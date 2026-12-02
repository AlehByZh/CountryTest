package org.example.countries.steps;

import io.qameta.allure.Step;
import io.restassured.response.ValidatableResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Steps extends Client {

    @Step("Отправка запроса на получение списка стран по code: {countryCode}")
    public ValidatableResponse sendGetNeighbours(String countryCode) {
        return spec()
                .queryParam("codes.alpha_3", countryCode)
                .when()
                .get()
                .then().log().all();
    }
}
