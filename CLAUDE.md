# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Сборка и тесты

Проект на Gradle (wrapper), Java 21, Spring Boot 4.0, Jackson 3. Пакеты: класс приложения `MerchantDetailsApplication` лежит в корне `net.rcetech.md`, чтобы сканирование видело все модули, а код каждого модуля — в `net.rcetech.md.<модуль>` (`md-integrations` → `net.rcetech.md.integrations`, `md-app` → `net.rcetech.md.app` и т. д.). Енамы и DTO из библиотеки `commons` остаются в `tgb.cryptoexchange.commons`. Логгер `net.rcetech.md` в `logback-spring.xml` пишет DEBUG в `application.log`. Многомодульный: модули подключают общий convention-плагин `md` из `buildSrc/src/main/groovy/md.gradle` (Java 21, `-parameters`, репозитории, BOM Spring Boot и Spring Cloud, Lombok, JUnit, запрет Jackson 2). Енамы, константы, исключения и DTO без зависимостей от остального кода лежат в `md-meta`. Сущности, репозитории, спецификации (`<Сущность>Specifications` с `PredicateSpecification` на метамодели `hibernate-processor`), сервисы сущностей (`ProviderAccountConfigService`, `ApiProviderAccountConfigService`, `VariableService`) и миграции Flyway лежат в `md-domain`; выборки для отображения отдают проекции из `md-meta` (`repository.findBy(spec, q -> q.as(projectionType).page(pageable))`), а данные интеграций (методы и статусы из `PlatformRegistry`) добавляет вызывающий код. Тесты репозиториев и сервисов `md-domain` с БД наследуют `AbstractDataJpaTest` (`@DataJpaTest` на своём контейнере MySQL). Интеграции с площадками (`platform/`, `properties/`, `RestClientsConfig`, `RequestService`, `SignatureService`, `ReceiptService`, `RequestMethodService` и т. п.) лежат в `md-integrations`, общие для них бины объявлены в `IntegrationsConfig`. Приём callback'ов (`ProviderCallbackController`, `ProviderCallbackService`, `ProviderCallbackEvent` и его отправка в Kafka, `ProviderCallbackConfig`) лежит в `md-callback`. Поиск реквизитов для ботов (`ProviderDetailsService`, Kafka-листенеры и продюсеры, бины в `SearchLegacyConfig`) лежит в `md-search-legacy`. Поиск реквизитов для процессинга (`ApiProviderDetailsService`, `ApiDetailsRequest`, пул `detailsRequestSearchExecutorApi` в `SearchConfig`) лежит в `md-search`. В `md-app` остаются приложение, gRPC-контроллеры с мапперами и сгенерированными классами, общие бины `MetaConfig`.

```bash
./gradlew build                       # сборка + тесты
./gradlew test                        # все тесты
./gradlew :md-integrations:test --tests 'net.rcetech.md.integrations.platform.asgard.AsgardAccountServiceTest'
./gradlew test --tests '*Asgard*'     # по маске
./gradlew bootJar                     # md-app/build/libs/merchant-details.jar
./gradlew generateProto               # перегенерировать gRPC-классы из md-app/src/main/proto
```

CI (Jenkinsfile) запускает `./gradlew clean test bootJar --no-daemon`, затем копирует jar на сервер и делает `docker rollout merchant-details`. Падение тестов блокирует деплой.

Тесты с контекстом Spring наследуют `AbstractMySqlTest`: он поднимает один контейнер MySQL (Testcontainers) на весь прогон, схему создают миграции Flyway, Hibernate работает в `validate`. Для тестов нужен запущенный Docker.

Зависимость `tgb.cryptoexchange:commons` берётся из `mavenLocal()`: без неё в `~/.m2` проект не соберётся. Enum'ы `ProviderAccount` и `Provider` (`tgb.cryptoexchange.commons.enums`) живут в `commons`, поэтому новый кабинет провайдера сначала добавляется туда.

## Конфигурация и запуск

- `md-app/src/main/resources/application.yml` импортирует `file:config/config.yml`. Каталог `config/` в `.gitignore`; шаблон с пустыми значениями лежит в `config_template/config.yml`.
- Фиктивные значения для каждого мерчанта (`<prefix>-url`, `<prefix>-token` и т. п.), `callback-secret` и `gateway-url` лежат в test fixtures модуля `md-integrations` (`md-integrations/src/testFixtures/resources/integrations-test.yml`). Тестовые `application.yml` обоих модулей импортируют его через `spring.config.import`. Тесты `properties/*PropertiesTest` сверяют именно эти значения; они и другие тесты `md-integrations` с контекстом Spring наследуют `AbstractIntegrationsContextTest` (контекст без БД и Kafka).
- `md-app/src/test/resources/application.yml` содержит путь к миграциям Flyway, Kafka-топики и отключённый Spring Cloud Config. Он перекрывает основной `application.yml`, поэтому общие настройки (например, `spring.flyway.locations`) нужно дублировать в нём.
- Профиль `kafka-disabled` отключает Kafka-листенеры, продюсеры и бины `ObjectMapper` из `MetaConfig` и `KafkaTemplate` из `SearchLegacyConfig`; поэтому зависимости от Kafka в сервисах внедряются с `@Autowired(required = false)` и проверяются на `null`.
- Схема БД ведётся миграциями Flyway в `md-domain/src/main/resources/database/migration`. Новую миграцию добавляют следующим номером `V<n>__<описание>.sql`, уже применённые не меняют. `baseline-on-migrate` с `baseline-version: 1` нужен для баз, созданных до Flyway: на них V1 не выполняется.
- `DdlAutoValidationEnvironmentPostProcessor` (регистрируется в `META-INF/spring.factories`) не даёт запустить приложение без профиля `dev`, если `spring.jpa.hibernate.ddl-auto` не равен `validate`.
- Jackson 2 запрещён в плагине `md`; исключения — `jackson-bom`, `jackson-annotations`, `jackson-core`, `jackson-databind`, которые нужны Flyway. ArchUnit-тест `JsonMappersArchTest` запрещает нашему коду зависеть от `com.fasterxml.jackson.core` и `databind`.
- Профиль `clear-merchants` при старте удаляет `ProviderAccountConfig` кабинетов, которых больше нет в enum `ProviderAccount`, и пересчитывает порядок.
- `server.servlet.context-path` = `/merchant-details`.

## Архитектура

Сервис получает реквизиты для сделок обменника у внешних платёжных провайдеров, принимает от них callback'и и хранит настройки кабинетов в MySQL (JPA).

### Входные точки

- Kafka: `DetailsRequestTopicListener` (топик `kafka.topic.merchant-details.request`) → `DetailsRequestProcessorService` запускает поиск в пуле `detailsRequestSearchExecutorBot` и хранит `Future` в `activeSearchMap` по id сделки (повторный запрос по той же сделке игнорируется). Результат (или пустой `DetailsResponse`) уходит в топик `...response`. `StopDetailsSearchTopicListener` (`...stop-search`) отменяет поиск через `Future.cancel(true)`, поэтому код поиска проверяет `Thread.currentThread().isInterrupted()`.
- REST `ProviderCallbackController` (`/merchant-details/callback?merchant=...&secret=...`): callback'и провайдеров, проверяются по `callback-secret`. Для части провайдеров тело сначала расшифровывается через `CallbackDecryptService` (map собирается в `ProviderCallbackConfig`). Дальше `ProviderCallbackService` просит площадку разобрать тело (`parseCallback`), отправляет статус `ProviderCallbackEvent` в Kafka и вызывает у площадки `deleteReceipt`.
- gRPC `ProviderDetailsControllerGrpc` реализует `md-app/src/main/proto/merchantdetails.proto` (сгенерированные классы в пакете `net.rcetech.md.app.grpc.generated`): конфиги кабинетов, переменные, отмена ордера и отправка чеков.

### Поиск реквизитов

`ProviderDetailsService.getDetails(request)`:
1. `ProviderAccountConfigService.findAllByMerchantsAndAmount` выбирает включённые кабинеты из запроса, подходящие по сумме, в порядке `merchantOrder`.
2. Кабинеты перебираются по очереди; цикл повторяется `VariableType.ATTEMPTS_COUNT` раз с минимальной длительностью попытки `MIN_ATTEMPT_TIME` (переменные хранятся в БД, `VariableService`).
3. Для каждого кабинета перебираются его методы из запроса; первый непустой ответ возвращается и публикуется событием `ProviderDetailsReceiveEvent`.
4. Ошибки отдельного кабинета логируются и считаются в метриках (`constants/Metrics`, Micrometer/Prometheus), поиск продолжается.

### Иерархия справочника

Метаданные интеграций в `md-meta` (`net.rcetech.md.meta.provider`) организованы в три уровня без дублирования свойств:
1. **`Platform`** — движок API (общий протокол и пакет `platform/<имя>`). Хранит свойства уровня протокола: `CurrencyPolicy` (`Code`, `NumericId`, `Implicit`), `baseUrlConfigPrefix` (общий префикс `url`, если он единый для платформы) и `explicitCategoryMethods`.
2. **`ProviderCatalog` / `ProviderSpec`** — отображение `Provider` (семейство из `commons`) → `{platform, amountMinorUnits}`.
3. **`ProviderAccountCatalog` / `ProviderAccountSpec`** — отображение `ProviderAccount` (конкретный кабинет из `commons`) → `{provider, currency, configPrefix, methodNames}` (при этом `platform()` и `amountMinorUnits()` делегируются в `ProviderCatalog`).

Правило: во всех справочных и диспетчеризующих `switch` по `Platform`, `Provider`, `ProviderAccount` (`ProviderAccountCatalog`, `ProviderCatalog`, `PlatformRegistry`, `ProviderServiceFactory`) используется **исчерпывающий `switch` без `default`**, чтобы добавление новой константы ломало компиляцию до обновления всех мест. Полноту валютной проводки проверяет `PlatformCurrenciesTest`.

### Как устроен провайдер и кабинет

Сервисы кабинетов реализуют `ProviderService`; `ProviderServiceRegistry` собирает их в `EnumMap<ProviderAccount, ProviderService>` из двух источников:
- явные `@Service`-бины для платформ и отдельных кабинетов с нестандартной логикой (всегда приоритетнее фабрики);
- `ProviderServiceFactory` создаёт через `new` сервисы для типовых кабинетов поддерживаемых платформ по данным `ProviderAccountCatalog` и привязывает свойства по `configPrefix` через `Binder`. Поскольку фабричные сервисы создаются вне Spring-контекста, зависимости базового класса (`RequestService`, `ObjectMapper`) фабрика проставляет вручную, а тест-страж в `ProviderServiceFactoryTest` запрещает добавлять новые `@Autowired`/`@Value` на поля и методы в иерархии `ProviderOrderCreationService`.

Почти все интеграции наследуют шаблонный `ProviderOrderCreationService<Response, Callback>`, который реализует весь поток (маппинг тела, запрос через `RequestService`, разбор и `validate()` ответа, разбор callback'а в `CallbackStatus`). Интеграция в основном занимается запросами к площадке и разбором её ответов, а инфраструктуру вроде Kafka и БД по возможности оставляет вызывающему коду: нужные данные приходят в параметрах (например, `requiredReceipt` в `OrderCreationRequest`). Наследник переопределяет `uriBuilder`, `headers`, `body`, `buildResponse` и при необходимости хуки: `method()`, `isValidRequestPredicate`, `isNoDetailsExceptionPredicate`, `hasResponseNoDetailsErrorPredicate`, `isIgnoreCallbackPredicate`, `makeCancelRequest`, `makeFetchCallbackData`, `sendReceipt`, `deleteReceipt`.

Типичная структура пакета `platform/<platform>/`: `Request`, `Response` (implements `ProviderDetailsResponse`), `Callback` (implements `ProviderCallback`), `Method` (implements `ProviderMethod`), `Status` (implements `ProviderOrderStatus`), `<Platform>OrderCreationService` и — только если конкретному кабинету нужна своя логика — отдельный `@Service`-подкласс.

Добавление нового кабинета существующей фабричной платформы:
1. Добавить константу в `ProviderAccount` и включить её в нужный `Provider` в `commons`, пересобрать `commons` в `mavenLocal()`.
2. Добавить запись в `ProviderAccountCatalog.config()` (и в `ProviderCatalog`, если провайдер новый).
3. Добавить блок ключей в `config_template/config.yml` и фиктивные значения в `md-integrations/src/testFixtures/resources/integrations-test.yml`.
4. Если кабинет использует валюту, ещё не поддержанную платформой (например `KZT`), — расширить `CurrencyPolicy` на нужной `Platform` (`PlatformCurrenciesTest` проверит это при сборке).

Если добавляется новая платформа или кабинет с нестандартным поведением — дополнительно создаются `properties/<Name>Properties`, пакет `platform/<platform>/`, `@Service`-бин (либо ветка в `ProviderServiceFactory`), ветки в `PlatformRegistry` и юнит-тесты в `md-integrations` (`properties/*PropertiesTest` на `AbstractIntegrationsContextTest` и `platform/<platform>/*Test`).

HTTP-запросы к провайдерам идут через `RequestService` на синхронном `RestClient` (webflux в проекте нет). Таймауты соединения и ожидания ответа по 30 секунд; таймаут ожидания ответа при создании ордера считается «нет реквизитов», а не ошибкой. Ошибки провайдера приходят как `HttpClientErrorException.*`/`HttpServerErrorException.*` (`RestClientResponseException`), ошибки соединения как `ResourceAccessException`. Отправка чеков (`requestAsync`) выполняется в пуле `asyncRequestExecutor` без ожидания ответа, ошибка уходит в переданный обработчик; тело multipart собирается через `util/MultipartFormBuilder` (`MultipartBodyBuilder` из Spring требует reactive-streams).

URL callback'а провайдеру формируется как `callbackConfig.getGatewayUrl() + "/merchant-details/callback?merchant=" + getMerchant().name() + "&secret=" + callbackConfig.getCallbackSecret()`.

### Данные

Сущности: `ProviderAccountConfig` (таблица `merchant_config`: вкл/выкл, порядок, лимиты сумм, методы, статусы успеха `ProviderSuccessStatus`, автоподтверждение `AutoConfirmConfig`, `groupChatId`, `minDealsCount`, `requiredReceipt`), `ApiProviderAccountConfig` (таблица `api_merchant_config`), `ProviderClientId` (таблица `merchant_client_id`) и `Variable` (глобальные настройки по `VariableType`). Подписи запросов к провайдерам — в `SignatureService`, работа с чеками — в `ReceiptService`.

## Git

- Каждый новый файл сразу после создания добавляй в индекс через `git add <файл>`, но не коммить.

## Прочее

- Логи и сообщения в коде пишутся на русском; при ошибке в лог пишется `System.currentTimeMillis()`, а наружу бросается `ServiceUnavailableException` с этим же таймстампом для поиска по логам.
- `merchant-details.postman_collection.json` — коллекция запросов к API площадок.

## Задачи в Planka

Просьбы «создай карточку», «создай задачу», «перемести задачу», «запиши оплату» относятся к Planka. Как работать с карточками, описано в [docs/planka.md](docs/planka.md).
