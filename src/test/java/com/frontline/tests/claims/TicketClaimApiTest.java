
package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.atlassian.oai.validator.restassured.OpenApiValidationFilter;
import com.frontline.tests.config.RequestSpecFactory;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TicketClaimApiTest {

        private int createTestEvent(String name, String venue, String startsAt) throws IOException {
                int eventId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("name", name, "venue", venue, "startsAt", startsAt))
                                .when()
                                .post("/api/events")
                                .then()
                                .statusCode(201)
                                .body("name", equalTo(name))
                                .body("venue", equalTo(venue))
                                .body("startsAt", equalTo(startsAt))
                                .extract()
                                .path("id");
                return eventId;
        }

        private int createTestTicketType(int eventId, int capacity, float price, String name) throws IOException {
                int ticketTypeId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("name", name, "price", price, "capacity", capacity))
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/ticket-types")
                                .then()
                                .statusCode(201)
                                .body("name", equalTo(name))
                                .body("price", equalTo(price))
                                .body("capacity", equalTo(capacity))
                                .extract()
                                .path("id");
                return ticketTypeId;
        }

        private int createTestClaim(int eventId, int ticketTypeId, String buyerId, int quantity,
                        float unitPrice, float totalPrice) throws IOException {

                String idempotencyKey = UUID.randomUUID().toString();

                int claimId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("ticketTypeId", ticketTypeId, "buyerId", buyerId, "quantity", quantity))
                                .pathParam("eventId", eventId)
                                .header("Idempotency-Key", idempotencyKey)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(201)
                                .body("claimId", notNullValue())
                                .body("eventId", equalTo(eventId))
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("buyerId", equalTo(buyerId))
                                .body("quantity", equalTo(quantity))
                                .body("unitPrice", equalTo(unitPrice))
                                .body("totalPrice", equalTo(totalPrice))
                                .extract()
                                .path("claimId");
                return claimId;
        }

        private void getTicketAvailabilityTest(int eventId, int ticketTypeId, String expectedName,
                        int expectedCapacity, int expectedClaimedCount, int expectedAvailableCount)
                        throws IOException {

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
                                .body("name", equalTo(expectedName))
                                .body("capacity", equalTo(expectedCapacity))
                                .body("claimedCount", equalTo(expectedClaimedCount))
                                .body("availableCount", equalTo(expectedAvailableCount))
                                .body("maxPerRequest", equalTo(10));
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims.csv", numLinesToSkip = 1)
        void ticketClaim(String name, String venue, String startsAt, int capacity, float price)
                        throws IOException {

                int eventId = createTestEvent(name, venue, startsAt);
                int ticketTypeId = createTestTicketType(eventId, capacity, price, name);
                String idempotencyKey = UUID.randomUUID().toString();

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
                                .body("unitPrice", equalTo(price))
                                .body("totalPrice", equalTo(price * 5))
                                .body("createdAt", notNullValue());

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

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims.csv", numLinesToSkip = 1)
        void getTicketAvailability(String name, String venue, String startsAt, int capacity, float price)
                        throws IOException {

                int eventId = createTestEvent(name, venue, startsAt);
                int ticketTypeId = createTestTicketType(eventId, capacity, price, name);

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
                                .body("name", equalTo(name))
                                .body("capacity", equalTo(capacity))
                                .body("claimedCount", equalTo(0))
                                .body("availableCount", equalTo(capacity))
                                .body("maxPerRequest", equalTo(10));
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/invalid-claim-quantities.csv", numLinesToSkip = 1)
        void invalidClaimQuantity(int quantity, int expectedStatus, String name, String venue,
                        String startsAt, String buyerId) throws IOException {

                int eventId = createTestEvent(name, venue, startsAt);
                int ticketTypeId = createTestTicketType(eventId, 100, 200.00f, name);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .body(Map.of("quantity", quantity, "ticketTypeId", ticketTypeId, "buyerId", buyerId))
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .pathParam("eventId", eventId)
                                .when()
                                .post("/api/events/{eventId}/claims")
                                .then()
                                .statusCode(expectedStatus)
                                .body("fields.quantity", notNullValue());
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims.csv", numLinesToSkip = 1)
        void idempotencyReplay(String name, String venue, String startsAt, int capacity, float price)
                        throws IOException {

                int eventId = createTestEvent(name, venue, startsAt);
                int ticketTypeId = createTestTicketType(eventId, capacity, price, name);
                String key = UUID.randomUUID().toString();

                int firstClaimId = given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", key)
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
                                .header("Idempotency-Key", key)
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

                int eventId = createTestEvent("Idempotency Test Event", "Test Venue", "2027-01-23T09:00:00");
                int ticketTypeId = createTestTicketType(eventId, 100, 200.00f, "Idempotency Test Ticket");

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
                int eventId = createTestEvent("Sold Out Test Event", "Test Venue", "2027-01-23T09:00:00");
                int ticketTypeId = createTestTicketType(eventId, 1, 200.00f, "Sold Out Test Ticket");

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

                getTicketAvailabilityTest(eventId, ticketTypeId, "Sold Out Test Ticket", 1, 1, 0);
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims.csv", numLinesToSkip = 1)
        void getTicketClaim(String name, String venue, String startsAt, int capacity, float price)
                        throws IOException {

                int eventId = createTestEvent(name, venue, startsAt);
                int ticketTypeId = createTestTicketType(eventId, capacity, price, name);
                int claimId = createTestClaim(eventId, ticketTypeId, "MED002", 5, price, price * 5);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", eventId)
                                .pathParam("claimId", claimId)
                                .when()
                                .get("/api/events/{eventId}/claims/{claimId}")
                                .then()
                                .statusCode(200)
                                .body("claimId", equalTo(claimId))
                                .body("eventId", equalTo(eventId))
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("buyerId", equalTo("MED002"))
                                .body("quantity", equalTo(5))
                                .body("unitPrice", equalTo( price));
        }
}
