package com.frontline.tests.events;

import com.frontline.tests.config.RequestSpecFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;

import static org.hamcrest.Matchers.equalTo;

import java.io.IOException;

import java.util.Map;

public class EventApiTest {

    int eventId;

    @DisplayName("Should return all events with HTTP 200")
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
                .contentType("application/json");
    }

    @DisplayName("Create new events and show response body and fields")
    @Tag("events")
    @CsvFileSource(resources = "/testdata/events.csv", numLinesToSkip = 1)
    @ParameterizedTest
    void createEvent(String name, String venue, String startsAt) throws IOException {
        eventId = given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .body(Map.of("name", name, "venue", venue, "startsAt", startsAt))
                .when()
                .post("/api/events")
                .then()
                .statusCode(201)
                .body("name", equalTo(name))
                .body("venue", equalTo(venue))
                .body("startsAt", notNullValue(), equalTo(startsAt))
                .extract()
                .path("id");

    }

}