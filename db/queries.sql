-- Проверочные запросы. Все запросы здесь только читают данные.
-- Выполнить после seed.sql и повторить после работы Java-программы.

-- 1. Остатки по ячейкам и маркер для сверки с заданием.
SELECT c.code AS cell_code, c.marker, p.sku, p.name AS product_name,
       c.quantity AS stock_quantity, p.unit
FROM cells c
JOIN products p ON p.id = c.product_id
ORDER BY c.zone, c.row_no, c.level_no, c.id;

-- 2. Проверка остатков по каждой позиции незавершённых заказов.
-- Сразу после загрузки только по GL-L в ZK-1002: нужно 4, доступно 2.
WITH stock AS (
    SELECT product_id, SUM(quantity) AS available_quantity
    FROM cells
    GROUP BY product_id
)
SELECT o.number AS order_number, i.id AS item_id, p.sku,
       i.quantity - i.picked_quantity AS remaining_quantity,
       COALESCE(s.available_quantity, 0) AS available_quantity,
       CASE
           WHEN s.product_id IS NULL THEN 'нет ячейки'
           WHEN s.available_quantity < i.quantity - i.picked_quantity THEN 'не хватает товара'
           ELSE 'достаточно'
       END AS stock_check
FROM orders o
JOIN order_items i ON i.order_id = o.id
JOIN products p ON p.id = i.product_id
LEFT JOIN stock s ON s.product_id = i.product_id
WHERE o.status = 'новый' AND i.picked_quantity < i.quantity
ORDER BY o.number, i.id;

-- 3. Ожидаемый маршрут при чтении ячеек в порядке ID.
-- Ячейку с минимальным ID выбирает логика первого размещения товара.
WITH first_cells AS (
    SELECT DISTINCT ON (product_id) product_id, id, code, marker, zone, row_no, level_no
    FROM cells
    ORDER BY product_id, id
)
SELECT o.number AS order_number, i.id AS item_id, c.code AS cell_code, c.marker
FROM orders o
JOIN order_items i ON i.order_id = o.id
JOIN first_cells c ON c.product_id = i.product_id
WHERE o.status = 'новый' AND i.picked_quantity < i.quantity
ORDER BY o.number, c.zone, c.row_no, c.level_no, i.id;

-- 4. Состояние заказов и заданий, исполнитель и время выполнения.
SELECT t.id AS task_id, o.number AS order_number, o.status AS order_status,
       e.full_name AS picker_name, e.role, t.status AS task_status,
       t.started_at, t.finished_at
FROM pick_tasks t
JOIN orders o ON o.id = t.order_id
JOIN employees e ON e.id = t.picker_id
ORDER BY t.id;

-- 5. Отобранное количество и итоговая недостача по позициям.
-- Для незавершённого заказа итоговая недостача ещё не определена.
SELECT o.number AS order_number, i.id AS item_id, p.sku, p.name AS product_name,
       i.quantity AS required_quantity, i.picked_quantity,
       CASE WHEN o.status = 'собран' THEN i.quantity - i.picked_quantity END AS shortage_quantity,
       p.unit
FROM orders o
JOIN order_items i ON i.order_id = o.id
JOIN products p ON p.id = i.product_id
ORDER BY o.number, i.id;
