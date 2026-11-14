-- Демонстрационные данные. Применяются только к пустой базе.
-- Каждая заявка создаётся отдельным CTE, чтобы не зависеть от конкретных ID.

INSERT INTO employees (full_name, email, department, position, active) VALUES
    ('Иванова Анна Сергеевна', 'a.ivanova@office.ru', 'Административный отдел', 'Офис-менеджер', TRUE),
    ('Петров Дмитрий Олегович', 'd.petrov@office.ru', 'ИТ-отдел', 'Системный администратор', TRUE),
    ('Смирнова Елена Викторовна', 'e.smirnova@office.ru', 'Бухгалтерия', 'Главный бухгалтер', TRUE),
    ('Кузнецов Артём Михайлович', 'a.kuznetsov@office.ru', 'Отдел продаж', 'Менеджер по продажам', TRUE),
    ('Соколова Мария Андреевна', 'm.sokolova@office.ru', 'HR-отдел', 'HR-специалист', TRUE),
    ('Новиков Илья Павлович', 'i.novikov@office.ru', 'ИТ-отдел', 'Разработчик', TRUE),
    ('Морозова Ольга Дмитриевна', 'o.morozova@office.ru', 'Маркетинг', 'Маркетолог', TRUE),
    ('Волков Сергей Николаевич', 's.volkov@office.ru', 'Логистика', 'Начальник склада', TRUE),
    ('Зайцева Виктория Игоревна', 'v.zaitseva@office.ru', 'Юридический отдел', 'Юрист', TRUE),
    ('Фёдоров Максим Александрович', 'm.fedorov@office.ru', 'Отдел продаж', 'Руководитель отдела', TRUE),
    ('Орлова Наталья Петровна', 'n.orlova@office.ru', 'Бухгалтерия', 'Бухгалтер', FALSE);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 40, 'COMPLETED', 'Плановый заказ канцелярии на месяц'
    FROM employees WHERE email = 'a.ivanova@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Бумага А4, 500 листов', 'Бумага', 20, 'пачка', 349.90),
    ('Ручка шариковая синяя', 'Письменные принадлежности', 50, 'шт.', 34.50),
    ('Папка-регистратор', 'Папки и файлы', 15, 'шт.', 189.00),
    ('Степлер', 'Офисные инструменты', 5, 'шт.', 420.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 35, 'COMPLETED', 'Оснащение новых рабочих мест'
    FROM employees WHERE email = 'd.petrov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Клавиатура USB', 'Компьютерная техника', 6, 'шт.', 1490.00),
    ('Мышь оптическая', 'Компьютерная техника', 6, 'шт.', 890.00),
    ('Кабель HDMI 2 м', 'Компьютерная техника', 4, 'шт.', 540.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 20, 'APPROVED', 'Заказ на квартал, согласован руководителем'
    FROM employees WHERE email = 'e.smirnova@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Бумага А4, 500 листов', 'Бумага', 30, 'пачка', 349.90),
    ('Тонер для принтера HP 26A', 'Расходные материалы', 4, 'шт.', 4890.00),
    ('Файл-вкладыш А4', 'Папки и файлы', 10, 'упак.', 220.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 10, 'NEW', 'Нужны материалы для встреч с клиентами'
    FROM employees WHERE email = 'a.kuznetsov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Блокнот А5', 'Бумага', 20, 'шт.', 145.00),
    ('Ручка гелевая чёрная', 'Письменные принадлежности', 25, 'шт.', 79.00),
    ('Маркер для доски', 'Письменные принадлежности', 10, 'шт.', 95.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 5, 'NEW', 'Для оформления сотрудников'
    FROM employees WHERE email = 'm.sokolova@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Папка с зажимом', 'Папки и файлы', 15, 'шт.', 125.00),
    ('Клей-карандаш', 'Офисные инструменты', 10, 'шт.', 68.00),
    ('Ножницы офисные', 'Офисные инструменты', 5, 'шт.', 210.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 25, 'REJECTED', 'Превышен бюджет закупки'
    FROM employees WHERE email = 'i.novikov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Монитор 27 дюймов', 'Компьютерная техника', 2, 'шт.', 28900.00),
    ('Док-станция USB-C', 'Компьютерная техника', 2, 'шт.', 8900.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 15, 'CANCELLED', 'Отменено: материалы заказаны в другом отделе'
    FROM employees WHERE email = 'o.morozova@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Ватман А1', 'Бумага', 10, 'шт.', 180.00),
    ('Краска акриловая', 'Творческие материалы', 6, 'шт.', 390.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 12, 'APPROVED', 'Пополнение складских запасов'
    FROM employees WHERE email = 's.volkov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Коробка архивная', 'Упаковка', 40, 'шт.', 95.00),
    ('Скотч упаковочный', 'Упаковка', 30, 'шт.', 48.00),
    ('Лоток для документов', 'Папки и файлы', 12, 'шт.', 310.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 60, 'COMPLETED', 'Заказ для юридического отдела'
    FROM employees WHERE email = 'v.zaitseva@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Бумага А4, 500 листов', 'Бумага', 12, 'пачка', 349.90),
    ('Тонер для принтера Canon 052', 'Расходные материалы', 2, 'шт.', 3990.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 2, 'NEW', 'Подготовка к презентации'
    FROM employees WHERE email = 'm.fedorov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Флипчарт', 'Офисное оборудование', 1, 'шт.', 5490.00),
    ('Маркер для доски', 'Письменные принадлежности', 12, 'шт.', 95.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE, 'NEW', 'Текущие канцелярские товары'
    FROM employees WHERE email = 'a.ivanova@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Бумага А4, 500 листов', 'Бумага', 10, 'пачка', 349.90),
    ('Стикеры 76x76', 'Бумага', 20, 'блок', 115.00),
    ('Ручка шариковая чёрная', 'Письменные принадлежности', 30, 'шт.', 34.50)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 3, 'APPROVED', 'Для тестового стенда'
    FROM employees WHERE email = 'd.petrov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Кабель Ethernet Cat.5e, 3 м', 'Компьютерная техника', 10, 'шт.', 320.00),
    ('Патч-панель 24 порта', 'Компьютерная техника', 1, 'шт.', 2890.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 18, 'COMPLETED', 'Закрытие месяца'
    FROM employees WHERE email = 'e.smirnova@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Папка-скоросшиватель', 'Папки и файлы', 25, 'шт.', 89.00),
    ('Скрепки 28 мм', 'Офисные инструменты', 20, 'упак.', 54.00),
    ('Клей ПВА', 'Офисные инструменты', 8, 'шт.', 92.00)
) AS v(name, category, quantity, unit, unit_price);

WITH r AS (
    INSERT INTO supply_requests (employee_id, request_date, status, comment)
    SELECT id, CURRENT_DATE - 70, 'COMPLETED', 'Первичное оснащение отдела'
    FROM employees WHERE email = 'a.kuznetsov@office.ru'
    RETURNING id
)
INSERT INTO supply_items (request_id, name, category, quantity, unit, unit_price)
SELECT r.id, v.name, v.category, v.quantity, v.unit, v.unit_price
FROM r CROSS JOIN (VALUES
    ('Шкаф для документов', 'Офисная мебель', 2, 'шт.', 12900.00),
    ('Лоток для документов', 'Папки и файлы', 6, 'шт.', 310.00),
    ('Настольный органайзер', 'Офисные инструменты', 6, 'шт.', 750.00)
) AS v(name, category, quantity, unit, unit_price);
