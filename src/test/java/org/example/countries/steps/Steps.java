package org.example.countries.steps;

import io.qameta.allure.Step;
import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.example.countries.constants.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

public class Steps {

    private static final Logger log = LoggerFactory.getLogger(Steps.class);
    private static final String RESPONSE_FIELDS = "codes.alpha_3,borders";
    private static final int HTTP_TOO_MANY_REQUESTS = 429;
    private static final int MAX_RATE_LIMIT_RETRIES = 2;
    private static final long DEFAULT_RETRY_DELAY_MS = 1000L;

    private final Client client;

    public Steps() {
        this(new Client());
    }

    public Steps(Client client) {
        this.client = client;
    }

    @Step("Отправка запроса на получение списка стран по code: {countryCode}")
    public ValidatableResponse sendGetNeighbours(String countryCode) {
        return getByPath("/codes.alpha_3/{code}", "code", countryCode, null, "границ для страны " + countryCode, client::spec);
    }

    @Step("Отправка запроса на получение страны {countryCode} с пользовательским токеном")
    public ValidatableResponse sendGetNeighboursWithToken(String countryCode, String token) {
        return getByPath(
                "/codes.alpha_3/{code}",
                "code",
                countryCode,
                null,
                "границ для страны " + countryCode + " с пользовательским токеном",
                () -> client.specWithToken(token)
        );
    }

    @Step("Отправка запроса на получение страны {countryCode} с заголовком Authorization")
    public ValidatableResponse sendGetNeighboursWithAuthHeader(String countryCode, String authorizationHeader) {
        return requestByPath(
                Method.GET,
                "/codes.alpha_3/{code}",
                "code",
                countryCode,
                null,
                "границ для страны " + countryCode + " с пользовательским заголовком Authorization",
                () -> client.specWithAuthHeader(authorizationHeader)
        );
    }

    @Step("Отправка запроса на получение страны {countryCode} без токена авторизации")
    public ValidatableResponse sendGetNeighboursWithoutToken(String countryCode) {
        return getByPath(
                "/codes.alpha_3/{code}",
                "code",
                countryCode,
                null,
                "границ для страны " + countryCode + " без токена",
                client::specWithoutAuth
        );
    }

    @Step("Отправка запроса на обратный поиск стран, граничащих с: {countryCode}")
    public ValidatableResponse sendGetBorderingCountries(String countryCode) {
        return getByPath(
                "/borders/{alpha_3}",
                "alpha_3",
                countryCode,
                Constants.DEFAULT_LIST_LIMIT,
                "стран, граничащих с " + countryCode,
                client::spec
        );
    }

    @Step("Отправка несуществующего запроса на эндпоинт")
    public ValidatableResponse sendGetUnknownEndpoint() {
        return requestByPath(Method.GET, "/unknown-endpoint", null, null, null, "несуществующего эндпоинта", client::spec);
    }

    @Step("Отправка {method}-запроса на GET-эндпоинт для страны {countryCode}")
    public ValidatableResponse sendUnsupportedMethodToNeighbours(Method method, String countryCode) {
        return requestByPath(
                method,
                "/codes.alpha_3/{code}",
                "code",
                countryCode,
                null,
                "проверки неподдерживаемого метода " + method + " для " + countryCode,
                client::spec
        );
    }

    private ValidatableResponse getByPath(
            String path,
            String pathParamName,
            String pathParamValue,
            Integer limit,
            String targetDescription,
            Supplier<RequestSpecification> specSupplier
    ) {
        return requestByPath(Method.GET, path, pathParamName, pathParamValue, limit, targetDescription, specSupplier);
    }

    private ValidatableResponse requestByPath(
            Method method,
            String path,
            String pathParamName,
            String pathParamValue,
            Integer limit,
            String targetDescription,
            Supplier<RequestSpecification> specSupplier
    ) {
        log.info("Выполнение {} запроса для получения {}", method, targetDescription);
        Response response = executeWithRateLimitRetry(method, path, pathParamName, pathParamValue, limit, specSupplier);
        log.info("Получен ответ (статус {}) на {} запрос по получению {}", response.statusCode(), method, targetDescription);
        return response.then().log().ifValidationFails();
    }

    private Response executeWithRateLimitRetry(
            Method method,
            String path,
            String pathParamName,
            String pathParamValue,
            Integer limit,
            Supplier<RequestSpecification> specSupplier
    ) {
        for (int attempt = 0; ; attempt++) {
            RequestSpecification spec = specSupplier.get()
                    .queryParam("response_fields", RESPONSE_FIELDS);
            if (pathParamName != null && pathParamValue != null) {
                spec.pathParam(pathParamName, pathParamValue);
            }
            if (limit != null) {
                spec.queryParam("limit", limit);
            }
            Response response = spec.when().request(method, path);
            if (response.statusCode() != HTTP_TOO_MANY_REQUESTS || attempt >= MAX_RATE_LIMIT_RETRIES) {
                return response;
            }
            long delayMs = resolveRetryDelayMs(response, attempt);
            log.warn("Получен 429 Too Many Requests, повторная попытка через {} мс (попытка {}/{})",
                    delayMs, attempt + 1, MAX_RATE_LIMIT_RETRIES);
            sleepQuietly(delayMs);
        }
    }

    private long resolveRetryDelayMs(Response response, int attempt) {
        String retryAfter = response.getHeader("Retry-After");
        if (retryAfter != null && !retryAfter.isBlank()) {
            try {
                long seconds = Long.parseLong(retryAfter.trim());
                if (seconds > 0) {
                    return seconds * 1000L;
                }
            } catch (NumberFormatException ignored) {
                // Non-numeric Retry-After header; fall back to exponential backoff.
            }
        }
        return DEFAULT_RETRY_DELAY_MS * (attempt + 1);
    }

    private void sleepQuietly(long delayMs) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание перед повтором запроса после 429 было прервано", e);
        }
    }
}