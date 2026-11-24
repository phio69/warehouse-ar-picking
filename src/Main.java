import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Процедурная реализация процесса «Комплектация заказа на складе» (КТ2).
 *
 * Только статические функции и стандартные структуры данных:
 * одна запись таблицы — Map<String, String> (столбец -> значение),
 * одна таблица — List<Map<String, String>>. Своих классов для сущностей нет,
 * глобальных изменяемых переменных нет: все данные передаются через параметры.
 *
 * Операции из таблицы автоматизируемых операций (задачи BPMN-диаграммы):
 *   «Сформировать задание на комплектацию»  -> formPickTask()  (внутри: checkStock(), buildRoute())
 *   «Сверить ячейку с заданием»             -> checkCell()
 *   «Зафиксировать недостачу»               -> registerShortage()
 *   «Отметить позицию как выполненную»      -> confirmPick()
 */
public class Main {

    private static final String SEPARATOR = ";";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) throws IOException {
        // вывод в UTF-8, чтобы русский текст корректно отображался в терминале
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        String dataDir = args.length > 0 ? args[0] : "data";

        List<Map<String, String>> products = readCsv(dataDir, "products.csv");
        List<Map<String, String>> cells = readCsv(dataDir, "cells.csv");
        List<Map<String, String>> employees = readCsv(dataDir, "employees.csv");
        List<Map<String, String>> orders = readCsv(dataDir, "orders.csv");
        List<Map<String, String>> orderItems = readCsv(dataDir, "order_items.csv");
        List<Map<String, String>> pickTasks = readCsv(dataDir, "pick_tasks.csv");

        Map<String, Map<String, String>> productById = indexById(products);
        Map<String, Map<String, String>> employeeById = indexById(employees);
        Map<String, Map<String, String>> cellById = indexById(cells);

        System.out.println("Комплектация заказов на складе (процедурная версия)");
        System.out.println("Загружено: товаров " + products.size() + ", ячеек " + cells.size()
                + ", заказов " + orders.size() + ", позиций " + orderItems.size());

        for (int i = 0; i < orders.size(); i++) {
            Map<String, String> order = orders.get(i);
            Map<String, String> task = findTaskByOrder(pickTasks, order.get("id"));
            if (task == null) {
                System.out.println("\nДля заказа " + order.get("number") + " нет задания на комплектацию — пропуск");
                continue;
            }
            List<Map<String, String>> items = itemsOfOrder(orderItems, order.get("id"));
            boolean simulateMistake = (i == 0); // в первом заказе показываем ошибку сканирования
            processOrder(order, task, items, cells, cellById, productById, employeeById, simulateMistake);
        }
    }


    // Сценарий одного заказа: проходит задачи BPMN-диаграммы по порядку
    static void processOrder(Map<String, String> order, Map<String, String> task,
                             List<Map<String, String>> items, List<Map<String, String>> cells,
                             Map<String, Map<String, String>> cellById,
                             Map<String, Map<String, String>> productById,
                             Map<String, Map<String, String>> employeeById,
                             boolean simulateMistake) {
        Map<String, String> picker = employeeById.get(task.get("picker_id"));
        if (picker == null) {
            System.out.println("\nДля задания №" + task.get("id") + " не найден комплектовщик — пропуск");
            return;
        }
        String pickerName = picker.get("full_name");
        System.out.println("\n=== Заказ " + order.get("number") + ", задание №" + task.get("id")
                + ", комплектовщик: " + pickerName + " ===");

        // 1. Сформировать задание на комплектацию
        List<Map<String, String>> route = formPickTask(task, items, cells, productById);

        // 2–4. Обход ячеек по маршруту
        List<Map<String, String>> shortages = new ArrayList<>();
        for (int s = 0; s < route.size(); s++) {
            Map<String, String> step = route.get(s);
            Map<String, String> item = findById(items, step.get("item_id"));
            Map<String, String> cell = cellById.get(step.get("cell_id"));

            // Сверить ячейку с заданием: сканируем маркеры, пока не попадём в нужную ячейку
            List<String> scans = scansForStep(step, cells, simulateMistake && s == 1);
            for (String marker : scans) {
                boolean correct = checkCell(marker, step);
                System.out.println("  [Сверить ячейку с заданием] маркер " + marker + " — "
                        + (correct ? "ячейка " + step.get("code") + " верная" : "НЕ ТА ЯЧЕЙКА, нужна " + step.get("code")));
                if (correct) {
                    break;
                }
            }

            // Взять товар из ячейки: сколько есть, но не больше, чем нужно
            int required = toInt(item.get("quantity"));
            int available = toInt(cell.get("quantity"));
            int taken = Math.min(required, available);
            cell.put("quantity", String.valueOf(available - taken));

            // Добор: товар может лежать в нескольких ячейках, а checkStock суммирует остаток по всем
            for (Map<String, String> extra : cells) {
                if (taken == required) {
                    break;
                }
                if (extra != cell && extra.get("product_id").equals(item.get("product_id"))) {
                    int more = Math.min(required - taken, toInt(extra.get("quantity")));
                    if (more > 0) {
                        extra.put("quantity", String.valueOf(toInt(extra.get("quantity")) - more));
                        taken += more;
                        System.out.println("  [Добор из другой ячейки] " + extra.get("code") + ": взято " + more
                                + " " + productById.get(item.get("product_id")).get("unit")
                                + ", в ячейке осталось " + extra.get("quantity"));
                    }
                }
            }

            // Товара в ячейке достаточно?
            if (taken < required) {
                shortages.add(registerShortage(step, item, productById, taken));
            }
            confirmPick(item, cell, taken, productById);
        }

        // Позиции, для которых на складе не нашлось ячейки, тоже фиксируются как недостача
        for (Map<String, String> item : items) {
            if (!isInRoute(route, item.get("id"))) {
                Map<String, String> noCell = new HashMap<>();
                noCell.put("code", "нет ячейки");
                shortages.add(registerShortage(noCell, item, productById, 0));
            }
        }

        // Доставить заказ в зону контроля, закрыть задание
        task.put("finished_at", now());
        task.put("status", shortages.isEmpty() ? "собрано" : "собрано с недостачей");
        order.put("status", "собран");
        printSummary(task, items, shortages, productById);
    }

    // Операция «Сформировать задание на комплектацию»
    static List<Map<String, String>> formPickTask(Map<String, String> task, List<Map<String, String>> items,
                                                  List<Map<String, String>> cells,
                                                  Map<String, Map<String, String>> productById) {
        System.out.println("[Сформировать задание на комплектацию]");

        List<Map<String, String>> conflicts = checkStock(items, cells);
        if (conflicts.isEmpty()) {
            System.out.println("  Проверка остатков: конфликтов нет");
        } else {
            System.out.println("  Проверка остатков: найдено конфликтов — " + conflicts.size());
            for (Map<String, String> c : conflicts) {
                Map<String, String> product = productById.get(c.get("product_id"));
                System.out.println("    ! " + product.get("name") + ": нужно " + c.get("required")
                        + ", в ячейках " + c.get("available") + " " + product.get("unit") + " (" + c.get("reason") + ")");
            }
        }

        List<Map<String, String>> route = buildRoute(items, cells);
        StringBuilder path = new StringBuilder();
        for (Map<String, String> step : route) {
            if (path.length() > 0) {
                path.append(" -> ");
            }
            path.append(step.get("code"));
        }
        System.out.println("  Маршрут обхода, ячеек " + route.size() + ": " + path);

        task.put("status", "в работе");
        task.put("started_at", now());
        return route;
    }

    /**
     * Алгоритм 1. Проверка позиций заказа на конфликты с остатками в ячейках.
     * n — число позиций заказа, m — число ячеек склада.
     * Внешний цикл по позициям (n раз), внутренний по всем ячейкам (m раз): O(n·m) по времени.
     * Память: список конфликтов, в худшем случае n записей — O(n).
     */
    static List<Map<String, String>> checkStock(List<Map<String, String>> items, List<Map<String, String>> cells) {
        List<Map<String, String>> conflicts = new ArrayList<>();
        for (Map<String, String> item : items) {
            int required = toInt(item.get("quantity"));
            int available = 0;
            boolean placed = false;
            for (Map<String, String> cell : cells) {
                if (cell.get("product_id").equals(item.get("product_id"))) {
                    available += toInt(cell.get("quantity"));
                    placed = true;
                }
            }
            if (!placed) {
                conflicts.add(conflict(item, required, available, "товар не размещен на складе"));
            } else if (available < required) {
                conflicts.add(conflict(item, required, available, "недостаточно товара"));
            }
        }
        return conflicts;
    }

    /**
     * Алгоритм 2. Построение маршрута обхода ячеек.
     * Сначала словарь «товар -> ячейка» за один проход по ячейкам (m шагов, поиск в HashMap O(1)),
     * затем шаг маршрута для каждой позиции (n шагов) и сортировка шагов по зоне, ряду и ярусу.
     * List.sort использует TimSort: O(n log n). Итого O(m + n log n) по времени, O(m + n) по памяти.
     */
    static List<Map<String, String>> buildRoute(List<Map<String, String>> items, List<Map<String, String>> cells) {
        Map<String, Map<String, String>> cellByProduct = new HashMap<>();
        for (Map<String, String> cell : cells) {
            if (!cellByProduct.containsKey(cell.get("product_id"))) {
                cellByProduct.put(cell.get("product_id"), cell);
            }
        }

        List<Map<String, String>> route = new ArrayList<>();
        for (Map<String, String> item : items) {
            Map<String, String> cell = cellByProduct.get(item.get("product_id"));
            if (cell != null) {
                Map<String, String> step = new HashMap<>();
                step.put("item_id", item.get("id"));
                step.put("cell_id", cell.get("id"));
                step.put("code", cell.get("code"));
                step.put("zone", cell.get("zone"));
                step.put("row", cell.get("row"));
                step.put("level", cell.get("level"));
                step.put("marker", cell.get("marker"));
                route.add(step);
            }
        }

        route.sort(Main::compareSteps);
        return route;
    }

    /** Порядок обхода: сначала зона, затем ряд, затем ярус. */
    static int compareSteps(Map<String, String> a, Map<String, String> b) {
        int byZone = a.get("zone").compareTo(b.get("zone"));
        if (byZone != 0) {
            return byZone;
        }
        int byRow = Integer.compare(toInt(a.get("row")), toInt(b.get("row")));
        if (byRow != 0) {
            return byRow;
        }
        return Integer.compare(toInt(a.get("level")), toInt(b.get("level")));
    }

    // Операция «Сверить ячейку с заданием»
    static boolean checkCell(String scannedMarker, Map<String, String> step) {
        return scannedMarker.equals(step.get("marker"));
    }

    // Операция «Зафиксировать недостачу»
    static Map<String, String> registerShortage(Map<String, String> step, Map<String, String> item,
                                                Map<String, Map<String, String>> productById, int taken) {
        int required = toInt(item.get("quantity"));
        Map<String, String> product = productById.get(item.get("product_id"));
        Map<String, String> shortage = new HashMap<>();
        shortage.put("code", step.get("code"));
        shortage.put("product_id", item.get("product_id"));
        shortage.put("missing", String.valueOf(required - taken));
        System.out.println("  [Зафиксировать недостачу] " + step.get("code") + ": " + product.get("name")
                + " — не хватает " + (required - taken) + " " + product.get("unit"));
        return shortage;
    }

    // Операция «Отметить позицию как выполненную»
    static void confirmPick(Map<String, String> item, Map<String, String> cell, int taken,
                            Map<String, Map<String, String>> productById) {
        item.put("picked_quantity", String.valueOf(taken));
        Map<String, String> product = productById.get(item.get("product_id"));
        System.out.println("  [Отметить позицию как выполненную] " + product.get("name") + ": отобрано "
                + taken + " из " + item.get("quantity") + " " + product.get("unit")
                + ", в ячейке " + cell.get("code") + " осталось " + cell.get("quantity"));
    }

    // Вывод итога по заданию
    static void printSummary(Map<String, String> task, List<Map<String, String>> items,
                             List<Map<String, String>> shortages, Map<String, Map<String, String>> productById) {
        int complete = 0;
        for (Map<String, String> item : items) {
            if (toInt(item.get("picked_quantity")) == toInt(item.get("quantity"))) {
                complete++;
            }
        }
        System.out.println("Итог: задание №" + task.get("id") + " — " + task.get("status")
                + "; полностью собрано позиций: " + complete + " из " + items.size());
        for (Map<String, String> s : shortages) {
            Map<String, String> product = productById.get(s.get("product_id"));
            System.out.println("  Недостача: " + s.get("code") + ", " + product.get("name")
                    + " — " + s.get("missing") + " " + product.get("unit"));
        }
        System.out.println("  Начато: " + task.get("started_at") + ", закончено: " + task.get("finished_at"));
    }


    // Вспомогательные функции
    
    /** Имитация сканирования маркеров камерой: при ошибке сначала «сканируется» соседняя ячейка. */
    static List<String> scansForStep(Map<String, String> step, List<Map<String, String>> cells, boolean withMistake) {
        List<String> scans = new ArrayList<>();
        if (withMistake) {
            for (Map<String, String> cell : cells) {
                if (!cell.get("marker").equals(step.get("marker"))) {
                    scans.add(cell.get("marker"));
                    break;
                }
            }
        }
        scans.add(step.get("marker"));
        return scans;
    }

    static Map<String, String> conflict(Map<String, String> item, int required, int available, String reason) {
        Map<String, String> c = new HashMap<>();
        c.put("item_id", item.get("id"));
        c.put("product_id", item.get("product_id"));
        c.put("required", String.valueOf(required));
        c.put("available", String.valueOf(available));
        c.put("reason", reason);
        return c;
    }

    static List<Map<String, String>> itemsOfOrder(List<Map<String, String>> items, String orderId) {
        List<Map<String, String>> result = new ArrayList<>();
        for (Map<String, String> item : items) {
            if (item.get("order_id").equals(orderId)) {
                result.add(item);
            }
        }
        return result;
    }

    static boolean isInRoute(List<Map<String, String>> route, String itemId) {
        for (Map<String, String> step : route) {
            if (step.get("item_id").equals(itemId)) {
                return true;
            }
        }
        return false;
    }

    static Map<String, String> findTaskByOrder(List<Map<String, String>> tasks, String orderId) {
        for (Map<String, String> task : tasks) {
            if (task.get("order_id").equals(orderId)) {
                return task;
            }
        }
        return null;
    }

    static Map<String, String> findById(List<Map<String, String>> rows, String id) {
        for (Map<String, String> row : rows) {
            if (row.get("id").equals(id)) {
                return row;
            }
        }
        return null;
    }

    static Map<String, Map<String, String>> indexById(List<Map<String, String>> rows) {
        Map<String, Map<String, String>> index = new HashMap<>();
        for (Map<String, String> row : rows) {
            index.put(row.get("id"), row);
        }
        return index;
    }

    /** Читает CSV с разделителем «;»: первая строка — названия столбцов. */
    static List<Map<String, String>> readCsv(String dir, String fileName) throws IOException {
        Path path = Paths.get(dir, fileName);
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        List<Map<String, String>> rows = new ArrayList<>();
        if (lines.isEmpty()) {
            return rows;
        }
        String[] header = lines.get(0).replace("﻿", "").split(SEPARATOR, -1);
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            String[] values = line.split(SEPARATOR, -1);
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < header.length; c++) {
                row.put(header[c].trim(), c < values.length ? values[c].trim() : "");
            }
            rows.add(row);
        }
        return rows;
    }

    static int toInt(String value) {
        return value == null || value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    static String now() {
        return LocalDateTime.now().format(TIME_FORMAT);
    }
}
