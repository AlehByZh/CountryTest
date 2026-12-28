package org.example.countries.constants;

import java.util.regex.Pattern;

public final class Constants {

    private Constants() {
    }

    public static final String BASE_URI = "https://api.restcountries.com";
    public static final String BASE_API = "/countries/v5";
    public static final String DEFAULT_COUNTRY_CODE = "BLR";
    public static final String COUNTRY_CODE_PROPERTY = "country.code";
    public static final int DEFAULT_LIST_LIMIT = 100;
    public static final String API_TOKEN_PROPERTY = "api.token";
    public static final String API_TOKEN_ENV = "REST_COUNTRIES_TOKEN";
    public static final String API_TOKEN_ALT_ENV = "API_TOKEN";
    public static final Pattern ALPHA_3_PATTERN = Pattern.compile("^[A-Z]{3}$");
}
