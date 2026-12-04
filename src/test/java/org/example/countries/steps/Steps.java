package org.example.countries.steps;

import io.qameta.allure.Step;
import io.restassured.response.ValidatableResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Steps extends Client {

    private static final Logger log = LoggerFactory.getLogger(Steps.class);

    @Step("Отправка запроса на получение списка стран по code: {countryCode}")
    public ValidatableResponse sendGetNeighbours(String countryCode) {
        log.info("Выполнение запроса для получения границ для страны {}", countryCode);
        ValidatableResponse response = spec()
                .queryParam("codes.alpha_3", countryCode)
                .when()
                .get()
                .then().log().all();
        log.info("Получение ответа на запрос по получению границ для страны {}", countryCode);
        return response;
    }
}