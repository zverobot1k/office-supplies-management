# Пайплайны КР №3 и КР №4 — разбор по цепочке

Этот файл объясняет движение запроса и данных простыми словами, в формате
«что это за объект, зачем он нужен и где лежит». Материал разделён на две
самостоятельные части:

- **Часть 1 — КР №3:** Spring Boot REST API, Hibernate и PostgreSQL.
- **Часть 2 — КР №4:** мобильный backend, расширения API и Android-клиент.

> Более подробные таблицы и точные HTTP-примеры лежат в
> [KR3-KR4-OVERVIEW.md](./KR3-KR4-OVERVIEW.md),
> [KR3-KR4-PIPELINE.md](./KR3-KR4-PIPELINE.md) и
> [api.http](./api.http).

---

# Часть 1. КР №3 — Spring Boot REST API

Главный сценарий КР №3 — пользователь создаёт заявку через
`POST /api/requests`. Ниже показан путь от HTTP-запроса до JSON-ответа, а в
конце — коротко остальные операции.

## 1. Кто принимает HTTP-запрос и проверяет права

**Spring Boot приложение** — точка входа серверной части. Файл:
`src/main/java/com/office/supplies/web/OfficeSuppliesSpringApplication.java`.
Оно запускает Spring-контекст и сканирует пакет `com.office.supplies`, поэтому
Spring находит контроллеры, сервисы, конфигурации и обработчик ошибок.

**`application.properties`** — настройки приложения: порт, подключение к
PostgreSQL, пул HikariCP, Jackson, Swagger/OpenAPI, параметры JWT. Файл:
`src/main/resources/application.properties`.

**`DatabaseBootstrap.java`** — при старте выполняет идемпотентный
`src/main/resources/db/schema.sql`: создаёт таблицы `employees`,
`supply_requests`, `supply_items`, `app_users`, `auth_sessions`, если их ещё
нет. Файл: `src/main/java/com/office/supplies/db/DatabaseBootstrap.java`.

**`CoreConfiguration.java`** — главная Java-конфигурация REST-режима. Здесь
создаются `DataSource`, `SessionFactory`, Hibernate-репозитории, сервисы и
контроллеры. Именно тут Spring узнаёт, что интерфейсу
`SupplyRequestRepository` соответствует реализация
`HibernateSupplyRequestRepository`. Файл:
`src/main/java/com/office/supplies/web/config/CoreConfiguration.java`.

**`SecurityConfiguration.java`** — настраивает цепочку безопасности Spring
Security: приложение stateless, CSRF/form-login/httpBasic отключены, а доступ к
`/api/**` описан правилами ролей (`VIEWER`, `EDITOR`, `ADMIN`). Сюда же
подключаются JWT-фильтр и фильтр аудита. Файл:
`src/main/java/com/office/supplies/web/security/SecurityConfiguration.java`.

**`JwtAuthenticationFilter.java`** — читает заголовок
`Authorization: Bearer <access JWT>`, проверяет токен через `JwtService`,
кладёт `AuthPrincipal` и роль `ROLE_*` в `SecurityContext`. Если в токене
стоит `mustChangePassword`, фильтр пускает только смену пароля, `me`, `logout`
и `refresh`. Файл:
`src/main/java/com/office/supplies/web/security/JwtAuthenticationFilter.java`.

**`JwtService.java`** — выпускает и проверяет access JWT (HS256). Внутри токена
лежат `sub` (логин), `role`, `pwd_change`, `iat`, `exp`. Файл:
`src/main/java/com/office/supplies/web/auth/JwtService.java`.

**`AuthPrincipal.java`** — обычный объект пользователя, которого Spring кладёт
в `SecurityContext` после проверки JWT. Файл:
`src/main/java/com/office/supplies/web/auth/AuthPrincipal.java`.

Откуда берётся токен: `AuthController` принимает `POST /api/auth/login`,
`AuthService` проверяет пользователя, пароль (BCrypt), активность и блокировку,
после чего `AuthAccountRepository` через Hibernate читает `app_users` и
сохраняет refresh-сессию в `auth_sessions` (в БД лежит только SHA-256-хэш
refresh-токена). Файлы:
`src/main/java/com/office/supplies/web/auth/AuthController.java`, `src/main/java/com/office/supplies/web/auth/AuthService.java`,
`src/main/java/com/office/supplies/web/auth/AuthAccountRepository.java`,
`src/main/java/com/office/supplies/web/auth/UserAccount.java`, `src/main/java/com/office/supplies/web/auth/AccountRole.java`.

## 2. JSON превращается во входные DTO

**`RequestCreateRequest.java`** — DTO всей заявки, которую присылает клиент.
В нём `employeeId`, необязательные `requestDate` и `comment`, а также список
позиций `items`. Поля размечены Bean Validation: `@NotNull`, `@Positive`,
`@Size`, `@NotEmpty`, `@Valid`. Файл:
`src/main/java/com/office/supplies/web/dto/RequestCreateRequest.java`.

**`ItemRequest.java`** — DTO одной позиции из JSON. Например:
`{"name":"Бумага А4","category":"Бумага","quantity":5,"unit":"пачка","unitPrice":349.90}`.
Здесь тоже стоят ограничения Bean Validation: название не пустое и до 200
символов, категория до 100, количество от 1 до 100000, единица измерения до 20
символов, цена неотрицательная и до двух знаков после запятой. Файл:
`src/main/java/com/office/supplies/web/dto/ItemRequest.java`.

**Jackson** (библиотека внутри Spring MVC) сам создаёт Java-record из
JSON-текста. **Bean Validation** проверяет DTO до входа в метод контроллера
благодаря аннотации `@Valid`. Если поле некорректно, контроллер вообще не
вызывается — Spring бросает `MethodArgumentNotValidException`.

**`RequestRestController.java`** — HTTP-граница заявок. Он принимает запросы
`/api/requests`, вызывает `ApiMapper`, передаёт команды в
`RequestController` и возвращает `ResponseEntity`. Файл:
`src/main/java/com/office/supplies/web/RequestRestController.java`.

**`ApiMapper.java`** — переводчик между REST-миром и внутренним миром
приложения. На входе он превращает DTO в доменные input-модели, на выходе —
доменные модели в response-DTO. Файл:
`src/main/java/com/office/supplies/web/mapper/ApiMapper.java`.

Метод `ApiMapper.toInput(RequestCreateRequest)` собирает **`RequestInput`** —
внутреннюю команду «создать заявку»: ID сотрудника, дату, комментарий и список
`SupplyItemInput`. Файл:
`src/main/java/com/office/supplies/model/RequestInput.java`.

Метод `ApiMapper.toInput(ItemRequest)` собирает **`SupplyItemInput`** — данные
позиции, пришедшие на вход. Например: «бумага, 5 пачек, 349.90». Эта модель
нужна логике приложения, чтобы сервис понял, что пользователь хочет добавить.
Файл: `src/main/java/com/office/supplies/model/SupplyItemInput.java`.

Важно: `SupplyItemInput` и `RequestInput` — это ещё не сущности БД и не
доменные объекты с ID. Это только входные данные, которые сервис должен
проверить и превратить в нормальные внутренние модели.

## 3. Контроллер передаёт команду сервису

Метод `RequestRestController.create(...)` вызывает:
`requestController.create(ApiMapper.toInput(request))`.

**`RequestController.java`** — фасад сценариев заявки, общий для REST,
JavaFX и консоли. Он не содержит бизнес-правил, а просто делегирует вызов в
`RequestService`. Файл:
`src/main/java/com/office/supplies/controller/RequestController.java`.

**`RequestService.java`** — бизнес-логика заявок. Именно он проверяет данные
позиции: количество должно быть допустимым, цена — неотрицательной, название и
категория — заполненными. Для этого он вызывает **`Validators.java`** —
единый набор проверок и нормализации текста, чисел и денег. Файл:
`src/main/java/com/office/supplies/util/Validators.java`.

Кроме проверки одной позиции, `RequestService.create(...)` проверяет:

- сотрудник существует и активен (`EmployeeRepository.findById`);
- в заявке есть хотя бы одна позиция и не больше 100 позиций;
- названия позиций внутри заявки не повторяются (без учёта регистра);
- дата по умолчанию — сегодня, если клиент её не передал;
- комментарий не длиннее 1000 символов;
- статус новой заявки — `NEW`.

После проверок `RequestService` собирает **`SupplyItem`** — обычную внутреннюю
модель позиции. Это объект, которым оперирует логика приложения, без
Hibernate-аннотаций и деталей хранения. В нём есть `id`, `requestId`, название,
категория, количество, единица, цена, `createdAt` и вычисляемый `lineTotal()`
(цена × количество). Файл:
`src/main/java/com/office/supplies/model/SupplyItem.java`.

Затем сервис собирает **`SupplyRequest`** — обычную внутреннюю модель заявки:
сотрудник, дата, статус, комментарий, временные метки и список `SupplyItem`.
У неё есть вычисляемые `total()` (сумма всех `lineTotal()`) и `itemCount()`.
Файл: `src/main/java/com/office/supplies/model/SupplyRequest.java`.

**`RequestStatus.java`** — перечисление статусов и правил переходов:
`NEW`, `APPROVED`, `REJECTED`, `COMPLETED`, `CANCELLED`; методы
`canTransitionTo`, `isEditable`, `isDeletable`, `allowedTransitions`. Благодаря
этому правила статусов живут в домене, а не в контроллере. Файл:
`src/main/java/com/office/supplies/model/RequestStatus.java`.

## 4. Сервис просит репозиторий сохранить модель

**`SupplyRequestRepository.java`** — договор о доступных операциях с заявками
и позициями. Сервис говорит «сохрани заявку», «найди по ID», «добавь
позицию», «смени статус», «посчитай», но не знает, какими SQL-командами это
делается. Файл:
`src/main/java/com/office/supplies/repository/SupplyRequestRepository.java`.

В REST-версии за этим договором стоит **`HibernateSupplyRequestRepository.java`**
— конкретная реализация на Hibernate. Её создаёт Spring в
`CoreConfiguration.java` и подставляет сервису как `SupplyRequestRepository`.
Важно: интерфейс сам ничего не сохраняет; Spring-конфигурация создаёт
конкретный Hibernate-класс, который этот интерфейс реализует.

**`HibernateRepositorySupport.java`** — общая инфраструктура Hibernate-
репозиториев. Метод `read(...)` открывает `Session` без транзакции, а
`write(...)` открывает `Session`, начинает транзакцию, делает `commit`, при
ошибке — `rollback` и оборачивает сбой в `DataAccessException`. Файл:
`src/main/java/com/office/supplies/repository/hibernate/HibernateRepositorySupport.java`.

## 5. Модель превращается в Hibernate Entity

Внутри `HibernateSupplyRequestRepository.create(SupplyRequest)` происходит
следующее:

1. Через `session.find(HibernateEmployeeEntity.class, employeeId)` находится
   Entity сотрудника, к которому привязывается заявка.
2. Создаётся **`HibernateSupplyRequestEntity`** — Entity заявки.
3. Каждая доменная `SupplyItem` методом `toEntity(...)` превращается в
   **`HibernateSupplyItemEntity`**.
4. Метод `entity.addItem(...)` добавляет позицию в коллекцию заявки и
   выставляет обратную ссылку `item.setRequest(entity)`.
5. Вызывается `session.persist(entity)` — Hibernate сохраняет заявку и по
   каскаду все позиции.
6. `session.flush()` и `session.refresh(entity)` нужны, чтобы получить
   сгенерированные БД `id` и временные метки `created_at`/`updated_at`.
7. Результат переводится обратно в доменную модель через
   `HibernateModelMapper.toModel(entity)`.

**Entity** — это специальный объект с инструкциями для Hibernate: в какую
таблицу писать и какое поле соответствует какому столбцу.

**`HibernateSupplyRequestEntity.java`** — Entity таблицы `supply_requests`:
`@Entity`, `@Table(name = "supply_requests")`, `@Id` с
`@GeneratedValue(IDENTITY)`, `@ManyToOne` на сотрудника, `@Enumerated(STRING)`
для статуса, `@OneToMany(mappedBy = "request", cascade = ALL, orphanRemoval =
true)` для позиций. Обычные поля размечены `@Column`. Файл:
`src/main/java/com/office/supplies/repository/hibernate/entity/HibernateSupplyRequestEntity.java`.

**`HibernateSupplyItemEntity.java`** — Entity таблицы `supply_items`:
`@Entity`, `@Table(name = "supply_items")`, `@Id`, `@ManyToOne` на заявку через
`request_id`, `@Column` для названия, категории, количества, единицы,
`unit_price`, `created_at`. Файл:
`src/main/java/com/office/supplies/repository/hibernate/entity/HibernateSupplyItemEntity.java`.

**`HibernateEmployeeEntity.java`** — Entity таблицы `employees`, на которую
ссылается заявка через `employee_id`. Файл:
`src/main/java/com/office/supplies/repository/hibernate/entity/HibernateEmployeeEntity.java`.

**`SessionFactory`** из `CoreConfiguration.java` — объект Hibernate, который
знает все зарегистрированные Entity (`HibernateEmployeeEntity`,
`HibernateSupplyRequestEntity`, `HibernateSupplyItemEntity`,
`HibernateAppUserEntity`, `HibernateAuthSessionEntity`) и умеет открывать
`Session`. В настройках стоит `hbm2ddl.auto = none`: схему создаёт
`DatabaseBootstrap`, а не Hibernate.

Hibernate сам формирует SQL `INSERT`/`SELECT`/`UPDATE`/`DELETE` по метаданным
Entity и работает с PostgreSQL. В `HibernateSupplyRequestRepository` для
чтения списка заявок используется нативный SQL с фильтрами и сортировкой, для
поиска по ID — HQL с `join fetch`, для смены статуса/заголовка — нативные
`UPDATE`, для добавления/удаления позиций — `Session`.

## 6. Entity превращается обратно в обычную модель

**`HibernateModelMapper.java`** берёт Entity из Hibernate и собирает из неё
`SupplyRequest`, `SupplyItem` и `Employee`. Например,
`toModel(HibernateSupplyRequestEntity)` читает сотрудника и коллекцию позиций
и возвращает обычный `SupplyRequest`; `toModel(HibernateSupplyItemEntity)` —
обычный `SupplyItem`. Файл:
`src/main/java/com/office/supplies/repository/hibernate/HibernateModelMapper.java`.

Репозиторий возвращает сервису обычные модели, а не Hibernate-объекты. Поэтому
бизнес-логика не зависит от `Session`, ленивых загрузок и аннотаций JPA.

## 7. Модель превращается в ответный DTO и JSON

Когда `RequestService.create(...)` вернул `SupplyRequest`, контроллер делает
`ApiMapper.toResponse(created)`.

**`RequestResponse.java`** — выходной DTO заявки: ID, сотрудник, дата, статус
и его отображаемое имя, комментарий, временные метки, сумма `total`,
`itemCount`, флаги `editable`/`deletable`, список допустимых переходов
`allowedTransitions` и список позиций. Файл:
`src/main/java/com/office/supplies/web/dto/RequestResponse.java`.

**`ItemResponse.java`** — выходной DTO позиции: поля позиции плюс вычисляемый
`lineTotal`. Файл:
`src/main/java/com/office/supplies/web/dto/ItemResponse.java`.

Jackson превращает эти records в JSON. Контроллер возвращает
`ResponseEntity.created(URI.create("/api/requests/" + id)).body(...)`, то есть
HTTP `201 Created` с заголовком `Location` и JSON-телом.

## 8. Остальные сценарии КР №3

- **Список заявок** `GET /api/requests`: параметры запроса собираются в
  `RequestFilter`, `RequestService.findAll` вызывает
  `SupplyRequestRepository.findAll`, Hibernate-репозиторий выполняет нативный
  SQL с `GROUP BY`, `HAVING`, сортировкой и возвращает `RequestSummary`;
  `ApiMapper` переводит их в `RequestSummaryResponse`.
- **Карточка** `GET /api/requests/{id}`: `RequestService.get` →
  `HibernateSupplyRequestRepository.findById` (HQL с `join fetch`) →
  `HibernateModelMapper` → `SupplyRequest` → `RequestResponse`.
- **Изменение заголовка** `PUT /api/requests/{id}`: только для статуса `NEW`;
  `updateRequest` делает `UPDATE` даты и комментария.
- **Смена статуса** `PATCH /api/requests/{id}/status`: `RequestService`
  проверяет допустимость перехода по `RequestStatus`; для `APPROVED`
  дополнительно запрещает согласовать заявку с нулевой суммой.
- **Удаление** `DELETE /api/requests/{id}`: только для `NEW`, `REJECTED`,
  `CANCELLED`; Hibernate удаляет заявку, позиции уходят каскадом.
- **Позиции**: `POST /api/requests/{id}/items`,
  `PUT /api/requests/{id}/items/{itemId}`,
  `DELETE /api/requests/{id}/items/{itemId}`. Сервис проверяет, что заявка в
  `NEW`, название позиции уникально, а последнюю позицию удалить нельзя.
- **Сотрудники** `EmployeeRestController` → `EmployeeService` →
  `EmployeeRepository` → `HibernateEmployeeRepository`.
- **Статистика** `StatisticsRestController` → `StatisticsService` →
  `StatisticsRepository` → `HibernateStatisticsRepository`.
- **Excel-экспорт** `ExportRestController` → `ExportService` →
  `ExcelExportService` + `SupplyRequestRepository`.
- **Ошибки** `GlobalExceptionHandler.java`: `ValidationException` и ошибки
  Bean Validation → `400`, `EntityNotFoundException` → `404`,
  `BusinessException` → `422`, `AuthFailureException` → `401`,
  `AccountConflictException` → `409`, `DataAccessException` и неожиданные
  ошибки → `500`. Ответ строится по RFC 7807 (`ProblemDetail`). Файл:
  `src/main/java/com/office/supplies/web/error/GlobalExceptionHandler.java`.

## Короткая цепочка КР №3 для ответа

```text
HTTP JSON
  → RequestRestController (@Valid DTO: RequestCreateRequest / ItemRequest)
  → ApiMapper.toInput
  → RequestInput / SupplyItemInput
  → RequestController
  → RequestService (+ Validators)
  → SupplyRequest / SupplyItem (доменные модели)
  → SupplyRequestRepository (интерфейс)
  → HibernateSupplyRequestRepository (реализация из CoreConfiguration)
  → HibernateSupplyRequestEntity / HibernateSupplyItemEntity (@Entity)
  → Session / SessionFactory
  → PostgreSQL (supply_requests, supply_items)
  → HibernateModelMapper
  → SupplyRequest / SupplyItem
  → ApiMapper.toResponse
  → RequestResponse / ItemResponse
  → Jackson → JSON
```

---

# Часть 2. КР №4 — мобильный backend и Android-клиент

КР №4 расширяет то же приложение: добавляет мобильные endpoints в пакет
`src/main/java/com/office/supplies/web/mobile`, расширяет схему БД, роли/аудит и нативный Android-клиент.
Основные отличия по данным:

- ядро заявок, сотрудников и пользователей по-прежнему работает через
  **Hibernate**;
- новые мобильные данные — архивный признак, теги, заметки, пагинация, CSV,
  расширенная аналитика, администрирование пользователей и аудит — работают
  через **`JdbcTemplate`** в `RequestExtrasRepository`, `UserAdminService`,
  `AuditService`;
- мобильный слой не дублирует бизнес-правила: он вызывает `RequestService`
  для проверки существования заявки, смены статуса и создания заявки из CSV.

## 1. Android-клиент: от экрана до HTTP

**`ApiModels.java`** — набор DTO для Android (обычные классы, а не records,
чтобы Gson стабильно работал на Android API 26+). Они повторяют JSON
backend: `LoginRequest`, `TokenPair`, `RequestResponse`, `RequestDetails`,
`PageResponse`, `NoteResponse`, `BulkResult`, `ImportValidation`,
`StatsOverview`, `AuditEventResponse`, `UserResponse` и т.д. Файл:
`android-client/app/src/main/java/com/office/supplies/android/model/ApiModels.java`.

**`OfficeSuppliesApi.java`** — Retrofit-интерфейс: описывает все HTTP-вызовы
(`login`, `requestPage`, `requestDetails`, `createRequest`, `archiveRequest`,
`addTag`, `notes`, `bulkArchive`, `exportCsv`, `validateCsv`, `importCsv`,
`statsOverview`, `users`, `audit` и др.). Файл:
`android-client/app/src/main/java/com/office/supplies/android/net/OfficeSuppliesApi.java`.

**`ApiClient.java`** — создаёт Retrofit/OkHttp и Gson. В основной клиент
добавляются `AuthInterceptor` и `TokenAuthenticator`; для обновления токена
используется отдельный клиент `refreshApi` без authenticator, чтобы не было
рекурсии. Базовый URL берётся из `BuildConfig.API_BASE_URL` (в debug —
`http://10.0.2.2:8080/api/`). Файл:
`android-client/app/src/main/java/com/office/supplies/android/net/ApiClient.java`.

**`AuthInterceptor.java`** — перед каждым запросом добавляет
`Authorization: Bearer <accessToken>` и `X-Correlation-Id`. Файл:
`android-client/app/src/main/java/com/office/supplies/android/net/AuthInterceptor.java`.

**`TokenAuthenticator.java`** — при ответе `401` под блокировкой проверяет
refresh-токен, один раз вызывает `POST /api/auth/refresh` через отдельный
`refreshApi`, сохраняет новую пару токенов и повторяет исходный запрос. Если
refresh не удался — очищает сессию. Файл:
`android-client/app/src/main/java/com/office/supplies/android/net/TokenAuthenticator.java`.

**`SessionManager.java`** и **`SecureTokenStorage.java`** — управление
сессией. Access JWT хранится только в памяти, refresh-токен — в зашифрованном
виде (AES/GCM, ключ в Android Keystore). Файлы:
`android-client/app/src/main/java/com/office/supplies/android/security/SessionManager.java`,
`android-client/app/src/main/java/com/office/supplies/android/security/SecureTokenStorage.java`.

**`ApiRunner.java`** — выполняет сетевые вызовы в фоновом пуле потоков и
возвращает результат в главный поток; разбирает `ProblemDetail` сервера в
понятное сообщение об ошибке. Файл:
`android-client/app/src/main/java/com/office/supplies/android/net/ApiRunner.java`.

**`LoginActivity.java`** — экран входа: `login`, затем `me`, сохранение
сессии и переход на смену пароля, если `mustChangePassword`. **`BaseActivity`**
проверяет сессию и роль. Файлы:
`android-client/app/src/main/java/com/office/supplies/android/ui/LoginActivity.java`,
`android-client/app/src/main/java/com/office/supplies/android/ui/BaseActivity.java`.

Основные экраны, которые используют мобильные endpoints:

- `RequestListActivity.java` — список с серверной пагинацией, поиском,
  фильтрами, мультивыбором, массовыми операциями, CSV-экспортом и импортом;
- `RequestDetailActivity.java` — карточка `/full`, теги, заметки, архив,
  восстановление, окончательное удаление;
- `RequestFormActivity.java` — создание/редактирование заявки, позиции, теги;
- `AnalyticsActivity.java` — `statistics/overview` и `statistics/total-buckets`;
- `UsersActivity.java` — список пользователей, роль, включение/отключение,
  сброс пароля;
- `AuditActivity.java` — журнал аудита.

## 2. Серверная граница КР №4: безопасность, роли и аудит

**`SecurityConfiguration.java`** в КР №4 расширена правилами:

- `/api/users/**`, `/api/audit/**`, `/api/admin/**` — только `ADMIN`;
- `DELETE /api/requests/*/final` — только `ADMIN`;
- `GET /api/export/**` — `EDITOR` или `ADMIN`;
- `GET /api/employees/**`, `/api/requests/**`, `/api/statistics/**` —
  `VIEWER`, `EDITOR`, `ADMIN`;
- остальные `/api/requests/**` и `/api/employees/**` — `EDITOR`, `ADMIN`;
- `/api/auth/me` и `/api/auth/change-password` — любой аутентифицированный.

**`JwtAuthenticationFilter.java`** проверяет JWT и, если
`mustChangePassword = true`, блокирует всё, кроме смены пароля, `me`,
`logout`, `refresh`. **`SecurityUtils.java`** достаёт из `SecurityContext`
логин и роль текущего пользователя — это нужно для аудита и проверки автора
заметки. Файл:
`src/main/java/com/office/supplies/web/mobile/SecurityUtils.java`.

**`AuthController.java`** при успешном `POST /api/auth/login` пишет в аудит
событие `LOGIN` с типом клиента (`NATIVE` для Android). **`AuthService.java`**
учитывает `enabled`, блокировку после неудачных попыток, BCrypt, ротацию
refresh-сессий, смену пароля. **`AuthAccountRepository.java`** читает
`app_users` и `auth_sessions` через Hibernate. Файлы:
`src/main/java/com/office/supplies/web/auth/AuthController.java`, `src/main/java/com/office/supplies/web/auth/AuthService.java`,
`src/main/java/com/office/supplies/web/auth/AuthAccountRepository.java`,
`src/main/java/com/office/supplies/repository/hibernate/entity/HibernateAppUserEntity.java`,
`src/main/java/com/office/supplies/repository/hibernate/entity/HibernateAuthSessionEntity.java`.

**`AuditTrailFilter.java`** стоит после JWT-фильтра. Для успешных
(`status < 400`) изменяющих запросов `POST/PUT/PATCH/DELETE` к `/api/**` он
пишет событие в `audit_events`. Логин/refresh/logout исключены, потому что
логин логируется явно в `AuthController`. Файл:
`src/main/java/com/office/supplies/web/mobile/AuditTrailFilter.java`.

**`AuditService.java`** — запись и чтение журнала аудита через `JdbcTemplate`.
Ошибка записи аудита не ломает основной запрос: она логируется и
проглатывается. Файл:
`src/main/java/com/office/supplies/web/mobile/AuditService.java`.

## 3. Мобильные DTO

**`MobileDtos.java`** — контейнер с вложенными records для мобильного API:

- `PageResponse<T>` — `content`, `page`, `size`, `totalElements`, `totalPages`;
- `RequestListItem` — строка списка заявок с суммой, числом позиций и
  `archived`;
- `RequestDetails` — `RequestResponse` из КР №3 + `archived`, `tags`,
  `noteCount`;
- `TagRequest`, `NoteRequest`, `NoteResponse`;
- `BulkIdsRequest`, `BulkStatusRequest`, `BulkTagRequest`, `BulkError`,
  `BulkResult`;
- `ImportRowError`, `ImportPreviewRow`, `ImportValidation`, `ImportResult`;
- `StatsOverview`, `TotalBucket`;
- `AuditEventResponse`;
- `UserResponse`, `UserUpdateRequest`, `ResetPasswordResponse`.

Файл: `src/main/java/com/office/supplies/web/mobile/MobileDtos.java`.
Jackson сериализует эти records в JSON на сервере, Gson разбирает их в
`ApiModels` на Android.

## 4. Пайплайн A: список заявок с пагинацией (`GET /api/requests/page`)

1. Android `RequestListActivity` собирает параметры (поиск, статус,
   сотрудник, даты, сумма, архив, тег, сортировка, `page`, `size`) и вызывает
   `OfficeSuppliesApi.requestPage(query)`. Запрос проходит через
   `AuthInterceptor` → серверные `JwtAuthenticationFilter` и
   `SecurityConfiguration` → проверка роли.
2. **`MobileRequestRestController.page(...)`** принимает параметры. Это
   HTTP-граница мобильных заявок. Файл:
   `src/main/java/com/office/supplies/web/mobile/MobileRequestRestController.java`.
   Для `page`/`size` стоят ограничения `@Min(0)`, `@Min(1)`, `@Max(100)`.
3. Контроллер вызывает **`RequestExtrasRepository.findPage(...)`**. Это
   `@Repository` с `JdbcTemplate`, который отвечает за расширенные данные
   КР №4. Файл:
   `src/main/java/com/office/supplies/web/mobile/RequestExtrasRepository.java`.
4. **`RequestFilterSql.build(...)`** собирает условия `WHERE` и `HAVING` с
   параметрами `?`. Это защищает от SQL-инъекций: значения не склеиваются в
   строку, сортировка выбирается по белому списку в `orderBy(...)`. Тот же
   построитель фильтров используется CSV-экспортом, чтобы поиск в списке и в
   CSV совпадал. Файл:
   `src/main/java/com/office/supplies/web/mobile/RequestFilterSql.java`.
5. `RequestExtrasRepository` сначала выполняет `count(*)` по сгруппированному
   запросу, затем страничный `SELECT ... LIMIT ? OFFSET ?`, присоединяя
   `employees` и `supply_items` и суммируя `quantity * unit_price`. Строки
   `ResultSet` превращаются в `MobileDtos.RequestListItem`.
6. **`PageResponse.of(...)`** добавляет `totalPages` и возвращает
   `MobileDtos.PageResponse<RequestListItem>`. Jackson отдаёт JSON, Android
   `ApiModels.PageResponse<RequestListItem>` показывает список и подгружает
   следующую страницу при прокрутке.

## 5. Пайплайн B: карточка заявки (`GET /api/requests/{id}/full`)

1. Android `RequestDetailActivity` или `RequestFormActivity` вызывает
   `api.requestDetails(id)`.
2. **`MobileRequestRestController.full(id)`** вызывает
   **`RequestExtrasService.details(id)`**. `RequestExtrasService` — сервис
   мобильных сценариев КР №4; он не дублирует бизнес-правила, а
   комбинирует `RequestService` и `RequestExtrasRepository`. Файл:
   `src/main/java/com/office/supplies/web/mobile/RequestExtrasService.java`.
3. Основные данные заявки берутся старым путём КР №3:
   `RequestService.get(id)` → `SupplyRequestRepository.findById(id)` →
   `HibernateSupplyRequestRepository.findById` (HQL с `join fetch` сотрудника
   и позиций) → `HibernateModelMapper` → доменная `SupplyRequest`. Если заявки
   нет — `EntityNotFoundException`, который станет `404`.
4. **`ApiMapper.toResponse(SupplyRequest)`** превращает доменную заявку в
   `RequestResponse` — тот же DTO, что и в КР №3, со всеми позициями,
   `editable`/`deletable`, `allowedTransitions`, `total`.
5. Дополнительные данные КР №4 читаются через
   **`RequestExtrasRepository`**:
   - `findArchived(id)` — `SELECT archived FROM supply_requests WHERE id = ?`;
   - `findTags(id)` — `SELECT tag FROM request_tags WHERE request_id = ?`;
   - `countNotes(id)` — `SELECT count(*) FROM request_notes WHERE request_id = ?`.
6. Сервис собирает **`MobileDtos.RequestDetails(request, archived, tags, noteCount)`**.
   Jackson отдаёт JSON, Android получает `ApiModels.RequestDetails` и
   показывает карточку, теги и число заметок.

Здесь видно разделение: сама заявка и позиции читаются через Hibernate, а
новые поля и таблицы КР №4 (`archived`, теги, заметки) — через `JdbcTemplate`.
`archived` нет в `HibernateSupplyRequestEntity`, поэтому им управляет
`RequestExtrasRepository`, а не Hibernate-репозиторий.

## 6. Пайплайн C: архив, теги, заметки и массовые операции

Все эти HTTP-запросы принимает `MobileRequestRestController`, а бизнес-логику
выполняет `RequestExtrasService`. Сначала сервис проверяет, что заявка
существует (`RequestService.get` → `404`), затем применяет правила, а в конце
вызывает `RequestExtrasRepository`.

**Архив и восстановление.** `POST /api/requests/{id}/archive` и
`POST /api/requests/{id}/restore` вызывают
`RequestExtrasService.setArchived(id, true/false)`. Сервис читает текущее
значение `archived`; повторный архив или восстановление неархивной заявки —
`BusinessException` (`422`). Затем `RequestExtrasRepository.setArchived`
выполняет `UPDATE supply_requests SET archived = ? ...`.

**Окончательное удаление.** `DELETE /api/requests/{id}/final` доступен
только `ADMIN` по правилам `SecurityConfiguration`. `RequestExtrasService`
проверяет, что заявка существует и что она архивная; иначе `422`. После этого
он вызывает обычный `SupplyRequestRepository.delete(id)` (Hibernate
`session.remove`), а позиции, теги и заметки удаляются каскадом на уровне БД.

**Теги.** `GET/POST/DELETE /api/requests/{id}/tags` работают через
`RequestExtrasService` и `RequestExtrasRepository`:

- `normalizeTag(...)` проверяет, что тег не пустой, не длиннее 50 символов и
  состоит из букв, цифр, пробела, дефиса и подчёркивания;
- `addTag` делает `INSERT INTO request_tags (request_id, tag) VALUES (?, ?)
  ON CONFLICT DO NOTHING` — повторное добавление безопасно;
- `removeTag` удаляет `WHERE request_id = ? AND lower(tag) = lower(?)`;
- после изменения сервис возвращает свежий список тегов из `findTags`.

**Заметки.** `GET/POST/PUT/DELETE /api/requests/{id}/notes`:

- `addNote` берёт автора из `SecurityUtils.currentActor()`, проверяет текст
  (не пустой, до 2000 символов) и вставляет запись в `request_notes` через
  `JdbcTemplate` с `GeneratedKeyHolder` (чтобы получить новый `id`);
- `findNotes` сортирует закреплённые первыми, затем по дате создания и ID;
- `updateNote`/`deleteNote` сначала находят заметку через `findNote` и
  проверяют, что текущий пользователь — её автор или `ADMIN`; иначе
  `BusinessException` (`422`);
- `NoteResponse` возвращается как DTO, Jackson сериализует его в JSON.

**Массовые операции.** `POST /api/requests/bulk/archive`,
`POST /api/requests/bulk/restore`, `PATCH /api/requests/bulk/status`,
`POST /api/requests/bulk/tags/add`, `POST /api/requests/bulk/tags/remove`:

- `normalizeIds(...)` проверяет, что список не пустой, не больше 200 ID, все
  ID положительные, и убирает дубликаты;
- `bulk(...)` идёт по ID в цикле: ошибка одной записи не откатывает остальные,
  она попадает в `BulkResult.errors`; успешные считаются в `success`;
- смена статуса вызывает `RequestService.changeStatus(...)`, чтобы не
  дублировать правила переходов; архив/теги идут через методы
  `RequestExtrasService`/`RequestExtrasRepository`;
- ответ — `MobileDtos.BulkResult(success, failed, errors)`.

## 7. Пайплайн D: CSV-экспорт, проверка и импорт

**`RequestCsvService.java`** — сервис CSV-сценариев. Файл:
`src/main/java/com/office/supplies/web/mobile/RequestCsvService.java`.

**Экспорт** `GET /api/requests/export.csv`:

1. `MobileRequestRestController.exportCsv(...)` принимает те же фильтры, что
   и список.
2. `RequestCsvService.exportCsv(...)` вызывает
   `RequestExtrasRepository.findCsvRows(...)`, который использует общий
   `RequestFilterSql.build(...)` и читает строки `supply_requests` +
   `employees` + `supply_items` + `request_tags`.
3. Сервис формирует CSV с заголовком
   `requestId,requestDate,employeeEmail,comment,status,archived,tags,itemName,itemCategory,itemQuantity,itemUnit,itemUnitPrice`,
   добавляет UTF-8 BOM (`\uFEFF`), экранирует значения и возвращает `byte[]`.
4. Контроллер отдаёт `text/csv;charset=UTF-8` с
   `Content-Disposition: attachment; filename="requests.csv"`. Android
   `RequestListActivity` сохраняет файл через SAF.

**Проверка** `POST /api/requests/import/validate` (multipart, часть `file`):

1. `MobileRequestRestController.readCsv(file)` проверяет, что файл выбран,
   не пустой и не больше 5 МБ.
2. `RequestCsvService.validateCsv(bytes)` вызывает `parseAndValidate(...)`:
   снимает BOM, разбирает CSV с кавычками, читает заголовок, проверяет каждую
   строку: дата `YYYY-MM-DD`, email сотрудника и его активность, комментарий
   до 1000 символов, название/категорию/единицу, количество > 0, цену ≥ 0,
   теги; строки с одинаковым `requestId` должны иметь одного сотрудника, дату
   и комментарий, а названия позиций внутри заявки не должны повторяться.
3. Возвращается `MobileDtos.ImportValidation(totalRows, validRows, invalidRows,
   errors, preview)` — предпросмотр первых 20 строк и список ошибок с номером строки.
   База данных при этом не изменяется.

**Импорт** `POST /api/requests/import`:

1. `RequestCsvService.importCsv(bytes)` снова разбирает и валидирует файл.
2. Если есть хотя бы одна ошибочная строка — `ValidationException` (`400`),
   импорт не начинается.
3. Иначе строки группируются по `requestId` в `RequestInput`, где позиции —
   это уже знакомые `SupplyItemInput`.
4. Для каждой группы вызывается **`RequestService.create(input)`** — тот же
   путь КР №3: проверки, `SupplyItem`, `SupplyRequest`, Hibernate-репозиторий,
   `HibernateModelMapper`. Затем через `RequestExtrasRepository.addTag(...)`
   добавляются теги.
5. Ошибка по одной группе попадает в `ImportResult.errors`, остальные группы
   продолжают импортироваться. Ответ — `MobileDtos.ImportResult(imported,
   failed, errors)`.

## 8. Пайплайн E: аналитика, пользователи и журнал аудита

**Аналитика.** `MobileStatisticsController.java`:

- `GET /api/statistics/overview` → `RequestExtrasRepository.overview()` —
  SQL считает всего/активные/архивные заявки, заявки с комментарием, общую
  сумму и среднюю сумму; результат — `MobileDtos.StatsOverview`;
- `GET /api/statistics/total-buckets` → `RequestExtrasRepository.totalBuckets()`
  — раскладывает заявки по диапазонам итоговой суммы («До 1 000»,
  «1 000 – 5 000», «5 000 – 20 000», «Свыше 20 000») и возвращает
  `List<MobileDtos.TotalBucket>`.

`MobileStatisticsController` использует тот же `RequestExtrasRepository` с
`JdbcTemplate` и отдаёт records Jackson'у. Файл:
`src/main/java/com/office/supplies/web/mobile/MobileStatisticsController.java`.

**Пользователи.** `UserAdminController.java` доступен только `ADMIN`:

- `GET /api/users?query=...` — список пользователей с поиском по логину;
- `PUT /api/users/{id}` — смена роли и/или `enabled`;
- `PATCH /api/users/{id}/enabled` — включить/отключить;
- `POST /api/users/{id}/reset-password` — сгенерировать временный пароль.

Работу делает **`UserAdminService.java`** через `JdbcTemplate` и
`PasswordEncoder` (BCrypt). Он не даёт отключить собственную учётную запись и
не даёт оставить систему без активного `ADMIN`, при отключении отзывает
`auth_sessions`, при сбросе пароля генерирует 16-символьный временный пароль,
сохраняет его BCrypt-хэш, ставит `must_change_password = TRUE`, включает
аккаунт, сбрасывает блокировку и отзывает сессии. Временный пароль
возвращается один раз в `MobileDtos.ResetPasswordResponse`. Файл:
`src/main/java/com/office/supplies/web/mobile/UserAdminService.java`.

**Аудит.** `AuditRestController.java` (`GET /api/audit`) доступен только
`ADMIN` и принимает `query`, `action`, `page`, `size`. `AuditService.search`
через `JdbcTemplate` ищет по `audit_events` (актор, действие, тип сущности,
детали), сортирует по дате и ID и возвращает
`MobileDtos.PageResponse<AuditEventResponse>`. Записи появляются из
`AuditTrailFilter` (успешные изменяющие запросы) и из
`AuthController.login` (событие `LOGIN`). Файл:
`src/main/java/com/office/supplies/web/mobile/AuditRestController.java`.

## 9. Изменения схемы БД в КР №4

Всё лежит в `src/main/resources/db/schema.sql` и выполняется идемпотентно при
старте через `DatabaseBootstrap`:

- `supply_requests.archived BOOLEAN NOT NULL DEFAULT FALSE` — логический архив;
- `app_users.enabled BOOLEAN NOT NULL DEFAULT TRUE` — включение/отключение
  пользователя;
- `request_tags` — теги заявки, уникальность `(request_id, lower(tag))`;
- `request_notes` — заметки: автор, текст до 2000 символов, `pinned`,
  временные метки;
- `audit_events` — журнал аудита: `actor`, `action`, `entity_type`,
  `entity_id`, `details`, `created_at`.

## Короткая цепочка КР №4 для ответа

```text
Android Activity (RequestListActivity / RequestDetailActivity / RequestFormActivity)
  → ApiRunner / Retrofit OfficeSuppliesApi
  → AuthInterceptor (Bearer + X-Correlation-Id)
  → OkHttp → HTTP JSON
  → SecurityConfiguration / JwtAuthenticationFilter / AuditTrailFilter
  → MobileRequestRestController (или MobileStatisticsController / UserAdminController / AuditRestController)
  → MobileDtos (вход и выход) [+ ApiMapper → RequestResponse]
  → RequestExtrasService / RequestCsvService / UserAdminService / AuditService / RequestService
      ├─ RequestExtrasRepository (JdbcTemplate)
      │    → RequestFilterSql → PostgreSQL: supply_requests, request_tags, request_notes, audit_events
      └─ RequestService → SupplyRequestRepository (интерфейс)
           → HibernateSupplyRequestRepository (CoreConfiguration)
           → HibernateSupplyRequestEntity / HibernateSupplyItemEntity
           → HibernateModelMapper → SupplyRequest
  → MobileDtos → Jackson → JSON → Gson ApiModels → UI Android
```

Главное, что стоит запомнить:

- **КР №3** — это классический REST-пайплайн: DTO → input-модель → сервис →
  доменная модель → интерфейс репозитория → Hibernate Entity → БД → Entity →
  доменная модель → response-DTO → JSON.
- **КР №4** — это надстройка: Android-клиент и мобильные endpoints, где ядро
  заявок по-прежнему идёт через `RequestService` и Hibernate, а новые
  возможности (архив, теги, заметки, пагинация, CSV, аналитика, пользователи,
  аудит) — через `RequestExtrasRepository`/`JdbcTemplate` и общие DTO
  `MobileDtos`. Бизнес-правила КР №3 не дублируются: КР №4 вызывает
  `RequestService`.
