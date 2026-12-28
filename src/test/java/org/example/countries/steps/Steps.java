package org.example.countries.steps;

import io.qameta.allure.Step;
import io.restassured.response.ValidatableResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Steps extends Client {

    private static final Logger log = LoggerFactory.getLogger(Steps.class);
    private static final String RESPONSE_FIELDS = "codes.alpha_3,borders";

    @Step("Отправка запроса на получение списка стран по code: {countryCode}")
    public ValidatableResponse sendGetNeighbours(String countryCode) {
        return getByPath("/codes.alpha_3/{code}", "code", countryCode, "границ для страны " + countryCode);
    }

    @Step("Отправка запроса на обратный поиск стран, граничащих с: {countryCode}")
    public ValidatableResponse sendGetBorderingCountries(String countryCode) {
        return getByPath("/borders/{alpha_3}", "alpha_3", countryCode, "стран, граничащих с " + countryCode);
    }

    private ValidatableResponse getByPath(String path, String pathParamName, String pathParamValue, String targetDescription) {
        log.info("Выполнение запроса для получения {}", targetDescription);
        ValidatableResponse response = spec()
                .pathParam(pathParamName, pathParamValue)
                .queryParam("response_fields", RESPONSE_FIELDS)
                .when()
                .get(path)
                .then().log().ifValidationFails();
        log.info("Получение ответа на запрос по получению {}", targetDescription);
        return response;
    }
}