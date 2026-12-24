package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import com.frontline.specs.RequestSpecFactory;

public class ClaimTestHelpers {

    public static int createTestEvent(String name, String venue, String startsAt)
            throws IOException {

        return given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .body(Map.of(
                        "name", name,
                        "venue", venue,
                        "startsAt", startsAt))
                .when()
                .post("/api/events")
                .then()
                .statusCode(201)
                .body("name", equalTo(name))
                .body("venue", equalTo(venue))
                .body("startsAt", equalTo(startsAt))
                .extract()
                .path("id");
    }

    static int createTestTicketType(int eventId, int capacity,
            float price, String name) throws IOException {

        return given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .pathParam("eventId", eventId)
                .body(Map.of(
                        "name", name,
                        "price", price,
                        "capacity", capacity))
                .when()
                .post("/api/events/{eventId}/ticket-types")
                .then()
                .statusCode(201)
                .body("name", equalTo(name))
                .body("price", equalTo(price))
                .body("capacity", equalTo(capacity))
                .extract()
                .path("id");
    }

    static int createTestClaim(int eventId, int ticketTypeId,
            String buyerId, int quantity, float price,
            int expectedStatus) throws IOException {

        return given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .pathParam("eventId", eventId)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .body(Map.of(
                        "ticketTypeId", ticketTypeId,
                        "buyerId", buyerId,
                        "quantity", quantity))
                .when()
                .post("/api/events/{eventId}/claims")
                .then()
                .statusCode(expectedStatus)
                .body("claimId", notNullValue())
                .body("eventId", equalTo(eventId))
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("buyerId", equalTo(buyerId))
                .body("quantity", equalTo(quantity))
                .body("unitPrice", equalTo(price))
                .body("totalPrice", equalTo(price * quantity))
                .extract()
                .path("claimId");
    }

    static void getTicketAvailability(int eventId, int ticketTypeId,
            String expectedName, int expectedCapacity,
            int expectedClaimedCount, int expectedAvailableCount,
            int maxPerRequest) throws IOException {

        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .pathParam("eventId", eventId)
                .pathParam("ticketTypeId", ticketTypeId)
                .when()
                .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
                .then()
                .statusCode(200)
                .body("ticketTypeId", equalTo(ticketTypeId))
                .body("name", equalTo(expectedName))
                .body("capacity", equalTo(expectedCapacity))
                .body("claimedCount", equalTo(expectedClaimedCount))
                .body("availableCount", equalTo(expectedAvailableCount))
                .body("maxPerRequest", equalTo(maxPerRequest));
    }


    static void verifyTicketInventory(int eventId, int ticketTypeId,
        int expectedClaimedCount, int expectedAvailableCount)
        throws IOException {

    given()
            .spec(RequestSpecFactory.getRequestSpecification())
            .pathParam("eventId", eventId)
            .pathParam("ticketTypeId", ticketTypeId)
            .when()
            .get("/api/events/{eventId}/ticket-types/{ticketTypeId}/availability")
            .then()
            .statusCode(200)
            .body("claimedCount", equalTo(expectedClaimedCount))
            .body("availableCount", equalTo(expectedAvailableCount));
}
}