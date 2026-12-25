package com.frontline.tests.claims;

import com.frontline.tests.support.ClaimTestHelpers;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.containsString;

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
                .log().ifValidationFails()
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
                .log().ifValidationFails()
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
                .log().ifValidationFails()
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
                .log().ifValidationFails()
                .statusCode(expectedStatus)
                .body("status", equalTo(expectedStatus))
                .body("error", equalTo("Conflict"))
                .body("message", containsString("Idempotency key"));

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/testdata/claims/idempotency/concurrent-idempotency.csv", numLinesToSkip = 1)
    void concurrentIdempotencyRequests(String name, String venue,
            String startsAt, int capacity, float price, String buyerId,
            int quantity, int expectedStatus, int expectedClaimedCount,
            int expectedAvailableCount, int concurrentRequests, int maxPerRequest)
            throws IOException, InterruptedException {

        int eventId = ClaimTestHelpers.createTestEvent(name, venue, startsAt);
        int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                eventId, capacity, price, name);
        String key = UUID.randomUUID().toString();

        ExecutorService executor = Executors.newFixedThreadPool(concurrentRequests);
        CountDownLatch startSignal = new CountDownLatch(1);
        CountDownLatch readySignal = new CountDownLatch(concurrentRequests);

        try {
            List<CompletableFuture<Response>> requests = new ArrayList<>();

            for (int i = 0; i < concurrentRequests; i++) {

                CompletableFuture<Response> future = CompletableFuture.supplyAsync(() -> {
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
                        throw new RuntimeException("Concurrent claim request failed for event "
                                + eventId + ", ticket type " + ticketTypeId
                                + " and idempotency key " + key, e);
                    }
                }, executor);

                requests.add(future);
            }
            readySignal.await();
            startSignal.countDown();

            List<Response> responses = requests.stream()
                    .map(CompletableFuture::join)
                    .toList();

            assertEquals(concurrentRequests, responses.size(),
                    "Every concurrent request should return a response");
            for (Response response : responses) {
                assertEquals(expectedStatus, response.statusCode(),
                        "Unexpected response body: " + response.asString());
            }

            Integer expectedClaimIdValue = responses.get(0).path("claimId");
            assertNotNull(expectedClaimIdValue,
                    "The first concurrent response must contain claimId: " + responses.get(0).asString());
            int expectedClaimId = expectedClaimIdValue;
            String expectedLocation = responses.get(0).header("Location");

            assertTrue(expectedLocation != null && !expectedLocation.isBlank());

            for (Response response : responses) {
                Integer actualClaimId = response.path("claimId");
                assertNotNull(actualClaimId,
                        "Concurrent response must contain claimId: " + response.asString());
                assertEquals(expectedClaimId, actualClaimId);
                assertEquals(expectedLocation, response.header("Location"));
            }

        } finally {
            startSignal.countDown();
            executor.shutdown();
            if (!executor.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {
                executor.shutdownNow();
                assertTrue(executor.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS),
                        "Concurrent request executor did not terminate");
            }
        }

        ClaimTestHelpers.getTicketAvailability(
                eventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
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
                .log().ifValidationFails()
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
                .log().ifValidationFails()
                .statusCode(expectedConflictStatus);

        // Confirm that inventory was deducted only once.
        ClaimTestHelpers.getTicketAvailability(
                firstEventId, ticketTypeId, name, capacity,
                expectedClaimedCount, expectedAvailableCount, maxPerRequest);
    }
}
