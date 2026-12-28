package org.example.countries.steps;

import io.qameta.allure.Allure;
import io.qameta.allure.Param;
import io.qameta.allure.Step;
import io.qameta.allure.model.Parameter;
import io.restassured.response.ValidatableResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static java.net.HttpURLConnection.HTTP_BAD_METHOD;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public class Checks {

    private static final Logger log = LoggerFactory.getLogger(Checks.class);
    private static final Pattern ALPHA_3_PATTERN = Pattern.compile("^[A-Z]{3}$");

    @Step("Проверка статуса 200 и получение списка граничных стран")
    public List<String> extractBorders(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        List<Map<?, ?>> objects = extractObjectList(response);
        assertEquals(1, objects.size(), "Ожидался ровно 1 объект страны в data.objects, получено: " + objects.size());

        Map<?, ?> countryObj = objects.get(0);
        String alpha3 = extractAlpha3(countryObj);
        List<String> result = extractAndValidateBorders(countryObj, alpha3);

        log.info("Статус ответа {}, извлечены граничные страны для {}: {}", HTTP_OK, alpha3, result);
        attachAllureParameter("borders", result.toString());
        return result;
    }

    @Step("Проверка статуса 200 и получение кодов стран")
    public List<String> extractCountryCodes(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        List<String> codes = extractStringList(response);
        validateAlpha3Codes(codes, "ответ /borders");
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

    @Step("Проверка, что страна {countryCode} не имеет сухопутных границ")
    public void checkEmptyBorders(List<String> borders, String countryCode) {
        assertNotNull(borders, "Список граничных стран для " + countryCode + " не должен быть null");
        assertTrue(
                borders.isEmpty(),
                "Островное государство " + countryCode + " не должно иметь сухопутных границ, фактически: " + borders
        );
        log.info("Подтверждено отсутствие сухопутных границ у страны {}", countryCode);
    }

    @Step("Проверка согласованности обратного поиска границ для {targetCountry}")
    public void checkBorderingCountriesMatch(List<String> expectedNeighbours, List<String> actualBorderingCountries, String targetCountry) {
        assertNotNull(expectedNeighbours, "Ожидаемый список соседей не должен быть null");
        assertNotNull(actualBorderingCountries, "Фактический список граничащих стран не должен быть null");
        log.info("Сравнение соседей {} ({}) с результатами обратного поиска ({})", targetCountry, expectedNeighbours, actualBorderingCountries);
        assertAll(
                () -> assertEquals(
                        new HashSet<>(expectedNeighbours).size(),
                        expectedNeighbours.size(),
                        "В ожидаемом списке соседей " + targetCountry + " обнаружены дубликаты: " + expectedNeighbours
                ),
                () -> assertEquals(
                        new HashSet<>(actualBorderingCountries).size(),
                        actualBorderingCountries.size(),
                        "В списке стран из /borders/" + targetCountry + " обнаружены дубликаты: " + actualBorderingCountries
                ),
                () -> assertEquals(
                        Set.copyOf(expectedNeighbours),
                        Set.copyOf(actualBorderingCountries),
                        "Список стран из /borders/" + targetCountry + " не совпадает с полем borders страны " + targetCountry
                )
        );
    }

    @Step("Проверка статуса 200 и пустого списка data.objects")
    public void checkEmptyObjectsResponse(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        Object raw = response
                .assertThat()
                .statusCode(HTTP_OK)
                .extract()
                .path("$.data.objects");
        assertNotNull(raw, "Ответ должен содержать массив data.objects");
        List<?> objects = assertInstanceOf(List.class, raw, "Поле data.objects должно быть массивом");
        assertTrue(objects.isEmpty(), "Ожидался пустой список data.objects, фактически: " + raw);
        log.info("Подтверждён статус 200 и пустой список data.objects");
    }

    @Step("Проверка ответа для некорректного формата кода ({context}): 200 с пустым data.objects или 400/404 с errors")
    public void checkEmptyOrClientErrorResponse(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response, String context) {
        int statusCode = response.extract().statusCode();
        if (statusCode == HTTP_OK) {
            checkEmptyObjectsResponse(response);
        } else if (statusCode == HTTP_BAD_REQUEST || statusCode == HTTP_NOT_FOUND) {
            checkErrorResponse(response, statusCode);
        } else {
            fail("Для некорректного кода (" + context + ") ожидался статус 200, 400 или 404, фактически: " + statusCode);
        }
    }

    @Step("Проверка ответа /codes.alpha_3/{code} для кода в нижнем регистре")
    public void checkLowercaseCountryResponse(
            @Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response,
            List<String> expectedBorders,
            String code
    ) {
        int statusCode = response.extract().statusCode();
        if (statusCode == HTTP_OK) {
            Object raw = response.extract().path("$.data.objects");
            if (raw instanceof List<?> && ((List<?>) raw).isEmpty()) {
                checkEmptyObjectsResponse(response);
            } else {
                List<String> actualBorders = extractBorders(response);
                assertEquals(
                        Set.copyOf(expectedBorders),
                        Set.copyOf(actualBorders),
                        "Список borders для " + code + " должен совпадать с ожидаемым: " + expectedBorders
                );
            }
        } else if (statusCode == HTTP_BAD_REQUEST) {
            checkErrorResponse(response, HTTP_BAD_REQUEST);
        } else {
            fail("Для кода в нижнем регистре (" + code + ") ожидался статус 200 или 400, фактически: " + statusCode);
        }
    }

    @Step("Проверка ответа /borders/{code} для кода в нижнем регистре")
    public void checkLowercaseBorderingResponse(
            @Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response,
            List<String> expectedBorders,
            String code
    ) {
        int statusCode = response.extract().statusCode();
        if (statusCode == HTTP_OK) {
            Object raw = response.extract().path("$.data.objects");
            if (raw instanceof List<?> && ((List<?>) raw).isEmpty()) {
                checkEmptyObjectsResponse(response);
            } else {
                List<String> actualCodes = extractCountryCodes(response);
                checkBorderingCountriesMatch(expectedBorders, actualCodes, code);
            }
        } else if (statusCode == HTTP_BAD_REQUEST) {
            checkErrorResponse(response, HTTP_BAD_REQUEST);
        } else {
            fail("Для кода в нижнем регистре (/borders/" + code + ") ожидался статус 200 или 400, фактически: " + statusCode);
        }
    }

    @Step("Проверка ответа с ошибкой: статус {expectedStatus} и формат массива errors")
    public void checkErrorResponse(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response, int expectedStatus) {
        Object rawErrors = response
                .assertThat()
                .statusCode(expectedStatus)
                .extract()
                .path("$.errors");
        assertNotNull(rawErrors, "Ответ с ошибкой (" + expectedStatus + ") должен содержать массив errors");
        List<?> errors = assertInstanceOf(List.class, rawErrors, "Поле errors должно быть массивом");
        assertFalse(errors.isEmpty(), "Массив errors не должен быть пустым для статуса " + expectedStatus);

        for (int i = 0; i < errors.size(); i++) {
            Object errorItem = errors.get(i);
            Map<?, ?> errorMap = assertInstanceOf(Map.class, errorItem, "Элемент errors[" + i + "] должен быть объектом");
            Object message = errorMap.get("message");
            assertTrue(
                    message instanceof String && !((String) message).isBlank(),
                    "Элемент errors[" + i + "] должен содержать непустое строковое поле message, фактически: " + errorMap
            );
            if (errorMap.containsKey("code") && errorMap.get("code") != null) {
                Object code = errorMap.get("code");
                assertTrue(
                        code instanceof String && !((String) code).isBlank(),
                        "Поле errors[" + i + "].code должно быть непустой строкой, фактически: " + code
                );
            }
        }
        log.info("Подтверждён ответ с ошибкой {} и валидным массивом errors ({} шт.)", expectedStatus, errors.size());
    }

    @Step("Проверка ответа на неподдерживаемый HTTP-метод: статус 405 или 404")
    public void checkUnsupportedMethodResponse(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        int statusCode = response.extract().statusCode();
        if (statusCode != HTTP_BAD_METHOD && statusCode != HTTP_NOT_FOUND) {
            fail("Для неподдерживаемого HTTP-метода ожидался статус 405 или 404, фактически: " + statusCode);
        }
        String contentType = response.extract().contentType();
        String body = response.extract().asString();
        if (contentType != null && contentType.contains("json") && body != null && !body.isBlank()
                && response.extract().path("$.errors") != null) {
            checkErrorResponse(response, statusCode);
        } else {
            log.info("Подтверждён статус {} на неподдерживаемый HTTP-метод (без массива errors)", statusCode);
        }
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
            Object item = items.get(i);
            result.add(assertInstanceOf(Map.class, item, "Элемент [" + i + "] по пути " + jsonPath + " должен быть объектом"));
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
        assertTrue(ALPHA_3_PATTERN.matcher(alpha3).matches(), "Некорректный формат codes.alpha_3: " + alpha3);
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
        return result;
    }

    private void validateAlpha3Codes(List<String> codes, String context) {
        Set<String> seen = new HashSet<>();
        for (String code : codes) {
            assertNotNull(code, "Код страны (" + context + ") не должен быть null");
            assertTrue(
                    ALPHA_3_PATTERN.matcher(code).matches(),
                    "Некорректный формат alpha-3 кода (" + context + "): " + code
            );
            assertTrue(
                    seen.add(code),
                    "Обнаружен дубликат кода страны (" + context + "): " + code
            );
        }
    }

    private void attachAllureParameter(String name, String value) {
        if (Allure.getLifecycle().getCurrentExecutableKey().isPresent()) {
            Allure.getLifecycle().updateStep(step ->
                    step.getParameters().add(new Parameter().setName(name).setValue(value))
            );
        }
    }
}
