# CountryTest (`TestJunit5`)

[![Run API tests](https://github.com/AlehByZh/CountryTest/actions/workflows/tests.yml/badge.svg)](https://github.com/AlehByZh/CountryTest/actions/workflows/tests.yml)
[![Allure Report](https://img.shields.io/badge/Allure%20Report-GitHub%20Pages-blue)](https://alehbyzh.github.io/CountryTest/)

Автотесты для проверки REST API сервиса стран (`https://api.restcountries.com/countries/v5`).

## Что проверяется

- **`countryTest`** (`GET /codes.alpha_3/{code}`): получает список пограничных стран для целевой страны (по умолчанию `BLR`, настраивается через `-Dcountry.code`) и проверяет, что каждая из них также содержит целевую страну в своём списке `borders`.
- **`reverseBordersConsistencyTest`** (`GET /borders/{alpha_3}`): выполняет обратный поиск граничащих стран и сверяет результат с полем `borders` целевой страны.
- **Негативные сценарии контракта v5**: проверка статусов `401 Unauthorized` (невалидный или отсутствующий токен), `200 OK` с пустым `data.objects` (несуществующий код страны `ZZZ`) и `404 Not Found` (несуществующий маршрут), а также структуры массива `errors`.

## Стек технологий

- **Java:** 17
- **Сборка:** Maven (`maven-compiler-plugin` 3.13.0, `maven-surefire-plugin` 3.5.3)
- **Тест-фреймворк:** JUnit Jupiter (`junit-bom` 6.1.3)
- **HTTP и JSONPath:** RestAssured 7.0.0, `json-path-jayway` 7.0.0
- **Отчётность:** Allure 3 (`allure-bom` 3.2.0, `allure-maven` 3.2.0, `reportVersion` 3.34.1), AspectJ Weaver 1.9.22
- **Логирование:** SLF4J 2.0.20 (`slf4j-simple`)

## Структура проекта

```text
├── .github/workflows/
│   └── tests.yml                             # CI-пайплайн GitHub Actions + деплой Allure в GitHub Pages
├── pom.xml
└── src/test/
    ├── java/org/example/countries/
    │   ├── constants/
    │   │   └── Constants.java                # Базовый URI, путь API, дефолтный код страны и имена настроек
    │   ├── steps/
    │   │   ├── Client.java                   # Конфигурация RestAssured (таймауты, маскирование), Allure-фильтр и токен
    │   │   ├── Steps.java                    # HTTP-шаги с @Step, параметром limit и ретраем при 429
    │   │   └── Checks.java                   # Типобезопасный парсинг ответов, проверка границ и errors
    │   └── tests/
    │       └── CountryTest.java              # Позитивные и негативные тесты Countries API v5
    └── resources/
        └── simplelogger.properties           # Настройки формата и уровня логирования slf4j-simple
```

## Предварительные требования

- **JDK 17+**
- **Maven 3.8+**
- Действующий OAuth2-токен доступа к `https://api.restcountries.com`

## Настройка API-токена

Токен не хранится в репозитории и считывается в [`Client.resolveApiToken()`](src/test/java/org/example/countries/steps/Client.java) в следующем порядке приоритета:

1. JVM-свойство `-Dapi.token`
2. Переменная окружения `REST_COUNTRIES_TOKEN`
3. Переменная окружения `API_TOKEN`

### Способы передачи токена локально

- **Через переменную окружения (PowerShell):**
  ```powershell
  $env:REST_COUNTRIES_TOKEN="ваш_токен"
  mvn test
  ```

- **Через переменную окружения (Git Bash / Linux / macOS):**
  ```bash
  export REST_COUNTRIES_TOKEN="ваш_токен"
  mvn test
  ```

- **Через Maven-параметр командной строки:**
  ```powershell
  mvn test "-Dapi.token=ваш_токен"
  ```

- **Через пользовательский `~/.m2/settings.xml`** (удобно для регулярного локального запуска без указания параметров):
  ```xml
  <settings>
    <profiles>
      <profile>
        <id>local-secrets</id>
        <activation>
          <activeByDefault>true</activeByDefault>
        </activation>
        <properties>
          <api.token>ваш_токен</api.token>
        </properties>
      </profile>
    </profiles>
  </settings>
  ```

- **В IntelliJ IDEA:**  
  `Run -> Edit Configurations...` -> выберите конфигурацию тестов -> добавьте `REST_COUNTRIES_TOKEN=ваш_токен` в поле `Environment variables`.

## Запуск тестов

Запуск со страной по умолчанию (`BLR`):
```powershell
mvn clean test
```

Запуск для другой страны (3-буквенный код `alpha_3`):
```powershell
mvn clean test "-Dcountry.code=POL"
```

## Генерация Allure-отчёта

Результаты прогона сохраняются в `target/allure-results`.

Сгенерировать и открыть отчёт в браузере:
```powershell
mvn allure:serve
```

Сгенерировать статический отчёт в `target/site/allure-maven-plugin`:
```powershell
mvn allure:report
```

## Использование в CI/CD (GitHub Actions и GitHub Pages)

Workflow [`.github/workflows/tests.yml`](.github/workflows/tests.yml) запускается при мерже Pull Request в `main` или вручную через **Actions → Run API tests → Run workflow**:

1. Добавьте токен в секреты репозитория:  
   `Settings -> Secrets and variables -> Actions -> New repository secret` с именем `REST_COUNTRIES_TOKEN`.
2. После прогона тестов генерируется отчёт Allure 3 с историей (`history.jsonl`) и публикуется в ветку `gh-pages`.
3. История запусков и логи каждого прогона после мержа: [`Actions → Run API tests`](https://github.com/AlehByZh/CountryTest/actions/workflows/tests.yml).
4. Опубликованный отчёт доступен по адресу: [GitHub Pages](https://alehbyzh.github.io/CountryTest/).
