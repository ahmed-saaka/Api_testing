package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.frontline.specs.RequestSpecFactory;
import com.frontline.tests.support.ClaimTestHelpers;

public class ClaimCreationApiTest {

    @Tag("known-defect")
    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/claims.csv", numLinesToSkip = 1)
    void ticketClaim(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int unknownEventId, int expectedStatus, int unknownClaimId,
            String secondEventName, int maxPerRequest,
            int expectedSuccessStatus) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);
        String key = UUID.randomUUID().toString();

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", key)
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedSuccessStatus)
                .body("claimId", notNullValue())
                .body("eventId", equalTo(eventId))
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("buyerId", equalTo(buyerId))
                .body("quantity", equalTo(quantity))
                .body("unitPrice", equalTo(price))
                .body("totalPrice", equalTo(price * quantity))
                .body("createdAt", notNullValue());

        ClaimTestHelpers.assertCreatedAtDateTimeMismatch(() -> given()
                        .spec(RequestSpecFactory.getRequestSpecification())
                        .filter(RequestSpecFactory.getOpenApiValidationFilter())
                        .header("Idempotency-Key", key)
                        .pathParam("eventId", eventId)
                        .body(Map.of(
                                "ticketTypeId", ticketTypeId,
                                "buyerId", buyerId,
                                "quantity", quantity))
                        .when()
                        .post("/api/events/{eventId}/claims")
                        .then()
                        .statusCode(expectedSuccessStatus));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/claims.csv", numLinesToSkip = 1)
    void unknownEvent(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int unknownEventId, int expectedStatus, int unknownClaimId,
            String secondEventName, int maxPerRequest,
            int expectedSuccessStatus) throws IOException {

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                ClaimTestHelpers.createTestEvent(name, venue, startsAt),
                capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", unknownEventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedStatus);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/invalid-claim-quantities.csv", numLinesToSkip = 1)
    void invalidClaimQuantity(int quantity, int expectedStatus,
            String name, String venue, String startsAt,
            String buyerId, int capacity, float price) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedStatus)
                .body("fields.quantity", notNullValue());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/missing-idempotency.csv", numLinesToSkip = 1)
    void missingIdempotencyKey(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int expectedBadRequestStatus, int expectedClaimedCount,
            int expectedAvailableCount, int maxPerRequest) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);
        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedBadRequestStatus);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/negative-claims.csv", numLinesToSkip = 1)
    void missingBuyerId(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int unknownTicketTypeId, String blankIdempotencyKey,
            int expectedBadRequestStatus, int expectedNotFoundStatus, int maxPerRequest)
            throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedBadRequestStatus)
                .body("fields.buyerId", notNullValue());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/negative-claims.csv", numLinesToSkip = 1)
    void missingTicketTypeId(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int unknownTicketTypeId, String blankIdempotencyKey,
            int expectedBadRequestStatus, int expectedNotFoundStatus, int maxPerRequest)
            throws IOException {
        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedBadRequestStatus)
                .body("fields.ticketTypeId", notNullValue());

    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/negative-claims.csv", numLinesToSkip = 1)
    void unknownTicketType(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int unknownTicketTypeId, String blankIdempotencyKey,
            int expectedBadRequestStatus, int expectedNotFoundStatus, int maxPerRequest)
            throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", unknownTicketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedNotFoundStatus);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/negative-claims.csv", numLinesToSkip = 1)
    void ticketTypeBelongsToAnotherEvent(String name, String venue,
            String startsAt, int capacity, float price, String buyerId,
            int quantity, int unknownTicketTypeId, String blankIdempotencyKey,
            int expectedBadRequestStatus, int expectedNotFoundStatus, int maxPerRequest)
            throws IOException {

        int firstEventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int secondEventId = ClaimTestHelpers.createTestEvent(
                name + " Second", venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                firstEventId, capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", secondEventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedNotFoundStatus);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/negative-claims.csv", numLinesToSkip = 1)
    void blankIdempotencyKey(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int unknownTicketTypeId, String blankIdempotencyKey,
            int expectedBadRequestStatus, int expectedNotFoundStatus, int maxPerRequest)
            throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                0, capacity, maxPerRequest);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", blankIdempotencyKey == null
                        ? ""
                        : blankIdempotencyKey)
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedBadRequestStatus);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                0, capacity, maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/creation/claim-boundaries.csv", numLinesToSkip = 1)
    void claimQuantityBoundary(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int expectedStatus) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedStatus)
                .body("quantity", equalTo(quantity));
    }

    @Test
    @DisplayName("Should reject malformed JSON with HTTP 400")
    @Tag("claims")
    void malformedJson() throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                "Malformed JSON Test Event",
                "Test Venue",
                "2027-02-15T10:00:00");

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body("{ \"ticketTypeId\": ")
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().body()
                .statusCode(400)
                .body("timestamp", notNullValue())
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"));

    }
}
