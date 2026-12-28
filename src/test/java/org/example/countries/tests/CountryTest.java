package org.example.countries.tests;

import io.restassured.http.Method;
import io.restassured.response.ValidatableResponse;
import org.example.countries.constants.Constants;
import org.example.countries.steps.Checks;
import org.example.countries.steps.Steps;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Проверка взаимной граничности и контракта Countries API v5")
public class CountryTest {

    private static final Pattern ALPHA_3_PATTERN = Pattern.compile("^[A-Z]{3}$");
    private static final String NON_EXISTENT_COUNTRY_CODE = "ZZZ";

    private final Steps step = new Steps();
    private final Checks check = new Checks();
    private final String targetCountry = resolveTargetCountry();
    private List<String> ourNeighbours;

    @BeforeAll
    public void beforeAll() {
        ValidatableResponse response = step.sendGetNeighbours(targetCountry);
        ourNeighbours = check.extractBorders(response);
        assertFalse(ourNeighbours.isEmpty(), "Список граничных стран для " + targetCountry + " не должен быть пустым");
    }

    Stream<Arguments> countryData() {
        assertNotNull(ourNeighbours, "Список граничных стран не инициализирован");
        return ourNeighbours.stream()
                .map(countryCode -> Arguments.of(countryCode, targetCountry));
    }

    @ParameterizedTest(name = "Страна {0} должна граничить с {1}")
    @MethodSource("countryData")
    @DisplayName("Проверка взаимной граничности стран")
    public void countryTest(String country, String neighbour) {
        ValidatableResponse testResp = step.sendGetNeighbours(country);
        List<String> neighbours = check.extractBorders(testResp);
        check.checkContainsNeighbour(neighbours, country, neighbour);
    }

    @Test
    @DisplayName("Проверка двусторонней согласованности границ через /borders/{alpha_3}")
    public void reverseBordersConsistencyTest() {
        ValidatableResponse reverseResp = step.sendGetBorderingCountries(targetCountry);
        List<String> borderingCountries = check.extractCountryCodes(reverseResp);
        check.checkBorderingCountriesMatch(ourNeighbours, borderingCountries, targetCountry);
    }

    @Test
    @DisplayName("Негативный сценарий: 401 Unauthorized при невалидном токене")
    public void invalidTokenUnauthorizedTest() {
        ValidatableResponse response = step.sendGetNeighboursWithToken(targetCountry, "invalid-token");
        check.checkErrorResponse(response, HTTP_UNAUTHORIZED);
    }

    @Test
    @DisplayName("Негативный сценарий: 401 Unauthorized при отсутствии токена")
    public void missingTokenUnauthorizedTest() {
        ValidatableResponse response = step.sendGetNeighboursWithoutToken(targetCountry);
        check.checkErrorResponse(response, HTTP_UNAUTHORIZED);
    }

    @Test
    @DisplayName("Негативный сценарий: 200 OK и пустой data.objects для несуществующего кода страны")
    public void unknownCountryReturnsEmptyListTest() {
        ValidatableResponse response = step.sendGetNeighbours(NON_EXISTENT_COUNTRY_CODE);
        check.checkEmptyObjectsResponse(response);
    }

    @Test
    @DisplayName("Негативный сценарий: 404 Not Found для несуществующего маршрута")
    public void unknownEndpointNotFoundTest() {
        ValidatableResponse response = step.sendGetUnknownEndpoint();
        check.checkErrorResponse(response, HTTP_NOT_FOUND);
    }

    @ParameterizedTest(name = "Островное государство {0} имеет пустой список borders в /codes.alpha_3/{0}")
    @ValueSource(strings = {"ISL", "JPN", "AUS"})
    @DisplayName("Граничный случай: у островного государства пустое поле borders")
    public void islandCountryHasEmptyBordersTest(String islandCode) {
        ValidatableResponse response = step.sendGetNeighbours(islandCode);
        List<String> borders = check.extractBorders(response);
        check.checkEmptyBorders(borders, islandCode);
    }

    @ParameterizedTest(name = "Обратный поиск /borders/{0} для островного государства возвращает пустой data.objects")
    @ValueSource(strings = {"ISL", "JPN", "AUS"})
    @DisplayName("Граничный случай: обратный поиск /borders/{alpha_3} для островного государства возвращает пустой список")
    public void islandCountryHasNoBorderingCountriesTest(String islandCode) {
        ValidatableResponse response = step.sendGetBorderingCountries(islandCode);
        check.checkEmptyObjectsResponse(response);
    }

    @ParameterizedTest(name = "Согласованность границ для репрезентативной страны {0}")
    @ValueSource(strings = {"BLR", "VAT", "SMR", "DEU", "CHN"})
    @DisplayName("Граничный случай: согласованность границ для репрезентативной выборки стран")
    public void representativeCountriesBordersConsistencyTest(String countryCode) {
        ValidatableResponse countryResp = step.sendGetNeighbours(countryCode);
        List<String> borders = check.extractBorders(countryResp);
        assertFalse(borders.isEmpty(), "Список граничных стран для " + countryCode + " не должен быть пустым");

        ValidatableResponse reverseResp = step.sendGetBorderingCountries(countryCode);
        List<String> borderingCountries = check.extractCountryCodes(reverseResp);
        check.checkBorderingCountriesMatch(borders, borderingCountries, countryCode);
    }

    @Test
    @DisplayName("Граничный случай: нижний регистр кода страны (blr) в /codes.alpha_3/{code}")
    public void lowercaseCountryCodeTest() {
        String lowercaseCode = targetCountry.toLowerCase(Locale.ROOT);
        ValidatableResponse response = step.sendGetNeighbours(lowercaseCode);
        check.checkLowercaseCountryResponse(response, ourNeighbours, lowercaseCode);
    }

    @Test
    @DisplayName("Граничный случай: нижний регистр кода страны (blr) в /borders/{alpha_3}")
    public void lowercaseBorderingCountryCodeTest() {
        String lowercaseCode = targetCountry.toLowerCase(Locale.ROOT);
        ValidatableResponse response = step.sendGetBorderingCountries(lowercaseCode);
        check.checkLowercaseBorderingResponse(response, ourNeighbours, lowercaseCode);
    }

    @ParameterizedTest(name = "Некорректный формат кода {0} в /codes.alpha_3/{0}")
    @ValueSource(strings = {"BL", "BLRR", "123", "B@R", "BL!"})
    @DisplayName("Негативный сценарий: некорректный формат кода в /codes.alpha_3/{code}")
    public void invalidCountryCodeFormatTest(String invalidCode) {
        ValidatableResponse response = step.sendGetNeighbours(invalidCode);
        check.checkEmptyOrClientErrorResponse(response, "/codes.alpha_3/" + invalidCode);
    }

    @ParameterizedTest(name = "Некорректный формат кода {0} в /borders/{0}")
    @ValueSource(strings = {"BL", "BLRR", "123", "B@R", "BL!"})
    @DisplayName("Негативный сценарий: некорректный формат кода в /borders/{alpha_3}")
    public void invalidBorderingCodeFormatTest(String invalidCode) {
        ValidatableResponse response = step.sendGetBorderingCountries(invalidCode);
        check.checkEmptyOrClientErrorResponse(response, "/borders/" + invalidCode);
    }

    @ParameterizedTest(name = "Негативный сценарий: 401 Unauthorized при заголовке Authorization: {0}")
    @ValueSource(strings = {"Bearer ", "Basic dXNlcjpwYXNz"})
    @DisplayName("Негативный сценарий: 401 Unauthorized при пустом Bearer или схеме Basic")
    public void invalidAuthHeaderSchemeUnauthorizedTest(String authHeader) {
        ValidatableResponse response = step.sendGetNeighboursWithAuthHeader(targetCountry, authHeader);
        check.checkErrorResponse(response, HTTP_UNAUTHORIZED);
    }

    @ParameterizedTest(name = "Негативный сценарий: неподдерживаемый HTTP-метод {0} на GET-эндпоинте")
    @EnumSource(value = Method.class, names = {"POST", "DELETE"})
    @DisplayName("Негативный сценарий: неподдерживаемые HTTP-методы (POST, DELETE) на GET-эндпоинте")
    public void unsupportedHttpMethodTest(Method method) {
        ValidatableResponse response = step.sendUnsupportedMethodToNeighbours(method, targetCountry);
        check.checkUnsupportedMethodResponse(response);
    }

    private String resolveTargetCountry() {
        String raw = System.getProperty(Constants.COUNTRY_CODE_PROPERTY);
        if (raw == null || raw.isBlank()) {
            return Constants.DEFAULT_COUNTRY_CODE;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALPHA_3_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Invalid -" + Constants.COUNTRY_CODE_PROPERTY + " value: '" + raw + "'. Expected 3 uppercase letters (e.g. BLR)."
            );
        }
        return normalized;
    }
}
