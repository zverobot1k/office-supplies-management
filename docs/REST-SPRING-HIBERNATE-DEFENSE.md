# REST API, Spring Boot, JWT и Hibernate — конспект для защиты

Документ описывает REST-часть проекта по текущей реализации: от запуска Spring
контекста до SQL и HTTP-ответа, роли JPA/Hibernate, модели данных, JWT и типовые
сценарии. Это шпаргалка для объяснения архитектуры и демонстрации приложения.

## 1. Коротко: что важно сказать на защите

> REST API — отдельный входной адаптер к общему предметному ядру. Spring Boot
> создаёт Spring `ApplicationContext`, в котором собраны REST-контроллеры,
> сервисы, Hibernate-репозитории, `SessionFactory`, конфигурация безопасности и
> обработчик ошибок. Контроллер принимает HTTP/JSON, валидирует DTO и вызывает
> общий сервис. Сервис применяет бизнес-правила, а репозиторий читает и меняет
> PostgreSQL через Hibernate. Spring Security проверяет Bearer JWT и роль до
> вызова защищённого endpoint. Ошибки REST возвращаются в RFC 7807 формате.

JavaFX и консоль используют те же сервисы/контроллеры, но запускаются отдельно
и создают собственный `AppContext` с JDBC-репозиториями. В REST-режиме основные
репозитории, включая пользователей и refresh-сессии, используют Hibernate.
Есть оговорка: создание схемы и импорт демонстрационного `seed.sql` пока
используют существующий SQL/bootstrap-механизм через JDBC.

## 2. Как запустить и где смотреть

Для локального запуска нужны JDK 21, Maven и PostgreSQL. Пример обычного
запуска REST API:

```bash
# Поднять PostgreSQL через Compose, если он ещё не запущен
docker compose up -d postgres

# Перед запуском задать случайный Base64 secret (не хранить в Git)
export JWT_SECRET="$(openssl rand -base64 32)"

# Запустить Spring Boot и REST API
mvn spring-boot:run
```

Для Compose полного стека используется `docker compose up -d`; там JWT secret
должен быть задан в окружении Compose. При запуске через основной JAR режим
выбирается аргументом `--web`.

| Адрес | Что открывается |
|---|---|
| `http://localhost:8080/` | Веб-интерфейс управления |
| `http://localhost:8080/swagger-ui.html` | Swagger UI |
| `http://localhost:8080/v3/api-docs` | OpenAPI JSON |
| `http://localhost:8080/actuator/health` | Health-check приложения |

Swagger и health разрешены без Bearer-токена; бизнес-endpoints требуют
аутентификацию и соответствующую роль.

## 3. Старт приложения и Spring-контекст

### Точка входа

REST-режим через основной launcher проходит через
[`Main`](../src/main/java/com/office/supplies/Main.java): при аргументе `--web`
он передаёт управление в
[`OfficeSuppliesSpringApplication`](../src/main/java/com/office/supplies/web/OfficeSuppliesSpringApplication.java).
Последний вызывает:

```java
SpringApplication.run(OfficeSuppliesSpringApplication.class, args);
```

Именно Spring Boot при этом создаёт Spring `ApplicationContext`. Это не файл и
не класс `AppContext`: контекст — объект контейнера зависимостей, собранный
Spring во время запуска.

### Что создаётся при старте

1. Spring Boot читает `application.properties`, environment variables и
   локальный `config.properties`.
2. Автоконфигурация создаёт `DataSource` с HikariCP для PostgreSQL.
3. [`CoreConfiguration`](../src/main/java/com/office/supplies/web/config/CoreConfiguration.java)
   объявляет прикладные бины: `ConnectionProvider`, `DatabaseBootstrap`,
   `SessionFactory`, репозитории, сервисы и framework-independent controllers.
4. `DatabaseBootstrap.initializeSchema()` создаёт таблицы идемпотентным
   `db/schema.sql`. `SessionFactory` объявлен с `@DependsOn("databaseBootstrap")`,
   поэтому схема готова до создания Hibernate-модели.
5. Hibernate получает тот же Spring `DataSource`, но `hibernate.hbm2ddl.auto`
   установлен в `none`: схему обслуживает явный SQL bootstrap, а не автоматическое
   создание схемы Hibernate.
6. Spring сканирует REST-контроллеры, security, exception advice и компоненты.
7. `BootstrapAdminInitializer` при старте создаёт bootstrap ADMIN только если
   пара логин/пароль явно настроена; пароль не зашит в исходники.
8. Spring запускает встроенный HTTP-сервер (по умолчанию порт 8080).

### Два разных контекста в одном репозитории

| Режим | Кто собирает зависимости | Репозитории |
|---|---|---|
| REST | Spring `ApplicationContext`, через `CoreConfiguration` | Hibernate |
| JavaFX и консоль | собственный [`AppContext`](../src/main/java/com/office/supplies/AppContext.java) | JDBC |

`CoreConfiguration` — Java-конфигурация Spring: каждый метод с `@Bean`
предоставляет объект контейнеру. Spring разрешает параметры методов по типам и
передаёт нужные бины. Например, `RequestService` получает репозитории,
`RequestController` получает сервис, `RequestRestController` получает
`RequestController`.

Доменные контроллеры и сервисы не обязаны быть Spring-аннотированными: в REST
их создают как `@Bean`, а JavaFX и консоль создают их вручную. Поэтому общие
бизнес-правила не привязаны к Spring MVC или JavaFX.

## 4. Сквозной pipeline HTTP-запроса

Типичный защищённый запрос проходит так:

```text
Браузер / Swagger / curl
        │ HTTP + JSON + Authorization: Bearer <JWT>
        ▼
Spring Security Filter Chain
  ├─ JwtAuthenticationFilter: проверяет подпись/срок JWT и создаёт principal
  └─ SecurityConfiguration: проверяет доступность endpoint и роль
        ▼
Spring MVC: маршрутизация по @RequestMapping и HTTP method
        ▼
REST Controller: связывает URL, query params и JSON с Java-типами
        ▼
Bean Validation: @Valid, @NotBlank, @Email, @Positive и ограничения полей
        ▼
ApiMapper: DTO API → входные модели предметной области
        ▼
Framework-independent Controller
        ▼
Service: бизнес-правила, сценарии и проверки
        ▼
Repository interface → Hibernate repository
        ▼
Hibernate Session → HQL/JPQL, Criteria или native SQL → PostgreSQL
        │
        ▼
Hibernate entity → domain model → ApiMapper → response DTO → JSON/HTTP
```

Не каждый endpoint проходит все стадии. Например, `/api/auth/login` не требует
JWT, `/actuator/health` не идёт в бизнес-сервис, а скачивание Excel возвращает
файл, а не JSON.

### Зачем слои разделены

- **REST controller** знает HTTP: пути, методы, статусы, query parameters,
  заголовки и DTO. Он не должен содержать SQL или бизнес-правила.
- **ApiMapper** отделяет форму HTTP-контракта от внутренних моделей.
- **Controller** предметного ядра — тонкий посредник между внешним интерфейсом
  и сервисом. Он общий для REST, JavaFX и консоли.
- **Service** содержит правила предметной области, например допустимость
  редактирования заявки или уникальность позиции.
- **Repository interface** — контракт операций с хранилищем.
- **Hibernate repository** — реализация контракта для REST; JDBC-реализации
  отдельно подключаются в `AppContext` JavaFX/консоли.

## 5. REST endpoints и права

Роли:

| Роль | Возможности |
|---|---|
| `VIEWER` | Чтение сотрудников, заявок и статистики |
| `EDITOR` | Чтение, CRUD сотрудников/заявок и Excel-экспорт |
| `ADMIN` | Возможности EDITOR, создание аккаунтов и `/api/admin/**` |

Фильтры и ограничения реализованы в
[`SecurityConfiguration`](../src/main/java/com/office/supplies/web/security/SecurityConfiguration.java).
UI скрывает управляющие формы для VIEWER, но фактическую защиту всегда
обеспечивает сервер: скрытая кнопка — не механизм авторизации.

### Аутентификация

| Метод | Путь | Результат |
|---|---|---|
| `POST` | `/api/auth/login` | Проверить логин/пароль; вернуть access JWT и refresh token |
| `POST` | `/api/auth/refresh` | Однократно ротировать refresh token и выдать новую пару |
| `POST` | `/api/auth/logout` | Отозвать refresh-сессию |
| `GET` | `/api/auth/me` | Данные текущего пользователя и признак обязательной смены пароля |
| `POST` | `/api/auth/change-password` | Сменить пароль и отозвать все refresh-сессии пользователя |
| `POST` | `/api/auth/accounts` | Создать пользователя (только ADMIN) |

Публичные без токена только login, refresh и logout. `/me`, смена пароля и
бизнес-endpoints требуют Bearer access token.

### Сотрудники

| Метод | Путь | Доступ |
|---|---|---|
| `GET` | `/api/employees` | VIEWER, EDITOR, ADMIN |
| `GET` | `/api/employees/{id}` | VIEWER, EDITOR, ADMIN |
| `POST` | `/api/employees` | EDITOR, ADMIN |
| `PUT` | `/api/employees/{id}` | EDITOR, ADMIN |
| `PATCH` | `/api/employees/{id}/active` | EDITOR, ADMIN |
| `DELETE` | `/api/employees/{id}` | EDITOR, ADMIN |

Удаление не пройдёт, если на сотрудника ссылаются заявки; в таком случае
обычно используют деактивацию.

### Заявки и позиции

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/requests` | Поиск и фильтрация списка заявок |
| `GET` | `/api/requests/{id}` | Полная заявка, позиции и доступные переходы |
| `POST` | `/api/requests` | Создать заявку с одной или несколькими позициями |
| `PUT` | `/api/requests/{id}` | Изменить дату и комментарий |
| `PATCH` | `/api/requests/{id}/status` | Изменить статус разрешённым переходом |
| `DELETE` | `/api/requests/{id}` | Удалить заявку, если разрешает её статус |
| `POST` | `/api/requests/{id}/items` | Добавить позицию |
| `PUT` | `/api/requests/{id}/items/{itemId}` | Изменить позицию |
| `DELETE` | `/api/requests/{id}/items/{itemId}` | Удалить позицию |

Все эти операции требуют EDITOR или ADMIN, кроме GET, который разрешён и
VIEWER.

### Статистика, экспорт, администрирование

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/statistics/overall` | Общие количества и суммы |
| `GET` | `/api/statistics/statuses` | Статистика по статусам |
| `GET` | `/api/statistics/categories?limit=10` | Топ категорий |
| `GET` | `/api/statistics/employees?limit=10` | Топ сотрудников |
| `GET` | `/api/statistics/monthly?months=12` | Динамика по месяцам |
| `GET` | `/api/export/requests.xlsx` | Excel по фильтрам; EDITOR/ADMIN |
| `POST` | `/api/admin/seed` | Демо-данные только для ADMIN |

## 6. JWT, refresh-сессии и Spring Security

### Access JWT

При успешном login
[`JwtService`](../src/main/java/com/office/supplies/web/auth/JwtService.java)
создаёт подписанный JWT. В claims находятся:

- `sub` — username;
- `role` — `VIEWER`, `EDITOR` или `ADMIN`;
- `pwd_change` — надо ли принудительно сменить временный пароль;
- стандартные `iat` и `exp` — время выдачи и окончания срока действия.

По умолчанию access JWT живёт 15 минут. Секрет задаётся через `JWT_SECRET` в
Base64 и должен декодироваться минимум в 32 байта. Подпись — HMAC SHA-256.

JWT **подписан, но не зашифрован**: его payload можно прочитать, поэтому туда
нельзя класть пароль, парольный хеш или другие секреты. Сервер проверяет подпись
и `exp`, клиент обычно передаёт JWT так:

```http
Authorization: Bearer <accessToken>
```

### Refresh token и server-side session

Refresh token — случайное значение, сгенерированное `SecureRandom`. Само значение
возвращается клиенту, но в таблице `auth_sessions` хранится только SHA-256 hash.
При refresh сервер блокирует активную сессию, отзывает старую и в той же
Hibernate-транзакции вставляет новую. Старый refresh token после этого повторно
использовать нельзя. По умолчанию срок refresh-сессии — 7 дней, верхний предел
настройки — 30 дней.

Logout отзывает сессию в БД. Смена пароля меняет хеш пароля, сбрасывает состояние
lockout и отзывает все активные refresh-сессии пользователя.

### Фильтр и principal

[`JwtAuthenticationFilter`](../src/main/java/com/office/supplies/web/security/JwtAuthenticationFilter.java)
— `OncePerRequestFilter`, который:

1. читает `Authorization`;
2. извлекает Bearer JWT;
3. вызывает `JwtService.parse`;
4. если токен валиден — создаёт `AuthPrincipal` и кладёт Authentication в
   Spring `SecurityContext`;
5. выставляет authority вида `ROLE_ADMIN`;
6. ограничивает пользователя, если `mustChangePassword=true`.

Временный пароль разрешено сменить и проверить `/me`, но доступ к остальным
бизнес-операциям закрывается до смены пароля. Роль записана в JWT и считается
действительной до истечения токена; поэтому после изменения роли старый access
token теоретически сохраняет прежние claims до `exp`.

### Защита паролей и lockout

- Пароль проверяется по политике: длина 12–72 UTF-8 байта, lowercase,
  uppercase, цифра и спецсимвол.
- Пароль кодируется BCrypt с cost 12.
- В ответах API никогда не возвращается пароль или BCrypt hash.
- Пять неправильных попыток входа в 15-минутном окне блокируют аккаунт на
  15 минут.
- Ошибки login не раскрывают, существует ли username.

### Создание пользователей

1. Bootstrap ADMIN создаётся при старте только если заданы обе настройки:
   `BOOTSTRAP_ADMIN_USERNAME` и `BOOTSTRAP_ADMIN_PASSWORD`.
2. Дальше ADMIN может вызвать `POST /api/auth/accounts`, передав username,
   временный password и роль.
3. Пароль сразу BCrypt-хешируется.
4. Новому пользователю ставится `must_change_password=true`.
5. Первоначальный JWT даёт доступ только к `/me`, смене пароля и завершению/
   обновлению auth-сессии.

## 7. Hibernate, JPA и устройство хранения

### JPA — стандарт, Hibernate — реализация

- **JPA** (сейчас Jakarta Persistence) задаёт стандарт аннотаций и операций:
  `@Entity`, `@Id`, `@ManyToOne`, `EntityManager` и правила отображения объектов
  в таблицы.
- **Hibernate ORM** — конкретная реализация этого стандарта. В приложении
  используется Hibernate `SessionFactory`/`Session` напрямую.
- **Hibernate не равен SQL-free**: ORM генерирует SQL для entity-операций, а
  при необходимости репозиторий может отправить native SQL через Hibernate API.
- **Spring Data JPA здесь не используется**: нет `JpaRepository`-интерфейсов и
  автогенерируемых методов. Репозитории вручную открывают Hibernate Session и
  выполняют HQL/JPQL, Criteria API или native SQL.

`SessionFactory` создаётся один раз как Spring bean и разделяется между
репозиториями. Она потокобезопасна. На отдельную операцию
[`HibernateRepositorySupport`](../src/main/java/com/office/supplies/repository/hibernate/HibernateRepositorySupport.java)
открывает короткоживущую `Session`; для записи открывает транзакцию, делает
commit, а при исключении — rollback. Сессия закрывается в `try`-with-resources.

Ошибки Hibernate оборачиваются в доменное `DataAccessException`; REST advice
логирует ошибку и возвращает безопасный HTTP 500 без SQL и stack trace клиенту.

### JPA entities

Persistence entities находятся в
[`repository/hibernate/entity`](../src/main/java/com/office/supplies/repository/hibernate/entity/).
Это классы отображения таблиц, а не входные DTO и не доменные модели.

| Entity | Таблица | Важные детали |
|---|---|---|
| `HibernateEmployeeEntity` | `employees` | ФИО, email, отдел, должность, active. `created_at` читается из БД (`insertable=false, updatable=false`). |
| `HibernateSupplyRequestEntity` | `supply_requests` | `@ManyToOne` к сотруднику; `@OneToMany` к позициям с `cascade=ALL`, `orphanRemoval=true`, сортировка `id ASC`. |
| `HibernateSupplyItemEntity` | `supply_items` | `@ManyToOne` к заявке; `BigDecimal unitPrice` с precision/scale; ссылка задаётся с обеих сторон через `request.addItem(item)`. |
| `HibernateAppUserEntity` | `app_users` | username, BCrypt hash, роль как строковый enum, флаг обязательной смены, счётчик попыток и lockout timestamps. |
| `HibernateAuthSessionEntity` | `auth_sessions` | `@ManyToOne` к пользователю, SHA-256 hash refresh token, expiry и revoked timestamp. |

Связи:

```text
employees 1 ───── * supply_requests 1 ───── * supply_items
app_users  1 ───── * auth_sessions
```

У `supply_requests` — много позиций. `cascade=ALL` и `orphanRemoval=true`
позволяют сохранять/удалять дочерние позиции вместе с заявкой в соответствующих
сценариях. При этом бизнес-сервис всё равно отдельно проверяет правила
редактирования и удаления.

### Реализации репозиториев для REST

В `CoreConfiguration` Spring привязывает интерфейсы к этим реализациям:

| Интерфейс | REST-реализация | Основные техники |
|---|---|---|
| `EmployeeRepository` | `HibernateEmployeeRepository` | HQL, Criteria для фильтров, Hibernate mutation query |
| `SupplyRequestRepository` | `HibernateSupplyRequestRepository` | HQL, Criteria/native SQL для списка и выборочных обновлений |
| `StatisticsRepository` | `HibernateStatisticsRepository` | агрегирующие native SQL через Hibernate |
| auth repository | `AuthAccountRepository` | HQL по entity, Hibernate mutations; PostgreSQL native query для lockout и bootstrap insert |

Native SQL в Hibernate-репозитории по-прежнему проходит через Hibernate
`Session` и участвует в его транзакции; это не использование `JdbcTemplate`.
Отдельное исключение — bootstrap схемы и импорт seed-файла, которые выполняют
SQL через JDBC-инфраструктуру.

### Зачем есть несколько видов моделей

Один и тот же бизнес-смысл представлен разными типами, потому что у них разные
задачи:

1. **Entity** отражает таблицу, связи и детали persistence.
2. **Domain model** отражает сущность предметной области, которую используют
   сервисы, JavaFX, консоль и REST.
3. **Input model** описывает данные, передаваемые в сервис на создание/изменение.
4. **API DTO** — стабильный HTTP/JSON-контракт. Входные DTO содержат Jakarta
   Validation и Swagger schema; response DTO не раскрывают внутреннюю структуру
   entity.
5. **Filter/query model** переносит параметры поиска.
6. **Statistics model** переносит результаты расчётов.

[`HibernateModelMapper`](../src/main/java/com/office/supplies/repository/hibernate/HibernateModelMapper.java)
преобразует entity в доменные объекты внутри persistence-слоя.
[`ApiMapper`](../src/main/java/com/office/supplies/web/mapper/ApiMapper.java)
преобразует API DTO и domain model на границе HTTP.

Такое разделение не даёт Jackson сериализовать Hibernate proxy/lazy-связи
напрямую, не связывает JSON-контракт с таблицами и позволяет не возвращать
парольные хеши или внутренние поля.

## 8. Каталог предметных моделей и DTO

### Domain models: `com.office.supplies.model`

| Модель | Назначение и основные поля |
|---|---|
| `Employee` | Полное доменное чтение сотрудника: `id`, `fullName`, `email`, `department`, `position`, `active`, `createdAt`. |
| `EmployeeInput` | Данные создания/редактирования сотрудника: `fullName`, `email`, `department`, `position`; ID и timestamps задаёт система. |
| `SupplyRequest` | Заявка: ID, сотрудник, дата, статус, комментарий, timestamps, `List<SupplyItem>`. Список копируется; `total()` и `itemCount()` вычисляются. |
| `RequestInput` | Вход сервиса для создания: `employeeId`, дата, комментарий, список `SupplyItemInput`; список копируется. |
| `RequestSummary` | Лёгкая строка списка/экспорта: заявка, сотрудник, дата, статус, число позиций, сумма, комментарий. |
| `SupplyItem` | Сохранённая позиция: ID, request ID, название, категория, количество, единица, цена, createdAt. `lineTotal()` рассчитывает количество × цену. |
| `SupplyItemInput` | Поля позиции до сохранения: название, категория, количество, единица, цена. |
| `EmployeeFilter` | Поиск, активность, поле и направление сортировки; по умолчанию ФИО ASC. |
| `RequestFilter` | Поиск, статус, employee ID, диапазон даты/суммы, сортировка; по умолчанию дата DESC. |
| `EmployeeSortField` | `FULL_NAME`, `DEPARTMENT`, `ACTIVE`, `CREATED_AT`. |
| `RequestSortField` | `DATE`, `STATUS`, `TOTAL`, `EMPLOYEE`, `ID`. |
| `SortDirection` | `ASC` или `DESC`. |
| `RequestStatus` | Статус, человекочитаемое имя и бизнес-переходы; также решает, редактируема ли заявка и можно ли её удалить. |

Статусы и переходы:

```text
NEW       → APPROVED, REJECTED, CANCELLED
APPROVED  → COMPLETED, CANCELLED
REJECTED  → конечный статус
COMPLETED → конечный статус
CANCELLED → конечный статус
```

Редактировать шапку и позиции можно только у `NEW`. Удалять заявку можно в
`NEW`, `REJECTED` и `CANCELLED`. Согласованную заявку нельзя редактировать или
удалить. Эти правила проверяются сервисом, а не только UI.

### Статистические domain models: `com.office.supplies.model.stats`

| Модель | Поля |
|---|---|
| `OverallStats` | Счётчики сотрудников/активных/заявок/позиций, общая сумма и средняя сумма заявки |
| `StatusStat` | Статус, количество заявок и сумма |
| `CategoryStat` | Категория, число строк-позиций, общее количество единиц и сумма |
| `EmployeeStat` | ID/имя/отдел сотрудника, число заявок и сумма |
| `MonthlyStat` | `YearMonth`, количество заявок и сумма |

### Входные и выходные REST DTO

Пакет: [`web/dto`](../src/main/java/com/office/supplies/web/dto/).

| DTO | Смысл |
|---|---|
| `EmployeeRequest` | Входные поля сотрудника, bean-validation: обязательные значения, длина, email |
| `EmployeeResponse` | Сотрудник для JSON: публичные поля и timestamps |
| `ActiveChangeRequest` | Boolean `active` для PATCH |
| `RequestCreateRequest` | `employeeId`, дата, комментарий и список позиций для POST |
| `RequestHeaderRequest` | Новая дата и комментарий для PUT заявки |
| `ItemRequest` | Входные поля позиции, с валидацией количества/цены/строк |
| `ItemResponse` | Позиция с ID, request ID, стоимостью строки и timestamp |
| `StatusChangeRequest` | Целевой enum `RequestStatus` |
| `RequestSummaryResponse` | Строка списка, включая display-name статуса, количество и сумму |
| `RequestResponse` | Полная заявка, позиции, общая сумма, флаги `editable`/`deletable` и `allowedTransitions` |
| `OverallStatsResponse` | JSON-сводка |
| `StatusStatResponse` | Статистика статусов и их отображаемое имя |
| `CategoryStatResponse` | Статистика категорий |
| `EmployeeStatResponse` | Статистика сотрудников |
| `MonthlyStatResponse` | Статистика месяца; месяц в JSON строкой |
| `SeedResponse` | Сколько сотрудников, заявок и позиций было добавлено |

Auth DTO объявлены рядом с [`AuthController`](../src/main/java/com/office/supplies/web/auth/AuthController.java):

- `LoginRequest`, `RefreshRequest`, `ChangePasswordRequest`,
  `CreateAccountRequest` — входные запросы;
- `UserResponse` — безопасное представление аккаунта, без password hash;
- `TokenPair` — access token, refresh token и время жизни access token.

Внутренние auth-модели:

- `UserAccount` — результат загрузки аккаунта для auth-сервиса;
- `AuthPrincipal` — username, роль и признак обязательной смены пароля из JWT;
- `AccountRole` — enum `VIEWER`, `EDITOR`, `ADMIN`.

## 9. Валидация, бизнес-ошибки и HTTP-ответы

Валидация происходит на нескольких уровнях:

1. Spring/Jackson преобразует JSON/query string в типы. Некорректный JSON или
   enum не доходит до сервиса.
2. `@Valid` и Bean Validation проверяют форму входного DTO: обязательность,
   длины, email, диапазоны.
3. Сервис проверяет бизнес-инварианты: активность сотрудника, допустимость
   статуса, уникальность позиции, запрет удалить последнюю позицию и т.п.
4. PostgreSQL constraints защищают целостность данных и при обходе приложения.

[`GlobalExceptionHandler`](../src/main/java/com/office/supplies/web/error/GlobalExceptionHandler.java)
преобразует ошибки в `ProblemDetail` / RFC 7807 с полями `type`, `title`,
`status`, `detail`, `instance`, `timestamp`; ошибки bean validation также
получают map `errors`.

| HTTP | Типичный смысл |
|---|---|
| `200 OK` | Успешное чтение/изменение, когда возвращается ресурс |
| `201 Created` | Создан сотрудник, заявка, позиция или аккаунт; для ресурсов указывают `Location` |
| `204 No Content` | Успешное удаление или операция без response body |
| `400 Bad Request` | Bean validation, неверный JSON, неправильный enum/параметр |
| `401 Unauthorized` | Не передан/невалиден JWT, неверные login credentials или refresh token |
| `403 Forbidden` | Валидная identity, но нет нужной роли; либо не выполнена обязательная смена пароля |
| `404 Not Found` | Не найден сотрудник, заявка или другой объект |
| `409 Conflict` | Например, такой username уже зарегистрирован |
| `422 Unprocessable Entity` | Запрос формально корректен, но нарушает бизнес-правило |
| `500 Internal Server Error` | Ошибка persistence/экспорта/непредвиденная ошибка; детали логируются, но не раскрываются |

Примечание: security filter отклоняет невалидную аутентификацию до MVC.
Такой ответ может быть пустым `401`, в отличие от `ProblemDetail`, созданного
контроллером/advice.

## 10. Пример сценария: пользователь меняет заявку в веб-интерфейсе

Предположим, редактор вошёл в систему и хочет поменять дату, комментарий и одну
позицию заявки №42 со статусом `NEW`.

### Шаг 0. Вход (один раз на сессию)

```http
POST /api/auth/login
Content-Type: application/json

{"username":"<editor-login>","password":"<editor-password>"}
```

Spring разрешает login без токена. `AuthService` находит аккаунт через
`AuthAccountRepository`/Hibernate, проверяет BCrypt и lockout. При успехе
сервис выдаёт подписанный JWT и случайный refresh token, в БД сохраняет только
hash refresh token. Клиент хранит access token в памяти, а refresh token —
в сессии браузера.

### Шаг 1. UI открывает список заявок

```http
GET /api/requests?sortBy=DATE&direction=DESC
Authorization: Bearer <accessToken>
```

`JwtAuthenticationFilter` валидирует JWT, роль `EDITOR` допускается правилом
GET `/api/requests/**`. Контроллер создаёт `RequestFilter`; доменный
`RequestController` передаёт его `RequestService`; репозиторий строит запрос и
возвращает `RequestSummary` list. `ApiMapper` преобразует список в
`RequestSummaryResponse`, Spring/Jackson сериализует его как JSON.

### Шаг 2. UI загружает подробности для редактора

```http
GET /api/requests/42
Authorization: Bearer <accessToken>
```

`HibernateSupplyRequestRepository.findById` загружает заявку вместе с
сотрудником и позициями (fetch join), пока Hibernate `Session` открыта.
Entity преобразуются в `SupplyRequest` и `SupplyItem`. `ApiMapper` формирует
`RequestResponse`, в том числе `editable`, `deletable` и `allowedTransitions`.
Для `NEW` ответ сообщает, что заявку можно редактировать.

### Шаг 3. Изменить шапку

```http
PUT /api/requests/42
Authorization: Bearer <accessToken>
Content-Type: application/json

{"requestDate":"2026-11-28","comment":"Срочное пополнение склада"}
```

REST-контроллер валидирует `RequestHeaderRequest`, затем вызывает
`RequestController.updateHeader`. Сервис повторно загружает заявку и вызывает
`requireEditable`: если статус не `NEW`, операция завершается business error.
После нормализации комментария Hibernate repository обновляет дату/комментарий
и `updated_at` в транзакции. REST-контроллер снова читает ресурс и возвращает
обновлённую полную заявку.

### Шаг 4. Изменить позицию

```http
PUT /api/requests/42/items/105
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "name":"Бумага А4, 500 листов",
  "category":"Бумага",
  "quantity":25,
  "unit":"пачка",
  "unitPrice":349.90
}
```

`ItemRequest` проверяется Bean Validation. Затем сервис проверяет, что заявка
ещё `NEW`, позиция №105 принадлежит именно заявке №42, поля нормализованы и
название не повторяет другую позицию в той же заявке. Hibernate загружает
entity позиции, меняет её поля и коммитит транзакцию. Успешный endpoint
возвращает `204 No Content`; UI после этого повторно запрашивает детали и
список, чтобы показать обновлённую сумму.

### Что если статус уже `APPROVED`

`GET /api/requests/42` вернёт `editable=false`. UI отключит редактирование, но
это только UX. Если клиент вручную отправит PUT, сервер всё равно проверит
статус в сервисе и вернёт `422 Unprocessable Entity`. Ни Swagger, ни браузер не
могут обойти бизнес-правила сервера.

## 11. Пример сценария: смена статуса

Для новой заявки доступные переходы возвращаются полем `allowedTransitions`.
Клиент выбирает `APPROVED` и вызывает:

```http
PATCH /api/requests/42/status
Authorization: Bearer <accessToken>
Content-Type: application/json

{"status":"APPROVED"}
```

`StatusChangeRequest` проверяет наличие статуса. `RequestService.changeStatus`
проверяет:

1. заявка существует;
2. target status не null и не равен текущему;
3. переход разрешён `RequestStatus.canTransitionTo`;
4. сумма больше нуля при согласовании.

Hibernate выполняет обновление статуса и `updated_at` в транзакции. В ответ
возвращается полная заявка уже с новым статусом, доступными следующими
переходами и новыми `editable/deletable`.

## 12. Пример сценария: access token истёк

1. API запрос с истёкшим JWT получает `401`.
2. UI отправляет `POST /api/auth/refresh` с refresh token.
3. Hibernate находит активную сессию и блокирует её строку для обновления.
4. В рамках одной транзакции старую сессию помечают revoked, создают новую с
   новым hash и expiry.
5. Ответ содержит новый access JWT и новый refresh token.
6. UI повторяет исходный API-запрос ровно один раз с новым access JWT.

Если refresh token уже отозван, истёк или был использован, сервер не выдаёт
новые токены: клиент должен войти снова.

## 13. Swagger / OpenAPI

OpenAPI генерируется Springdoc из Spring MVC mappings и метаданных в
[`OpenApiConfiguration`](../src/main/java/com/office/supplies/web/config/OpenApiConfiguration.java),
`@Tag`, `@Operation`, `@Parameter`, `@Schema` и `@SecurityRequirement`.
Swagger UI — интерактивный клиент API, не отдельная реализация бизнес-логики.

Для проверки защищённых операций:

1. Открыть `/swagger-ui.html`.
2. Выполнить `POST /api/auth/login` и передать credentials.
3. Скопировать `accessToken` из ответа.
4. Нажать **Authorize** и вставить access token без `Bearer ` — схему задаёт
   HTTP Bearer, префикс добавляет Swagger.
5. Выбрать endpoint и нажать **Try it out** → **Execute**.

У login/refresh/logout нет требования Bearer, но `/me`, заявки, сотрудники,
статистика и экспорт показывают security scheme. Request/response DTO
документированы и снабжены валидационными ограничениями/примерами.

## 14. Конфигурация, которую полезно помнить

| Настройка | Источник | Назначение |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | env или `config.properties` | PostgreSQL |
| `SERVER_PORT` | env | HTTP-порт, default `8080` |
| `JWT_SECRET` | env/secret manager | Base64 HMAC key, минимум 32 байта после декодирования |
| `JWT_ACCESS_TTL` | env | Access TTL, default `PT15M`, максимум 1 час |
| `JWT_REFRESH_TTL` | env | Refresh TTL, default `P7D`, максимум 30 дней |
| `BOOTSTRAP_ADMIN_USERNAME` и `BOOTSTRAP_ADMIN_PASSWORD` | env/secret manager | Необязательное создание начального ADMIN |
| `EXPORT_DIR` | env или `config.properties` | Папка для файлов Excel |

Не помещать JWT secret, пароли и реальные refresh/access tokens в репозиторий,
скриншоты Swagger или логи.

## 15. Что тестируется

Тесты разделены по уровню:

- `EmployeeServiceTest`, `RequestServiceTest`, `StatisticsServiceTest` —
  бизнес-правила независимо от Spring и UI.
- `EmployeeRestControllerTest`, `RequestRestControllerTest`,
  `StatisticsRestControllerTest` — MVC-контракт с mock dependencies.
- `SpringApiIntegrationTest` — полный Spring контекст, реальные Hibernate
  repositories и PostgreSQL в Testcontainers; включая auth lifecycle и
  OpenAPI security metadata.
- `HibernateRepositoriesIntegrationTest` — интеграционная проверка Hibernate
  repository implementations на PostgreSQL.
- `PostgresIntegrationTest` — исходная JDBC persistence/schema для консоли и
  JavaFX.

Обычная команда:

```bash
mvn test
```

Если Docker недоступен, Testcontainers-тесты настроены пропускаться;
unit- и MVC-тесты всё равно запускаются.

## 16. Частые вопросы на защите

**Почему не отдать Hibernate entity напрямую в JSON?**  
Чтобы HTTP-контракт не зависел от структуры таблиц, не раскрывал внутренние
поля и не сериализовал lazy proxy/циклические связи. Поэтому entity → domain →
response DTO через mapper.

**Что такое `SessionFactory` и `Session`?**  
`SessionFactory` — дорогой долгоживущий и потокобезопасный объект настройки
Hibernate и создания сессий. `Session` — короткоживущий unit of work для
конкретного чтения или транзакции.

**Hibernate — это JPA?**  
JPA — спецификация; Hibernate — её ORM-реализация. В проекте используются JPA
annotations на entity и Hibernate API для Session/queries. Spring Data JPA
репозиториев здесь нет.

**Значит ли Hibernate, что SQL нигде не видно?**  
Нет. Hibernate генерирует SQL для ORM-запросов; агрегаты и отдельные операции
используют native SQL через Hibernate Session. Это позволяет применить
PostgreSQL-функции, но не превращает вызов в `JdbcTemplate`.

**Почему есть JDBC, если REST на Hibernate?**  
JDBC-репозитории остаются для JavaFX и консоли. REST через `CoreConfiguration`
подключает Hibernate-реализации. Существующий bootstrap схемы и импорт demo
SQL остаются JDBC-механизмом — это отдельный инфраструктурный exception.

**Где настоящая проверка ролей?**  
На сервере, в Spring Security filter chain и matcher rules. Фронтенд лишь
скрывает недоступные элементы; API-права не зависят от того, что отрисовал UI.

**Что делает mapper?**  
Преобразует типы на границах: `EmployeeRequest` → `EmployeeInput` перед
сервисом и `Employee` → `EmployeeResponse` перед JSON. Это сохраняет изоляцию
HTTP-формата, предметной области и persistence.

**Почему смена статуса — PATCH, а изменение шапки — PUT?**  
PATCH отражает частичное изменение одного атрибута (статуса). PUT здесь
обновляет фиксированный набор полей шапки заявки: дату и комментарий.

**Почему при редактировании `APPROVED` приходит 422, а не 403?**  
403 относится к отсутствию роли/доступа. Пользователь с ролью EDITOR
авторизован, но конкретное изменение запрещено состоянием бизнес-объекта; это
ошибка бизнес-правила и отображается как 422.

## 17. Файлы, которые удобно открыть при демонстрации

| Что показать | Файл |
|---|---|
| Spring Boot entry point | [`OfficeSuppliesSpringApplication`](../src/main/java/com/office/supplies/web/OfficeSuppliesSpringApplication.java) |
| Сборка Spring beans и Hibernate | [`CoreConfiguration`](../src/main/java/com/office/supplies/web/config/CoreConfiguration.java) |
| URL и HTTP methods заявок | [`RequestRestController`](../src/main/java/com/office/supplies/web/RequestRestController.java) |
| Бизнес-правила заявки | [`RequestService`](../src/main/java/com/office/supplies/service/RequestService.java) |
| Hibernate persistence заявки | [`HibernateSupplyRequestRepository`](../src/main/java/com/office/supplies/repository/hibernate/HibernateSupplyRequestRepository.java) |
| JWT и пароли | [`AuthService`](../src/main/java/com/office/supplies/web/auth/AuthService.java), [`JwtService`](../src/main/java/com/office/supplies/web/auth/JwtService.java) |
| Фильтр и роли | [`JwtAuthenticationFilter`](../src/main/java/com/office/supplies/web/security/JwtAuthenticationFilter.java), [`SecurityConfiguration`](../src/main/java/com/office/supplies/web/security/SecurityConfiguration.java) |
| OpenAPI metadata | [`OpenApiConfiguration`](../src/main/java/com/office/supplies/web/config/OpenApiConfiguration.java) |
| RFC 7807 errors | [`GlobalExceptionHandler`](../src/main/java/com/office/supplies/web/error/GlobalExceptionHandler.java) |
| Таблицы/ограничения БД | [`schema.sql`](../src/main/resources/db/schema.sql) |
