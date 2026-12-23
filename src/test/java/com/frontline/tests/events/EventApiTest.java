package com.frontline.tests.events;

import com.frontline.tests.config.RequestSpecFactory;



import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;


import java.io.IOException;
import java.util.List;
import java.util.Map;

public class EventApiTest {

    int eventId;
   

    @DisplayName("Should return all events with HTTP 200 and valid response fields")
    @Tag("events")
    @Test
    void getEvents() throws IOException {
        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .when()
                .get("/api/events")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .contentType("application/json")
                .body("size()", greaterThanOrEqualTo(1))
                .body("$", instanceOf((List.class)))
                .body("[0].name", notNullValue())
                .body("[0].venue", notNullValue())
                .body("[0].startsAt", notNullValue());
    }

    @DisplayName("Create new events and show response body and fields")
    @Tag("events")
    @Test
    void createEvent() throws IOException {
        eventId = given()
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

    }

   

}