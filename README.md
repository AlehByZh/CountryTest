# CountryTest (`TestJunit5`)

Автотесты для проверки REST API сервиса стран (`https://api.restcountries.com/countries/v5`).  
Основной сценарий проверяет **симметричность границ**: получает список пограничных стран для Беларуси (`BLR`) и убеждается, что каждая из этих стран также содержит `BLR` в своём списке `borders`.

## Стек технологий

- **Java:** 17
- **Сборка:** Maven (`maven-compiler-plugin` 3.13.0, `maven-surefire-plugin` 3.5.3)
- **Тест-фреймворк:** JUnit Jupiter (`junit-bom` 6.1.3)
- **HTTP-клиент и JSONPath:** RestAssured 7.0.0, `json-path-jayway` 7.0.0
- **Отчётность:** Allure 3 (`allure-bom` 3.2.0, `allure-maven` 3.2.0, `reportVersion` 3.34.1), AspectJ Weaver 1.9.22
- **Логирование:** SLF4J 2.0.20 (`slf4j-simple`)

## Структура проекта

```text
├── pom.xml
└── src/test/java/org/example/countries/
    ├── constants/
    │   └── Constants.java      # Базовый URI, путь API, коды стран и имена настроек токена
    ├── steps/
    │   ├── Client.java         # Базовая спецификация RestAssured, Allure-фильтр и OAuth2-токен
    │   ├── Steps.java          # HTTP-шаги (запросы к API)
    │   └── Checks.java         # Проверки ответа и извлечение списка borders
    └── tests/
        └── CountryTest.java    # Параметризованный тест взаимной граничности стран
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

```powershell
mvn clean test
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

## Использование в CI/CD (GitHub Actions)

1. Добавьте токен в секреты репозитория:  
   `Settings -> Secrets and variables -> Actions -> New repository secret` с именем `REST_COUNTRIES_TOKEN`.
2. Передавайте секрет в шаг запуска тестов через переменную окружения:
   ```yaml
   - name: Run tests
     env:
       REST_COUNTRIES_TOKEN: ${{ secrets.REST_COUNTRIES_TOKEN }}
     run: mvn test
   ```
