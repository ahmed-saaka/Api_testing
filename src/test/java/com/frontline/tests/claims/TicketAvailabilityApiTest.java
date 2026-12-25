package com.frontline.tests.claims;

import com.frontline.tests.support.ClaimTestHelpers;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.frontline.specs.RequestSpecFactory;

public class TicketAvailabilityApiTest {

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/availability/availability.csv", numLinesToSkip = 1)
    void getTicketAvailability(String name, String venue,
            String startsAt, int capacity, float price,
            int expectedClaimedCount, int expectedAvailableCount,
            int maxPerRequest, int expectedStatus) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .filter(RequestSpecFactory.getOpenApiValidationFilter())
                .pathParam("eventId", eventId)
                .pathParam("ticketTypeId", ticketTypeId)
                .when()
                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedStatus)
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("name", equalTo(name))
                .body("capacity", equalTo(capacity))
                .body("claimedCount", equalTo(expectedClaimedCount))
                .body("availableCount", equalTo(expectedAvailableCount))
                .body("maxPerRequest", equalTo(maxPerRequest));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/claims.csv", numLinesToSkip = 1)
    void availabilityAfterClaim(String name, String venue,
            String startsAt, int capacity, float price, String buyerId,
            int quantity, int unknownEventId, int expectedStatus,
            int unknownClaimId, String secondEventName,
            int maxPerRequest, int expectedSuccessStatus) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        ClaimTestHelpers.createTestClaim(
                eventId, ticketTypeId, buyerId, quantity,
                price, expectedSuccessStatus);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                quantity, capacity - quantity, maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/availability/sold-out.csv", numLinesToSkip = 1)
    void soldOutEventTest(String name, String venue,
            String startsAt, int capacity, float price, String buyerId,
            int quantity, int expectedStatus, int expectedClaimedCount,
            int expectedAvailableCount, int expectedSuccessStatus,
            int maxPerRequest) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        ClaimTestHelpers.createTestClaim(
                eventId, ticketTypeId, buyerId, quantity,
                price, expectedSuccessStatus);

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
                .body("status", equalTo(expectedStatus))
                .body("error", equalTo("Conflict"))
                .body("message", containsString("Not enough tickets available"));

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount,
                maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/availability/partial-sell-out.csv", numLinesToSkip = 1)
    void partialSellOut(String name, String venue, String startsAt,
            int capacity, float price, String buyerId,
            int initialClaimQuantity, int firstQuantity, int secondQuantity,
            int expectedSuccessStatus, int expectedConflictStatus,
            int expectedClaimedCount, int expectedAvailableCount,
            int maxPerRequest) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        // Claim the initial quantity supplied by the CSV row.
        ClaimTestHelpers.createTestClaim(
                eventId, ticketTypeId, buyerId,
                initialClaimQuantity, price, expectedSuccessStatus);
        // Claim the first additional quantity supplied by the CSV row.

        ClaimTestHelpers.createTestClaim(
                eventId, ticketTypeId, buyerId,
                firstQuantity, price, expectedSuccessStatus);
        // Attempt the second additional quantity, which should exceed remaining inventory.
        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", secondQuantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedConflictStatus)
                .body("status", equalTo(expectedConflictStatus))
                .body("error", equalTo("Conflict"))
                .body("message", containsString("Not enough tickets available"));

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/availability/negative-availability.csv", numLinesToSkip = 1)
    void getAvailabilityWithUnknownEvent(String name, String venue,
            String startsAt, int capacity, float price,
            int unknownEventId, int unknownTicketTypeId,
            int expectedNotFoundStatus) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .pathParam("eventId", unknownEventId)
                .pathParam("ticketTypeId", ticketTypeId)
                .when()
                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedNotFoundStatus)
                .body("timestamp", notNullValue())
                .body("status", equalTo(expectedNotFoundStatus))
                .body("error", equalTo("Not Found"))
                .body("message", containsString("Event " + unknownEventId + " not found"))
                .body("fields", equalTo(Map.of()));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/availability/negative-availability.csv", numLinesToSkip = 1)
    void getAvailabilityWithUnknownTicketType(String name, String venue,
            String startsAt, int capacity, float price,
            int unknownEventId, int unknownTicketTypeId,
            int expectedNotFoundStatus) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .pathParam("eventId", eventId)
                .pathParam("ticketTypeId", unknownTicketTypeId)
                .when()
                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                .then()
                .log().ifValidationFails()
                .statusCode(expectedNotFoundStatus)
                .body("timestamp", notNullValue())
                .body("status", equalTo(expectedNotFoundStatus))
                .body("error", equalTo("Not Found"))
                .body("message", containsString("Ticket type " + unknownTicketTypeId + " not found"))
                .body("fields", equalTo(Map.of()));
    }
}
