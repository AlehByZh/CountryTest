package org.example.countries.steps;

import io.qameta.allure.Step;
import io.restassured.response.ValidatableResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;

import static java.net.HttpURLConnection.HTTP_OK;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Checks {

    private static final Logger log = LoggerFactory.getLogger(Checks.class);

    @Step("Проверка статуса 200 и получение списка граничных стран")
    public List<String> extractBorders(ValidatableResponse response) {
        List<List<String>> bordersByCountry = response
                .assertThat()
                .statusCode(HTTP_OK)
                .extract()
                .path("$.data.objects[*].borders");

        assertNotNull(bordersByCountry, "Ответ не содержит поля borders");
        assertFalse(bordersByCountry.isEmpty(), "Список стран в ответе пуст");

        List<String> borders = bordersByCountry.get(0);
        return borders != null ? borders : Collections.emptyList();
    }

    @Step("Проверка, что страна {country} граничит со страной {expectedNeighbour}")
    public void checkContainsNeighbour(List<String> neighbours, String country, String expectedNeighbour) {
        log.info("Выполнение проверки граничности стран {} и {}", expectedNeighbour, country);
        assertNotNull(neighbours, "Список граничных стран для " + country + " не должен быть null");
        assertTrue(
                neighbours.contains(expectedNeighbour),
                "Страна " + country + " должна иметь " + expectedNeighbour + " в качестве соседа, фактически: " + neighbours
        );
    }
}
