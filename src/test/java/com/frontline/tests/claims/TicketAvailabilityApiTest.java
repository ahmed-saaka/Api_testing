
package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.frontline.specs.RequestSpecFactory;

public class TicketAvailabilityApiTest {

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/availability.csv",
            numLinesToSkip = 1)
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
                .pathParam("eventId", eventId)
                .pathParam("ticketTypeId", ticketTypeId)
                .when()
                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                .then()
                .statusCode(expectedStatus)
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("name", equalTo(name))
                .body("capacity", equalTo(capacity))
                .body("claimedCount", equalTo(expectedClaimedCount))
                .body("availableCount", equalTo(expectedAvailableCount))
                .body("maxPerRequest", equalTo(maxPerRequest));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims.csv",
            numLinesToSkip = 1)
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
    @CsvFileSource(resources = "/testdata/sold-out.csv",
            numLinesToSkip = 1)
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
                .statusCode(expectedStatus);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount,
                maxPerRequest);
    }
}
