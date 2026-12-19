package org.example.countries.steps;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.config.LogConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.example.countries.constants.Constants;

import static io.restassured.RestAssured.given;

public class Client {

    public RequestSpecification spec() {
        return given()
                .config(RestAssuredConfig.config().logConfig(LogConfig.logConfig().blacklistHeader("Authorization")))
                .filter(new AllureRestAssured())
                .accept(ContentType.JSON)
                .baseUri(Constants.BASE_URI)
                .basePath(Constants.BASE_API)
                .auth().oauth2(resolveApiToken());
    }

    private String resolveApiToken() {
        String token = System.getProperty(Constants.API_TOKEN_PROPERTY);
        if (token == null || token.isBlank()) {
            token = System.getenv(Constants.API_TOKEN_ENV);
        }
        if (token == null || token.isBlank()) {
            token = System.getenv(Constants.API_TOKEN_ALT_ENV);
        }
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(
                    "API token is not configured. Pass -D" + Constants.API_TOKEN_PROPERTY
                            + "=<token> or set " + Constants.API_TOKEN_ENV + " / "
                            + Constants.API_TOKEN_ALT_ENV + " environment variable."
            );
        }
        return token;
    }
}
