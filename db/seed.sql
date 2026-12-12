-- Выполняется после schema.sql на пустой демонстрационной базе.
-- ID и содержимое сохранены из src/java/data для сравнения с КТ3.
-- ZK-1001: полный отбор. ZK-1002: требуется 4 пары перчаток при наличии 2.
-- Сотрудник 2 является контролером и подходит для отрицательного сценария
-- проверки роли. Исходные задания назначены комплектовщику 1.

BEGIN;

INSERT INTO products (id, sku, name, unit) VALUES
    (1, 'BX-3020', 'Коробка 30x20', 'шт'),
    (2, 'TP-48', 'Скотч упаковочный 48 мм', 'шт'),
    (3, 'ST-200', 'Стрейч-пленка 200 м', 'шт'),
    (4, 'LB-100', 'Этикетки 100x150', 'уп'),
    (5, 'GL-L', 'Перчатки рабочие L', 'пар');

INSERT INTO employees (id, full_name, role) VALUES
    (1, 'Иванов И. И.', 'комплектовщик'),
    (2, 'Петрова А. С.', 'контролер'),
    (3, 'Сидоров П. В.', 'диспетчер');

INSERT INTO orders (id, number, created_at, status) VALUES
    (1, 'ZK-1001', TIMESTAMP '2026-11-02 09:00:00', 'новый'),
    (2, 'ZK-1002', TIMESTAMP '2026-11-02 09:15:00', 'новый');

INSERT INTO cells (id, code, zone, row_no, level_no, marker, product_id, quantity) VALUES
    (1, 'A-01-1', 'A', 1, 1, 'marker_A0101', 1, 40),
    (2, 'A-01-2', 'A', 1, 2, 'marker_A0102', 2, 15),
    (3, 'A-02-1', 'A', 2, 1, 'marker_A0201', 3, 6),
    (4, 'B-01-1', 'B', 1, 1, 'marker_B0101', 4, 20),
    (5, 'B-03-2', 'B', 3, 2, 'marker_B0302', 5, 2);

INSERT INTO order_items (id, order_id, product_id, quantity, picked_quantity) VALUES
    (1, 1, 4, 2, 0),
    (2, 1, 1, 5, 0),
    (3, 1, 3, 1, 0),
    (4, 2, 5, 4, 0),
    (5, 2, 2, 3, 0);

INSERT INTO pick_tasks (id, order_id, picker_id, status) VALUES
    (1, 1, 1, 'новое'),
    (2, 2, 1, 'новое');

-- Явно заданные ID из CSV не сдвигают последовательности IDENTITY.
ALTER TABLE products ALTER COLUMN id RESTART WITH 6;
ALTER TABLE employees ALTER COLUMN id RESTART WITH 4;
ALTER TABLE orders ALTER COLUMN id RESTART WITH 3;
ALTER TABLE cells ALTER COLUMN id RESTART WITH 6;
ALTER TABLE order_items ALTER COLUMN id RESTART WITH 6;
ALTER TABLE pick_tasks ALTER COLUMN id RESTART WITH 3;

COMMIT;
