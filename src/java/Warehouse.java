import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Склад: товары, ячейки, сотрудники, заказы и задания на комплектацию.
 * Здесь же оба алгоритма из КТ2: проверка остатков и построение маршрута.
 */
public class Warehouse {

    private final Map<String, Product> products = new LinkedHashMap<>();
    private final List<Cell> cells = new ArrayList<>();
    private final Map<String, Employee> employees = new LinkedHashMap<>();
    private final List<Order> orders = new ArrayList<>();
    private final List<PickTask> tasks = new ArrayList<>();

    public Warehouse() {}

    Warehouse(Map<String, Product> products, List<Cell> cells, Map<String, Employee> employees,
              List<Order> orders, List<PickTask> tasks) {
        this.products.putAll(products);
        this.cells.addAll(cells);
        this.employees.putAll(employees);
        this.orders.addAll(orders);
        this.tasks.addAll(tasks);
    }

    /** Загружает склад из CSV-файлов папки dir. */
    public static Warehouse load(String dir) throws IOException {
        CsvReader csv = new CsvReader(dir);
        Warehouse w = new Warehouse();

        for (Map<String, String> r : csv.read("products.csv")) {
            w.products.put(r.get("id"), new Product(r.get("id"), r.get("sku"), r.get("name"), r.get("unit")));
        }
        for (Map<String, String> r : csv.read("cells.csv")) {
            w.cells.add(new Cell(r.get("id"), r.get("code"), r.get("zone"),
                    CsvReader.toInt(r.get("row")), CsvReader.toInt(r.get("level")), r.get("marker"),
                    w.products.get(r.get("product_id")), CsvReader.toInt(r.get("quantity"))));
        }
        for (Map<String, String> r : csv.read("employees.csv")) {
            w.employees.put(r.get("id"), Employee.create(r.get("id"), r.get("full_name"), r.get("role")));
        }
        Map<String, Order> orderById = new HashMap<>();
        for (Map<String, String> r : csv.read("orders.csv")) {
            Order order = new Order(r.get("id"), r.get("number"), r.get("created_at"), r.get("status"));
            w.orders.add(order);
            orderById.put(order.getId(), order);
        }
        for (Map<String, String> r : csv.read("order_items.csv")) {
            Order order = orderById.get(r.get("order_id"));
            order.addItem(r.get("id"), w.products.get(r.get("product_id")),
                    CsvReader.toInt(r.get("quantity")), CsvReader.toInt(r.get("picked_quantity")));
        }
        for (Map<String, String> r : csv.read("pick_tasks.csv")) {
            w.tasks.add(new PickTask(r.get("id"), orderById.get(r.get("order_id")),
                    w.employees.get(r.get("picker_id")), r.get("status")));
        }
        return w;
    }

    /**
     * Алгоритм 1. Проверка позиций заказа на конфликты с остатками в ячейках.
     * n — число позиций заказа, m — число ячеек склада.
     * Внешний цикл по позициям (n раз), внутренний по всем ячейкам (m раз): O(n·m) по времени.
     * Память: список конфликтов, в худшем случае n записей — O(n).
     */
    public List<StockConflict> checkStock(List<OrderItem> items) {
        List<StockConflict> conflicts = new ArrayList<>();
        for (OrderItem item : items) {
            long available = 0;
            boolean placed = false;
            for (Cell cell : cells) {
                if (cell.holds(item.getProduct())) {
                    available += cell.getQuantity();
                    placed = true;
                }
            }
            if (!placed) {
                conflicts.add(new StockConflict(item, available, StockConflict.NOT_PLACED));
            } else if (available < item.getRemainingQuantity()) {
                conflicts.add(new StockConflict(item, available, StockConflict.NOT_ENOUGH));
            }
        }
        return conflicts;
    }

    /**
     * Алгоритм 2. Построение маршрута обхода ячеек.
     * Словарь «товар -> ячейка» за один проход по ячейкам (m шагов, поиск в HashMap O(1)),
     * затем шаг маршрута для каждой позиции (n шагов) и сортировка по зоне, ряду и ярусу.
     * List.sort использует TimSort: O(n log n). Итого O(m + n log n) по времени, O(m + n) по памяти.
     */
    public List<RouteStep> buildRoute(List<OrderItem> items) {
        Map<String, Cell> cellByProduct = new HashMap<>();
        for (Cell cell : cells) {
            if (cell.getProduct() != null) {
                cellByProduct.putIfAbsent(cell.getProduct().getId(), cell);
            }
        }

        List<RouteStep> route = new ArrayList<>();
        for (OrderItem item : items) {
            Cell cell = cellByProduct.get(item.getProduct().getId());
            if (cell != null) {
                route.add(new RouteStep(item, cell));
            }
        }

        route.sort(RouteStep.ROUTE_ORDER);
        return route;
    }

    /** Все ячейки, в которых лежит товар, в порядке файла cells.csv. */
    public List<Cell> cellsOf(Product product) {
        List<Cell> result = new ArrayList<>();
        for (Cell cell : cells) {
            if (cell.holds(product)) {
                result.add(cell);
            }
        }
        return result;
    }

    /** Задание на комплектацию для заказа или null, если его нет. */
    public PickTask findTask(Order order) {
        for (PickTask task : tasks) {
            if (task.getOrder() == order) {
                return task;
            }
        }
        return null;
    }

    public int countItems() {
        int count = 0;
        for (Order order : orders) {
            count += order.getItems().size();
        }
        return count;
    }

    public List<Cell> getCells() {
        return Collections.unmodifiableList(cells);
    }

    public List<Order> getOrders() {
        return Collections.unmodifiableList(orders);
    }

    public Map<String, Product> getProducts() {
        return Collections.unmodifiableMap(products);
    }

    public Map<String, Employee> getEmployees() {
        return Collections.unmodifiableMap(employees);
    }
}
