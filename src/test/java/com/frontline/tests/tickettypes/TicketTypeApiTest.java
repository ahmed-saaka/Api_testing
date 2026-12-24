package com.frontline.tests.tickettypes;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import com.frontline.specs.RequestSpecFactory;

public class TicketTypeApiTest {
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

    int ticketTypeId;

    @CsvFileSource(resources = "/testdata/events/events.csv", numLinesToSkip = 1)
    @ParameterizedTest
    void createTicketType(String name, String venue, String startsAt) throws IOException {
        int eventId = createTestEvent(name, venue, startsAt);

        ticketTypeId = given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .body(Map.of("name", "General Access", "price", 200, "capacity", 100))
                .pathParam("eventId", eventId)
                .when()
                .post("/api/events/{eventId}/ticket-types")
                .then()
                .statusCode(201)
                .body("name", equalTo("General Access"))
                .body("price", equalTo(200))
                .body("capacity", equalTo(100))
                .extract()
                .path("id");

    }

}
