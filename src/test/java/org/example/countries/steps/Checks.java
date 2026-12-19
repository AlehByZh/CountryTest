package org.example.countries.steps;

import io.qameta.allure.Allure;
import io.qameta.allure.Param;
import io.qameta.allure.Step;
import io.qameta.allure.model.Parameter;
import io.restassured.response.ValidatableResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static java.net.HttpURLConnection.HTTP_OK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Checks {

    private static final Logger log = LoggerFactory.getLogger(Checks.class);
    private static final Pattern ALPHA_3_PATTERN = Pattern.compile("^[A-Z]{3}$");

    @Step("Проверка статуса 200 и получение списка граничных стран")
    public List<String> extractBorders(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        List<Map<String, Object>> objects = extractList(
                response,
                "$.data.objects",
                "Ответ не содержит списка объектов стран",
                "Список стран в ответе пуст"
        );
        assertEquals(1, objects.size(), "Ожидался ровно 1 объект страны в data.objects, получено: " + objects.size());

        Map<String, Object> countryObj = objects.get(0);
        String alpha3 = extractAlpha3(countryObj);
        List<String> result = extractAndValidateBorders(countryObj, alpha3);

        log.info("Статус ответа {}, извлечены граничные страны для {}: {}", HTTP_OK, alpha3, result);
        attachAllureParameter("borders", result.toString());
        return result;
    }

    @Step("Проверка статуса 200 и получение границ для нескольких стран")
    public Map<String, List<String>> extractBordersByCountryCode(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        List<Map<String, Object>> objects = extractList(
                response,
                "$.data.objects",
                "Ответ не содержит списка объектов стран",
                "Список стран в ответе пуст"
        );

        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map<String, Object> countryObj : objects) {
            String alpha3 = extractAlpha3(countryObj);
            result.put(alpha3, extractAndValidateBorders(countryObj, alpha3));
        }
        log.info("Статус ответа {}, извлечены границы для стран: {}", HTTP_OK, result.keySet());
        attachAllureParameter("bordersByCountry", result.toString());
        return result;
    }

    @Step("Проверка статуса 200 и получение кодов стран")
    public List<String> extractCountryCodes(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        List<String> codes = extractList(
                response,
                "$.data.objects[*].codes.alpha_3",
                "Ответ не содержит кодов alpha_3",
                "Список кодов стран в ответе пуст"
        );
        log.info("Статус ответа {}, извлечены коды стран: {}", HTTP_OK, codes);
        attachAllureParameter("countryCodes", codes.toString());
        return codes;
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

    @Step("Проверка взаимной граничности стран {expectedNeighbours} со страной {targetCountry}")
    public void checkMutualBorders(Map<String, List<String>> bordersByCountry, String targetCountry, List<String> expectedNeighbours) {
        assertNotNull(bordersByCountry, "Карта граничных стран не должна быть null");
        for (String neighbour : expectedNeighbours) {
            assertTrue(
                    bordersByCountry.containsKey(neighbour),
                    "В батч-ответе отсутствует страна-сосед " + neighbour
            );
            checkContainsNeighbour(bordersByCountry.get(neighbour), neighbour, targetCountry);
        }
    }

    @Step("Проверка согласованности обратного поиска границ для {targetCountry}")
    public void checkBorderingCountriesMatch(List<String> expectedNeighbours, List<String> actualBorderingCountries, String targetCountry) {
        assertNotNull(expectedNeighbours, "Ожидаемый список соседей не должен быть null");
        assertNotNull(actualBorderingCountries, "Фактический список граничащих стран не должен быть null");
        log.info("Сравнение соседей {} ({}) с результатами обратного поиска ({})", targetCountry, expectedNeighbours, actualBorderingCountries);
        assertEquals(
                Set.copyOf(expectedNeighbours),
                Set.copyOf(actualBorderingCountries),
                "Список стран из /borders/" + targetCountry + " не совпадает с полем borders страны " + targetCountry
        );
    }

    private <T> List<T> extractList(ValidatableResponse response, String jsonPath, String nullMessage, String emptyMessage) {
        List<T> items = response
                .assertThat()
                .statusCode(HTTP_OK)
                .extract()
                .path(jsonPath);
        assertNotNull(items, nullMessage);
        assertFalse(items.isEmpty(), emptyMessage);
        return items;
    }

    private String extractAlpha3(Map<String, Object> countryObj) {
        @SuppressWarnings("unchecked")
        Map<String, Object> codes = (Map<String, Object>) countryObj.get("codes");
        assertNotNull(codes, "Объект страны не содержит поля codes");
        Object alpha3Obj = codes.get("alpha_3");
        assertNotNull(alpha3Obj, "Поле codes не содержит alpha_3");
        return alpha3Obj.toString();
    }

    private List<String> extractAndValidateBorders(Map<String, Object> countryObj, String selfCode) {
        @SuppressWarnings("unchecked")
        List<String> borders = (List<String>) countryObj.get("borders");
        List<String> result = borders != null ? borders : Collections.emptyList();
        for (String borderCode : result) {
            assertNotNull(borderCode, "Код граничной страны для " + selfCode + " не должен быть null");
            assertTrue(
                    ALPHA_3_PATTERN.matcher(borderCode).matches(),
                    "Некорректный формат alpha-3 кода границы для " + selfCode + ": " + borderCode
            );
        }
        assertFalse(
                result.contains(selfCode),
                "Список границ страны " + selfCode + " не должен содержать её собственный код"
        );
        return result;
    }

    private void attachAllureParameter(String name, String value) {
        if (Allure.getLifecycle().getCurrentExecutableKey().isPresent()) {
            Allure.getLifecycle().updateStep(step ->
                    step.getParameters().add(new Parameter().setName(name).setValue(value))
            );
        }
    }
}
