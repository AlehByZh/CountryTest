package org.example.countries.steps;

import io.qameta.allure.Allure;
import io.qameta.allure.Param;
import io.qameta.allure.Step;
import io.qameta.allure.model.Parameter;
import io.restassured.response.ValidatableResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static java.net.HttpURLConnection.HTTP_BAD_METHOD;
import static java.net.HttpURLConnection.HTTP_BAD_REQUEST;
import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_OK;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public class Checks {

    private static final Logger log = LoggerFactory.getLogger(Checks.class);

    private final ResponseExtractor extractor;

    public Checks() {
        this(new ResponseExtractor());
    }

    public Checks(ResponseExtractor extractor) {
        this.extractor = extractor;
    }

    @Step("Проверка статуса 200 и получение списка граничных стран")
    public List<String> extractBorders(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        ResponseExtractor.CountryBorders countryBorders = extractor.extractCountryBorders(response);
        log.info("Статус ответа {}, извлечены граничные страны для {}: {}",
                HTTP_OK, countryBorders.alpha3(), countryBorders.borders());
        attachAllureParameter("borders", countryBorders.borders().toString());
        return countryBorders.borders();
    }

    @Step("Проверка статуса 200 и получение кодов стран")
    public List<String> extractCountryCodes(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response) {
        List<String> codes = List.copyOf(extractor.extractCountryCodes(response));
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
        List<?> objects = extractor.extractObjects(response);
        assertTrue(objects.isEmpty(), "Ожидался пустой список data.objects, фактически: " + objects);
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
        checkLowercaseResponse(response, code, resp -> {
            List<String> actualBorders = extractBorders(resp);
            assertEquals(
                    Set.copyOf(expectedBorders),
                    Set.copyOf(actualBorders),
                    "Список borders для " + code + " должен совпадать с ожидаемым: " + expectedBorders
            );
        });
    }

    @Step("Проверка ответа /borders/{code} для кода в нижнем регистре")
    public void checkLowercaseBorderingResponse(
            @Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response,
            List<String> expectedBorders,
            String code
    ) {
        checkLowercaseResponse(response, "/borders/" + code, resp -> {
            List<String> actualCodes = extractCountryCodes(resp);
            checkBorderingCountriesMatch(expectedBorders, actualCodes, code);
        });
    }

    @Step("Проверка ответа с ошибкой: статус {expectedStatus} и формат массива errors")
    public void checkErrorResponse(@Param(mode = Parameter.Mode.HIDDEN) ValidatableResponse response, int expectedStatus) {
        List<Map<?, ?>> errors = extractor.extractErrors(response, expectedStatus);
        for (int i = 0; i < errors.size(); i++) {
            Map<?, ?> errorMap = errors.get(i);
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
        if (extractor.hasJsonErrors(response)) {
            checkErrorResponse(response, statusCode);
        } else {
            log.info("Подтверждён статус {} на неподдерживаемый HTTP-метод (без массива errors)", statusCode);
        }
    }

    private void checkLowercaseResponse(
            ValidatableResponse response,
            String context,
            Consumer<ValidatableResponse> nonEmptyCheck
    ) {
        int statusCode = response.extract().statusCode();
        if (statusCode == HTTP_OK) {
            if (extractor.isEmptyObjectsArray(response)) {
                checkEmptyObjectsResponse(response);
            } else {
                nonEmptyCheck.accept(response);
            }
        } else if (statusCode == HTTP_BAD_REQUEST) {
            checkErrorResponse(response, HTTP_BAD_REQUEST);
        } else {
            fail("Для кода в нижнем регистре (" + context + ") ожидался статус 200 или 400, фактически: " + statusCode);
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
