package org.example.countries.steps;

import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import lombok.extern.slf4j.Slf4j;
import org.example.countries.constants.Constants;

import static io.restassured.RestAssured.given;

@Slf4j
public class Client {

    public RequestSpecification spec() {
            return given()
                    .filter(new AllureRestAssured())
                    .contentType(ContentType.JSON)
                    .baseUri(Constants.BASE_URI)
                    .basePath(Constants.BASE_API)
                    .auth().oauth2("rc_live_f10675ff7f2a42979b5dc01b83fcd822");
        }
    }
