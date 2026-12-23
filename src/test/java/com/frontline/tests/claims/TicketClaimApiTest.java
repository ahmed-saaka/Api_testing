package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.atlassian.oai.validator.restassured.OpenApiValidationFilter;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.UUID;

import com.frontline.tests.config.RequestSpecFactory;



public class TicketClaimApiTest {
        int eventId;
        int ticketTypeId;

        private int createTestEvent() throws IOException {
                int eventId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("name", "Med", "venue", "Accra", "startsAt", "2027-06-15T18:00:00"))
                                .when()
                                .post("/api/events")
                                .then()
                                .statusCode(201)
                                .body("name", equalTo("Med"))
                                .body("venue", equalTo("Accra"))
                                .body("startsAt", notNullValue())
                                .extract()
                                .path("id");
                return eventId;
        }

        private int createTestTicketType(int eventId, int capacity) throws IOException {
                ticketTypeId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("name", "General Access", "price", 200, "capacity", capacity))
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/ticket-types")
                                .then()
                                .statusCode(201)
                                .body("name", equalTo("General Access"))
                                .body("price", equalTo(200))
                                .body("capacity", equalTo(capacity))
                                .extract()
                                .path("id");
                return ticketTypeId;

        }

        private int createTestClaim(int eventId, int ticketTypeId) throws IOException {
                int claimId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 5))
                                .pathParam("eventId", eventId)
                                .header("Idempotency-Key", idempotencyKey)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201)
                                .body("claimId", notNullValue())
                                .body("eventId", equalTo(eventId))
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("buyerId", equalTo("MED002"))
                                .body("quantity", equalTo(5))
                                .body("unitPrice", equalTo(200.00f))
                                .body("totalPrice", equalTo(1000.00f))
                                .body("createdAt", notNullValue())
                                .extract()
                                .path("claimId");
                return claimId;

        }

        private void getTicketAvailabilityTest(int eventId,
                        int ticketTypeId,
                        int expectedCapacity,
                        int expectedClaimedCount,
                        int expectedAvailableCount) throws IOException {

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", eventId)
                                .pathParam("ticketTypeId", ticketTypeId)
                                .log().ifValidationFails()
                                .when()
                                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                                .then()
                                .statusCode(200)
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("name", equalTo("General Access"))
                                .body("capacity", equalTo(expectedCapacity))
                                .body("claimedCount", equalTo(expectedClaimedCount))
                                .body("availableCount", equalTo(expectedAvailableCount))
                                .body("maxPerRequest", equalTo(10));
        }

        String idempotencyKey = UUID.randomUUID().toString();

        @Test
        void ticketClaim() throws IOException {
                int eventId = createTestEvent();
                int ticketTypeId = createTestTicketType(eventId, 100);

                // First request: verify that the claim is created successfully.
                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 5))
                                .pathParam("eventId", eventId)
                                .header("Idempotency-Key", idempotencyKey)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201)
                                .body("claimId", notNullValue())
                                .body("eventId", equalTo(eventId))
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("buyerId", equalTo("MED002"))
                                .body("quantity", equalTo(5))
                                .body("unitPrice", equalTo(200.00f))
                                .body("totalPrice", equalTo(1000.00f))
                                .body("createdAt", notNullValue());

                // Second request: verify that OpenAPI detects the known defect.
                OpenApiValidationFilter.OpenApiValidationException exception = assertThrows(
                                OpenApiValidationFilter.OpenApiValidationException.class,
                                () -> given()
                                                .spec(RequestSpecFactory.getRequestSpecification())
                                                .filter(new OpenApiValidationFilter(
                                                                "http://localhost:8080/v3/api-docs"))
                                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002",
                                                                "quantity", 5))
                                                .pathParam("eventId", eventId)
                                                .header("Idempotency-Key", idempotencyKey)
                                                .when()
                                                .post("/api/events/{eventId}/claims")
                                                .then()
                                                .statusCode(201));

                assertTrue(exception.getMessage().contains(
                                "validation.response.body.schema.format.date-time"));
        }

        @Test
        void getTicketAvailability() throws IOException {
                int eventId = createTestEvent();
                int ticketTypeId = createTestTicketType(eventId, 100);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", eventId)
                                .pathParam("ticketTypeId", ticketTypeId)
                                .log().ifValidationFails()
                                .when()
                                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                                .then()
                                .statusCode(200)
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("name", equalTo("General Access"))
                                .body("capacity", equalTo(100))
                                .body("claimedCount", equalTo(0))
                                .body("availableCount", equalTo(100))
                                .body("maxPerRequest", equalTo(10));
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/invalid-claim-quantities.csv", numLinesToSkip = 1)
        void invalidClaimQuantity(int quantity, int expectedStatus) throws IOException {

                int eventId = createTestEvent();

                int ticketTypeId = createTestTicketType(eventId, 100);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("quantity", quantity, "ticketTypeId", ticketTypeId, "buyerId", "MED002"))
                                .header("Idempotency-Key", idempotencyKey)
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(expectedStatus)
                                .body("fields.quantity", notNullValue());

        }

        @Test
        void idempotencyReplay() throws IOException {
                int eventId = createTestEvent();
                int ticketTypeId = createTestTicketType(eventId, 100);
                int firstClaimId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", idempotencyKey)
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 5))
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201)
                                .extract()
                                .path("claimId");

                int secondClaimId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", idempotencyKey)
                                .pathParam("eventId", eventId)
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 5))
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201)
                                .extract()
                                .path("claimId");
                assertEquals(firstClaimId, secondClaimId);

        }

        @Test
        void idempotencyKeyWithDifferentBody() throws IOException {
                String key = UUID.randomUUID().toString();

                int eventId = createTestEvent();
                int ticketTypeId = createTestTicketType(eventId, 100);
                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", key)
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 5))
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", key)
                                .pathParam("eventId", eventId)
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 3))
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(409);

        }

        @Test
        void soldOutEventTest() throws IOException {
                int eventId = createTestEvent();
                int ticketTypeId = createTestTicketType(eventId, 1);

                String firstKey = UUID.randomUUID().toString();
                String secondKey = UUID.randomUUID().toString();

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", firstKey)
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 1))
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", secondKey)
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", "MED002", "quantity", 1))
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(409);

                getTicketAvailabilityTest(eventId, ticketTypeId, 1, 1, 0);

        }
}
