
package com.frontline.tests.claims;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.atlassian.oai.validator.restassured.OpenApiValidationFilter;
import com.frontline.specs.RequestSpecFactory;

public class ClaimRetrievalApiTest {

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims/retrieval/retrieval.csv", numLinesToSkip = 1)
        void getTicketClaim(String name, String venue, String startsAt,
                        int capacity, float price, String buyerId, int quantity,
                        int unknownEventId, int expectedNotFoundStatus,
                        int unknownClaimId, String secondEventName,
                        int expectedClaimCreationStatus,
                        int expectedRetrievalStatus) throws IOException {

                int eventId = ClaimTestHelpers.createTestEvent(
                                name, venue, startsAt);

                int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                                eventId, capacity, price, name);

                int claimId = ClaimTestHelpers.createTestClaim(
                                eventId, ticketTypeId, buyerId, quantity,
                                price, expectedClaimCreationStatus);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", eventId)
                                .pathParam("claimId", claimId)
                                .when()
                                .get("/api/events/{eventId}/claims/{claimId}")
                                .then()
                                .statusCode(expectedRetrievalStatus)
                                .body("claimId", equalTo(claimId))
                                .body("eventId", equalTo(eventId))
                                .body("ticketTypeId", equalTo(ticketTypeId))
                                .body("buyerId", equalTo(buyerId))
                                .body("quantity", equalTo(quantity))
                                .body("unitPrice", equalTo(price))
                                .body("totalPrice", equalTo(price * quantity));

                OpenApiValidationFilter.OpenApiValidationException exception = org.junit.jupiter.api.Assertions
                                .assertThrows(
                                                OpenApiValidationFilter.OpenApiValidationException.class,
                                                () -> given()
                                                                .spec(RequestSpecFactory.getRequestSpecification())
                                                                .filter(new OpenApiValidationFilter(
                                                                                RequestSpecFactory.getBaseUrl()
                                                                                                + "/v3/api-docs"))
                                                                .pathParam("eventId", eventId)
                                                                .pathParam("claimId", claimId)
                                                                .when()
                                                                .get("/api/events/{eventId}/claims/{claimId}")
                                                                .then()
                                                                .statusCode(expectedRetrievalStatus));

                org.junit.jupiter.api.Assertions.assertTrue(
                                exception.getMessage().contains(
                                                "validation.response.body.schema.format.date-time"));
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims/retrieval/retrieval.csv", numLinesToSkip = 1)
        void getClaimWithUnknownEvent(String name, String venue,
                        String startsAt, int capacity, float price, String buyerId,
                        int quantity, int unknownEventId, int expectedNotFoundStatus,
                        int unknownClaimId, String secondEventName,
                        int expectedClaimCreationStatus,
                        int expectedRetrievalStatus) throws IOException {

                int eventId = ClaimTestHelpers.createTestEvent(
                                name, venue, startsAt);

                int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                                eventId, capacity, price, name);

                int claimId = ClaimTestHelpers.createTestClaim(
                                eventId, ticketTypeId, buyerId, quantity,
                                price, expectedClaimCreationStatus);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", unknownEventId)
                                .pathParam("claimId", claimId)
                                .when()
                                .get("/api/events/{eventId}/claims/{claimId}")
                                .then()
                                .statusCode(expectedNotFoundStatus)
                                .body("timestamp", notNullValue())
                                .body("status", equalTo(expectedNotFoundStatus))
                                .body("error", equalTo("Not Found"))
                                .body("message", equalTo("Ticket claim not found"))
                                .body("fields", equalTo(Map.of()));
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims/retrieval/retrieval.csv", numLinesToSkip = 1)
        void getUnknownClaim(String name, String venue, String startsAt,
                        int capacity, float price, String buyerId, int quantity,
                        int unknownEventId, int expectedNotFoundStatus,
                        int unknownClaimId, String secondEventName,
                        int expectedClaimCreationStatus,
                        int expectedRetrievalStatus) throws IOException {

                int eventId = ClaimTestHelpers.createTestEvent(
                                name, venue, startsAt);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", eventId)
                                .pathParam("claimId", unknownClaimId)
                                .when()
                                .get("/api/events/{eventId}/claims/{claimId}")
                                .then()
                                .statusCode(expectedNotFoundStatus)
                                .body("timestamp", notNullValue())
                                .body("status", equalTo(expectedNotFoundStatus))
                                .body("error", equalTo("Not Found"))
                                .body("message", equalTo("Ticket claim not found"))
                                .body("fields", equalTo(Map.of()));
        }

        @ParameterizedTest
        @CsvFileSource(resources = "/testdata/claims/retrieval/retrieval.csv", numLinesToSkip = 1)
        void getClaimUsingWrongEvent(String name, String venue,
                        String startsAt, int capacity, float price, String buyerId,
                        int quantity, int unknownEventId, int expectedNotFoundStatus,
                        int unknownClaimId, String secondEventName,
                        int expectedClaimCreationStatus,
                        int expectedRetrievalStatus) throws IOException {

                int firstEventId = ClaimTestHelpers.createTestEvent(
                                name, venue, startsAt);

                int secondEventId = ClaimTestHelpers.createTestEvent(
                                secondEventName, venue, startsAt);

                int ticketTypeId = ClaimTestHelpers.createTestTicketType(
                                firstEventId, capacity, price, name);

                int claimId = ClaimTestHelpers.createTestClaim(
                                firstEventId, ticketTypeId, buyerId, quantity,
                                price, expectedClaimCreationStatus);

                given()
                                .spec(RequestSpecFactory.getRequestSpecification())
                                .pathParam("eventId", secondEventId)
                                .pathParam("claimId", claimId)
                                .when()
                                .get("/api/events/{eventId}/claims/{claimId}")
                                .then()
                                .statusCode(expectedNotFoundStatus)
                                .body("timestamp", notNullValue())
                                .body("status", equalTo(expectedNotFoundStatus))
                                .body("error", equalTo("Not Found"))
                                .body("message", equalTo("Ticket claim not found"))
                                .body("fields", equalTo(Map.of()));
        }
}