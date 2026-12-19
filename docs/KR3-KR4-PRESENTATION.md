# КР №3 и КР №4 — короткая презентация и пайплайны

> Только объяснение для показа. Код не менялся. Все пути к файлам указаны от
> корня проекта.

## 0. Если нужно объяснить за 30 секунд

Проект — система учёта заявок на офисные материалы.

- **КР №3** — серверная часть: Spring Boot REST API. Принимает HTTP и JSON,
  проверяет данные, сохраняет и читает их через Hibernate и PostgreSQL,
  возвращает JSON. Плюс JWT, роли, DTO, Bean Validation, Swagger и единая
  обработка ошибок.
- **КР №4** — мобильная надстройка: новые endpoints в
  `src/main/java/com/office/supplies/web/mobile/` и Android-приложение.
  Добавлены пагинация, архив, теги, заметки, массовые операции, CSV,
  аналитика, управление пользователями и аудит.
- **Связь:** КР №3 — ядро. КР №4 не переписывает бизнес-логику, а использует
  сервисы, доменные модели и DTO КР №3. Новые мобильные данные КР №4 работают
  через `JdbcTemplate`, а ядро заявок — через
  `src/main/java/com/office/supplies/service/RequestService.java` и Hibernate.

---

# 1. КР №3 — Spring Boot REST API

## 1.1. Что сделано

- Spring Boot-приложение с REST-контроллерами и Java-конфигурацией бинов.
- Hibernate-репозитории для заявок, сотрудников, статистики, пользователей и
  refresh-сессий.
- DTO запросов/ответов, Bean Validation и явный маппер DTO ↔ домен.
- Доменные модели без Hibernate-аннотаций: `SupplyRequest`, `SupplyItem`,
  `Employee`, `RequestStatus`.
- JWT-аутентификация, роли `VIEWER` / `EDITOR` / `ADMIN`, refresh-токены.
- Ошибки в формате RFC 7807 (`ProblemDetail`), OpenAPI/Swagger, Actuator,
  интеграционные тесты.

## 1.2. Пайплайн КР №3: создание заявки `POST /api/requests`

**1. Запрос приходит и проходит проверку прав.**
Spring Boot запускает контекст:
`src/main/java/com/office/supplies/web/OfficeSuppliesSpringApplication.java`,
настройки лежат в `src/main/resources/application.properties`, а схему БД при
старте создаёт `src/main/java/com/office/supplies/db/DatabaseBootstrap.java`
по скрипту `src/main/resources/db/schema.sql`.
Правила доступа задаёт
`src/main/java/com/office/supplies/web/security/SecurityConfiguration.java`,
JWT проверяет
`src/main/java/com/office/supplies/web/security/JwtAuthenticationFilter.java`,
а выпускает и читает токен
`src/main/java/com/office/supplies/web/auth/JwtService.java`.
Для входа `POST /api/auth/login` используют
`src/main/java/com/office/supplies/web/auth/AuthController.java` и
`src/main/java/com/office/supplies/web/auth/AuthService.java`; пользователей
читает
`src/main/java/com/office/supplies/web/auth/AuthAccountRepository.java`.

**2. JSON превращается во входные DTO.**
Вся заявка — это
`src/main/java/com/office/supplies/web/dto/RequestCreateRequest.java`
(сотрудник, дата, комментарий, позиции). Одна позиция — это
`src/main/java/com/office/supplies/web/dto/ItemRequest.java`
(название, категория, количество, единица, цена). Jackson создаёт record из
JSON, а Bean Validation проверяет поля до входа в метод контроллера
(`@NotNull`, `@NotBlank`, `@Min`, `@DecimalMin`, `@Valid` и т.д.).

**3. DTO превращается во внутренние входные модели.**
HTTP-граница заявок — `src/main/java/com/office/supplies/web/RequestRestController.java`.
Маппер `src/main/java/com/office/supplies/web/mapper/ApiMapper.java` переводит
DTO в `RequestInput` и `SupplyItemInput`. `RequestInput` — внутренняя команда
«создать заявку»:
`src/main/java/com/office/supplies/model/RequestInput.java`.
`SupplyItemInput` — данные позиции, пришедшие на вход. Например: «бумага,
5 пачек, 349.90». Эта модель нужна логике приложения, чтобы сервис понял, что
пользователь хочет добавить. Файл:
`src/main/java/com/office/supplies/model/SupplyItemInput.java`.

**4. Сервис проверяет данные и собирает доменные модели.**
Фасад сценариев — `src/main/java/com/office/supplies/controller/RequestController.java`,
он передаёт вызов в
`src/main/java/com/office/supplies/service/RequestService.java`.
Сервис проверяет: сотрудник существует и активен; позиций от 1 до 100; названия
не повторяются без учёта регистра; дата по умолчанию — сегодня; количество
1–100000; цена неотрицательная; обязательные тексты заполнены. Общие проверки
лежат в `src/main/java/com/office/supplies/util/Validators.java`.

После проверок сервис собирает обычные внутренние модели:
`src/main/java/com/office/supplies/model/SupplyItem.java` (позиция, вычисляемый
`lineTotal()`) и
`src/main/java/com/office/supplies/model/SupplyRequest.java` (заявка,
вычисляемые `total()` и `itemCount()`). Это объекты для бизнес-логики, без
Hibernate-аннотаций и деталей хранения. Правила статусов и переходов лежат в
`src/main/java/com/office/supplies/model/RequestStatus.java`.

**5. Сервис просит репозиторий сохранить модель.**
`SupplyRequestRepository` — договор о доступных операциях. Сервис говорит
«сохрани заявку», но не знает, какими SQL-командами это делать. Файл:
`src/main/java/com/office/supplies/repository/SupplyRequestRepository.java`.
В REST-версии за этим договором стоит
`src/main/java/com/office/supplies/repository/hibernate/HibernateSupplyRequestRepository.java`.
Это настроено в
`src/main/java/com/office/supplies/web/config/CoreConfiguration.java`: Spring
создаёт конкретный Hibernate-класс и подставляет его как реализацию
интерфейса. Важно: интерфейс сам ничего не сохраняет.
Общая инфраструктура `Session` и транзакций (`read`/`write`, `commit`,
`rollback`) лежит в
`src/main/java/com/office/supplies/repository/hibernate/HibernateRepositorySupport.java`.

**6. Hibernate-репозиторий превращает модель в Entity и сохраняет.**
Внутри `HibernateSupplyRequestRepository.create(...)` находит Entity
сотрудника, создаёт Entity заявки, каждую доменную позицию превращает в
Entity позиции, связывает их и вызывает `session.persist(...)`, затем
`flush()`/`refresh()` для получения ID и дат из БД.

Entity — специальный объект с инструкциями для Hibernate: в какую таблицу
писать и какое поле соответствует какому столбцу.

- Entity заявки: `src/main/java/com/office/supplies/repository/hibernate/entity/HibernateSupplyRequestEntity.java`
  (`@Entity`, `@Table(name = "supply_requests")`, `@Id`, `@ManyToOne` на
  сотрудника, `@Enumerated(STRING)` для статуса, `@OneToMany` для позиций,
  `@Column` для полей).
- Entity позиции: `src/main/java/com/office/supplies/repository/hibernate/entity/HibernateSupplyItemEntity.java`
  (`@Entity`, `@Table(name = "supply_items")`, `@Id`, `@ManyToOne` на заявку,
  `@Column` для названия, категории, количества, единицы, цены, даты).
- Entity сотрудника: `src/main/java/com/office/supplies/repository/hibernate/entity/HibernateEmployeeEntity.java`.

`SessionFactory` создаётся в `CoreConfiguration` и знает эти Entity. Hibernate
сам формирует SQL и работает с PostgreSQL: таблицы `supply_requests`,
`supply_items`, `employees`, `app_users`, `auth_sessions`.

**7. Entity превращается обратно в обычную модель.**
`src/main/java/com/office/supplies/repository/hibernate/HibernateModelMapper.java`
берёт Entity из Hibernate и собирает из неё `SupplyRequest`, `SupplyItem`,
`Employee`. Репозиторий возвращает сервису обычные модели, а не
Hibernate-объекты.

**8. Модель превращается в DTO и JSON-ответ.**
`ApiMapper.toResponse(...)` собирает
`src/main/java/com/office/supplies/web/dto/RequestResponse.java`
(статус, сумма, число позиций, `editable`/`deletable`, допустимые переходы,
список позиций) и
`src/main/java/com/office/supplies/web/dto/ItemResponse.java`.
Jackson сериализует DTO в JSON. Контроллер возвращает `201 Created` с
заголовком `Location`.

**9. Если что-то пошло не так.**
`src/main/java/com/office/supplies/web/error/GlobalExceptionHandler.java`
превращает исключения в `ProblemDetail`: `400` — валидация, `404` — не найдено,
`422` — нарушено бизнес-правило, `401` — ошибка входа, `409` — конфликт,
`500` — ошибка БД или неожиданная ошибка.

### Короткая схема КР №3

```text
HTTP JSON
  -> RequestRestController (DTO: RequestCreateRequest / ItemRequest)
  -> ApiMapper -> RequestInput / SupplyItemInput
  -> RequestController -> RequestService (+ Validators)
  -> SupplyRequest / SupplyItem
  -> SupplyRequestRepository (интерфейс)
  -> HibernateSupplyRequestRepository (реализация из CoreConfiguration)
  -> HibernateSupplyRequestEntity / HibernateSupplyItemEntity
  -> SessionFactory -> PostgreSQL
  -> HibernateModelMapper -> SupplyRequest / SupplyItem
  -> ApiMapper -> RequestResponse / ItemResponse
  -> Jackson -> JSON
```

## 1.3. Как показать КР №3

Демо: запустить PostgreSQL и приложение по `README.md`
(`docker compose up -d postgres`, `mvn clean package`,
`java -jar target/office-supplies-management.jar --web`), открыть
`http://localhost:8080/swagger-ui.html`, войти через `POST /api/auth/login`,
нажать **Authorize** и показать:

1. `POST /api/requests` с одной позицией — `201 Created` и `Location`.
2. `GET /api/requests/{id}` и `GET /api/requests`.
3. Ошибку валидации (количество `0` или отрицательная цена) — `400`.
4. Бизнес-ошибку (дубль позиции или недопустимый переход статуса) — `422`.

Порядок открытия кода: `RequestRestController` → `RequestCreateRequest` /
`ItemRequest` → `ApiMapper` → `SupplyItemInput` / `RequestInput` →
`RequestService` → `SupplyRequest` / `SupplyItem` → `SupplyRequestRepository` →
`CoreConfiguration` → `HibernateSupplyRequestRepository` →
`HibernateSupplyRequestEntity` / `HibernateSupplyItemEntity` →
`HibernateModelMapper` → `RequestResponse` → `GlobalExceptionHandler`.
Полные пути этих файлов указаны выше в пайплайне.

---

# 2. КР №4 — мобильный backend и Android-клиент

## 2.1. Что добавлено

- Мобильные endpoints в `src/main/java/com/office/supplies/web/mobile/`.
- Список с пагинацией `/api/requests/page` и расширенная карточка
  `/api/requests/{id}/full`.
- Архив, восстановление, окончательное удаление архивной заявки.
- Теги, заметки, массовые операции (до 200 ID, частичный успех).
- CSV: экспорт, проверка импорта, импорт.
- Аналитика, управление пользователями, журнал аудита.
- Android-клиент в `android-client/`.
- Новые объекты БД в `src/main/resources/db/schema.sql`: `archived`, `enabled`,
  таблицы `request_tags`, `request_notes`, `audit_events`.

## 2.2. Пайплайн КР №4: от Android до сервера и обратно

**1. Android-экран отправляет запрос.**
Основные экраны:

- `android-client/app/src/main/java/com/office/supplies/android/ui/LoginActivity.java`;
- `android-client/app/src/main/java/com/office/supplies/android/ui/RequestListActivity.java`;
- `android-client/app/src/main/java/com/office/supplies/android/ui/RequestDetailActivity.java`;
- `android-client/app/src/main/java/com/office/supplies/android/ui/RequestFormActivity.java`;
- `android-client/app/src/main/java/com/office/supplies/android/ui/AnalyticsActivity.java`;
- `android-client/app/src/main/java/com/office/supplies/android/ui/UsersActivity.java`;
- `android-client/app/src/main/java/com/office/supplies/android/ui/AuditActivity.java`.

DTO Android-клиента повторяют JSON сервера:
`android-client/app/src/main/java/com/office/supplies/android/model/ApiModels.java`.
HTTP-вызовы описаны в
`android-client/app/src/main/java/com/office/supplies/android/net/OfficeSuppliesApi.java`
(Retrofit). Сеть создаёт
`android-client/app/src/main/java/com/office/supplies/android/net/ApiClient.java`.
Перед запросом `AuthInterceptor` добавляет `Authorization: Bearer ...` и
`X-Correlation-Id`:
`android-client/app/src/main/java/com/office/supplies/android/net/AuthInterceptor.java`.
При `401` `TokenAuthenticator` один раз обновляет токены через
`/api/auth/refresh`:
`android-client/app/src/main/java/com/office/supplies/android/net/TokenAuthenticator.java`.
Access-токен хранится в памяти, refresh-токен — зашифрованно:
`android-client/app/src/main/java/com/office/supplies/android/security/SessionManager.java`
и
`android-client/app/src/main/java/com/office/supplies/android/security/SecureTokenStorage.java`.
Запрос выполняется в фоне через
`android-client/app/src/main/java/com/office/supplies/android/net/ApiRunner.java`.

**2. Сервер проверяет JWT, роль и пишет аудит.**
Правила ролей — в
`src/main/java/com/office/supplies/web/security/SecurityConfiguration.java`:
чтение заявок доступно `VIEWER`/`EDITOR`/`ADMIN`, изменение —
`EDITOR`/`ADMIN`, `/api/users/**` и `/api/audit/**` — только `ADMIN`,
окончательное удаление `/final` — только `ADMIN`.
JWT проверяет
`src/main/java/com/office/supplies/web/security/JwtAuthenticationFilter.java`.
Успешные изменяющие запросы к `/api/**` записывает
`src/main/java/com/office/supplies/web/mobile/AuditTrailFilter.java` через
`src/main/java/com/office/supplies/web/mobile/AuditService.java`.
Логин и роль для аудита и заметок достаёт
`src/main/java/com/office/supplies/web/mobile/SecurityUtils.java`.

**3. Мобильный контроллер принимает запрос.**
HTTP-граница КР №4 —
`src/main/java/com/office/supplies/web/mobile/MobileRequestRestController.java`.
Ответы и запросы описаны в
`src/main/java/com/office/supplies/web/mobile/MobileDtos.java`
(`PageResponse`, `RequestListItem`, `RequestDetails`, `BulkResult`,
`NoteResponse`, `ImportValidation`, `StatsOverview`, `UserResponse` и др.).
Дальше путь расходится на две ветки.

**4. Ветка ядра — используется КР №3.**
`src/main/java/com/office/supplies/web/mobile/RequestExtrasService.java`
проверяет существование заявки и вызывает `RequestService`. Основная заявка
идёт тем же путём, что и в КР №3:

`RequestService` →
`src/main/java/com/office/supplies/repository/SupplyRequestRepository.java` →
`src/main/java/com/office/supplies/repository/hibernate/HibernateSupplyRequestRepository.java` →
Hibernate Entity →
`src/main/java/com/office/supplies/repository/hibernate/HibernateModelMapper.java` →
`SupplyRequest` →
`src/main/java/com/office/supplies/web/mapper/ApiMapper.java` →
`RequestResponse`.

**5. Ветка расширений — `JdbcTemplate`.**
Новые данные обслуживает
`src/main/java/com/office/supplies/web/mobile/RequestExtrasRepository.java`:
пагинация, `archived`, теги, заметки, CSV-строки, агрегаты аналитики.
SQL-фильтры и безопасную сортировку по белому списку собирает
`src/main/java/com/office/supplies/web/mobile/RequestFilterSql.java`.
Значения передаются только через `?`, поэтому SQL-инъекции нет.

**6. Ответ возвращается в Android.**
`MobileDtos` → Jackson на сервере → JSON → Gson в `ApiModels` → Activity
обновляет экран.

### Короткая схема КР №4

```text
Android Activity
  -> OfficeSuppliesApi (Retrofit)
  -> ApiClient + AuthInterceptor + TokenAuthenticator
  -> SecurityConfiguration + JwtAuthenticationFilter + AuditTrailFilter
  -> MobileRequestRestController
  -> RequestExtrasService / RequestCsvService / RequestService
       |-- КР №3: RequestService -> SupplyRequestRepository
       |           -> HibernateSupplyRequestRepository -> Hibernate Entity
       |           -> HibernateModelMapper -> SupplyRequest
       |           -> ApiMapper -> RequestResponse
       |-- КР №4: RequestExtrasRepository (JdbcTemplate) + RequestFilterSql
       |           -> PostgreSQL: archived, request_tags, request_notes, audit_events
       -> MobileDtos -> Jackson -> JSON
  -> Gson ApiModels -> Android UI
```

## 2.3. Главные мобильные сценарии

- **Список `/api/requests/page`:** `MobileRequestRestController.page(...)` →
  `RequestExtrasRepository.findPage(...)` → `RequestFilterSql.build(...)` →
  SQL `count` + `SELECT ... LIMIT ? OFFSET ?` → `PageResponse.of(...)`.
- **Карточка `/api/requests/{id}/full`:** `RequestExtrasService.details(id)`
  берёт основную заявку через КР №3 (`RequestService.get` + Hibernate) и
  добавляет `archived`, теги и число заметок через `RequestExtrasRepository`;
  результат — `MobileDtos.RequestDetails(request, archived, tags, noteCount)`.
- **Архив/восстановление:** проверка текущего состояния и
  `UPDATE supply_requests SET archived = ?`; повторное действие — `422`.
- **Окончательное удаление:** только `ADMIN` и только для архивной заявки;
  после проверки вызывается `SupplyRequestRepository.delete(id)` через
  Hibernate.
- **Теги:** проверка до 50 символов; добавление через
  `INSERT ... ON CONFLICT DO NOTHING`; удаление без учёта регистра.
- **Заметки:** автор из `SecurityUtils.currentActor()`, текст до 2000
  символов, `pinned`; менять/удалять может автор или `ADMIN`.
- **Массовые операции:** до 200 уникальных положительных ID; ошибка по одному
  ID не откатывает остальные; для смены статуса вызывается
  `RequestService.changeStatus(...)`.
- **CSV:** экспорт и разбор в
  `src/main/java/com/office/supplies/web/mobile/RequestCsvService.java`.
  `validateCsv` ничего не пишет в БД. `importCsv` при нуле ошибок группирует
  строки по `requestId` в `RequestInput` + `SupplyItemInput`, вызывает
  `RequestService.create(...)` и добавляет теги.
- **Аналитика:** `src/main/java/com/office/supplies/web/mobile/MobileStatisticsController.java`
  → `RequestExtrasRepository.overview()` / `totalBuckets()`.
- **Пользователи:** `src/main/java/com/office/supplies/web/mobile/UserAdminController.java`
  → `src/main/java/com/office/supplies/web/mobile/UserAdminService.java`
  (`JdbcTemplate` + BCrypt): роль, включение/отключение, сброс временного
  пароля; нельзя отключить себя и последнего активного администратора.
- **Аудит:** `src/main/java/com/office/supplies/web/mobile/AuditRestController.java`
  → `AuditService.search(...)` → таблица `audit_events` с поиском и
  пагинацией.

## 2.4. Как показать КР №4

Через Android-эмулятор или Swagger/`docs/api.http`:

1. Войти под `ADMIN`.
2. Показать список: пагинация, поиск, фильтры.
3. Открыть карточку `/full`: позиции, теги, заметки.
4. Добавить тег и заметку, закрепить заметку.
5. Архивировать и восстановить заявку.
6. Выделить несколько заявок и выполнить массовую операцию.
7. Экспортировать CSV, проверить и импортировать изменённый файл.
8. Показать аналитику, пользователей и журнал аудита.

Порядок открытия кода: Android `OfficeSuppliesApi` / `ApiClient` /
`AuthInterceptor` → `MobileRequestRestController` → `MobileDtos` →
`RequestExtrasService` → `RequestExtrasRepository` → `RequestFilterSql` →
`RequestCsvService` → `MobileStatisticsController` / `UserAdminController` /
`AuditRestController`. Полные пути перечислены выше.

---

# 3. Связь КР №3 и КР №4

## Что КР №4 берёт из КР №3

| Компонент КР №3 | Как используется в КР №4 |
|---|---|
| `RequestService` — `src/main/java/com/office/supplies/service/RequestService.java` | Проверка существования заявки, смена статуса, создание заявки из CSV |
| `RequestStatus` — `src/main/java/com/office/supplies/model/RequestStatus.java` | Проверка допустимых переходов статуса |
| `SupplyRequestRepository` — `src/main/java/com/office/supplies/repository/SupplyRequestRepository.java` | Окончательное удаление архивной заявки |
| `HibernateSupplyRequestRepository` — `src/main/java/com/office/supplies/repository/hibernate/HibernateSupplyRequestRepository.java` | Чтение заявки с позициями и сотрудником |
| `SupplyRequest` / `SupplyItem` — `src/main/java/com/office/supplies/model/SupplyRequest.java`, `src/main/java/com/office/supplies/model/SupplyItem.java` | Доменная модель заявки и позиции |
| `ApiMapper` — `src/main/java/com/office/supplies/web/mapper/ApiMapper.java` | `SupplyRequest` → `RequestResponse` |
| `RequestResponse` — `src/main/java/com/office/supplies/web/dto/RequestResponse.java` | Часть ответа `/full` |
| `SecurityConfiguration`, `JwtAuthenticationFilter`, `JwtService` | Та же JWT-аутентификация с новыми правилами ролей |
| `GlobalExceptionHandler` — `src/main/java/com/office/supplies/web/error/GlobalExceptionHandler.java` | Ошибки КР №4 тоже возвращаются как `ProblemDetail` |

## Что КР №4 добавляет своего

- Пакет `src/main/java/com/office/supplies/web/mobile/`.
- `RequestExtrasRepository` на `JdbcTemplate` и `RequestFilterSql`.
- CSV, аналитику, пользователей, аудит.
- Расширение `src/main/resources/db/schema.sql`.
- Android-клиент в `android-client/`.

## Главная фраза для презентации

**КР №3 — фундамент и основные операции с заявками. КР №4 — мобильный фасад
и дополнительные возможности, который вызывает фундамент, а не копирует его.**

```text
КР №4 Android
   -> MobileRequestRestController / MobileDtos
   -> RequestExtrasService
        |-> RequestService (КР №3) -> SupplyRequestRepository -> Hibernate -> PostgreSQL
        |-> RequestExtrasRepository (JdbcTemplate) -> PostgreSQL
   -> MobileDtos / RequestResponse -> JSON -> Android
```

---

# 4. Шпаргалка для защиты

**Почему репозиторий — интерфейс?**
Чтобы сервис не зависел от конкретной реализации. Интерфейс — договор, а
`CoreConfiguration` решает, какую реализацию подставить.

**Зачем отдельно доменная модель и Entity?**
`SupplyRequest` и `SupplyItem` — обычные объекты для бизнес-логики. Entity
нужны только для отображения на таблицы. Их связывает `HibernateModelMapper`,
поэтому бизнес-логика не зависит от Hibernate.

**Почему в КР №4 и Hibernate, и `JdbcTemplate`?**
Основные заявки, сотрудники, пользователи и сессии уже работают через
Hibernate. Новые мобильные данные (архив, теги, заметки, аудит, пагинация,
CSV, агрегаты) удобнее делать прямым SQL через `JdbcTemplate`. Бизнес-правила
не дублируются: КР №4 вызывает `RequestService`.

**Где проверяются входные данные?**
Bean Validation на DTO даёт быстрый `400`, а `Validators` и `RequestService`
проверяют те же правила в бизнес-логике — в том числе при вызове из CSV.

**Как ошибки превращаются в HTTP-ответы?**
`GlobalExceptionHandler` перехватывает исключения и возвращает `ProblemDetail`
с нужным статусом.

**Как защищена пагинация от SQL-инъекций?**
`RequestFilterSql` передаёт значения только через `?`, а сортировку выбирает
по белому списку.

**Как устроен импорт CSV?**
`validateCsv` только проверяет строки. `importCsv` при отсутствии ошибок
группирует строки по `requestId`, собирает `RequestInput` со списком
`SupplyItemInput` и вызывает `RequestService.create(...)` — тот же путь, что и
при обычном создании заявки.

**Зачем аудит?**
`AuditTrailFilter` пишет успешные изменяющие запросы в `audit_events`, а
`AuditService` отдаёт журнал администратору. Ошибка аудита не ломает основной
запрос.
