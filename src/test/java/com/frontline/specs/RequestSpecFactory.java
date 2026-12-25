package com.frontline.specs;

import java.io.IOException;
import java.util.Properties;

import com.atlassian.oai.validator.restassured.OpenApiValidationFilter;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;

public final class RequestSpecFactory {

    private static volatile OpenApiValidationFilter openApiValidationFilter;
    private static volatile Properties cachedProperties;

    private RequestSpecFactory() {
    }

    public static RequestSpecification getRequestSpecification() throws IOException {
        return new RequestSpecBuilder()
                .setBaseUri(getBaseUrl())
                .setContentType("application/json")
                .build();
    }

    public static String getBaseUrl() throws IOException {
        return System.getProperty("base.url", loadProperties().getProperty("base.url"));
    }

    public static OpenApiValidationFilter getOpenApiValidationFilter() throws IOException {
        if (openApiValidationFilter == null) {
            synchronized (RequestSpecFactory.class) {
                if (openApiValidationFilter == null) {
                    openApiValidationFilter = new OpenApiValidationFilter(
                            getBaseUrl() + "/v3/api-docs");
                }
            }
        }
        return openApiValidationFilter;
    }

    private static Properties loadProperties() throws IOException {
        if (cachedProperties == null) {
            synchronized (RequestSpecFactory.class) {
                if (cachedProperties == null) {
                    Properties properties = new Properties();
                    try (var input = RequestSpecFactory.class.getClassLoader()
                            .getResourceAsStream("config/dev.properties")) {
                        if (input == null) {
                            throw new IOException("config/dev.properties not found");
                        }
                        properties.load(input);
                    }
                    cachedProperties = properties;
                }
            }
        }
        return cachedProperties;
    }
}
