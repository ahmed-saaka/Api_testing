package com.frontline.tests.config;

import java.io.IOException;
import java.util.Properties;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;

public class RequestSpecFactory {

    public static RequestSpecification getRequestSpecification() throws IOException {
        Properties properties = new Properties();

        try (var input = RequestSpecFactory.class.getClassLoader()
                .getResourceAsStream("config.properties")) {

            if (input == null) {
                throw new IOException("config.properties not found");
            }

            properties.load(input);
        }

        return new RequestSpecBuilder()
                .setBaseUri(properties.getProperty("base.url"))
                .setContentType("application/json")
                .build();
    }
}