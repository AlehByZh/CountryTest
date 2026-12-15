package org.example.countries.tests;

import io.restassured.response.ValidatableResponse;
import org.example.countries.constants.Constants;
import org.example.countries.steps.Checks;
import org.example.countries.steps.Steps;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("Проверка взаимной граничности стран для " + Constants.BLR_CODE)
public class CountryTest {

    private static final Steps step = new Steps();
    private static final Checks check = new Checks();
    private static List<String> ourNeighbours;

    @BeforeAll
    public static void beforeAll() {
        ValidatableResponse response = step.sendGetNeighbours(Constants.BLR_CODE);
        ourNeighbours = check.extractBorders(response);
        assertFalse(ourNeighbours.isEmpty(), "Список граничных стран для " + Constants.BLR_CODE + " не должен быть пустым");
    }

    static Stream<Arguments> countryData() {
        assertNotNull(ourNeighbours, "Список граничных стран не инициализирован");
        return ourNeighbours.stream()
                .map(countryCode -> Arguments.of(countryCode, Constants.BLR_CODE));
    }

    @ParameterizedTest(name = "Страна {0} должна граничить с {1}")
    @MethodSource("countryData")
    @DisplayName("Проверка граничности стран")
    public void countryTest(String country, String neighbour) {
        ValidatableResponse testResp = step.sendGetNeighbours(country);
        List<String> neighbours = check.extractBorders(testResp);
        check.checkContainsNeighbour(neighbours, country, neighbour);
    }

    @Test
    @DisplayName("Батч-проверка взаимной граничности всех соседей для " + Constants.BLR_CODE)
    public void batchNeighboursTest() {
        ValidatableResponse batchResp = step.sendGetCountriesByCodes(ourNeighbours);
        Map<String, List<String>> bordersByCountry = check.extractBordersByCountryCode(batchResp);
        check.checkMutualBorders(bordersByCountry, Constants.BLR_CODE, ourNeighbours);
    }

    @Test
    @DisplayName("Проверка двусторонней согласованности границ через /borders/" + Constants.BLR_CODE)
    public void reverseBordersConsistencyTest() {
        ValidatableResponse reverseResp = step.sendGetBorderingCountries(Constants.BLR_CODE);
        List<String> borderingCountries = check.extractCountryCodes(reverseResp);
        check.checkBorderingCountriesMatch(ourNeighbours, borderingCountries, Constants.BLR_CODE);
    }
}
