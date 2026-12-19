# КР №3 и КР №4: что где находится и для чего нужно

Документ выделяет только работы **КР №3** (Spring Boot REST API) и **КР №4**
(расширение API для мобильного клиента + Android-приложение). Материал КР №1–№2
(JDBC, PostgreSQL, JavaFX, консоль, экспорт XLSX) здесь не пересказывается — он
используется как предметное ядро, поверх которого работают REST и Android.

Связанные документы:

- [Пайплайн POST/GET](./KR3-KR4-PIPELINE.md) — пошаговый разбор создания и получения заявки;
- [Подробный конспект по REST/Spring/Hibernate](./REST-SPRING-HIBERNATE-DEFENSE.md);
- [Примеры HTTP-запросов](./api.http);
- [Инструкция по Android Studio](../README.md#сборка-и-запуск-android-приложения-в-android-studio).

---

## 1. Граница работ: КР №3 и КР №4

| Работа | Что сделано | Где лежит |
|---|---|---|
| **КР №3** | Spring Boot REST API: DI-контейнер, Java-конфигурация, типизированные свойства, Bean Validation, DTO и мапперы, Hibernate-репозитории для REST, JWT-аутентификация и роли, единая обработка ошибок RFC 7807, OpenAPI/Swagger UI, Actuator, интеграционные тесты на Testcontainers | `src/main/java/com/office/supplies/web/` (кроме `web/mobile/`), `src/main/resources/application.properties` |
| **КР №4** | Мобильные endpoints: серверная пагинация, расширенная карточка, архив/восстановление/окончательное удаление, теги, заметки, массовые операции, CSV-импорт/экспорт, расширенная аналитика, управление пользователями, аудит; нативный Android-клиент на Java | `src/main/java/com/office/supplies/web/mobile/`, изменения в `web/auth/`, `web/security/`, `db/schema.sql`; клиент — `android-client/` |

Общая схема движения запроса:

```text
Android-приложение / curl / Swagger
        │ HTTP + JSON, Authorization: Bearer <access JWT>
        ▼
Spring Security: JwtAuthenticationFilter → правила ролей → AuditTrailFilter
        ▼
Spring MVC: контроллеры КР №3 или web.mobile (КР №4)
        ▼
DTO (Jackson + Bean Validation) → ApiMapper → доменная модель
        ▼
Сервисы предметной области (RequestService, EmployeeService, …)
        ▼
Репозитории:
  • ядро заявок/сотрудников/статистики в REST — Hibernate (SessionFactory);
  • расширения КР №4 (теги, заметки, архив, аудит, пользователи) — JdbcTemplate;
  • JavaFX/консоль (КР №1–2) — JDBC-реализации через AppContext.
        ▼
PostgreSQL (порт 5433 в Docker Compose)
```

> Важно: в REST-режиме основные сущности заявок, сотрудников, статистики,
> пользователей и refresh-сессий работают через **Hibernate** (см.
> `CoreConfiguration`). Новые мобильные операции КР №4 используют `JdbcTemplate`
> и `RequestExtrasRepository`, но переиспользуют доменные сервисы и DTO КР №3.
> JavaFX и консоль по-прежнему собирают JDBC-репозитории в `AppContext`.

---

## 2. КР №3 — Spring Boot REST API

### 2.1. Запуск, конфигурация и сборка бинов

| Файл | Для чего нужен |
|---|---|
| `src/main/java/com/office/supplies/Main.java` | Единая точка входа JAR: режимы JavaFX, консоль, `--web`, `--seed` |
| `web/OfficeSuppliesSpringApplication.java` | Точка входа Spring Boot; `@SpringBootApplication(scanBasePackages = "com.office.supplies")`, включает `OfficeProperties` |
| `src/main/resources/application.properties` | Порт, DataSource, HikariCP, Jackson, Actuator, OpenAPI, JWT/refresh TTL, bootstrap-администратор, лимиты multipart |
| `web/config/CoreConfiguration.java` | Java-конфигурация: `DataSource`, `SessionFactory`, Hibernate-репозитории, сервисы, контроллеры, `Clock`, `DatabaseBootstrap` |
| `web/config/OfficeProperties.java` | Типизированные свойства `app.*` (`app.export-dir`) |
| `web/db/DataSourceConnectionProvider.java` | Адаптер Spring `DataSource` к общему интерфейсу `ConnectionProvider` |
| `db/DatabaseBootstrap.java` + `src/main/resources/db/schema.sql` | Идемпотентное создание/обновление схемы до старта обработки запросов |
| `web/config/OpenApiConfiguration.java` | Метаданные OpenAPI, Bearer-схема, теги; Swagger UI `/swagger-ui.html`, JSON `/v3/api-docs` |
| `config.properties` (локально, не в Git) | `db.*`, `app.exportDir`; секреты JWT и bootstrap-админа передаются через `.env`/переменные окружения |

Порядок старта:

1. `OfficeSuppliesSpringApplication` поднимает контекст Spring Boot и встроенный Tomcat.
2. `DatabaseBootstrap` с `initMethod = "initializeSchema"` выполняет `db/schema.sql`.
3. Создаются `SessionFactory` и Hibernate-сущности: `HibernateEmployeeEntity`,
   `HibernateSupplyRequestEntity`, `HibernateSupplyItemEntity`,
   `HibernateAppUserEntity`, `HibernateAuthSessionEntity`.
4. `BootstrapAdminInitializer` при заданных `BOOTSTRAP_ADMIN_USERNAME` и
   `BOOTSTRAP_ADMIN_PASSWORD` создаёт администратора (или проверяет его роль).
5. Spring Security настраивает цепочку фильтров; после этого сервер готов принимать `/api/**`.

### 2.2. Безопасность и аутентификация (КР №3, расширена в КР №4)

| Класс | Назначение |
|---|---|
| `web/security/SecurityConfiguration.java` | Статeless-цепочка: отключены CSRF/formLogin/httpBasic, настроены публичные маршруты, роли и фильтры |
| `web/security/JwtAuthenticationFilter.java` | Читает `Authorization: Bearer`, проверяет JWT, кладёт `AuthPrincipal` и `ROLE_*` в `SecurityContext`; блокирует запросы при `mustChangePassword`, кроме смены пароля/`me`/`logout`/`refresh` |
| `web/auth/JwtService.java` | Выпуск и проверка access JWT (HS256, ключ из `JWT_SECRET` ≥ 32 байт); claims: `sub`, `role`, `pwd_change`, `iat`, `exp` |
| `web/auth/AuthController.java` | `/api/auth/login`, `/refresh`, `/logout`, `/me`, `/change-password`, `/accounts`; в login пишет аудит с `clientType` |
| `web/auth/AuthService.java` | Проверка BCrypt-пароля, блокировка после неудачных попыток, выпуск пары токенов, SHA-256-хэширование refresh-токена, ротация и отзыв сессий, смена пароля |
| `web/auth/AuthAccountRepository.java` | Hibernate-запросы к `app_users` и `auth_sessions`; пессимистическая блокировка при ротации refresh-сессии |
| `web/auth/PasswordPolicy.java` | Политика пароля: 12–72 байта, строчная/прописная буква, цифра, спецсимвол |
| `web/auth/BootstrapAdminInitializer.java` | Создаёт начального `ADMIN` из окружения; временный пароль требует смены при первом входе |
| `web/auth/AccountRole.java` | Роли: `VIEWER`, `EDITOR`, `ADMIN` |
| `web/mobile/AuditService.java` + `AuditTrailFilter.java` | Аудит действий (подключён в КР №4, но логин/смена пароля используют его из `AuthController`) |

Как работает вход и обновление токенов:

1. `POST /api/auth/login` → `AuthService.login` ищет пользователя, проверяет
   `enabled`, блокировку и BCrypt-хэш.
2. При успехе генерируется случайный refresh-токен (32 байта, Base64URL); в БД
   сохраняется только его SHA-256-хэш в `auth_sessions`. Клиент получает
   `accessToken`, `refreshToken`, `expiresIn`.
3. Android кладёт access JWT только в память, refresh-токен — в зашифрованный
   `SharedPreferences` (AES/GCM, ключ в Android Keystore).
4. `POST /api/auth/refresh` ротирует сессию: старый refresh-хэш помечается
   отозванным, создаётся новая запись и новая пара токенов. Повторное использование
   старого refresh-токена не проходит.
5. `POST /api/auth/logout` отзывает refresh-сессию. Смена пароля отзывает все
   refresh-сессии пользователя.

Роли в КР №3–№4:

| Роль | Возможности |
|---|---|
| `VIEWER` | Чтение заявок, сотрудников, статистики, тегов/заметок; только GET-запросы к `/api/requests/**`, `/api/employees/**`, `/api/statistics/**` |
| `EDITOR` | Всё, что `VIEWER`, плюс создание/изменение заявок и позиций, архив/восстановление, теги, заметки, массовые операции, CSV-импорт, Excel-экспорт |
| `ADMIN` | Всё, что `EDITOR`, плюс пользователи, аудит, создание учётных записей, `/api/admin/**`, окончательное удаление архивных заявок (`DELETE /api/requests/{id}/final`) |

### 2.3. REST-слой КР №3

| Контроллер | Базовый путь | Назначение |
|---|---|---|
| `web/auth/AuthController.java` | `/api/auth` | Вход, refresh, logout, `me`, смена пароля, создание аккаунта |
| `web/RequestRestController.java` | `/api/requests` | CRUD заявок, смена статуса, позиции |
| `web/EmployeeRestController.java` | `/api/employees` | Справочник сотрудников, активность, удаление |
| `web/StatisticsRestController.java` | `/api/statistics` | `overall`, `statuses`, `categories`, `employees`, `monthly` |
| `web/ExportRestController.java` | `/api/export` | Excel-экспорт `/api/export/requests.xlsx` |
| `web/AdminRestController.java` | `/api/admin` | `POST /api/admin/seed` — демо-данные (только ADMIN) |

DTO и преобразование:

- Входные DTO (`web/dto/*Request.java`) — Java records с Bean Validation
  (`@NotNull`, `@NotBlank`, `@Size`, `@Min`, `@DecimalMin`, `@Digits`, `@Valid`,
  `@NotEmpty`). Jackson создаёт DTO из JSON, Spring проверяет ограничения до входа
  в метод контроллера.
- Выходные DTO (`*Response.java`) — records без зависимости от Hibernate-сущностей.
- `web/mapper/ApiMapper.java` — явное преобразование DTO ↔ доменные модели
  (`RequestInput`, `RequestSummary`, `SupplyRequest`, `SupplyItem`, …). Домен не
  знает о Jackson/HTTP, API не зависит от внутренних полей сущностей.

Основные endpoints КР №3:

| Метод | Путь | Что делает |
|---|---|---|
| `GET` | `/api/requests` | Список заявок с фильтрами и сортировкой (без пагинации) |
| `GET` | `/api/requests/{id}` | Заявка с позициями, `editable`/`deletable`, `allowedTransitions` |
| `POST` | `/api/requests` | Создание заявки (`201 Created`, `Location`) |
| `PUT` | `/api/requests/{id}` | Изменение даты/комментария только в статусе `NEW` |
| `PATCH` | `/api/requests/{id}/status` | Разрешённый переход статуса |
| `DELETE` | `/api/requests/{id}` | Удаление, если статус `NEW`/`REJECTED`/`CANCELLED` |
| `POST` | `/api/requests/{id}/items` | Добавить позицию (только `NEW`) |
| `PUT/DELETE` | `/api/requests/{id}/items/{itemId}` | Изменить/удалить позицию (нельзя удалить последнюю) |
| `GET/POST` | `/api/employees` | Список/создание сотрудника |
| `GET/PUT/PATCH/DELETE` | `/api/employees/{id}`, `/active` | Карточка, изменение, активность, удаление |
| `GET` | `/api/statistics/...` | Сводная статистика |
| `GET` | `/api/export/requests.xlsx` | Excel-выгрузка |

### 2.4. Доменный слой и бизнес-правила

| Класс | Для чего |
|---|---|
| `controller/RequestController.java` | Фасад сценариев заявок для REST, JavaFX и консоли; делегирует в `RequestService` |
| `service/RequestService.java` | Бизнес-логика заявок: активный сотрудник, 1–100 позиций, уникальность названий без учёта регистра, дата по умолчанию «сегодня», нормализация текста, допустимые переходы статусов, запрет удаления последней позиции и т.д. |
| `model/SupplyRequest.java` | Доменная запись заявки; `total()` и `itemCount()` считаются по позициям |
| `model/SupplyItem.java` | Доменная позиция; `lineTotal()` = `unitPrice * quantity` с округлением до 2 знаков |
| `model/RequestStatus.java` | Статусы `NEW`, `APPROVED`, `REJECTED`, `COMPLETED`, `CANCELLED`; правила переходов (`NEW → APPROVED/REJECTED/CANCELLED`, `APPROVED → COMPLETED/CANCELLED`, терминальные статусы), `isEditable()`, `isDeletable()` |
| `service/EmployeeService.java`, `StatisticsService.java`, `ExportService.java`, `SeedDataService.java` | Сотрудники, статистика, XLSX, демо-данные |

Статусная модель:

```text
NEW ──► APPROVED ──► COMPLETED
 │          │
 ├──► REJECTED
 └──► CANCELLED

Редактировать заявку и позиции можно только в NEW.
Удалить (обычным DELETE) — только NEW / REJECTED / CANCELLED.
Архивировать (КР №4) можно заявку в любом статусе; окончательно удалить архивную — только ADMIN.
```

### 2.5. Репозитории и транзакции в REST

- REST-конфигурация (`CoreConfiguration`) создаёт Hibernate-репозитории:
  `HibernateEmployeeRepository`, `HibernateSupplyRequestRepository`,
  `HibernateStatisticsRepository`; доступ к пользователям и сессиям тоже идёт
  через Hibernate (`AuthAccountRepository`).
- `HibernateRepositorySupport` открывает `Session` на операцию:
  - `read(operation, action)` — без транзакции;
  - `write(operation, action)` — с `beginTransaction()`, `commit()` и `rollback()`
    при `RuntimeException`; ошибки оборачиваются в `DataAccessException`.
- Hibernate-сущности (`repository/hibernate/entity/*`) отделены от доменных
  моделей; `HibernateModelMapper` переводит Entity → доменный record.
- `HibernateSupplyRequestRepository.create` сохраняет заявку и позиции одной
  транзакцией через каскад (`CascadeType.ALL`), затем делает `flush`/`refresh`
  для получения сгенерированных ID и временных меток БД.
- Альтернативные JDBC-реализации (`repository/jdbc/*`) остаются для JavaFX/консоли
  (создаются в `AppContext`), поэтому предметное ядро не дублируется.

### 2.6. Ошибки REST (RFC 7807)

`web/error/GlobalExceptionHandler.java` (`@RestControllerAdvice`) превращает
исключения в `ProblemDetail` (`type`, `title`, `status`, `detail`, `instance`,
`timestamp`, а для ошибок полей — `errors`):

| Исключение | HTTP | Когда возникает |
|---|---|---|
| `ValidationException` | `400` | Нарушено бизнес-правило формата (например, пустой комментарий сверх лимита) |
| `MethodArgumentNotValidException` / `ConstraintViolationException` | `400` | Не прошла Bean Validation DTO или параметров запроса |
| `HttpMessageNotReadableException` | `400` | Битый JSON / недопустимое значение даты |
| `MethodArgumentTypeMismatchException` | `400` | Например, `/api/requests/abc` |
| `AuthInputException` | `400` | Некорректный запрос смены пароля/аккаунта |
| `AuthFailureException` | `401` | Неверный логин/пароль/refresh-токен |
| `EntityNotFoundException` | `404` | Заявка/сотрудник/позиция/заметка не найдены |
| `AccountConflictException` | `409` | Логин уже занят |
| `BusinessException` | `422` | Нарушение бизнес-правила: неактивный сотрудник, недопустимый переход, дубль позиции, нельзя удалить последнюю позицию, нельзя удалить неархивную заявку и т.п. |
| `DataAccessException`, `ExportException`, `Exception` | `500` | Ошибка БД/экспорта/непредвиденная ошибка; детали не раскрываются клиенту |

---

## 3. КР №4 — мобильный backend

### 3.1. Пакет `web.mobile`: что за что отвечает

| Файл | Назначение |
|---|---|
| `MobileRequestRestController.java` | HTTP-граница мобильных операций с заявками: `/page`, `/full`, архив/восстановление/final, теги, заметки, массовые операции, CSV |
| `MobileDtos.java` | DTO КР №4: `PageResponse`, `RequestListItem`, `RequestDetails`, `NoteResponse`, `BulkResult`, `ImportValidation`, `ImportResult`, `StatsOverview`, `TotalBucket`, `AuditEventResponse`, `UserResponse`, запросы тегов/заметок/массовых операций |
| `RequestExtrasService.java` | Бизнес-логика КР №4 поверх `RequestService`: архив/восстановление/final, теги, заметки (проверка автора), массовые операции с частичными ошибками |
| `RequestExtrasRepository.java` | `JdbcTemplate`-запросы: пагинация, архив, теги, заметки, CSV-строки, агрегаты аналитики |
| `RequestFilterSql.java` | Единый построитель параметризованных `WHERE`/`HAVING`/`ORDER BY` для `/page` и CSV; защита от SQL-инъекций (значения — только `?`, сортировка — по белому списку) |
| `RequestCsvService.java` | CSV-экспорт с BOM, парсинг, валидация строк, группировка строк по `requestId` и импорт через `RequestService.create` |
| `MobileStatisticsController.java` | `GET /api/statistics/overview` и `/total-buckets` |
| `UserAdminController.java` | `GET /api/users`, `PUT /api/users/{id}`, `PATCH /api/users/{id}/enabled`, `POST /api/users/{id}/reset-password` |
| `UserAdminService.java` | Список/поиск пользователей, смена роли/активности, защита от отключения себя и последнего активного `ADMIN`, отзыв сессий, генерация временного пароля |
| `AuditRestController.java` | `GET /api/audit` — журнал с поиском, фильтром по действию и пагинацией |
| `AuditService.java` | Запись событий в `audit_events` и чтение страницы журнала; ошибка аудита не ломает основной запрос |
| `AuditTrailFilter.java` | Фильтр после `JwtAuthenticationFilter`: для успешных (`< 400`) `POST/PUT/PATCH/DELETE` к `/api/**` пишет событие (кроме login/refresh/logout, которые логируются явно) |
| `SecurityUtils.java` | Достаёт логин/роль текущего пользователя из `SecurityContext` для аудита и авторства заметок |

### 3.2. Изменения схемы БД

`src/main/resources/db/schema.sql` дополнен идемпотентными блоками:

- `supply_requests.archived BOOLEAN NOT NULL DEFAULT FALSE` — логический архив;
- `app_users.enabled BOOLEAN NOT NULL DEFAULT TRUE` — включение/отключение учётных записей;
- `request_tags` — теги заявки, уникальность `(request_id, lower(tag))`, каскадное удаление;
- `request_notes` — заметки: автор, текст до 2000 символов, `pinned`, метки времени, каскадное удаление;
- `audit_events` — журнал: `actor`, `action`, `entity_type`, `entity_id`, `details`, `created_at`.

Скрипт можно выполнять повторно: блоки КР №4 используют `IF NOT EXISTS`.

### 3.3. Endpoints КР №4

| Метод | Путь | Назначение | Доступ |
|---|---|---|---|
| `GET` | `/api/requests/page` | Серверная пагинация: `query`, `status`, `employeeId`, `dateFrom`, `dateTo`, `minTotal`, `maxTotal`, `archived`, `tag`, `sortBy`, `direction`, `page`, `size` (1–100) | VIEWER/EDITOR/ADMIN |
| `GET` | `/api/requests/{id}/full` | `RequestResponse` + `archived` + `tags` + `noteCount` | VIEWER/EDITOR/ADMIN |
| `POST` | `/api/requests/{id}/archive` | Архивировать заявку | EDITOR/ADMIN |
| `POST` | `/api/requests/{id}/restore` | Восстановить из архива | EDITOR/ADMIN |
| `DELETE` | `/api/requests/{id}/final` | Окончательно удалить только архивную заявку | только ADMIN |
| `GET` | `/api/requests/{id}/tags` | Список тегов | VIEWER/EDITOR/ADMIN |
| `POST` | `/api/requests/{id}/tags` | Добавить тег (`{"tag":"..."}`), вернуть новый список | EDITOR/ADMIN |
| `DELETE` | `/api/requests/{id}/tags?tag=...` | Удалить тег (без учёта регистра) | EDITOR/ADMIN |
| `GET` | `/api/requests/{id}/notes` | Заметки: закреплённые первыми, затем новые | VIEWER/EDITOR/ADMIN |
| `POST` | `/api/requests/{id}/notes` | Создать заметку (`201`) | EDITOR/ADMIN |
| `PUT` | `/api/requests/{id}/notes/{noteId}` | Изменить заметку (автор или ADMIN) | EDITOR/ADMIN |
| `DELETE` | `/api/requests/{id}/notes/{noteId}` | Удалить заметку (автор или ADMIN) | EDITOR/ADMIN |
| `POST` | `/api/requests/bulk/archive`, `/bulk/restore` | Массовый архив/восстановление (`{"ids":[...]}`) | EDITOR/ADMIN |
| `PATCH` | `/api/requests/bulk/status` | Массовая смена статуса (`{"ids":[...],"status":"..."}`) | EDITOR/ADMIN |
| `POST` | `/api/requests/bulk/tags/add`, `/bulk/tags/remove` | Массовое добавление/удаление тега | EDITOR/ADMIN |
| `GET` | `/api/requests/export.csv` | CSV-экспорт выборки (те же фильтры, что у списка) | VIEWER/EDITOR/ADMIN |
| `POST` | `/api/requests/import/validate` | Проверка CSV (`multipart/form-data`, часть `file`, ≤ 5 МБ) | EDITOR/ADMIN |
| `POST` | `/api/requests/import` | Импорт CSV только при 0 ошибок валидации | EDITOR/ADMIN |
| `GET` | `/api/statistics/overview` | Всего/активные/архивные/с комментарием, сумма и средняя сумма | VIEWER/EDITOR/ADMIN |
| `GET` | `/api/statistics/total-buckets` | 4 диапазона итоговой суммы заявки | VIEWER/EDITOR/ADMIN |
| `GET` | `/api/users` | Список пользователей, поиск `query` | ADMIN |
| `PUT` | `/api/users/{id}` | Смена роли и/или `enabled` | ADMIN |
| `PATCH` | `/api/users/{id}/enabled` | Включить/отключить | ADMIN |
| `POST` | `/api/users/{id}/reset-password` | Сгенерировать временный пароль, включить аккаунт, отозвать сессии | ADMIN |
| `GET` | `/api/audit` | Журнал: `query`, `action`, `page`, `size` | ADMIN |

Особенности поведения:

- **Массовые операции** (`RequestExtrasService.bulk*`) обрабатывают до 200
  уникальных положительных ID и возвращают
  `{"success": N, "failed": M, "errors":[{"id":...,"message":"..."}]}` —
  частичный успех допустим, ошибка по одной записи не откатывает остальные.
- **Заметки**: автор определяется по JWT (`SecurityUtils.currentActor()`);
  изменять/удалять может автор или `ADMIN`.
- **Теги**: до 50 символов, буквы/цифры/пробел/дефис/подчёркивание; уникальность
  без учёта регистра; добавление идемпотентно (`ON CONFLICT DO NOTHING`).
- **Архив**: повторный архив/восстановление дают `422`; `final` для неархивной
  заявки — `422`, для несуществующей — `404`.
- **CSV**: заголовок `requestId,requestDate,employeeEmail,comment,status,archived,tags,itemName,itemCategory,itemQuantity,itemUnit,itemUnitPrice`;
  экспорт добавляет BOM UTF-8; импорт группирует строки с одинаковым `requestId`
  в одну заявку, валидирует email сотрудника, дату, статус, количество, цену,
  теги и создаёт заявки через `RequestService.create`, затем добавляет теги.
- **Аудит**: пишется для успешных изменяющих запросов (`< 400`), а также явно
  для `LOGIN` и смены пароля; токены и пароли в `details` не попадают.
- **`mustChangePassword`**: JWT содержит `pwd_change`; пока флаг `true`,
  `JwtAuthenticationFilter` пропускает только `/api/auth/change-password`,
  `/api/auth/me`, `/api/auth/logout`, `/api/auth/refresh`; остальные запросы
  получают `403`.

### 3.4. Как КР №4 использует КР №3

- `RequestExtrasService` вызывает `RequestService.get(...)` для проверки
  существования заявки и `RequestService.changeStatus(...)` для массовой смены
  статуса — бизнес-правила не дублируются.
- `RequestCsvService.importCsv` создаёт заявки через `RequestService.create`.
- `RequestExtrasService.details` использует `ApiMapper.toResponse(SupplyRequest)`,
  поэтому `/full` возвращает тот же `RequestResponse`, что и КР №3, плюс
  мобильные расширения.
- `RequestFilterSql` вынесен отдельно, чтобы фильтры `/page` и CSV-экспорта
  совпадали.
- `SecurityConfiguration` расширена правилами для новых путей и `/error`
  (чтобы ошибки доступа отдавались как `403`, а не подменялись на `401` при
  внутреннем error-dispatch).

---

## 4. КР №4 — Android-клиент (`android-client/`)

### 4.1. Структура и назначение классов

| Файл / пакет | Для чего |
|---|---|
| `app/build.gradle`, `build.gradle`, `settings.gradle` | AGP 8.13.2, Gradle Wrapper 8.13, `compileSdk 37` + `compileSdkMinor 0`, `targetSdk 35`, `minSdk 26`, Java 17, зависимости AppCompat/Material/RecyclerView/SwipeRefreshLayout/Retrofit/OkHttp/Gson/JUnit 4; `BuildConfig.API_BASE_URL` для debug/release |
| `App.java` | `Application`: инициализирует `SessionManager`/`ApiClient`, ставит обработчик истечения сессии → экран входа |
| `model/ApiModels.java` | Gson-DTO для всех ответов/запросов API и `ProblemDetail` |
| `net/OfficeSuppliesApi.java` | Retrofit-интерфейс всех endpoints КР №3–№4 |
| `net/ApiClient.java` | Создаёт `OkHttpClient`, `Retrofit`, `Gson`; отдельный `refreshApi` без `Authenticator`, чтобы refresh не зацикливался |
| `net/AuthInterceptor.java` | Добавляет `Authorization: Bearer <access>` и `X-Correlation-Id` к каждому запросу |
| `net/TokenAuthenticator.java` | При `401`: однократный single-flight refresh под блокировкой, сохранение новой пары, повтор исходного запроса; повторный `401`/неуспешный refresh → истечение сессии |
| `net/ApiRunner.java` | Выполняет вызовы Retrofit/многошаговые задачи в `ExecutorService`, результат возвращает в main `Handler`; разбирает RFC 7807 ошибки; главный поток не блокируется |
| `security/SessionManager.java` | Access JWT и текущий пользователь — только в памяти; refresh-токен — через `SecureTokenStorage`; роли `isAdmin()`/`canEdit()`; `expireSession()` |
| `security/SecureTokenStorage.java` | AES/GCM/NoPadding, ключ 256 бит в `AndroidKeyStore` (alias `office_supplies_refresh_aes_key`), в `SharedPreferences("secure_session")` только Base64 IV и шифротекст; при ошибке очищает |
| `ui/BaseActivity.java` | Общая проверка сессии, навигация, обработка ошибок/уведомлений |
| `ui/LoginActivity.java` | Вход (`clientType: NATIVE`) и молчаливый refresh при старте, если сохранён refresh-токен; маршрутизация на смену пароля или главное меню |
| `ui/ChangePasswordActivity.java` | Принудительная/добровольная смена пароля; после успеха просит войти заново |
| `ui/MainActivity.java` | Главное меню; кнопки «Пользователи» и «Аудит» видны только `ADMIN` |
| `ui/AnalyticsActivity.java` | Сводка, диапазоны сумм, статусы, топ сотрудников |
| `ui/RequestListActivity.java` | Список заявок: поиск, фильтры (статус, архив, тег, сумма), сортировка, серверная пагинация, SwipeRefresh, множественный выбор, массовые операции, CSV-импорт/экспорт через системные файловые диалоги |
| `ui/RequestDetailActivity.java` | Карточка: все поля, позиции, теги, заметки с закреплением, архив/восстановление, окончательное удаление для `ADMIN`, смена статуса, переход к редактированию |
| `ui/RequestFormActivity.java` | Создание/редактирование заявки: сотрудник, дата, комментарий, теги, позиции, клиентская валидация, расчёт итога; при редактировании синхронизирует позиции/теги/статус и передаёт `version` |
| `ui/EmployeeListActivity.java`, `EmployeeFormActivity.java` | Справочник сотрудников и форма администратора |
| `ui/UsersActivity.java` | Управление пользователями: создание, роль, включение/отключение, сброс пароля |
| `ui/AuditActivity.java` | Журнал аудита с поиском и пагинацией |
| `ui/adapter/*` | RecyclerView-адаптеры: заявки, сотрудники, заметки, пользователи, аудит |
| `util/ValidationUtils.java`, `FormatUtils.java`, `UiUtils.java` | Валидация (пароль, даты, деньги, теги, статусы), форматирование дат/сумм, UI-хелперы |
| `src/test/.../ValidationUtilsTest.java` | JUnit 4-тесты валидаторов и форматирования (4 теста) |

### 4.2. Как устроена сеть и безопасность на Android

- **Base URL** задаётся в `app/build.gradle` как `BuildConfig.API_BASE_URL`:
  - debug: `http://10.0.2.2:8080/api/` (localhost компьютера из эмулятора);
  - release: `https://office-supplies-api.example.org/api/` — перед релизом
    заменить на реальный HTTPS-адрес.
- **Cleartext** в release запрещён: `res/xml/network_security_config.xml`
  разрешает HTTP только доменам `10.0.2.2`, `127.0.0.1`, `localhost`.
- **Токены**: access JWT живёт только в памяти процесса; refresh-токен
  шифруется AES/GCM и хранится в `SharedPreferences`; при неуспешном refresh
  сессия очищается и приложение возвращается на вход.
- **401**: `TokenAuthenticator` синхронизирует параллельные refresh-запросы
  (`synchronized` + проверка, не обновил ли уже другой поток access), повторяет
  исходный запрос один раз; запросы login/refresh/logout не перехватываются.
- **Потоки**: все сетевые вызовы и файловые операции — через `ApiRunner`
  (`ExecutorService`), UI обновляется через `Handler(Looper.getMainLooper())`;
  прямой сети в main thread нет.
- **Логи**: приложение не логирует токены, пароли и тела авторизации в Logcat;
  ошибки показываются пользователю текстом (в том числе разобранный
  `ProblemDetail.detail`/`errors`).
- **Роли в UI**: `VIEWER` не видит кнопок создания/редактирования; `ADMIN`
  дополнительно видит управление пользователями, аудит и окончательное удаление.

### 4.3. Запуск и сборка

Кратко (полная пошаговая инструкция — в
[README](../README.md#сборка-и-запуск-android-приложения-в-android-studio)):

1. Backend запущен на `localhost:8080` (PostgreSQL через Docker Compose + JAR `--web`).
2. Открыть в Android Studio каталог `android-client` (не корень репозитория).
3. Gradle JDK — Embedded JDK (jbr-21) или JDK 17+, Android SDK Platform 37.
4. Эмулятор — адрес по умолчанию `10.0.2.2:8080`; физическое устройство —
   `adb reverse tcp:8080 tcp:8080` и `API_BASE_URL` debug =
   `http://127.0.0.1:8080/api/`.
5. Вход: `admin@example.org` и временный пароль из `.env`; при первом входе
   обязательна смена пароля.

---

## 5. Быстрая карта «что смотреть по вопросу»

| Вопрос | Куда смотреть |
|---|---|
| Как поднимается Spring и создаются бины | `web/OfficeSuppliesSpringApplication.java`, `web/config/CoreConfiguration.java` |
| Где настраивается безопасность и роли | `web/security/SecurityConfiguration.java`, `JwtAuthenticationFilter.java` |
| Как выдаются и обновляются токены | `web/auth/AuthController.java`, `AuthService.java`, `JwtService.java`, `AuthAccountRepository.java` |
| Как создать/получить заявку (КР №3) | `web/RequestRestController.java`, `web/dto/RequestCreateRequest.java`, `web/mapper/ApiMapper.java`, `service/RequestService.java` |
| Как работает Hibernate-репозиторий заявок | `repository/hibernate/HibernateSupplyRequestRepository.java`, `HibernateRepositorySupport.java`, `HibernateModelMapper.java` |
| Как устроены ошибки RFC 7807 | `web/error/GlobalExceptionHandler.java` |
| Пагинация, фильтры, теги, заметки, архив, bulk | `web/mobile/MobileRequestRestController.java`, `RequestExtrasService.java`, `RequestExtrasRepository.java`, `RequestFilterSql.java` |
| CSV-импорт/экспорт | `web/mobile/RequestCsvService.java` |
| Аналитика КР №4 | `web/mobile/MobileStatisticsController.java`, `RequestExtrasRepository.overview()/totalBuckets()` |
| Пользователи и аудит | `web/mobile/UserAdminController.java`, `UserAdminService.java`, `AuditRestController.java`, `AuditService.java`, `AuditTrailFilter.java` |
| Схема БД КР №4 | `src/main/resources/db/schema.sql` (блок «КР №4») |
| Android-сеть и токены | `android-client/.../net/ApiClient.java`, `AuthInterceptor.java`, `TokenAuthenticator.java`, `security/SecureTokenStorage.java` |
| Android-экраны | `android-client/.../ui/*.java`, `res/layout/*.xml` |
| Пошаговый сценарий POST/GET | [KR3-KR4-PIPELINE.md](./KR3-KR4-PIPELINE.md) |

Короткая формулировка для защиты:

> КР №3 — это REST-адаптер поверх существующего предметного ядра: Spring Boot
> принимает HTTP/JSON, Spring Security проверяет JWT и роль, контроллер
> валидирует DTO, `ApiMapper` переводит его в доменную модель, сервис применяет
> бизнес-правила, Hibernate-репозиторий сохраняет/читает PostgreSQL, а
> `GlobalExceptionHandler` возвращает ошибки в RFC 7807. КР №4 добавляет
> мобильные сценарии (пагинация, архив, теги, заметки, bulk, CSV, аналитика,
> пользователи, аудит) в отдельном пакете `web.mobile` с переиспользованием
> `RequestService`/`ApiMapper`, а также Android-клиент на Java с Retrofit/OkHttp,
> JWT в памяти, зашифрованным refresh-токеном в Android Keystore и фоновым
> выполнением сетевых вызовов.
