package com.frontline.specs;

import java.io.IOException;
import java.util.Properties;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;

public class RequestSpecFactory {

    public static RequestSpecification getRequestSpecification() throws IOException {
        Properties properties = new Properties();

        try (var input = RequestSpecFactory.class.getClassLoader()
                .getResourceAsStream("config/dev.properties")) {

            if (input == null) {
                throw new IOException("config/dev.properties not found");
            }

            properties.load(input);
        }

        return new RequestSpecBuilder()
                .setBaseUri(System.getProperty("base.url", properties.getProperty("base.url")))
                .setContentType("application/json")
                .build();
    }

    public static String getBaseUrl() throws IOException {
        Properties properties = new Properties();

        try (var input = RequestSpecFactory.class.getClassLoader()
                .getResourceAsStream("config/dev.properties")) {

            if (input == null) {
                throw new IOException("config/dev.properties not found");
            }

            properties.load(input);
        }

        return System.getProperty("base.url", properties.getProperty("base.url"));
    }
}