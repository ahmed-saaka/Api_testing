
package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.frontline.specs.RequestSpecFactory;

public class ClaimIdempotencyApiTest {

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/idempotency.csv",
            numLinesToSkip = 1)
    void idempotencyReplay(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int secondQuantity, int expectedStatus,
            int expectedClaimedCount, int expectedAvailableCount,
            int expectedReplayStatus, int maxPerRequest) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);
        String key = UUID.randomUUID().toString();

        int firstClaimId = given()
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
                .statusCode(expectedReplayStatus)
                .extract()
                .path("claimId");

        int secondClaimId = given()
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
                .statusCode(expectedReplayStatus)
                .extract()
                .path("claimId");

        assertEquals(firstClaimId, secondClaimId);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/idempotency.csv",
            numLinesToSkip = 1)
    void idempotencyKeyWithDifferentBody(String name, String venue,
            String startsAt, int capacity, float price, String buyerId,
            int quantity, int secondQuantity, int expectedStatus,
            int expectedClaimedCount, int expectedAvailableCount,
            int expectedReplayStatus, int maxPerRequest) throws IOException {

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
                .statusCode(expectedReplayStatus);

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", key)
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", secondQuantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .statusCode(expectedStatus);

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }
}
