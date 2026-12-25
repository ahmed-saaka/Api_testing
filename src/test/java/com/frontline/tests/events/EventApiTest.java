package com.frontline.tests.events;

import com.frontline.specs.RequestSpecFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static io.restassured.RestAssured.given;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.notNullValue;

import java.io.IOException;

import java.util.Map;

public class EventApiTest {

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
                .contentType("application/json")
                .body("size()", greaterThanOrEqualTo(1))
                .body("[0].name", notNullValue())
                .body("[0].venue", notNullValue())
                .body("[0].startsAt", notNullValue());
    }

    @DisplayName("Create new events and show response body and fields")
    @Tag("events")
    @CsvFileSource(resources = "/testdata/events/events.csv", numLinesToSkip = 1)
    @ParameterizedTest
    void createEvent(String name, String venue, String startsAt) throws IOException {
        given()
                .spec(RequestSpecFactory.getRequestSpecification())
                .body(Map.of("name", name, "venue", venue, "startsAt", startsAt))
                .when()
                .post("/api/events")
                .then()
                .statusCode(201)
                .body("name", equalTo(name))
                .body("venue", equalTo(venue))
                .body("startsAt",equalTo(startsAt))
                .body("id", notNullValue());

    }
}
