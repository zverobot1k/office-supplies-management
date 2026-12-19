# Пайплайн КР №3–№4: создание (POST) и получение (GET) заявки изнутри

Документ разбирает один и тот же объект — **заявку на офисные материалы** — на
примере двух сценариев:

- `POST /api/requests` — создание заявки;
- `GET /api/requests/{id}` (КР №3), `GET /api/requests/{id}/full` и
  `GET /api/requests/page` (КР №4) — получение заявки и списка.

Показан полный путь: Android-клиент → HTTP/OkHttp → фильтры Spring Security →
контроллер → DTO/Bean Validation → `ApiMapper` → сервис → репозиторий
(Hibernate/JDBC) → PostgreSQL → JSON-ответ. В конце — таблица ошибок и ссылки на
код.

> Общая карта классов и «что для чего» — в
> [KR3-KR4-OVERVIEW.md](./KR3-KR4-OVERVIEW.md).

---

## 1. Участники и уровни

| Уровень | Компоненты | Ответственность |
|---|---|---|
| Клиент | Android `RequestFormActivity`, `RequestDetailActivity`, `RequestListActivity`; `OfficeSuppliesApi` (Retrofit), `OkHttp`, `ApiRunner` | Валидация формы, фоновый вызов, показ ошибок |
| Сеть клиента | `AuthInterceptor`, `TokenAuthenticator` | Добавить Bearer/`X-Correlation-Id`; при `401` один раз обновить токены |
| Безопасность сервера | `JwtAuthenticationFilter`, `SecurityConfiguration` | Проверить JWT, положить `AuthPrincipal` и роль, ограничить endpoint, проверить `mustChangePassword` |
| Аудит | `AuditTrailFilter`, `AuditService` | После успешного изменяющего запроса записать событие в `audit_events` |
| HTTP-граница | `RequestRestController` (КР №3), `MobileRequestRestController` (КР №4) | Принять JSON/параметры, запустить Bean Validation, вызвать маппер/сервис, вернуть `ResponseEntity` |
| DTO и маппинг | `RequestCreateRequest`, `ItemRequest`, `RequestResponse`, `ApiMapper` | Отделить JSON-контракт от домена |
| Бизнес-логика | `RequestController`, `RequestService`, `RequestExtrasService` | Проверить правила, собрать доменную модель, управлять статусами/архивом/тегами/заметками |
| Доступ к данным | `HibernateSupplyRequestRepository` (ядро), `RequestExtrasRepository` (`JdbcTemplate`, расширения КР №4) | SQL/HQL, транзакции, маппинг Entity ↔ домен |
| БД | PostgreSQL (`supply_requests`, `supply_items`, `employees`, `request_tags`, `request_notes`, `audit_events`) | Хранение, ограничения, `DEFAULT`/`BIGSERIAL`/временные метки |
| Ошибки | `GlobalExceptionHandler` | Превратить исключение в `ProblemDetail` RFC 7807 с нужным HTTP-кодом |

---

## 2. Предварительное условие: откуда берётся Bearer-токен

Оба сценария требуют access JWT. Короткая цепочка входа:

1. Android `LoginActivity.submit()` вызывает `POST /api/auth/login` с
   `{"username": "...", "password": "...", "clientType": "NATIVE"}`.
2. `AuthController.login()` → `AuthService.login()`:
   - `AuthAccountRepository.findByUsername()` читает `app_users` через Hibernate;
   - проверяются `enabled`, блокировка после неудачных попыток и BCrypt-хэш;
   - генерируется случайный refresh-токен (32 байта, Base64URL), в
     `auth_sessions` сохраняется только его SHA-256-хэш;
   - `JwtService.issue()` выпускает JWT (HS256) с claims `sub`, `role`,
     `pwd_change`, `iat`, `exp`.
3. `AuthController` пишет событие аудита `LOGIN` с типом клиента (`NATIVE`).
4. Android `SessionManager.saveTokens()`:
   - access JWT — только в поле памяти;
   - refresh-токен — через `SecureTokenStorage.save()`: AES/GCM-шифрование ключом
     из `AndroidKeyStore`, в `SharedPreferences` пишутся только Base64 IV и
     шифротекст.
5. Каждый следующий запрос проходит через `AuthInterceptor`:
   добавляет `Authorization: Bearer <accessToken>` и `X-Correlation-Id`.
6. Если сервер ответил `401`, `TokenAuthenticator`:
   - под `synchronized` проверяет, не обновил ли токен другой поток;
   - вызывает отдельный `refreshApi.refresh(refreshToken)` (без authenticator,
     чтобы не было рекурсии);
   - сохраняет новую пару токенов и один раз повторяет исходный запрос;
   - при неуспехе очищает сессию и возвращает пользователя на экран входа.

Дополнительно: пока `must_change_password = true`, JWT содержит `pwd_change=true`,
и `JwtAuthenticationFilter` пропускает только `/api/auth/change-password`,
`/api/auth/me`, `/api/auth/logout`, `/api/auth/refresh`; остальные запросы
получают `403`.

---

## 3. Сценарий POST: создание заявки

### 3.1. Пример запроса

```http
POST /api/requests HTTP/1.1
Host: localhost:8080
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
Content-Type: application/json
X-Correlation-Id: 5f0c...

{
  "employeeId": 1,
  "requestDate": "2026-12-19",
  "comment": "Плановое пополнение канцелярии",
  "items": [
    {
      "name": "Бумага А4, 500 листов",
      "category": "Бумага",
      "quantity": 10,
      "unit": "пачка",
      "unitPrice": 299.90
    },
    {
      "name": "Ручка синяя",
      "category": "Канцелярия",
      "quantity": 20,
      "unit": "шт",
      "unitPrice": 45.50
    }
  ]
}
```

Ожидаемый ответ — `201 Created`, заголовок `Location: /api/requests/{id}` и
JSON:

```json
{
  "id": 15,
  "employeeId": 1,
  "employeeName": "Иванов Иван Иванович",
  "employeeDepartment": "Администрация",
  "requestDate": "2026-12-19",
  "status": "NEW",
  "statusName": "Новая",
  "comment": "Плановое пополнение канцелярии",
  "createdAt": "2026-12-19T16:40:12.123",
  "updatedAt": "2026-12-19T16:40:12.123",
  "total": 3909.00,
  "itemCount": 2,
  "editable": true,
  "deletable": true,
  "allowedTransitions": ["APPROVED", "REJECTED", "CANCELLED"],
  "items": [
    {
      "id": 41,
      "requestId": 15,
      "name": "Бумага А4, 500 листов",
      "category": "Бумага",
      "quantity": 10,
      "unit": "пачка",
      "unitPrice": 299.90,
      "lineTotal": 2999.00,
      "createdAt": "2026-12-19T16:40:12.123"
    },
    {
      "id": 42,
      "requestId": 15,
      "name": "Ручка синяя",
      "category": "Канцелярия",
      "quantity": 20,
      "unit": "шт",
      "unitPrice": 45.50,
      "lineTotal": 910.00,
      "createdAt": "2026-12-19T16:40:12.123"
    }
  ]
}
```

`total` = `10 × 299.90 + 20 × 45.50 = 3909.00`. Поля со значением `null`
могут отсутствовать в JSON: в `application.properties` включено
`spring.jackson.default-property-inclusion=non_null`.

### 3.2. Пошаговый пайплайн

#### Шаг 1. Android: форма и клиентская валидация

Файл: `android-client/app/src/main/java/com/office/supplies/android/ui/RequestFormActivity.java`,
метод `save()`.

1. Проверяется, что форма не в процессе загрузки/сохранения и заявка
   редактируема.
2. Проверяются выбранный сотрудник (для создания — активный), дата
   `YYYY-MM-DD`, длина комментария ≤ 1000, теги, 1–100 позиций.
3. Для каждой позиции проверяются:
   - наименование 1–200 символов, категория 1–100, единица 1–20;
   - уникальность наименований без учёта регистра;
   - количество — целое от 1 до 100 000;
   - цена — от `0.00` до `9 999 999.99`, не более 2 знаков после запятой.
4. Собирается `ApiModels.RequestCreateRequest(employeeId, date, comment, items)`.
5. Вызов уходит в `ApiRunner.task(...)`: задача выполняется в
   `ExecutorService`, то есть **не в UI-потоке**.
6. Фоновый код вызывает `ApiRunner.execute(api.createRequest(request))`.

#### Шаг 2. Retrofit/OkHttp: HTTP-запрос

1. `OfficeSuppliesApi.createRequest(@Body RequestCreateRequest)` — это
   `@POST("requests") Call<RequestResponse>`; base URL берётся из
   `BuildConfig.API_BASE_URL` (`http://10.0.2.2:8080/api/` в debug).
2. `AuthInterceptor` добавляет `Authorization: Bearer <access>` и
   `X-Correlation-Id`.
3. Gson сериализует DTO в JSON.
4. `ApiRunner.execute()` вызывает `call.execute()` синхронно **в фоновом
   потоке**, получает `Response<RequestResponse>`.
5. Если пришёл `401`, срабатывает `TokenAuthenticator` (см. раздел 2); при
   успешном refresh запрос повторяется один раз.

#### Шаг 3. Сервер: фильтры Spring Security

Запрос попадает во встроенный Tomcat и проходит цепочку фильтров
(`SecurityConfiguration`):

1. `JwtAuthenticationFilter` (перед `UsernamePasswordAuthenticationFilter`):
   - читает `Authorization: Bearer ...`;
   - `JwtService.parse()` проверяет подпись HS256 и срок действия;
   - при успехе создаёт `AuthPrincipal(username, role, mustChangePassword)` и
     `UsernamePasswordAuthenticationToken` с authority `ROLE_<role>`;
   - кладёт аутентификацию в `SecurityContext`;
   - если `mustChangePassword = true` и путь не входит в разрешённые
     (`change-password`, `me`, `logout`, `refresh`) → `403`.
2. `AuditTrailFilter` (после `JwtAuthenticationFilter`):
   - определяет, что метод `POST` изменяющий и путь начинается с `/api/`;
   - **пропускает запрос дальше** через `filterChain.doFilter(...)`;
   - в `finally` при статусе ответа `< 400` вызывает
     `AuditService.record(actor, "POST", "requests", null, "POST /api/requests -> 201")`.
     Ошибка записи аудита только логируется и не ломает ответ.
3. Авторизация `SecurityConfiguration`:
   - `POST /api/requests` попадает под правило
     `.requestMatchers("/api/employees/**", "/api/requests/**").hasAnyRole("EDITOR", "ADMIN")`;
   - `VIEWER` получает `403` ещё до контроллера.

#### Шаг 4. Spring MVC: контроллер и Bean Validation

1. `DispatcherServlet` находит `RequestRestController.create(...)` по
   `@PostMapping` + `@RequestMapping("/api/requests")`.
2. Jackson читает тело в `RequestCreateRequest` — record с полями
   `employeeId`, `requestDate`, `comment`, `items`.
3. `@Valid` запускает Bean Validation **до входа в тело метода**:
   - `employeeId`: `@NotNull`, `@Positive`;
   - `comment`: `@Size(max = 1000)`;
   - `items`: `@NotEmpty`, `@Size(max = 100)`, `@Valid` для вложенных
     `ItemRequest`;
   - у `ItemRequest`: `@NotBlank`, `@Size`, `@Min(1)`, `@Max(100000)`,
     `@DecimalMin("0.00")`, `@Digits(integer = 7, fraction = 2)`.
4. Если валидация не прошла, метод контроллера не вызывается;
   `MethodArgumentNotValidException` обрабатывает
   `GlobalExceptionHandler.handleBeanValidation` → `400 Bad Request` с
   `ProblemDetail` и картой `errors` по полям.
5. Если JSON синтаксически неверен или дата не парсится —
   `HttpMessageNotReadableException` → `400`.

Метод контроллера (`web/RequestRestController.java`):

```java
@PostMapping
public ResponseEntity<RequestResponse> create(@Valid @RequestBody RequestCreateRequest request) {
    SupplyRequest created = requestController.create(ApiMapper.toInput(request));
    return ResponseEntity
            .created(URI.create("/api/requests/" + created.id()))
            .body(ApiMapper.toResponse(created));
}
```

#### Шаг 5. Маппинг DTO → домен и вызов сервиса

1. `ApiMapper.toInput(RequestCreateRequest)` превращает DTO в
   `RequestInput(employeeId, requestDate, comment, List<SupplyItemInput>)`.
   `ItemRequest → SupplyItemInput` выполняется тем же маппером.
2. `RequestController.create(input)` — общий фасад для REST/JavaFX/консоли —
   делегирует в `RequestService.create(input)`.

#### Шаг 6. Бизнес-логика `RequestService.create()`

Файл: `src/main/java/com/office/supplies/service/RequestService.java`.

1. `employeeRepository.findById(employeeId)`:
   - используется Hibernate-репозиторий `HibernateEmployeeRepository`
     (`session.find(HibernateEmployeeEntity.class, id)`);
   - сотрудник не найден → `EntityNotFoundException` → `404`;
   - сотрудник неактивен → `BusinessException` → `422`.
2. Проверка позиций:
   - пустой список → `ValidationException` → `400`;
   - больше 100 позиций → `ValidationException` → `400` (дублирующая защита
     после DTO).
3. Дата: если `requestDate == null`, подставляется `LocalDate.now()`.
4. Комментарий нормализуется `Validators.optionalText(comment, "Комментарий", 1000)`:
   пустая строка превращается в `null`, слишком длинная — ошибка.
5. Каждая позиция проходит `buildItem(0, itemInput)` →
   `Validators.requireText/requireIntInRange/requireMoney`; проверяются
   диапазоны и точность денег.
6. Проверка уникальности названий позиций без учёта регистра через
   `Validators.key(name)` и `HashSet`; дубль → `BusinessException` → `422`.
7. Создаётся доменная модель:

```java
new SupplyRequest(
    0,                       // id ещё не присвоен
    employee.id(),
    employee.fullName(),
    employee.department(),
    requestDate,
    RequestStatus.NEW,
    comment,
    null, null,              // createdAt/updatedAt получит БД
    items
)
```

8. Вызывается `requestRepository.create(request)`.

#### Шаг 7. Hibernate-репозиторий и транзакция

Файл:
`src/main/java/com/office/supplies/repository/hibernate/HibernateSupplyRequestRepository.java`.

1. `HibernateRepositorySupport.write("сохранении заявки", action)`:
   - открывает `Session` из `SessionFactory`;
   - вызывает `session.beginTransaction()`;
   - выполняет лямбду;
   - при успехе `commit()`, при `RuntimeException` — `rollback()` и
     оборачивание в `DataAccessException`.
2. Внутри транзакции:
   - `session.find(HibernateEmployeeEntity.class, request.employeeId())` —
     повторная проверка существования сотрудника на границе БД;
   - создаётся `HibernateSupplyRequestEntity(employee, requestDate, NEW, comment)`;
   - для каждой позиции `entity.addItem(toEntity(item))` создаёт
     `HibernateSupplyItemEntity` и выставляет обратную ссылку `item.setRequest(entity)`;
   - `session.persist(entity)` — каскад `CascadeType.ALL` вставляет заявку и все
     позиции;
   - `session.flush()` — Hibernate выполняет `INSERT` в `supply_requests` и
     `supply_items`, получает сгенерированные `BIGSERIAL`-идентификаторы;
   - `session.refresh(entity)` и `entity.getItems().forEach(session::refresh)` —
     читаются значения БД, включая `created_at`/`updated_at` (в сущности они
     `insertable = false, updatable = false`) и `archived` (по умолчанию `false`
     в БД);
   - `HibernateModelMapper.toModel(entity)` превращает Entity обратно в
     доменный `SupplyRequest` с уже присвоенными `id`, `createdAt`, `updatedAt`.
3. При ошибке SQL/Hibernate транзакция откатывается: заявка и позиции не
   сохраняются частично. `DataAccessException` обрабатывается
   `GlobalExceptionHandler` как `500` без раскрытия SQL-деталей.

Схематично SQL, который генерирует Hibernate:

```sql
INSERT INTO supply_requests (employee_id, request_date, status, comment)
VALUES (?, ?, 'NEW', ?);

INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
VALUES (?, ?, ?, ?, ?, ?);
```

`archived`, `created_at`, `updated_at` заполняются значениями по умолчанию БД.

#### Шаг 8. Формирование ответа

1. `RequestService` возвращает созданный `SupplyRequest`.
2. `ApiMapper.toResponse(created)` строит `RequestResponse`:
   - `employeeName`/`employeeDepartment` уже есть в доменной модели;
   - `statusName = status.displayName()`;
   - `total = SupplyRequest.total()` — сумма `SupplyItem.lineTotal()`, округление
     до 2 знаков `HALF_UP`;
   - `itemCount = items.size()`;
   - `editable = status.isEditable()` (`NEW → true`);
   - `deletable = status.isDeletable()` (`NEW/REJECTED/CANCELLED → true`);
   - `allowedTransitions = List.copyOf(status.allowedTransitions())`;
   - каждая позиция → `ItemResponse` с `lineTotal`.
3. `ResponseEntity.created(URI.create("/api/requests/" + id))` выставляет
   `201 Created` и заголовок `Location`.
4. Jackson сериализует response record в JSON (даты — ISO-строки, `null`-поля
   опускаются).
5. `AuditTrailFilter` в `finally` записывает событие аудита через
   `AuditService` (`JdbcTemplate` → `INSERT INTO audit_events`).

#### Шаг 9. Возврат на Android

1. `ApiRunner` получает `RequestResponse` в фоновом потоке и через
   `Handler(Looper.getMainLooper())` вызывает `Callback.onSuccess`.
2. При создании из Android-формы `RequestFormActivity` дополнительно:
   - для каждого тега вызывает `POST /api/requests/{id}/tags` (отдельный
     HTTP-запрос);
   - если пользователь выбрал статус, отличный от `NEW`, вызывает
     `PATCH /api/requests/{id}/status`.
3. После успеха показывается toast «Заявка создана», экран закрывается и
   список обновляется.
4. Если любой запрос вернул ошибку, `ApiRunner.parseError()` разбирает
   `ProblemDetail` (`detail`, `errors`) и отдаёт текст в `onError`; ошибки
   `401/403` обрабатываются глобально (refresh/истечение сессии).

> Важно: создание заявки и последующие добавление тегов/смена статуса — это
> **разные HTTP-запросы**, а не одна серверная транзакция. Если заявка уже
> создана, а добавление тега не удалось, заявка останется в БД без этого тега.

### 3.3. Последовательность POST (Mermaid)

```mermaid
sequenceDiagram
    autonumber
    participant UI as RequestFormActivity
    participant Net as Retrofit/OkHttp + ApiRunner
    participant Sec as Spring Security Filters
    participant Ctl as RequestRestController
    participant Map as ApiMapper
    participant Svc as RequestService
    participant Repo as HibernateSupplyRequestRepository
    participant DB as PostgreSQL
    participant Audit as AuditTrailFilter / AuditService

    UI->>UI: клиентская валидация формы
    UI->>Net: ApiRunner.task → api.createRequest(dto)
    Net->>Net: AuthInterceptor: Bearer + X-Correlation-Id
    Net->>Sec: POST /api/requests + JSON
    Sec->>Sec: JwtAuthenticationFilter: проверить JWT, роль EDITOR/ADMIN
    Sec->>Ctl: пропустить запрос (AuditTrailFilter обернул chain)
    Ctl->>Ctl: Jackson → RequestCreateRequest, @Valid Bean Validation
    alt Ошибка валидации DTO
        Ctl-->>Net: 400 ProblemDetail (errors)
    else DTO корректна
        Ctl->>Map: toInput(request)
        Map-->>Ctl: RequestInput
        Ctl->>Svc: create(RequestInput)
        Svc->>Repo: employeeRepository.findById(employeeId)
        Repo->>DB: SELECT employee
        DB-->>Repo: employee / empty
        alt сотрудник не найден / неактивен / дубль позиции
            Svc-->>Ctl: EntityNotFoundException / BusinessException
            Ctl-->>Net: 404 / 422 ProblemDetail
        else бизнес-проверки пройдены
            Svc->>Svc: дата по умолчанию, проверка позиций, NEW
            Svc->>Repo: create(SupplyRequest)
            Repo->>DB: BEGIN; INSERT supply_requests; INSERT supply_items; COMMIT
            DB-->>Repo: id, created_at, updated_at
            Repo-->>Svc: SupplyRequest (id присвоен)
            Svc-->>Ctl: SupplyRequest
            Ctl->>Map: toResponse(created)
            Map-->>Ctl: RequestResponse
            Ctl-->>Net: 201 Created + Location + JSON
        end
    end
    Sec->>Audit: finally: status < 400 → INSERT audit_events
    Net-->>UI: Handler(main): onSuccess(RequestResponse)
    UI->>UI: (опционально) POST /tags, PATCH /status
```

### 3.4. Ошибки POST

| Ситуация | Где ловится | HTTP | `ProblemDetail.title` / деталь |
|---|---|---|---|
| Нет/просрочен JWT, неверная подпись | `JwtAuthenticationFilter` / `SecurityConfiguration` | `401` | `Authentication failed` / entry point без тела |
| `VIEWER` пытается создать | `SecurityConfiguration` | `403` | Доступ запрещён |
| `must_change_password=true` | `JwtAuthenticationFilter` | `403` | Сначала сменить пароль |
| Нет `employeeId`, пустые `items`, отрицательная цена, >100 позиций | Bean Validation | `400` | `Ошибка валидации` + `errors` |
| Битый JSON/неверный формат даты | Jackson / `HttpMessageNotReadableException` | `400` | `Некорректный JSON` |
| Сотрудник не найден | `RequestService.create` → `EntityNotFoundException` | `404` | `Объект не найден` |
| Сотрудник неактивен | `RequestService.create` → `BusinessException` | `422` | `Нарушение бизнес-правила` |
| Дубликат названия позиции (без учёта регистра) | `RequestService.create` → `BusinessException` | `422` | `Нарушение бизнес-правила` |
| Ошибка БД/Hibernate | `DataAccessException` | `500` | `Ошибка базы данных` (без SQL-деталей) |

---

## 4. Сценарий GET: получение заявки

В проекте есть три разных GET-сценария, их важно не путать:

| Endpoint | Работа | Что возвращает |
|---|---|---|
| `GET /api/requests` | КР №3 | `List<RequestSummaryResponse>` — список без пагинации |
| `GET /api/requests/{id}` | КР №3 | `RequestResponse` — заявка + позиции + `editable`/`deletable`/`allowedTransitions` |
| `GET /api/requests/{id}/full` | КР №4 | `RequestDetails`: `request` (`RequestResponse`) + `archived` + `tags` + `noteCount` |
| `GET /api/requests/page` | КР №4 | `PageResponse<RequestListItem>` — страница списка с фильтрами |

Android использует `/api/requests/page` для списка и `/api/requests/{id}/full`
для карточки/формы редактирования. Рассмотрим `/full` максимально подробно, а
затем `/page`.

### 4.1. Пример GET `/full`

```http
GET /api/requests/15/full HTTP/1.1
Host: localhost:8080
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
X-Correlation-Id: 8b1d...
```

Ответ `200 OK`:

```json
{
  "request": {
    "id": 15,
    "employeeId": 1,
    "employeeName": "Иванов Иван Иванович",
    "employeeDepartment": "Администрация",
    "requestDate": "2026-12-19",
    "status": "NEW",
    "statusName": "Новая",
    "comment": "Плановое пополнение канцелярии",
    "createdAt": "2026-12-19T16:40:12.123",
    "updatedAt": "2026-12-19T16:40:12.123",
    "total": 3909.00,
    "itemCount": 2,
    "editable": true,
    "deletable": true,
    "allowedTransitions": ["APPROVED", "REJECTED", "CANCELLED"],
    "items": [
      {
        "id": 41,
        "requestId": 15,
        "name": "Бумага А4, 500 листов",
        "category": "Бумага",
        "quantity": 10,
        "unit": "пачка",
        "unitPrice": 299.90,
        "lineTotal": 2999.00,
        "createdAt": "2026-12-19T16:40:12.123"
      }
    ]
  },
  "archived": false,
  "tags": ["планово", "срочно"],
  "noteCount": 1
}
```

Заметки в `/full` не вкладываются — Android загружает их отдельным
`GET /api/requests/{id}/notes` (закреплённые первыми).

### 4.2. Пошаговый пайплайн GET `/full`

#### Шаг 1. Android: экран карточки

Файл:
`android-client/app/src/main/java/com/office/supplies/android/ui/RequestDetailActivity.java`,
метод `loadAll()`.

1. Экран открывается с `requestId` из `Intent`.
2. `onResume()`/`SwipeRefreshLayout` запускают `loadAll()`.
3. В `ApiRunner.task(...)` в фоновом потоке последовательно выполняются:
   - `ApiRunner.execute(api.requestDetails(requestId))` →
     `GET /api/requests/{id}/full`;
   - `ApiRunner.execute(api.notes(requestId))` →
     `GET /api/requests/{id}/notes`.
4. `AuthInterceptor` добавляет Bearer; при `401` `TokenAuthenticator` выполняет
   refresh и повторяет запрос.
5. Результат через main `Handler` попадает в `onSuccess(Loaded)`; вызываются
   `bindDetails(details)` и `bindNotes(...)`.

#### Шаг 2. Фильтры сервера

1. `JwtAuthenticationFilter` проверяет JWT и кладёт `AuthPrincipal` с ролью.
2. `AuditTrailFilter` для `GET` **ничего не пишет** (аудит только для
   `POST/PUT/PATCH/DELETE`), сразу передаёт запрос дальше.
3. `SecurityConfiguration`: `GET /api/requests/**` разрешён ролям
   `VIEWER`, `EDITOR`, `ADMIN`; отсутствие/просрочка токена → `401`.

#### Шаг 3. Контроллер

`web/mobile/MobileRequestRestController.full(@PathVariable long id)`:

```java
@GetMapping("/{id}/full")
public MobileDtos.RequestDetails full(@PathVariable long id) {
    return extrasService.details(id);
}
```

- `{id}` конвертируется в `long`; если пришло нечисловое значение —
  `MethodArgumentTypeMismatchException` → `400`.
- Тела запроса и Bean Validation здесь нет; вся проверка существования — в
  сервисе/репозитории.

#### Шаг 4. `RequestExtrasService.details(id)` — сборка трёх источников

Файл: `src/main/java/com/office/supplies/web/mobile/RequestExtrasService.java`.

```java
public MobileDtos.RequestDetails details(long requestId) {
    SupplyRequest request = requestService.get(requestId);       // Hibernate
    return new MobileDtos.RequestDetails(
            ApiMapper.toResponse(request),                        // КР №3 DTO
            extras.findArchived(requestId).orElse(false),         // JDBC
            extras.findTags(requestId),                           // JDBC
            extras.countNotes(requestId)                          // JDBC
    );
}
```

1. **Ядро заявки** — `requestService.get(requestId)`:
   - `RequestService` вызывает `requestRepository.findById(id)`;
   - в REST это `HibernateSupplyRequestRepository.findById(id)`:

     ```java
     return read("загрузке заявки", session ->
         session.createQuery("""
                 select distinct r
                 from HibernateSupplyRequestEntity r
                 join fetch r.employee
                 left join fetch r.items
                 where r.id = :id
                 """, HibernateSupplyRequestEntity.class)
             .setParameter("id", id)
             .uniqueResultOptional()
             .map(HibernateModelMapper::toModel));
     ```

   - `join fetch r.employee` сразу подтягивает сотрудника (без N+1);
     `left join fetch r.items` — позиции; `distinct` убирает дубликаты
     родителя из-за join по позициям;
   - если записи нет — `Optional.empty()` → `EntityNotFoundException` → `404`
     (`Заявка с ID ... не найдена.`);
   - `HibernateModelMapper.toModel` собирает доменный `SupplyRequest`:
     `id`, `employeeId`, ФИО/отдел, дата, статус, комментарий, временные метки,
     список `SupplyItem`.
2. **Архивный признак** — `RequestExtrasRepository.findArchived(id)`:
   `SELECT archived FROM supply_requests WHERE id = ?` через `JdbcTemplate`.
3. **Теги** — `findTags(id)`:
   `SELECT tag FROM request_tags WHERE request_id = ? ORDER BY lower(tag)`.
   Список может быть пустым.
4. **Число заметок** — `countNotes(id)`:
   `SELECT count(*) FROM request_notes WHERE request_id = ?`.
5. Всё упаковывается в `MobileDtos.RequestDetails`.

> Здесь наглядно видно разделение КР №3 и КР №4: основная заявка читается
> Hibernate-репозиторием, а расширения (`archived`, теги, заметки) — через
> `JdbcTemplate` в `RequestExtrasRepository`. Оба слоя работают с одной и той же
> таблицей `supply_requests` и одной БД PostgreSQL.

#### Шаг 5. Маппинг в DTO и JSON

1. `ApiMapper.toResponse(request)` строит `RequestResponse` так же, как в КР №3:
   - `total` считается по позициям (`SupplyItem.lineTotal()`), а не SQL-запросом;
   - `editable = status == NEW`;
   - `deletable = status ∈ {NEW, REJECTED, CANCELLED}`;
   - `allowedTransitions` — из `RequestStatus.allowedTransitions()`;
   - позиции → `ItemResponse` с `lineTotal`.
2. `RequestDetails` сериализуется Jackson в JSON: `request`, `archived`, `tags`,
   `noteCount`.
3. `GlobalExceptionHandler` при `404` вернёт `ProblemDetail`:
   `title: "Объект не найден"`, `detail: "Заявка с ID 15 не найдена."`,
   `status: 404`.

#### Шаг 6. Android: отображение

1. `bindDetails(loaded)` заполняет поля, позиции, теги, архивный бейдж, суммы.
2. `btnArchive` показывается, если `canEdit && !archived`;
   `btnRestore` — если `canEdit && archived`;
   `btnDeleteFinal` — только если `isAdmin() && archived`.
3. `loadNotesOnly()`/`notes` обновляют `RecyclerView` заметок; закреплённые
   записи приходят первыми (`ORDER BY pinned DESC, created_at DESC, id DESC`).
4. Если сервер вернул `404`, экран показывает сообщение и закрывается; `401`
   уходит в общий обработчик сессии.

### 4.3. Последовательность GET `/full` (Mermaid)

```mermaid
sequenceDiagram
    autonumber
    participant UI as RequestDetailActivity
    participant Net as Retrofit/OkHttp + ApiRunner
    participant Sec as Spring Security Filters
    participant Ctl as MobileRequestRestController
    participant ExtSvc as RequestExtrasService
    participant Svc as RequestService
    participant HRepo as HibernateSupplyRequestRepository / DB
    participant JRepo as RequestExtrasRepository (JdbcTemplate)
    participant Map as ApiMapper

    UI->>Net: ApiRunner.task: GET /api/requests/15/full + GET /notes
    Net->>Net: AuthInterceptor: Bearer + X-Correlation-Id
    Net->>Sec: GET /api/requests/15/full
    Sec->>Sec: JwtAuthenticationFilter: проверить JWT и роль (VIEWER/EDITOR/ADMIN)
    Sec->>Ctl: пропустить (AuditTrailFilter GET не аудирует)
    Ctl->>ExtSvc: details(15)
    ExtSvc->>Svc: get(15)
    Svc->>HRepo: findById(15)
    HRepo->>HRepo: HQL: select distinct r join fetch employee left join fetch items where r.id=15
    alt заявки нет
        HRepo-->>Svc: Optional.empty()
        Svc-->>Ctl: EntityNotFoundException
        Ctl-->>Net: 404 ProblemDetail
    else заявка найдена
        HRepo-->>Svc: HibernateSupplyRequestEntity → SupplyRequest
        Svc-->>ExtSvc: SupplyRequest
        ExtSvc->>JRepo: findArchived(15), findTags(15), countNotes(15)
        JRepo-->>ExtSvc: archived, List<String> tags, long noteCount
        ExtSvc->>Map: toResponse(SupplyRequest)
        Map-->>ExtSvc: RequestResponse (total, flags, items)
        ExtSvc-->>Ctl: RequestDetails(request, archived, tags, noteCount)
        Ctl-->>Net: 200 OK + JSON
    end
    Net-->>UI: main Handler: bindDetails + bindNotes
```

### 4.4. Отдельно: GET `/api/requests/page` — список с пагинацией

Файл: `MobileRequestRestController.page(...)`.

1. `RequestListActivity` собирает `Map<String, String> query`: `query`, `status`,
   `archived`, `tag`, `minTotal`, `maxTotal`, `page`, `size`, `sortBy=DATE`,
   `direction=DESC` (пустые фильтры не добавляются).
2. Фоновый `ApiRunner.task` вызывает `api.requestPage(query)` →
   `GET /api/requests/page?...`.
3. Spring MVC связывает query-параметры:
   - `status` → enum `RequestStatus` (некорректное значение → `400` через
     `MethodArgumentTypeMismatchException`);
   - `dateFrom`/`dateTo` → `LocalDate` (`@DateTimeFormat(ISO.DATE)`);
   - `page` (`@Min(0)`), `size` (`@Min(1)`, `@Max(100)`), `sortBy`, `direction`.
4. Контроллер вызывает `RequestExtrasRepository.findPage(...)`.
5. `RequestFilterSql.build(...)` формирует:
   - `WHERE 1 = 1` + условия `status`, `employee_id`, `request_date`,
     `archived`, полнотекстовый `ILIKE` по комментарию/ФИО/email/позициям,
     `EXISTS` по тегу; все значения передаются через `?`;
   - `HAVING` для `minTotal`/`maxTotal` по `COALESCE(SUM(si.quantity * si.unit_price), 0)`.
6. Сначала выполняется `count`-запрос по сгруппированному подзапросу:

   ```sql
   SELECT count(*) FROM (
     SELECT r.id
     FROM supply_requests r
     JOIN employees e ON e.id = r.employee_id
     LEFT JOIN supply_items si ON si.request_id = r.id
     ... WHERE/HAVING ...
     GROUP BY r.id, e.id
   ) grouped
   ```

7. Затем — запрос страницы:

   ```sql
   SELECT r.id, r.employee_id, e.full_name, e.department, r.request_date,
          r.status, r.comment, count(si.id) AS item_count,
          COALESCE(SUM(si.quantity * si.unit_price), 0) AS total, r.archived
   FROM supply_requests r
   JOIN employees e ON e.id = r.employee_id
   LEFT JOIN supply_items si ON si.request_id = r.id
   ... WHERE/HAVING ...
   GROUP BY r.id, e.id
   ORDER BY ... (белый список RequestFilterSql.orderBy)
   LIMIT ? OFFSET ?
   ```

   `ORDER BY` строится только из фиксированного набора (`request_date`,
   `total`, `employee_name`, `CASE status`, `id`), направление — `ASC`/`DESC`;
   пользовательская строка в SQL не подставляется.
8. Строки маппятся в `RequestListItem` (включая `archived`, `statusName`,
   `total`, `itemCount`), затем `PageResponse.of(content, page, size, total)`
   считает `totalPages = ceil(totalElements / size)` и возвращает:

```json
{
  "content": [
    {
      "id": 15,
      "employeeId": 1,
      "employeeName": "Иванов Иван Иванович",
      "employeeDepartment": "Администрация",
      "requestDate": "2026-12-19",
      "status": "NEW",
      "statusName": "Новая",
      "itemCount": 2,
      "total": 3909.00,
      "comment": "Плановое пополнение канцелярии",
      "archived": false
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 14,
  "totalPages": 1
}
```

### 4.5. Классический GET `/api/requests/{id}` (КР №3)

Если нужен только `RequestResponse` без архива/тегов/заметок, используется
старый endpoint:

```text
RequestRestController.get(id)
  → RequestController.get(id)
  → RequestService.get(id)
  → HibernateSupplyRequestRepository.findById(id)
  → HibernateModelMapper.toModel(...)
  → ApiMapper.toResponse(...)
```

Он возвращает тот же JSON-объект заявки, что лежит внутри поля `request` у
`/full`; отличается только отсутствием мобильной обёртки.

---

## 5. Где смотреть код

| Этап | Файл |
|---|---|
| Android-форма создания | `android-client/app/src/main/java/com/office/supplies/android/ui/RequestFormActivity.java` |
| Android-карточка/список | `.../ui/RequestDetailActivity.java`, `.../ui/RequestListActivity.java` |
| Retrofit-контракт | `.../net/OfficeSuppliesApi.java` |
| Выполнение в фоне и ошибки | `.../net/ApiRunner.java` |
| Bearer и refresh | `.../net/AuthInterceptor.java`, `.../net/TokenAuthenticator.java` |
| Шифрование refresh-токена | `.../security/SecureTokenStorage.java`, `.../security/SessionManager.java` |
| DTO Android | `.../model/ApiModels.java` |
| JWT-фильтр и роли | `src/main/java/com/office/supplies/web/security/JwtAuthenticationFilter.java`, `SecurityConfiguration.java` |
| Аудит | `web/mobile/AuditTrailFilter.java`, `web/mobile/AuditService.java` |
| POST/GET (КР №3) | `web/RequestRestController.java`, `web/dto/RequestCreateRequest.java`, `web/dto/ItemRequest.java`, `web/dto/RequestResponse.java`, `web/mapper/ApiMapper.java` |
| GET `/full`, `/page` (КР №4) | `web/mobile/MobileRequestRestController.java`, `web/mobile/RequestExtrasService.java`, `web/mobile/RequestExtrasRepository.java`, `web/mobile/RequestFilterSql.java`, `web/mobile/MobileDtos.java` |
| Бизнес-правила | `service/RequestService.java`, `model/RequestStatus.java`, `model/SupplyRequest.java`, `model/SupplyItem.java` |
| Hibernate-сохранение/чтение | `repository/hibernate/HibernateSupplyRequestRepository.java`, `HibernateRepositorySupport.java`, `HibernateModelMapper.java` |
| Обработка ошибок | `web/error/GlobalExceptionHandler.java` |
| Схема БД | `src/main/resources/db/schema.sql` |

---

## 6. Мини-конспект для ответа

**POST `/api/requests`:** Android валидирует форму и в фоне отправляет JSON
через Retrofit/OkHttp с Bearer JWT. `JwtAuthenticationFilter` проверяет токен,
`SecurityConfiguration` — роль `EDITOR/ADMIN`. `RequestRestController` принимает
`RequestCreateRequest`, `@Valid` проверяет Bean Validation. `ApiMapper.toInput`
переводит DTO в `RequestInput`, `RequestService.create` проверяет сотрудника,
позиции и уникальность названий, создаёт доменную заявку в статусе `NEW`.
`HibernateSupplyRequestRepository.create` в одной транзакции сохраняет заявку и
позиции каскадом, получает ID и временные метки. `ApiMapper.toResponse` считает
итог/флаги/переходы, контроллер возвращает `201 Created` с `Location`, а
`AuditTrailFilter` пишет событие в `audit_events`.

**GET `/api/requests/{id}/full`:** Android в фоне запрашивает карточку и заметки.
После проверки JWT и роли `MobileRequestRestController` вызывает
`RequestExtrasService.details`: `RequestService.get` через Hibernate-репозиторий
читает заявку с сотрудником и позициями (`join fetch`), затем
`RequestExtrasRepository` через `JdbcTemplate` читает `archived`, теги и число
заметок. `ApiMapper.toResponse` формирует `RequestResponse`, всё вместе
упаковывается в `RequestDetails` и возвращается как JSON. Если заявки нет —
`EntityNotFoundException` превращается в `404 ProblemDetail`. `/page` устроен
похоже, но вместо `Entity`-загрузки выполняет два SQL-запроса (`count` и
`LIMIT/OFFSET`) с параметризованными фильтрами из `RequestFilterSql`.
