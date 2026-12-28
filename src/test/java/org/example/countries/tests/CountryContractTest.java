package org.example.countries.tests;

import io.restassured.http.Method;
import io.restassured.response.ValidatableResponse;
import org.example.countries.steps.Checks;
import org.example.countries.steps.Steps;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static java.net.HttpURLConnection.HTTP_NOT_FOUND;
import static java.net.HttpURLConnection.HTTP_UNAUTHORIZED;

@DisplayName("Контрактные и негативные сценарии Countries API v5")
public class CountryContractTest {

    private static final String NON_EXISTENT_COUNTRY_CODE = "ZZZ";

    private final Steps step = new Steps();
    private final Checks check = new Checks();
    private final String targetCountry = TestConfig.resolveTargetCountry();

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
}
