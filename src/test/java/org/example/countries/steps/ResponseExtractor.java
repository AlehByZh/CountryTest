package org.example.countries.steps;

import io.restassured.response.ValidatableResponse;
import org.example.countries.constants.Constants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.net.HttpURLConnection.HTTP_OK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Извлекает и валидирует структуру данных из HTTP-ответов Countries API.
 */
public class ResponseExtractor {

    public record CountryBorders(String alpha3, List<String> borders) {
    }

    public CountryBorders extractCountryBorders(ValidatableResponse response) {
        List<Map<?, ?>> objects = extractObjectList(response);
        assertEquals(1, objects.size(), "Ожидался ровно 1 объект страны в data.objects, получено: " + objects.size());

        Map<?, ?> countryObj = objects.get(0);
        String alpha3 = extractAlpha3(countryObj);
        List<String> borders = extractAndValidateBorders(countryObj, alpha3);
        return new CountryBorders(alpha3, borders);
    }

    public List<String> extractCountryCodes(ValidatableResponse response) {
        List<String> codes = extractStringList(response);
        validateAlpha3Codes(codes, "ответ /borders");
        return codes;
    }

    public List<?> extractObjects(ValidatableResponse response) {
        Object raw = response
                .assertThat()
                .statusCode(HTTP_OK)
                .extract()
                .path("$.data.objects");
        assertNotNull(raw, "Ответ должен содержать массив data.objects");
        return assertInstanceOf(List.class, raw, "Поле data.objects должно быть массивом");
    }

    public List<Map<?, ?>> extractErrors(ValidatableResponse response, int expectedStatus) {
        Object rawErrors = response
                .assertThat()
                .statusCode(expectedStatus)
                .extract()
                .path("$.errors");
        assertNotNull(rawErrors, "Ответ с ошибкой (" + expectedStatus + ") должен содержать массив errors");
        List<?> errors = assertInstanceOf(List.class, rawErrors, "Поле errors должно быть массивом");
        assertFalse(errors.isEmpty(), "Массив errors не должен быть пустым для статуса " + expectedStatus);

        List<Map<?, ?>> result = new ArrayList<>(errors.size());
        for (int i = 0; i < errors.size(); i++) {
            result.add(assertInstanceOf(Map.class, errors.get(i), "Элемент errors[" + i + "] должен быть объектом"));
        }
        return result;
    }

    public boolean isEmptyObjectsArray(ValidatableResponse response) {
        Object raw = response.extract().path("$.data.objects");
        return raw instanceof List<?> list && list.isEmpty();
    }

    public boolean hasJsonErrors(ValidatableResponse response) {
        String contentType = response.extract().contentType();
        String body = response.extract().asString();
        return contentType != null
                && contentType.contains("json")
                && body != null
                && !body.isBlank()
                && response.extract().path("$.errors") != null;
    }

    private List<?> extractRawList(ValidatableResponse response, String jsonPath, String nullMessage, String emptyMessage) {
        Object raw = response
                .assertThat()
                .statusCode(HTTP_OK)
                .extract()
                .path(jsonPath);
        assertNotNull(raw, nullMessage);
        List<?> items = assertInstanceOf(List.class, raw, "Ожидался список по пути " + jsonPath);
        assertFalse(items.isEmpty(), emptyMessage);
        return items;
    }

    private List<Map<?, ?>> extractObjectList(ValidatableResponse response) {
        String jsonPath = "$.data.objects";
        List<?> items = extractRawList(
                response,
                jsonPath,
                "Ответ не содержит списка объектов стран",
                "Список стран в ответе пуст"
        );
        List<Map<?, ?>> result = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            result.add(assertInstanceOf(Map.class, items.get(i), "Элемент [" + i + "] по пути " + jsonPath + " должен быть объектом"));
        }
        return result;
    }

    private List<String> extractStringList(ValidatableResponse response) {
        String jsonPath = "$.data.objects[*].codes.alpha_3";
        List<?> items = extractRawList(
                response,
                jsonPath,
                "Ответ не содержит кодов alpha_3",
                "Список кодов стран в ответе пуст"
        );
        return toStringList(items, jsonPath);
    }

    private List<String> toStringList(List<?> items, String context) {
        List<String> result = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            Object item = items.get(i);
            assertNotNull(item, "Элемент [" + i + "] (" + context + ") не должен быть null");
            result.add(assertInstanceOf(String.class, item, "Элемент [" + i + "] (" + context + ") должен быть строкой"));
        }
        return result;
    }

    private String extractAlpha3(Map<?, ?> countryObj) {
        Object codesObj = countryObj.get("codes");
        assertNotNull(codesObj, "Объект страны не содержит поля codes");
        Map<?, ?> codesMap = assertInstanceOf(Map.class, codesObj, "Поле codes должно быть объектом");
        Object alpha3Obj = codesMap.get("alpha_3");
        assertNotNull(alpha3Obj, "Поле codes не содержит alpha_3");
        String alpha3 = assertInstanceOf(String.class, alpha3Obj, "Поле codes.alpha_3 должно быть строкой");
        assertTrue(Constants.ALPHA_3_PATTERN.matcher(alpha3).matches(), "Некорректный формат codes.alpha_3: " + alpha3);
        return alpha3;
    }

    private List<String> extractAndValidateBorders(Map<?, ?> countryObj, String selfCode) {
        Object bordersObj = countryObj.get("borders");
        if (bordersObj == null) {
            return Collections.emptyList();
        }
        List<?> bordersList = assertInstanceOf(List.class, bordersObj, "Поле borders для " + selfCode + " должно быть массивом");
        List<String> result = toStringList(bordersList, "границы для " + selfCode);
        validateAlpha3Codes(result, "границы для " + selfCode);
        assertFalse(
                result.contains(selfCode),
                "Список границ страны " + selfCode + " не должен содержать её собственный код"
        );
        return List.copyOf(result);
    }

    private void validateAlpha3Codes(List<String> codes, String context) {
        Set<String> seen = new HashSet<>();
        for (String code : codes) {
            assertNotNull(code, "Код страны (" + context + ") не должен быть null");
            assertTrue(
                    Constants.ALPHA_3_PATTERN.matcher(code).matches(),
                    "Некорректный формат alpha-3 кода (" + context + "): " + code
            );
            assertTrue(
                    seen.add(code),
                    "Обнаружен дубликат кода страны (" + context + "): " + code
            );
        }
    }
}
