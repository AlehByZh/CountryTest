package org.example.countries.steps;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.LogConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.example.countries.constants.Constants;

import java.time.Duration;

import static io.restassured.RestAssured.given;

public class Client {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration CONNECTION_REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private static final RestAssuredConfig REST_ASSURED_CONFIG = RestAssuredConfig.config()
            .logConfig(LogConfig.logConfig().blacklistHeader("Authorization"))
            .httpClient(HttpClientConfig.httpClientConfig()
                    .connectTimeout(CONNECT_TIMEOUT)
                    .readTimeout(READ_TIMEOUT)
                    .connectionRequestTimeout(CONNECTION_REQUEST_TIMEOUT));

    private static final AllureRestAssured ALLURE_FILTER = new AllureRestAssured();

    private volatile String cachedToken;

    public RequestSpecification spec() {
        return specWithToken(resolveApiToken());
    }

    public RequestSpecification specWithToken(String token) {
        return baseSpec().auth().oauth2(token);
    }

    public RequestSpecification specWithAuthHeader(String authorizationHeader) {
        return baseSpec().header("Authorization", authorizationHeader);
    }

    public RequestSpecification specWithoutAuth() {
        return baseSpec();
    }

    private RequestSpecification baseSpec() {
        return given()
                .config(REST_ASSURED_CONFIG)
                .filter(ALLURE_FILTER)
                .accept(ContentType.JSON)
                .baseUri(Constants.BASE_URI)
                .basePath(Constants.BASE_API);
    }

    private String resolveApiToken() {
        String token = cachedToken;
        if (token != null) {
            return token;
        }
        synchronized (this) {
            if (cachedToken != null) {
                return cachedToken;
            }
            token = System.getProperty(Constants.API_TOKEN_PROPERTY);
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
            cachedToken = token;
            return token;
        }
    }
}
