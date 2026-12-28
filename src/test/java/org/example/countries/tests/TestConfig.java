package org.example.countries.tests;

import org.example.countries.constants.Constants;

import java.util.Locale;

final class TestConfig {

    private TestConfig() {
    }

    static String resolveTargetCountry() {
        String raw = System.getProperty(Constants.COUNTRY_CODE_PROPERTY);
        if (raw == null || raw.isBlank()) {
            return Constants.DEFAULT_COUNTRY_CODE;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!Constants.ALPHA_3_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Invalid -" + Constants.COUNTRY_CODE_PROPERTY + " value: '" + raw + "'. Expected 3 uppercase letters (e.g. BLR)."
            );
        }
        return normalized;
    }
}
