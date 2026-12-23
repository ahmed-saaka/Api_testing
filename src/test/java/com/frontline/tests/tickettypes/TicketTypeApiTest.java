package com.frontline.tests.tickettypes;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.frontline.tests.config.RequestSpecFactory;

public class TicketTypeApiTest {
    int ticketTypeId;
     @Test
    void createTicketType() throws IOException {
        int eventId = given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .body(Map.of("name", "Med", "venue", "Accra", "startsAt", "2027-06-15T18:00:00"))
                .when()
                .post("/api/events")
                .then()
                .statusCode(201)
                .body("name", equalTo("Med"))
                .body("venue", equalTo("Accra"))
                .body("startsAt", notNullValue())
                .extract()
                .path("id");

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
