
package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import com.frontline.specs.RequestSpecFactory;
import java.util.List;
import io.restassured.response.Response;

public class ClaimIdempotencyApiTest {

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/idempotency/idempotency.csv", numLinesToSkip = 1)
    void idempotencyReplay(String name, String venue, String startsAt,
            int capacity, float price, String buyerId, int quantity,
            int secondQuantity, int expectedStatus,
            int expectedClaimedCount, int expectedAvailableCount,
            int expectedReplayStatus, int maxPerRequest) throws IOException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);
        String key = UUID.randomUUID().toString();

        Response firstResponse = given()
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
                .response();

        Response secondResponse = given()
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
                .response();
        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
        assertEquals(
                firstResponse.jsonPath().getInt("claimId"),
                secondResponse.jsonPath().getInt("claimId"));
        assertEquals(
                firstResponse.getHeader("Location"),
                secondResponse.getHeader("Location"));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/idempotency/idempotency.csv", numLinesToSkip = 1)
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

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/idempotency/concurrent-idempotency.csv", numLinesToSkip = 1)
    void concurrentIdempotencyRequests(String name, String venue,
            String startsAt, int capacity, float price, String buyerId,
            int quantity, int expectedStatus, int expectedClaimedCount,
            int expectedAvailableCount, int concurrentRequests)
            throws IOException, InterruptedException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);
        String key = UUID.randomUUID().toString();

        ExecutorService executor = Executors.newFixedThreadPool(concurrentRequests);
        CountDownLatch startSignal = new CountDownLatch(1);
        CountDownLatch readySignal = new CountDownLatch(concurrentRequests);

        try {
            List<CompletableFuture<io.restassured.response.Response>> requests = new ArrayList<>();

            for (int i = 0; i < concurrentRequests; i++) {

                CompletableFuture<io.restassured.response.Response> future = CompletableFuture.supplyAsync(() -> {
                    readySignal.countDown();
                    try {
                        startSignal.await();
                        return given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .header("Idempotency-Key", key)
                                .pathParam("eventId", eventId)
                                .body(Map.of(
                                        "ticketTypeId", ticketTypeId,
                                        "buyerId", buyerId,
                                        "quantity", quantity))
                                .when()
                                .post("/api/events/{eventId}/claims");

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);

                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }, executor);

                requests.add(future);
            }
            readySignal.await();
            startSignal.countDown();

            List<io.restassured.response.Response> responses = requests.stream()
                    .map(CompletableFuture::join)
                    .toList();

            for (io.restassured.response.Response response : responses) {
                assertEquals(expectedStatus, response.statusCode());
            }

            int expectedClaimId = responses.get(0).path("claimId");
            String expectedLocation = responses.get(0).header("Location");

            assertTrue(expectedLocation != null && !expectedLocation.isBlank());

            for (io.restassured.response.Response response : responses) {
                assertEquals(expectedClaimId, (int) response.path("claimId"));
                assertEquals(expectedLocation, response.header("Location"));
            }

        } finally {
            startSignal.countDown();
            executor.shutdownNow();
        }

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, 10);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/idempotency/cross-event-idempotency.csv", numLinesToSkip = 1)
    void idempotencyKeyReusedForDifferentEvent(
            String name, String venue, String startsAt,
            String secondEventName, String secondVenue, String secondStartsAt,
            int capacity, float price, String buyerId, int quantity,
            int expectedSuccessStatus, int expectedConflictStatus,
            int expectedClaimedCount, int expectedAvailableCount,
            int maxPerRequest) throws IOException {

        int firstEventId = ClaimTestHelpers.createTestEvent(
                name, venue, startsAt);

        int secondEventId = ClaimTestHelpers.createTestEvent(
                secondEventName, secondVenue, secondStartsAt);

        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                firstEventId, capacity, price, name);

        String key = UUID.randomUUID().toString();

        // First request: create the claim for the first event.
        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", key)
                .pathParam("eventId", firstEventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .statusCode(expectedSuccessStatus);

        // Second request: reuse the same key and body for another event.
        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .header("Idempotency-Key", key)
                .pathParam("eventId", secondEventId)
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .statusCode(expectedConflictStatus);

        // Confirm that inventory was deducted only once.
        ClaimTestHelpers.getTicketAvailability(
                firstEventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }
}