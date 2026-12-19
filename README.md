# Office Supplies Management — КР №1 + КР №2 + КР №3 + КР №4

Система управления заявками на офисные материалы: PostgreSQL, JDBC, JavaFX,
консоль и **Spring Boot REST API**. Все интерфейсы работают поверх одного
предметного ядра, поэтому бизнес-правила не дублируются.

Проект развивается последовательно:

- **КР №1** — Java 21, JDBC, PostgreSQL, CRUD, бизнес-правила, поиск, статистика,
  Excel-экспорт, демо-данные и SQL-скрипты.
- **КР №2** — полноценный JavaFX-интерфейс поверх тех же контроллеров и сервисов:
  таблицы, фильтры, формы, диалоги, график, обработка ошибок и CSS-оформление.
- **КР №3** — Spring Boot REST API: DI-контейнер, Java-конфигурация, типизированные
  свойства, Bean Validation, единая обработка ошибок RFC 7807, OpenAPI/Swagger UI,
  Actuator и интеграционные тесты на Testcontainers.
- **КР №4** — расширение REST API для мобильного клиента (серверная пагинация, фильтры,
  архив/восстановление/окончательное удаление, теги, заметки, массовые операции,
  CSV-импорт/экспорт, расширенная аналитика, администрирование пользователей и аудит)
  и нативный **Android-клиент** на Java в каталоге `android-client/`.

## Содержание

- [Возможности](#возможности)
- [Интерфейс JavaFX](#интерфейс-javafx)
- [REST API (КР №3)](#rest-api-кр-3)
- [Мобильный backend и Android-клиент (КР №4)](#мобильный-backend-и-android-клиент-кр-4)
- [Сборка и запуск Android-приложения в Android Studio](#сборка-и-запуск-android-приложения-в-android-studio)
- [Подробный гайд REST/Spring/Hibernate](docs/REST-SPRING-HIBERNATE-DEFENSE.md)
- [Технологии](#технологии)
- [Быстрый старт](#быстрый-старт)
- [Конфигурация](#конфигурация)
- [Консольный режим](#консольный-режим)
- [Бизнес-правила](#бизнес-правила)
- [Поиск, фильтрация и сортировка](#поиск-фильтрация-и-сортировка)
- [Статистика](#статистика)
- [Excel-экспорт](#excel-экспорт)
- [Архитектура](#архитектура)
- [Структура проекта](#структура-проекта)
- [База данных и ER-диаграмма](#база-данных-и-er-диаграмма)
- [SQL-скрипты](#sql-скрипты)
- [Тестирование](#тестирование)
- [Проверенные сценарии](#проверенные-сценарии)
- [Ограничения](#ограничения)

## Возможности

- **Сотрудники**: создание, просмотр, редактирование, поиск, фильтрация по активности,
  сортировка, активация/деактивация и удаление с проверкой связанных заявок.
- **Заявки**: создание с несколькими позициями, просмотр, изменение даты/комментария,
  управление позициями, смена статуса по допустимым переходам, удаление.
- **Позиции заявки**: добавление, редактирование, удаление; запрет дублей и удаления
  последней позиции; автоматический расчёт стоимости строки и итога заявки.
- **Поиск и фильтрация**: по сотруднику, email, комментарию, названию позиции и категории;
  по статусу, сотруднику, диапазону дат и сумме.
- **Сортировка**: по дате, статусу, сумме, сотруднику и номеру заявки; для сотрудников —
  по ФИО, отделу, активности и дате добавления.
- **Статистика**: общая сводка, распределение по статусам, топ категорий, топ сотрудников,
  статистика по месяцам (включая месяцы без заявок).
- **Excel-экспорт**: XLSX с листами «Заявки» и «Позиции», итоговыми строками,
  автофильтром, закреплённой шапкой и денежными/датовыми форматами.
- **Три интерфейса**: JavaFX (основной), консоль (резервный/автоматизация) и REST API
  со Swagger UI и веб-интерфейсом управления.
- **Демонстрационные данные**: 11 сотрудников, 14 заявок и 38 позиций, покрывающих все
  статусы и разные периоды; добавляются из меню JavaFX, командой `--seed` или
  `POST /api/admin/seed`.
- **Надёжность**: транзакционное создание заявки с позициями, валидация на уровне сервисов,
  Bean Validation на уровне API и ограничения целостности на уровне PostgreSQL.

## Интерфейс JavaFX

Главное окно содержит три вкладки и общую строку состояния.

### Вкладка «Заявки»

- Панель фильтров: поиск, статус, сотрудник, даты «с»/«по», сумма «от»/«до»,
  сортировка и направление.
- Таблица заявок: номер, дата, сотрудник, отдел, статус-бейдж, число позиций,
  сумма и комментарий.
- Панель деталей: реквизиты заявки, таблица позиций и итог.
- Действия: создать заявку, изменить дату/комментарий, добавить/изменить/удалить
  позицию, применить допустимый статус, удалить заявку, экспортировать текущую выборку.
- Недоступные действия отключаются в зависимости от статуса заявки.

### Вкладка «Сотрудники»

- Поиск по ФИО, email, отделу и должности.
- Фильтр «все / активные / неактивные» и сортировка.
- Таблица с бейджем активности и датой добавления.
- Создание, редактирование, активация/деактивация и удаление сотрудника.
- Двойной щелчок по строке открывает редактирование.

### Вкладка «Статистика»

- Пять сводных карточек: сотрудники, заявки, позиции, общая стоимость, средняя заявка.
- Столбчатая диаграмма суммы заявок по месяцам с подсказками при наведении.
- Таблицы по статусам, топ-10 категорий и топ-10 сотрудников.
- Выбор периода от 1 до 60 месяцев и кнопка обновления.

### Общие элементы

- Меню «Файл» (экспорт, выход), «Сервис» (обновление, демо-данные), «Справка».
- Горячие клавиши: `Ctrl/Cmd+E` — экспорт, `Ctrl/Cmd+R` — обновление,
  `Ctrl/Cmd+Q` — выход.
- Единое CSS-оформление, цветовые бейджи статусов, диалоги подтверждения и ошибок.
- Денежные суммы и даты отображаются в русской локали.

UI не содержит SQL и бизнес-логики: все операции выполняются через существующие
контроллеры и сервисы.

## REST API (КР №3)

Spring Boot-приложение стартует в том же JAR, что JavaFX и консоль:

```bash
java -jar target/office-supplies-management.jar --web
# другой порт:
java -jar target/office-supplies-management.jar --web --server.port=9090
# или без сборки JAR:
mvn spring-boot:run
```

После запуска доступны:

| Адрес | Назначение |
|---|---|
| `http://localhost:8080/` | Веб-интерфейс: сводка, управление сотрудниками и заявками |
| `http://localhost:8080/swagger-ui.html` | Swagger UI |
| `http://localhost:8080/v3/api-docs` | OpenAPI-спецификация в JSON |
| `http://localhost:8080/actuator/health` | Проверка состояния приложения |
| `http://localhost:8080/actuator/info` | Информация о приложении |

### Основные endpoints

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/employees` | Список сотрудников (`query`, `active`, `sortBy`, `direction`) |
| `GET` | `/api/employees/{id}` | Сотрудник по ID |
| `POST` | `/api/employees` | Создание сотрудника |
| `PUT` | `/api/employees/{id}` | Редактирование сотрудника |
| `PATCH` | `/api/employees/{id}/active` | Активация/деактивация |
| `DELETE` | `/api/employees/{id}` | Удаление сотрудника без заявок |
| `GET` | `/api/requests` | Список заявок с фильтрами и сортировкой |
| `GET` | `/api/requests/{id}` | Заявка с позициями и допустимыми переходами |
| `POST` | `/api/requests` | Создание заявки с позициями |
| `PUT` | `/api/requests/{id}` | Изменение даты/комментария |
| `PATCH` | `/api/requests/{id}/status` | Смена статуса |
| `DELETE` | `/api/requests/{id}` | Удаление заявки |
| `POST` | `/api/requests/{id}/items` | Добавление позиции |
| `PUT` | `/api/requests/{id}/items/{itemId}` | Редактирование позиции |
| `DELETE` | `/api/requests/{id}/items/{itemId}` | Удаление позиции |
| `GET` | `/api/statistics/overall` | Общая сводка |
| `GET` | `/api/statistics/statuses` | Статистика по статусам |
| `GET` | `/api/statistics/categories?limit=10` | Топ категорий |
| `GET` | `/api/statistics/employees?limit=10` | Топ сотрудников |
| `GET` | `/api/statistics/monthly?months=12` | Статистика по месяцам |
| `GET` | `/api/export/requests.xlsx` | Excel-выгрузка выборки |
| `POST` | `/api/admin/seed` | Демонстрационные данные в пустую БД |

Полные примеры запросов — в [`docs/api.http`](docs/api.http).

В Swagger UI (`/swagger-ui.html`) сначала вызовите `POST /api/auth/login`,
скопируйте значение `accessToken` из ответа, нажмите **Authorize** и вставьте
токен без префикса `Bearer`. Swagger добавит заголовок автоматически.

### Аутентификация и роли

REST API требует JWT для бизнес-операций. Доступны роли `VIEWER` (чтение,
списки, статистика), `EDITOR` (чтение, CRUD и Excel-экспорт) и `ADMIN`
(всё перечисленное, управление учётными записями и `/api/admin/**`).
Администратор создаёт пользователя `POST /api/auth/accounts` с JSON
`{"username":"...","password":"...","role":"VIEWER|EDITOR|ADMIN"}`.
Пароль при создании не возвращается; новая учётная запись обязана сменить
его перед использованием остальных операций.

| Метод | Путь | Назначение |
|---|---|---|
| `POST` | `/api/auth/login` | Логин по username/password; выдаёт краткоживущий access JWT и refresh token |
| `POST` | `/api/auth/refresh` | Однократная ротация refresh token и получение новой пары токенов |
| `POST` | `/api/auth/logout` | Отзыв refresh-сессии |
| `GET` | `/api/auth/me` | Текущая учётная запись и признак обязательной смены пароля |
| `POST` | `/api/auth/change-password` | Смена пароля по старому и новому значению |
| `POST` | `/api/auth/accounts` | Создание пользователя администратором |

Пароли хранятся только в виде BCrypt-хеша. После пяти неверных попыток входа
учётная запись блокируется на 15 минут; ответы входа не раскрывают наличие
пользователя. Refresh-токены хранятся только в виде SHA-256-хеша, ротируются
при обновлении и отзываются при выходе. Access JWT действует 15 минут по
умолчанию.
После смены пароля все refresh-сессии отзываются; войдите снова для получения
новой пары токенов.

В веб-интерфейсе роли `EDITOR` и `ADMIN` могут создавать, редактировать,
деактивировать и удалять сотрудников, а также создавать заявки, изменять их
позиции и статусы. Роль `VIEWER` видит данные без элементов управления.
Ограничения бизнес-правил сохраняются: позиции и шапку можно менять только у
новой заявки; удаление доступно только для новых, отклонённых или отменённых
заявок.

Перед запуском REST-сервера задайте `JWT_SECRET` — Base64-строку, полученную
из криптографически случайных минимум 32 байт. Например:

```bash
export JWT_SECRET="$(openssl rand -base64 32)"
```

Для первого администратора (опционально) задайте **обе** переменные
`BOOTSTRAP_ADMIN_USERNAME` и `BOOTSTRAP_ADMIN_PASSWORD` при запуске. Они
создают администратора только если такого логина ещё нет. Сильный пароль
должен содержать не менее 12 символов, строчные и прописные буквы, цифру и
спецсимвол (не более 72 байт UTF-8); первое действие этой учётной записи —
смена пароля. Не задавайте пароль в командной строке/истории shell и не
публикуйте вывод секретов; предпочтительны secret manager или защищённые
переменные окружения. Без явного bootstrap аккаунты автоматически не
создаются. Секреты не имеют встроенных значений по умолчанию.

Для локального тестового заполнения БД выполните `scripts/seed-test-data.sh`.
Скрипт загружает `db/seed.sql` только если таблица сотрудников пуста, затем
создаёт временную ADMIN-учётную запись с BCrypt-хешем. Логин и пароль
сохраняются в локальный `test-credentials.txt` (файл исключён из Git); после
первого входа потребуется сменить пароль. `db/seed.sql` само по себе при
старте приложения не запускается: демо-данные добавляются командой `--seed`,
REST endpoint-ом администратора или указанным скриптом.

При аутентификации передавайте access токен заголовком
`Authorization: Bearer <accessToken>`. Login/refresh/logout примеры находятся
в `docs/api.http`.

### Примеры

```bash
# Список активных сотрудников
curl 'http://localhost:8080/api/employees?active=true&sortBy=FULL_NAME&direction=ASC'

# Создание сотрудника
curl -X POST http://localhost:8080/api/employees \
  -H 'Content-Type: application/json' \
  -d '{
        "fullName": "Петров Пётр Петрович",
        "email": "p.petrov@example.ru",
        "department": "Отдел продаж",
        "position": "Менеджер по продажам"
      }'

# Создание заявки с двумя позициями
curl -X POST http://localhost:8080/api/requests \
  -H 'Content-Type: application/json' \
  -d '{
        "employeeId": 1,
        "requestDate": "2026-11-14",
        "comment": "Плановый заказ",
        "items": [
          {"name": "Бумага А4", "category": "Бумага",
           "quantity": 10, "unit": "пачка", "unitPrice": 349.90},
          {"name": "Ручка синяя", "category": "Канцелярия",
           "quantity": 20, "unit": "шт.", "unitPrice": 89.50}
        ]
      }'

# Согласование заявки
curl -X PATCH http://localhost:8080/api/requests/1/status \
  -H 'Content-Type: application/json' \
  -d '{"status": "APPROVED"}'

# Excel-выгрузка только новых заявок
curl -OJ 'http://localhost:8080/api/export/requests.xlsx?status=NEW'
```

### Ошибки

Все ошибки возвращаются в формате **RFC 7807 Problem Details** с полями
`type`, `title`, `status`, `detail`, `instance` и `timestamp`:

| Ситуация | HTTP-статус |
|---|---|
| Некорректное тело запроса или поля DTO | `400 Bad Request` + карта `errors` |
| Некорректный query-параметр (например, неизвестный статус) | `400 Bad Request` |
| Неверные учётные данные, refresh token или отсутствующий access JWT | `401 Unauthorized` |
| Недостаточная роль или обязательная смена пароля ещё не выполнена | `403 Forbidden` |
| Объект не найден | `404 Not Found` |
| Нарушено бизнес-правило (например, удаление сотрудника с заявками) | `422 Unprocessable Entity` |
| Ошибка БД или экспорта | `500 Internal Server Error` без stack trace в ответе |

```json
{
  "type": "about:blank",
  "title": "Ошибка валидации",
  "status": 400,
  "detail": "Запрос содержит некорректные поля.",
  "instance": "/api/employees",
  "timestamp": "2026-11-14T16:17:09.501924+03:00",
  "errors": {
    "email": "Некорректный email",
    "fullName": "ФИО должно содержать от 2 до 150 символов"
  }
}
```


## Мобильный backend и Android-клиент (КР №4)

### Что добавлено на backend

Расширения собраны в отдельном пакете
`src/main/java/com/office/supplies/web/mobile/` и не меняют существующие
контракты КР №1–КР №3. Схема БД дополнена идемпотентными изменениями в
`src/main/resources/db/schema.sql`:

- `supply_requests.archived` — логический архив заявок;
- `app_users.enabled` — включение/отключение учётных записей;
- `request_tags` — теги заявок (уникальность без учёта регистра);
- `request_notes` — заметки с автором, временем и закреплением;
- `audit_events` — журнал действий пользователей.

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/requests/page` | Серверная пагинация заявок: `query`, `status`, `employeeId`, `dateFrom`, `dateTo`, `minTotal`, `maxTotal`, `archived`, `tag`, `sortBy`, `direction`, `page`, `size` |
| `GET` | `/api/requests/{id}/full` | Карточка заявки: поля, позиции, архивный признак, теги, число заметок |
| `POST` | `/api/requests/{id}/archive` | Архивировать заявку |
| `POST` | `/api/requests/{id}/restore` | Восстановить заявку из архива |
| `DELETE` | `/api/requests/{id}/final` | Окончательно удалить архивную заявку (только `ADMIN`) |
| `GET/POST/DELETE` | `/api/requests/{id}/tags` | Получить/добавить (`{"tag":"..."}`)/удалить (`?tag=...`) тег |
| `GET/POST/PUT/DELETE` | `/api/requests/{id}/notes` | Список (закреплённые первыми), создание, изменение и удаление заметок |
| `POST` | `/api/requests/bulk/archive`, `/bulk/restore` | Массовый архив/восстановление |
| `PATCH` | `/api/requests/bulk/status` | Массовая смена статуса |
| `POST` | `/api/requests/bulk/tags/add`, `/bulk/tags/remove` | Массовое добавление/удаление тега |
| `GET` | `/api/requests/export.csv` | Экспорт выборки в CSV (поддерживает фильтры списка) |
| `POST` | `/api/requests/import/validate` | Проверка CSV (multipart, часть `file`, до 5 МБ) |
| `POST` | `/api/requests/import` | Импорт CSV при отсутствии ошибок |
| `GET` | `/api/statistics/overview` | Сводка: всего, активные, архивные, с комментарием, сумма, средняя сумма |
| `GET` | `/api/statistics/total-buckets` | Группировка заявок по диапазонам итоговой суммы |
| `GET` | `/api/users` | Список пользователей (только `ADMIN`) |
| `PUT` | `/api/users/{id}` | Смена роли и/или признака `enabled` |
| `PATCH` | `/api/users/{id}/enabled` | Включить/отключить пользователя |
| `POST` | `/api/users/{id}/reset-password` | Сгенерировать временный пароль и завершить сессии |
| `GET` | `/api/audit` | Журнал аудита: поиск `query`, фильтр `action`, пагинация |

Массовые операции возвращают `{ "success": N, "failed": M, "errors": [{"id":..., "message":...}] }`.
CSV-валидация возвращает `totalRows`, `validRows`, `invalidRows`, `errors`, `preview`.
Аудит пишется фильтром `AuditTrailFilter` для изменяющих запросов и явно для входа/смены
пароля; токены и пароли в журнал не попадают. Роль `VIEWER` имеет доступ только к
чтению, `EDITOR` — к заявкам/позициям/справочнику сотрудников и CSV, `ADMIN` — ко всем
разделам, включая пользователей, аудит и окончательное удаление.

### Android-клиент

Проект находится в `android-client/` и собирается как отдельное Android-приложение:

- **Язык и SDK**: Java, `sourceCompatibility`/`targetCompatibility` 17, `minSdk 26`,
  `targetSdk 35`, `compileSdk 37` (с `compileSdkMinor 0`), Android Gradle Plugin 8.13.2,
  Gradle Wrapper 8.13.
- **Зависимости**: AppCompat 1.7.0, Activity 1.10.1, RecyclerView 1.4.0,
  SwipeRefreshLayout 1.1.0, Material 1.12.0, Retrofit 2.11.0, Gson Converter 2.11.0,
  OkHttp 4.12.0, Gson 2.11.0, JUnit 4.13.2.
- **Сеть**: Retrofit-интерфейс `OfficeSuppliesApi`, Gson, OkHttp. `AuthInterceptor`
  добавляет `Authorization: Bearer` и `X-Correlation-Id`; `TokenAuthenticator`
  при `401` однократно обновляет пару токенов (single-flight) и повторяет запрос.
  Все сетевые вызовы вынесены с главного потока через `ApiRunner`.
- **Безопасность**: access JWT хранится только в памяти; refresh-токен шифруется
  AES/GCM с ключом в Android Keystore и сохраняется в `SharedPreferences` в виде IV
  и шифротекста. Логи чувствительных данных не пишутся. Для release используется
  HTTPS (`https://office-supplies-api.example.org/api/`), открытый HTTP разрешён
  только для `10.0.2.2`, `127.0.0.1` и `localhost` в debug-среде.
- **Экраны**: вход с молчаливым обновлением сессии при старте; принудительная и
  добровольная смена пароля; главное меню с ролевым скрытием разделов; аналитика;
  список заявок (поиск, умный фильтр, серверная пагинация, SwipeRefresh,
  множественный выбор, массовые операции, CSV-импорт/экспорт через системные
  файловые диалоги); карточка заявки (все поля, теги, позиции, архив/восстановление,
  окончательное удаление для `ADMIN`, заметки с закреплением); форма создания и
  редактирования заявки с клиентской валидацией и передачей `version`; справочник
  сотрудников и форма администратора; управление пользователями и журнал аудита.

### Демо-доступ

Для локального запуска backend с демонстрационным администратором в `.env`
(файл исключён из Git) задаются:

```properties
JWT_SECRET=<Base64-ключ минимум 32 байта>
BOOTSTRAP_ADMIN_USERNAME=admin@example.org
BOOTSTRAP_ADMIN_PASSWORD=Adm1!750DF9E52689A0B47E4DE85BC5C8AAC0
```

Первый вход выполняется с временным паролем, после чего приложение и backend требуют
обязательную смену пароля. Для чистой демо-базы:

```bash
docker compose down -v
docker compose up -d postgres
set -a; source .env; set +a
java -jar target/office-supplies-management.jar --web
```

Локальный адрес API для эмулятора Android: `http://10.0.2.2:8080/api/`.
Для физического устройства с USB-отладкой пробросьте порт и используйте
`http://127.0.0.1:8080/api/`:

```bash
adb reverse tcp:8080 tcp:8080
```

В `android-client/app/build.gradle` адрес задаётся полем `API_BASE_URL` в `buildTypes`:
для `debug` уже прописан `http://10.0.2.2:8080/api/`, для `release` — HTTPS-адрес
`https://office-supplies-api.example.org/api/`. Перед сборкой release замените его на
реальный HTTPS-адрес вашего backend.

## Сборка и запуск Android-приложения в Android Studio

Полная пошаговая инструкция: от подготовки backend и SDK до запуска приложения на
эмуляторе/устройстве, сборки APK и release-версии. Gradle из терминала запускать не
обязательно — всё делается средствами Android Studio.

### 1. Что понадобится

- **Android Studio** актуальной стабильной версии (с встроенным JDK 21 / JBR).
- **Android SDK Platform 37 (API 37)** — требование `compileSdk 37` / `compileSdkMinor 0`.
- **Android SDK Build-Tools**, **Android SDK Platform-Tools**, **Android Emulator**
  (если запуск на эмуляторе).
- **JDK 17+** — можно использовать встроенный в Android Studio JDK.
- **JDK 21 + Maven 3.9+** и **Docker с Compose** — только для сборки и запуска
  backend на компьютере.
- Запущенный backend на порту `8080` (для debug-сборки).

### 2. Подготовьте и запустите backend

Все команды выполняются из корня репозитория `office-supplies-management`
(не из `android-client`). Backend должен быть доступен на `http://localhost:8080`.

Если JAR ещё не собран:

```bash
# JDK 21 (пример для macOS с Homebrew; на Windows/Linux укажите свой путь к JDK 21)
export JAVA_HOME="$(brew --prefix openjdk@21)"
export PATH="$JAVA_HOME/bin:$PATH"

# Локальная конфигурация БД (файл config.properties исключён из Git)
cp config.properties.example config.properties

# Сборка JAR (тесты при этом не запускаются)
mvn -q -DskipTests package
```

Задайте параметры аутентификации. Файл `.env` уже может существовать локально; если
его нет — создайте его в корне проекта:

```properties
JWT_SECRET=<Base64-ключ минимум 32 байта; например: openssl rand -base64 32>
BOOTSTRAP_ADMIN_USERNAME=admin@example.org
BOOTSTRAP_ADMIN_PASSWORD=Adm1!750DF9E52689A0B47E4DE85BC5C8AAC0
```

Запустите PostgreSQL и заполните демо-данные (если база пустая):

```bash
# Поднять только PostgreSQL из compose.yaml (порт 5433)
docker compose up -d postgres

# Загрузить переменные окружения из .env в текущую оболочку
set -a
source .env
set +a

# Первичное заполнение демо-данными (11 сотрудников, 14 заявок, 38 позиций)
java -jar target/office-supplies-management.jar --seed
```

Запустите REST API (оставьте это окно терминала открытым):

```bash
java -jar target/office-supplies-management.jar --web
```

Проверьте, что API отвечает:

```bash
curl http://localhost:8080/actuator/health
# Ожидается: {"status":"UP"}
```

> Альтернатива: `docker compose up -d` поднимает и PostgreSQL, и API в контейнере
> (порт `8080`). Для этого в окружении должен быть задан `JWT_SECRET`, а образ API
> должен быть собран. Локальный запуск через `java -jar ... --web` удобнее для отладки.
>
> Если база ранее уже использовалась и пароль администратора неизменен/неизвестен,
> пересоздайте демо-базу: `docker compose down -v && docker compose up -d postgres`,
> затем снова выполните `--seed` и `--web` с загруженным `.env`.

### 3. Установите Android SDK

1. Запустите **Android Studio**.
2. Откройте **Tools → SDK Manager** (или **Settings/Preferences → Languages & Frameworks
   → Android SDK**).
3. Вкладка **SDK Platforms**:
   - установите **Android SDK Platform 37** (API Level 37);
   - примечание: проект использует `compileSdk 37` и `compileSdkMinor 0`
     (платформа `android-37.0`). Если Android Studio не показывает API 37 —
     обновите Android Studio до актуальной стабильной версии.
4. Вкладка **SDK Tools**:
   - **Android SDK Build-Tools**;
   - **Android SDK Platform-Tools** (включает `adb`);
   - **Android SDK Command-line Tools (latest)**;
   - **Android Emulator** и **Android SDK Platform-Tools** для запуска на эмуляторе;
   - примите лицензии, нажмите **Apply / OK**.
5. Запомните путь **Android SDK Location** вверху окна настроек:
   - macOS: обычно `~/Library/Android/sdk`;
   - Windows: обычно `%LOCALAPPDATA%\Android\Sdk`;
   - Linux: обычно `~/Android/Sdk`.

### 4. Настройте JDK для Gradle

1. Откройте **Settings/Preferences → Build, Execution, Deployment → Build Tools → Gradle**.
2. В поле **Gradle JDK** выберите **Embedded JDK (jbr-21)** (или установленный JDK 17+).
3. Нажмите **Apply / OK**.
4. Глобально устанавливать Gradle не нужно: проект использует **Gradle Wrapper 8.13**
   (`android-client/gradle/wrapper/gradle-wrapper.properties`), Android Studio сама
   скачает нужный дистрибутив.

### 5. Откройте проект `android-client`

1. В Android Studio выберите **File → Open…**.
2. Укажите каталог:

   ```text
   office-supplies-management/android-client
   ```

   Важно: открывать нужно именно папку `android-client` (в ней лежат `settings.gradle`,
   `build.gradle`, `gradlew`), а **не** корень репозитория `office-supplies-management`.
3. Нажмите **OK**. Если Android Studio спросит про доверие к проекту (Trust Project),
   подтвердите.
4. Дождитесь окончания **Gradle Sync** (прогресс и сообщения видны внизу окна).
   При первом запуске Gradle скачает зависимости (AppCompat, Material, Retrofit,
   OkHttp, Gson и т.д.) — нужен доступ в интернет.
5. Если Android Studio попросит указать **Android SDK Location**, укажите путь из шага 3
   (можно также прописать его в `android-client/local.properties` строкой
   `sdk.dir=/путь/к/Android/sdk`, но обычно файл создаётся автоматически).

Если Sync не запустился автоматически: **File → Sync Project with Gradle Files**.
Успешный Sync означает, что проект готов к запуску.

### 6. Подготовьте устройство для запуска

#### Вариант A. Эмулятор Android (рекомендуется для демонстрации)

1. Откройте **Tools → Device Manager**.
2. Нажмите **Create Device** (или **+**).
3. Выберите телефон (например, **Pixel 7**), нажмите **Next**.
4. На вкладке выбора системного образа выберите образ с **API 35** (подойдёт любой
   API от 26 до 35; при необходимости скачайте образ по ссылке Download) и нажмите
   **Next → Finish**.
5. Запустите созданный эмулятор кнопкой **▶** в Device Manager. Дождитесь загрузки
   Android.
6. В эмуляторе адрес компьютера доступен как `10.0.2.2`. В debug-сборке уже прописан
   адрес `http://10.0.2.2:8080/api/`, поэтому дополнительные настройки не нужны —
   главное, чтобы backend работал на `localhost:8080`.

#### Вариант B. Физическое Android-устройство

1. На устройстве включите **Настройки → О телефоне → Номер сборки** (7 нажатий),
   затем **Настройки → Система → Для разработчиков → Отладка по USB**.
2. Подключите устройство кабелем к компьютеру и подтвердите запрос «Разрешить отладку
   по USB» на экране устройства.
3. Проверьте, что устройство видно (из папки `platform-tools`; в Android Studio можно
   открыть встроенный терминал **View → Tool Windows → Terminal**):

   ```bash
   adb devices
   # В списке должно быть ваше устройство со статусом device
   ```

4. Пробросьте порт backend на устройство:

   ```bash
   adb reverse tcp:8080 tcp:8080
   ```

   Команду нужно повторять после переподключения кабеля/перезагрузки устройства.

5. Откройте `android-client/app/build.gradle` и в блоке `buildTypes → debug`
   замените `API_BASE_URL`:

   ```groovy
   debug {
       buildConfigField "String", "API_BASE_URL", "\"http://127.0.0.1:8080/api/\""
   }
   ```

   Для эмулятора оставьте `http://10.0.2.2:8080/api/`. После изменения файла нажмите
   **Sync Now** в появившейся плашке (или **File → Sync Project with Gradle Files**).

### 7. Запустите приложение из Android Studio

1. В верхней панели инструментов выберите конфигурацию запуска **app**.
2. В выпадающем списке устройств выберите запущенный эмулятор или подключённое
   физическое устройство.
3. Нажмите зелёную кнопку **Run ▶** (или **Shift+F10**).
4. Android Studio соберёт debug-приложение, установит его на устройство и откроет
   экран входа. Ход сборки отображается в окне **Build** внизу.
5. При первом запуске на физическом устройстве может потребоваться подтвердить
   установку приложения из неизвестного источника.

Проверка установки/перезапуска:

- **Run → Apply Changes** — быстро применить изменения к запущенному приложению;
- **Run → Stop** — остановить приложение;
- **Run → Debug** — запустить с отладчиком.

### 8. Войдите в приложение

После запуска откроется экран входа:

1. Логин: `admin@example.org`.
2. Временный пароль: `Adm1!750DF9E52689A0B47E4DE85BC5C8AAC0`
   (если вы использовали `.env` из шага 2 и чистую БД).
3. Нажмите **Войти**. Backend выдаст access JWT и refresh token; access хранится только
   в памяти, refresh — в зашифрованном виде через Android Keystore.
4. Так как пароль временный, приложение откроет экран **обязательной смены пароля**.
   Введите временный пароль, новый пароль (не короче 12 символов, строчная и прописная
   буквы, цифра и спецсимвол) и повтор. После смены backend отзовёт все сессии, и
   приложение попросит войти заново — теперь с новым паролем.
5. После входа откроется главное меню. Доступные разделы зависят от роли:
   `ADMIN` видит аналитику, заявки, сотрудников, а также «Пользователи» и «Аудит»;
   `EDITOR` — аналитику, заявки и сотрудников без администрирования;
   `VIEWER` — только чтение.

Если при входе ошибка «Неверный логин или пароль» после того, как пароль уже менялся,
используйте новый пароль. Чтобы вернуть исходный временный пароль из `.env`, снесите
демо-базу (`docker compose down -v`), поднимите `postgres` заново и перезапустите
backend с загруженным `.env` (шаг 2).

### 9. Соберите APK в Android Studio

1. Убедитесь, что **Gradle Sync** завершён без ошибок.
2. В меню выберите **Build → Build App Bundle(s) / APK(s) → Build APK(s)**
   (в некоторых версиях: **Build → Build Bundle(s) / APK(s) → Build APK(s)**).
3. Дождитесь окончания сборки; внизу появится уведомление **APK(s) generated
   successfully** со ссылкой **locate**.
4. Готовый debug-APK находится по пути:

   ```text
   android-client/app/build/outputs/apk/debug/app-debug.apk
   ```

При необходимости установить APK на подключённое устройство вручную:

```bash
adb install -r android-client/app/build/outputs/apk/debug/app-debug.apk
```

Другие полезные команды меню:

- **Build → Make Project** (Ctrl/Cmd+F9) — только компиляция;
- **Build → Clean Project** — очистка;
- **Build → Rebuild Project** — полная пересборка.

### 10. Запустите unit-тесты Android из Android Studio

1. В левом дереве проекта (**Project → Android**) откройте
   `app/src/test/java/com/office/supplies/android/ValidationUtilsTest.java`.
2. Нажмите зелёную стрелку **▶** рядом с объявлением класса или метода теста и
   выберите **Run 'ValidationUtilsTest'**.
3. Результат отобразится в панели **Run → Test** (должно быть 4 успешных теста,
   0 ошибок).

Альтернативно в панели **Gradle** (справа): `android-client → app → Tasks →
verification → testDebugUnitTest`.

### 11. Release-сборка

1. В `android-client/app/build.gradle` в блоке `buildTypes → release` замените
   `API_BASE_URL` на реальный HTTPS-адрес вашего backend, например:

   ```groovy
   release {
       buildConfigField "String", "API_BASE_URL", "\"https://api.example.org/api/\""
   }
   ```

   Открытый HTTP в release запрещён (`network_security_config.xml` разрешает cleartext
   только для `10.0.2.2`, `127.0.0.1`, `localhost` в debug-целях).
2. Выполните **File → Sync Project with Gradle Files**.
3. Выберите **Build → Generate Signed App Bundle / APK… → APK → Next**.
4. Укажите или создайте keystore (**Create new…**), укажите **release** и нажмите
   **Create / Finish**.
5. Готовый подписанный APK появится в
   `android-client/app/build/outputs/apk/release/`. Keystore и пароли не добавляйте
   в Git (они уже исключены в `android-client/.gitignore`).

### 12. Частые проблемы и решения

| Проблема | Причина и решение |
|---|---|
| `SDK location not found` / не найден Android SDK | В **Settings → Languages & Frameworks → Android SDK** укажите путь к SDK; либо создайте `android-client/local.properties` со строкой `sdk.dir=/путь/к/Android/sdk`. |
| Sync падает с ошибкой отсутствующего `platforms;android-37` / API 37 | Установите **Android SDK Platform 37 (API 37)** через SDK Manager и обновите Android Studio до актуальной стабильной версии; проверьте `compileSdk 37` и `compileSdkMinor 0` в `app/build.gradle`. |
| `Unsupported class file major version` / ошибка JDK | **Settings → Build Tools → Gradle → Gradle JDK → Embedded JDK (jbr-21)** (или JDK 17+). |
| Gradle долго не синхронизируется / не скачивает зависимости | Проверьте доступ в интернет; при необходимости настройте прокси в **Settings → Appearance & Behavior → System Settings → HTTP Proxy** и повторите **File → Sync Project with Gradle Files**. |
| Приложение пишет «Нет соединения с сервером» на эмуляторе | Backend не запущен или не на порту `8080`. Проверьте `http://localhost:8080/actuator/health` на компьютере. Эмулятор ходит на `http://10.0.2.2:8080/api/`. |
| На физическом устройстве нет соединения с backend | Выполните `adb reverse tcp:8080 tcp:8080` и пропишите `API_BASE_URL` debug-сборки `http://127.0.0.1:8080/api/`, затем пересоберите/переустановите приложение. |
| `CLEARTEXT communication to ... not permitted` | Используйте один из разрешённых адресов (`10.0.2.2`, `127.0.0.1`, `localhost`) в debug или HTTPS в release; после правки `API_BASE_URL` сделайте Sync и Run. |
| `401`/`403` после входа | Temporary-пароль требует смены — завершите смену пароля; если база уже с другим паролем администратора, пересоздайте демо-БД (`docker compose down -v && docker compose up -d postgres`) и перезапустите backend из шага 2. |
| Устройство не отображается в списке запуска | Включите отладку по USB, подтвердите RSA-ключ на устройстве, проверьте `adb devices`; при необходимости переподключите кабель и выполните `adb kill-server && adb start-server`. |
| `Build APK(s)` недоступен или кнопка Run неактивна | Дождитесь окончания Gradle Sync; проверьте, что открыт именно каталог `android-client` и выбран модуль **app**. |

## Технологии

| Технология | Версия / назначение |
|---|---|
| Java | 21 (LTS), `maven.compiler.release=21` |
| Maven | 3.9+ (проверено на 3.10.0) |
| Spring Boot | 3.5.3: Web MVC, Validation, JDBC, Actuator, Test |
| Springdoc OpenAPI | 2.8.6: Swagger UI и `/v3/api-docs` |
| JavaFX | 21.0.7 (`javafx-controls`, CSS, таблицы, диалоги, диаграммы) |
| PostgreSQL | 16 (Docker-образ `postgres:16-alpine`) |
| JDBC | PostgreSQL JDBC Driver 42.7.14 |
| HikariCP | 6.3.3, пул соединений |
| Apache POI | 5.5.1, генерация XLSX |
| SLF4J + Logback | 2.0.20 / 1.5.38 |
| JUnit 5 | 5.14.4 |
| Mockito / AssertJ | 5.24.0 / 3.27.7 |
| Testcontainers | 1.21.4, интеграционные тесты PostgreSQL |
| Docker / Compose | локальная БД |
| Android SDK / AGP / Gradle | compileSdk 37, targetSdk 35, minSdk 26; AGP 8.13.2, Gradle 8.13 |
| Android UI / сеть | AppCompat 1.7.0, Material 1.12.0, RecyclerView 1.4.0, SwipeRefreshLayout 1.1.0; Retrofit 2.11.0, OkHttp 4.12.0, Gson 2.11.0 |

## Быстрый старт

Требования: JDK 21, Maven 3.9+, Docker с Compose. Для Android-клиента — Android Studio, JDK 17+ (подойдёт встроенный JDK Android Studio) и Android SDK Platform 37; подробности в разделе «Сборка и запуск Android-приложения в Android Studio».

```bash
# 1. Локальная конфигурация (файл исключён из Git)
cp config.properties.example config.properties

# 2. Создайте отдельный JWT signing key и задайте его до старта API.
#    При необходимости передайте bootstrap-логин/пароль через secret manager.
export JWT_SECRET="$(openssl rand -base64 32)"

# 3. PostgreSQL и отдельный REST API в Docker Compose
docker compose up -d

# 4. Сборка JAR для консоли и JavaFX
mvn clean package

# 5. Первичное заполнение демонстрационными данными
java -jar target/office-supplies-management.jar --seed

# 6. Запуск JavaFX-интерфейса (режим по умолчанию)
java -jar target/office-supplies-management.jar

# 7. REST API уже запущен в контейнере и доступен на http://localhost:8080
#    Для отдельного запуска API вне Docker:
java -jar target/office-supplies-management.jar --web
```

Если `java`/`mvn` используют не JDK 21 (например, на macOS установлено несколько JDK):

```bash
export JAVA_HOME="$(brew --prefix openjdk@21)"
export PATH="$JAVA_HOME/bin:$PATH"
```

Запуск через Maven без сборки JAR:

```bash
mvn javafx:run          # JavaFX
mvn spring-boot:run     # REST API в отдельном локальном процессе
```

Приложение при старте само создаёт схему БД (`CREATE TABLE IF NOT EXISTS`), поэтому
отдельный ручной запуск `schema.sql` не обязателен.

В Docker Compose REST API работает отдельным сервисом `api` и подключается к
сервису `postgres` по внутренней сети Compose. API запускается после проверки
готовности базы; порт по умолчанию — `8080` (можно изменить через `API_PORT`).
Остановить только API можно командой `docker compose stop api`, а запустить
только базу — `docker compose up -d postgres`.

Полезные команды:

```bash
java -jar target/office-supplies-management.jar --help
java -jar target/office-supplies-management.jar --console   # консольный режим
java -jar target/office-supplies-management.jar --web       # REST API
java -jar target/office-supplies-management.jar --seed

# Полный сброс демо-базы
docker compose down -v
docker compose up -d
java -jar target/office-supplies-management.jar --seed
```

### Использование собственного PostgreSQL

Создайте базу и пользователя, затем укажите параметры в `config.properties` или
переменных окружения. Пример для локального сервера:

```properties
db.url=jdbc:postgresql://localhost:5432/office_supplies
db.user=office
db.password=ваш_пароль
db.poolSize=5
app.exportDir=exports
```

Схема создастся автоматически. Для демо-данных база должна быть пустой.

## Конфигурация

JavaFX и консоль читают `config.properties` напрямую через `AppConfig`.
Spring Boot дополнительно импортирует этот файл как внешний источник:

```properties
spring.config.import=optional:file:./config.properties
```

Итоговый приоритет значений:

1. значения по умолчанию в коде и `application.properties`;
2. `config.properties` в рабочем каталоге;
3. переменные окружения;
4. аргументы командной строки Spring Boot (например, `--server.port=9090`).

| Переменная | Свойство | Назначение | По умолчанию |
|---|---|---|---|
| `DB_URL` | `db.url` / `spring.datasource.url` | JDBC URL PostgreSQL | `jdbc:postgresql://localhost:5433/office_supplies` |
| `DB_USER` | `db.user` / `spring.datasource.username` | Пользователь БД | не задан |
| `DB_PASSWORD` | `db.password` / `spring.datasource.password` | Пароль БД | пустой |
| `DB_POOL_SIZE` | `db.poolSize` / пул Hikari | Размер пула | `5` |
| `EXPORT_DIR` | `app.exportDir` / `app.export-dir` | Каталог Excel-файлов | `exports` |
| `SERVER_PORT` | `server.port` | Порт REST API | `8080` |
| `JWT_SECRET` | `app.auth.jwt-secret` | Base64-ключ подписи JWT, минимум 32 случайных байта | обязательно для REST |
| `JWT_ACCESS_TTL` | `app.auth.access-token-ttl` | Время жизни access JWT | `PT15M` |
| `JWT_REFRESH_TTL` | `app.auth.refresh-token-ttl` | Время жизни refresh-токена | `P7D` |
| `BOOTSTRAP_ADMIN_USERNAME` | `app.auth.bootstrap-admin-username` | Логин первого администратора (вместе с паролем) | не задан |
| `BOOTSTRAP_ADMIN_PASSWORD` | `app.auth.bootstrap-admin-password` | Начальный пароль администратора | не задан |

`config.properties` исключён из Git. В репозитории хранится только
`config.properties.example`. Пароли из `compose.yaml` (`office`/`office`) являются
локальными демонстрационными и не предназначены для production.

## Консольный режим

Консольный интерфейс сохранён для работы без графической среды и для автоматизации:

```bash
java -jar target/office-supplies-management.jar --console
```

Главное меню:

```text
1. Сотрудники
2. Заявки
3. Статистика
4. Экспорт в Excel
5. Демонстрационные данные
0. Выход
```

Возможности консоли полностью совпадают с JavaFX-версией: справочник сотрудников,
создание и редактирование заявок, управление позициями, переходы статусов,
поиск/фильтрация/сортировка, статистика, Excel-экспорт и демо-данные.

## Бизнес-правила

### Сотрудники

1. ФИО, email, отдел и должность обязательны.
2. Email проверяется по формату и должен быть уникальным без учёта регистра.
3. Неактивный сотрудник не может быть выбран для новой заявки.
4. Деактивация не удаляет заявки и статистику.
5. Удалить сотрудника можно только при отсутствии заявок; иначе предлагается деактивация.

### Заявки

1. Заявка создаётся только для существующего активного сотрудника.
2. В заявке должна быть хотя бы одна позиция; максимум — 100.
3. Дата заявки обязательна; комментарий — до 1000 символов.
4. Изменять дату, комментарий и позиции можно только в статусе «Новая».
5. Удалять можно только «Новую», «Отклонённую» или «Отменённую» заявку.
6. Согласовать заявку с нулевой стоимостью нельзя.
7. Статус меняется только по разрешённой схеме:

```text
Новая ──> Согласована ──> Выполнена
  │            │
  ├──> Отклонена
  └──> Отменена <── Согласована

Отклонена, Выполнена, Отменена — конечные статусы.
```

### Позиции

1. Наименование, категория и единица измерения обязательны.
2. Количество — от 1 до 100 000.
3. Цена — от 0 до 9 999 999,99 ₽, не более двух знаков после запятой.
4. Названия позиций внутри одной заявки уникальны без учёта регистра и лишних пробелов.
5. Нельзя удалить последнюю позицию заявки.
6. Стоимость строки = количество × цена; итог заявки — сумма строк.
7. Создание заявки и всех её позиций выполняется в одной транзакции.

## Поиск, фильтрация и сортировка

**Заявки**

- Поиск по комментарию, ФИО сотрудника, email, названию позиции и категории.
- Фильтры: статус, сотрудник, дата «с»/«по», минимальная/максимальная сумма.
- Сортировка: по дате, статусу, сумме, сотруднику, номеру; направление ASC/DESC.
- Поиск использует параметризованные запросы и `ILIKE`; SQL-инъекции исключены.

**Сотрудники**

- Поиск по ФИО, email, отделу, должности.
- Фильтр: все / только активные / только неактивные.
- Сортировка: ФИО, отдел, активность, дата добавления; ASC/DESC.

## Статистика

- **Общая сводка**: количество сотрудников и активных сотрудников, заявок, позиций,
  общая стоимость позиций и средняя сумма заявки.
- **По статусам**: количество заявок и сумма по каждому статусу, включая статусы с нулём.
- **Топ категорий**: количество строк, суммарное количество и стоимость по категориям.
- **Топ сотрудников**: количество заявок и сумма по сотрудникам.
- **По месяцам**: количество заявок и сумма за последние N месяцев (по умолчанию 12);
  месяцы без заявок отображаются с нулями.

Статистика намеренно считается по всем заявкам, включая отклонённые и отменённые:
это позволяет видеть полную картину заявок. Для анализа только согласованных/выполненных
заявок используйте фильтр по статусу в разделе «Заявки».

## Excel-экспорт

В JavaFX-интерфейсе кнопка «Экспорт в Excel» выгружает заявки с учётом текущих
фильтров. В REST API файл скачивается по `GET /api/export/requests.xlsx` с теми же
фильтрами в query-параметрах. Файл сохраняется в `exports/` (или каталог из
`app.exportDir`) с именем вида `requests-2026-11-14_15-31-08.xlsx`.

Лист **«Заявки»**:

- №, дата, сотрудник, отдел, статус, количество позиций, сумма, комментарий;
- итоговая строка, автофильтр и закреплённая шапка.

Лист **«Позиции»**:

- № заявки, наименование, категория, количество, единица, цена, сумма;
- итоговая строка и автофильтр.

## Архитектура

```text
JavaFX / Console / REST Controller
        │
        ▼
Controllers: Employee, Request, Statistics, Export, Seed
        │
        ▼
Services: EmployeeService, RequestService,
          StatisticsService, ExcelExportService, SeedDataService
        │
        ▼
Repository interfaces: EmployeeRepository,
                       SupplyRequestRepository,
                       StatisticsRepository
        │
        ▼
JavaFX / консоль: JDBC-реализации
REST API: Hibernate-реализации (включая auth)
        │
        ▼
PostgreSQL
```

- **UI** отвечает только за отображение, ввод и диалоги. JavaFX, консоль и REST
  используют один и тот же слой контроллеров.
- **AppContext** собирает приложение для JavaFX и консоли.
- **Spring `CoreConfiguration`** собирает те же сервисы и контроллеры как бины.
  Предметные классы намеренно не помечены Spring-аннотациями: они остаются
  обычными Java-классами и переиспользуются всеми интерфейсами.
- **`DataSourceConnectionProvider`** — адаптер между Spring `DataSource` и
  `ConnectionProvider`; он используется bootstrap схемы и импорта демо-данных.
- **Controller** предоставляет сценарии приложения и не зависит от UI.
- **Service** содержит валидацию, бизнес-правила и расчёты; не знает SQL.
- **Repository** инкапсулирует доступ к данным; интерфейсы позволяют подменять
  реализацию в тестах.
- JavaFX и консоль подключают JDBC-репозитории через `AppContext`. REST-режим
  создаёт `SessionFactory` в `CoreConfiguration` и использует Hibernate-репозитории
  из `repository/hibernate/`, включая Hibernate-хранилище пользователей и refresh-сессий.
- **Database** — PostgreSQL, ограничения целостности и индексы.
- Все ожидаемые ошибки наследуются от `AppException`; REST-слой преобразует их
  в `ProblemDetail`, JavaFX показывает диалог, консоль — сообщение.

### Spring Boot: ключевые механизмы

| Механизм | Где применяется |
|---|---|
| `@SpringBootApplication` | `OfficeSuppliesSpringApplication`, сканирование пакета `com.office.supplies` |
| Java-based configuration | `CoreConfiguration` — `@Bean` для сервисов, репозиториев, контроллеров |
| Внедрение зависимостей | конструкторное внедрение во всех REST-контроллерах и сервисах |
| `@ConfigurationProperties` | `OfficeProperties` — типизированное свойство `app.export-dir` |
| `@RestController` / `@RequestMapping` | пять REST-контроллеров в пакете `web` |
| Bean Validation | `@Valid`, `@NotBlank`, `@Email`, `@Min`, `@Digits` в DTO |
| `@RestControllerAdvice` | `GlobalExceptionHandler` — единый маппинг исключений в HTTP |
| RFC 7807 | `ProblemDetail` с `type/title/status/detail/instance` |
| Actuator | `/actuator/health`, `/actuator/info`, `/actuator/metrics` |
| Springdoc | `/v3/api-docs`, `/swagger-ui.html` |
| Тесты | `@WebMvcTest` + `MockitoBean`, `@SpringBootTest` + Testcontainers |

## Структура проекта

```text
.
├── android-client/                  # КР №4: Android-приложение (Java)
│   ├── app/src/main/java/com/office/supplies/android/
│   │   ├── model/                   # DTO JSON
│   │   ├── net/                     # Retrofit, OkHttp, interceptors, authenticator
│   │   ├── security/                # SessionManager, AES/GCM token storage
│   │   ├── ui/                      # Activity-экраны и adapters/
│   │   └── util/                    # валидация и форматирование
│   └── app/src/main/res/            # layout, menu, values, network_security_config
├── compose.yaml
├── config.properties.example
├── pom.xml
├── docs/
│   ├── api.http                     # примеры запросов КР №3
│   └── er-diagram.md
├── src/main/java/com/office/supplies/
│   ├── Main.java                    # режимы JavaFX / консоль / web / seed / help
│   ├── AppContext.java              # сборка приложения для JavaFX и консоли
│   ├── config/                      # загрузка конфигурации
│   ├── controller/                  # сценарии для UI и API
│   ├── db/                          # пул соединений, bootstrap схемы, SQL-скрипты
│   ├── exception/                   # доменные исключения
│   ├── model/                       # сущности, фильтры, DTO статистики
│   ├── repository/                  # интерфейсы + JDBC- и Hibernate-реализации
│   │   ├── jdbc/                    # текущая реализация, используемая приложением
│   │   └── hibernate/               # альтернативная реализация
│   ├── service/                     # бизнес-логика, экспорт, демо-данные
│   ├── ui/
│   │   ├── ConsoleApp.java          # консольный интерфейс
│   │   ├── ConsoleIO.java
│   │   └── javafx/                  # JavaFX-представления и диалоги
│   ├── util/                        # валидаторы и разбор ввода
│   └── web/                         # КР №3
│       ├── OfficeSuppliesSpringApplication.java
│       ├── *RestController.java
│       ├── config/                  # CoreConfiguration, OfficeProperties, OpenAPI
│       ├── db/                      # DataSourceConnectionProvider
│       ├── dto/                     # входные и выходные DTO
│       ├── error/                   # GlobalExceptionHandler
│       ├── mapper/                  # ApiMapper: домен ↔ DTO
│       └── mobile/                  # КР №4: пагинация, архив, теги, заметки, CSV, аудит, пользователи
├── src/main/resources/
│   ├── application.properties       # конфигурация Spring Boot
│   ├── logback.xml                  # логирование JavaFX и консоли
│   ├── logback-spring.xml           # логирование Spring Boot
│   ├── static/index.html            # статический дашборд API
│   ├── ui/app.css                   # оформление JavaFX
│   └── db/
│       ├── schema.sql
│       └── seed.sql
└── src/test/java/com/office/supplies/
    ├── db/                          # тесты SQL-парсера
    ├── integration/                 # Testcontainers + PostgreSQL (JDBC и Hibernate)
    ├── model/                       # тесты статусов
    ├── service/                     # тесты бизнес-логики (Mockito)
    ├── ui/javafx/support/           # тесты форматирования
    ├── util/                        # тесты валидации и разбора чисел
    └── web/                         # MVC slice-тесты и Spring Boot integration
```

## База данных и ER-диаграмма

```mermaid
erDiagram
    EMPLOYEES ||--o{ SUPPLY_REQUESTS : "создаёт"
    SUPPLY_REQUESTS ||--|{ SUPPLY_ITEMS : "содержит"

    EMPLOYEES {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar department
        varchar position
        boolean active
        timestamp created_at
    }

    SUPPLY_REQUESTS {
        bigint id PK
        bigint employee_id FK
        date request_date
        varchar status
        varchar comment
        timestamp created_at
        timestamp updated_at
    }

    SUPPLY_ITEMS {
        bigint id PK
        bigint request_id FK
        varchar name
        varchar category
        integer quantity
        varchar unit
        numeric unit_price
        timestamp created_at
    }
```

Подробное описание полей, ограничений и индексов — в
[`docs/er-diagram.md`](docs/er-diagram.md).

Ключевые ограничения БД:

- уникальный email сотрудника (`employees_email_unique`);
- проверка формата email и непустых обязательных полей;
- статус заявки ограничен набором `NEW/APPROVED/REJECTED/COMPLETED/CANCELLED`;
- `supply_items.quantity > 0`, `unit_price >= 0`;
- `ON DELETE RESTRICT` для сотрудника с заявками;
- `ON DELETE CASCADE` для позиций при удалении заявки;
- уникальный индекс `(request_id, lower(name))` для названий позиций;
- индексы по отделу, активности, статусу, дате, сотруднику и категории.

## SQL-скрипты

| Файл | Назначение |
|---|---|
| `src/main/resources/db/schema.sql` | Идемпотентное создание таблиц, ограничений и индексов |
| `src/main/resources/db/seed.sql` | Демонстрационные данные (11 сотрудников, 14 заявок, 38 позиций) |

Скрипты применяются приложением из classpath:

- `schema.sql` — при каждом запуске (безопасно благодаря `IF NOT EXISTS`);
- `seed.sql` — по команде `--seed`, через `POST /api/admin/seed` или через меню
  «Сервис → Добавить демонстрационные данные», только если таблица сотрудников пуста.

SQL-скрипты также можно применить вручную:

```bash
psql -h localhost -p 5433 -U office -d office_supplies \
  -f src/main/resources/db/schema.sql
psql -h localhost -p 5433 -U office -d office_supplies \
  -f src/main/resources/db/seed.sql
```

## Тестирование

```bash
mvn clean verify
```

- **66 тестов**, 0 ошибок:
  - модульные тесты статусов, валидаторов, сервисов, SQL-парсера, разбора чисел
    и форматирования дат/денег;
  - `EmployeeRestControllerTest` и `RequestRestControllerTest` — MVC slice-тесты
    на `@WebMvcTest` с `MockitoBean`: HTTP-контракт, коды ответов, JSON, ошибки;
  - `SpringApiIntegrationTest` — полный Spring Boot-контекст и реальный PostgreSQL
    в Testcontainers: Hibernate CRUD/auth, статистика, Excel, OpenAPI и демо-данные;
  - `PostgresIntegrationTest` — JDBC-слой и схема БД через Testcontainers.
- Если Docker недоступен, интеграционные тесты пропускаются
  (`@Testcontainers(disabledWithoutDocker = true)`), модульные тесты выполняются всегда.
- Spring Boot-тесты используют `@DynamicPropertySource` для подстановки параметров
  контейнера и `MockMvc` для проверки HTTP без запуска реального сервера.
- Android-ядро проверяется JUnit 4-тестами в `android-client/app/src/test/`
  (`ValidationUtilsTest`: политика паролей, теги, деньги, статусы и форматирование).
- Мобильные endpoints вручную проверены smoke-сценарием на PostgreSQL: вход с
  `clientType: NATIVE`, обязательная смена пароля, refresh-ротация и отзыв,
  пагинация/фильтры, архив/восстановление/окончательное удаление, теги, заметки,
  массовые операции, CSV-валидация/импорт/экспорт, аналитика, пользователи и аудит,
  а также ограничения ролей `VIEWER`/`ADMIN`.

Сборка исполняемого JAR:

```bash
mvn clean package
```

`spring-boot-maven-plugin` собирает единый JAR с nested jars. Это важно: при слиянии
`META-INF/spring.factories` обычным shade-плагином дублирующиеся ключи теряются,
и Spring Boot перестаёт читать `application.properties`. Nested-jar-подход сохраняет
все метаданные Spring корректно.

## Проверенные сценарии

Вручную проверено на PostgreSQL 16 в Docker:

1. `--seed` добавляет 11 сотрудников, 14 заявок и 38 позиций.
2. Список сотрудников и заявок отображается, суммы и статусы совпадают с данными.
3. Создание сотрудника, создание заявки с двумя позициями, добавление третьей позиции.
4. Согласование заявки; после согласования редактирование позиций запрещено.
5. Попытка удалить сотрудника с заявкой возвращает понятную бизнес-ошибку.
6. Деактивация сотрудника; создание заявки для неактивного сотрудника запрещено.
7. Поиск по названию позиции возвращает корректный набор заявок.
8. Статистика по статусам и общая сводка совпадают с таблицей заявок.
9. Excel-файл создаётся и содержит листы «Заявки» и «Позиции», итоговые строки и форматирование.
10. JavaFX-приложение запускается из единого JAR и через `mvn javafx:run`, применяет CSS,
    открывает главное окно и загружает все три вкладки.
11. Фильтры JavaFX передают параметры в существующие контроллеры; диалоги создания/редактирования
    используют те же сервисы, что и консоль, поэтому бизнес-правила не дублируются.
12. REST API запускается через `--web` и `mvn spring-boot:run`; `/actuator/health` возвращает `UP`,
    `/v3/api-docs` и `/swagger-ui.html` доступны, веб-интерфейс открывается.
13. Через API проверены создание/чтение/обновление/удаление, смена статуса, добавление позиции,
    запрет редактирования согласованной заявки, ошибки 400/404/422 и Excel-выгрузка.
14. `mvn clean verify` — 66 тестов, 0 ошибок; интеграционные тесты прошли на реальном PostgreSQL.

## Ограничения

- JavaFX-интерфейс реализован программно на Java API с CSS; FXML/Scene Builder не
  используются (это осознанный выбор для удобной параметризации таблиц и диалогов).
- При запуске JavaFX из JAR JDK выводит информационное предупреждение
  `Unsupported JavaFX configuration: classes were loaded from unnamed module`;
  для чистого запуска используйте `mvn javafx:run`.
- Endpoint `POST /api/admin/seed` доступен только роли `ADMIN`; для production
  следует отключить его профилем или удалить.
- Классические endpoints КР №3 (`/api/requests`, `/api/employees`) по-прежнему
  возвращают списки целиком; для мобильного клиента добавлены пагинированный
  `/api/requests/page` и расширенная карточка `/full`. Аудит, теги, заметки,
  архивирование, массовые операции и CSV-импорт/экспорт доступны через мобильные
  endpoints и Android-приложение.
- Сотрудника заявки нельзя заменить после создания; можно изменить дату, комментарий и
  позиции только в статусе «Новая».
- Статистика включает все статусы; для выборки по статусу используйте фильтр заявок.
- Excel-экспорт рассчитан на локальный объём данных; для больших выгрузок потребуется
  потоковая генерация и пагинация.
- Flyway не используется: схема создаётся идемпотентным `schema.sql`.
