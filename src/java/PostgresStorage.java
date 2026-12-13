import java.io.Console;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;

final class PostgresStorage {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/warehouse_kt4";

    private PostgresStorage() {}

    static int run(Function<Warehouse, List<PickTask>> processOrders) throws SQLException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("LOCK TABLE orders, pick_tasks, order_items, cells IN SHARE ROW EXCLUSIVE MODE");
                }
                Warehouse warehouse = load(connection);
                List<Cell> cells = warehouse.getCells();
                List<Integer> initialQuantities = cells.stream().map(Cell::getQuantity).toList();
                List<PickTask> completed = processOrders.apply(warehouse);
                if (!completed.isEmpty()) {
                    save(connection, cells, initialQuantities, completed);
                }
                connection.commit();
                return completed.size();
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    private static Connection connect() throws SQLException {
        Map<String, String> env = System.getenv();
        String url = env.getOrDefault("WAREHOUSE_DB_URL", DEFAULT_URL);
        String user = env.getOrDefault("WAREHOUSE_DB_USER", "postgres");
        Properties credentials = new Properties();
        credentials.setProperty("user", user);

        String password = env.get("WAREHOUSE_DB_PASSWORD");
        Console console = System.console();
        if (password == null && console != null) {
            char[] entered = console.readPassword("Пароль PostgreSQL для %s: ", user);
            if (entered != null) {
                password = new String(entered);
                Arrays.fill(entered, '\0');
            }
        }
        if (password != null) {
            credentials.setProperty("password", password);
        }
        return DriverManager.getConnection(url, credentials);
    }

    private static Warehouse load(Connection connection) throws SQLException {
        Map<String, Product> products = new LinkedHashMap<>();
        Map<String, Employee> employees = new LinkedHashMap<>();
        Map<String, Order> orders = new LinkedHashMap<>();
        List<Cell> cells = new ArrayList<>();
        List<PickTask> tasks = new ArrayList<>();

        try (Statement statement = connection.createStatement()) {
            try (ResultSet rows = statement.executeQuery("SELECT id, sku, name, unit FROM products ORDER BY id")) {
                while (rows.next()) {
                    String id = rows.getString("id");
                    products.put(id, new Product(id, rows.getString("sku"), rows.getString("name"), rows.getString("unit")));
                }
            }
            try (ResultSet rows = statement.executeQuery("SELECT id, full_name, role FROM employees ORDER BY id")) {
                while (rows.next()) {
                    String id = rows.getString("id");
                    employees.put(id, Employee.create(id, rows.getString("full_name"), rows.getString("role")));
                }
            }
            try (ResultSet rows = statement.executeQuery("SELECT id, number, created_at, status FROM orders ORDER BY id")) {
                while (rows.next()) {
                    String id = rows.getString("id");
                    orders.put(id, new Order(id, rows.getString("number"), rows.getString("created_at"), rows.getString("status")));
                }
            }
            try (ResultSet rows = statement.executeQuery("""
                    SELECT id, code, zone, row_no, level_no, marker, product_id, quantity
                    FROM cells ORDER BY id
                    """)) {
                while (rows.next()) {
                    cells.add(new Cell(rows.getString("id"), rows.getString("code"), rows.getString("zone"),
                            rows.getInt("row_no"), rows.getInt("level_no"), rows.getString("marker"),
                            products.get(rows.getString("product_id")), rows.getInt("quantity")));
                }
            }
            try (ResultSet rows = statement.executeQuery("""
                    SELECT id, order_id, product_id, quantity, picked_quantity
                    FROM order_items ORDER BY id
                    """)) {
                while (rows.next()) {
                    Order order = orders.get(rows.getString("order_id"));
                    order.addItem(rows.getString("id"), products.get(rows.getString("product_id")),
                            rows.getInt("quantity"), rows.getInt("picked_quantity"));
                }
            }
            try (ResultSet rows = statement.executeQuery("""
                    SELECT id, order_id, picker_id, status, started_at, finished_at
                    FROM pick_tasks ORDER BY id
                    """)) {
                while (rows.next()) {
                    tasks.add(new PickTask(rows.getString("id"), orders.get(rows.getString("order_id")),
                            employees.get(rows.getString("picker_id")), rows.getString("status"),
                            rows.getObject("started_at", LocalDateTime.class),
                            rows.getObject("finished_at", LocalDateTime.class)));
                }
            }
        }
        return new Warehouse(products, cells, employees, new ArrayList<>(orders.values()), tasks);
    }

    private static void save(Connection connection, List<Cell> cells, List<Integer> initialQuantities,
                             List<PickTask> completed) throws SQLException {
        try (PreparedStatement cellUpdate = connection.prepareStatement("UPDATE cells SET quantity = ? WHERE id = ?");
             PreparedStatement itemUpdate = connection.prepareStatement("UPDATE order_items SET picked_quantity = ? WHERE id = ?");
             PreparedStatement orderUpdate = connection.prepareStatement("UPDATE orders SET status = ? WHERE id = ?");
             PreparedStatement taskUpdate = connection.prepareStatement(
                     "UPDATE pick_tasks SET status = ?, started_at = ?, finished_at = ? WHERE id = ?")) {
            for (int i = 0; i < cells.size(); i++) {
                Cell cell = cells.get(i);
                if (cell.getQuantity() != initialQuantities.get(i)) {
                    cellUpdate.setInt(1, cell.getQuantity());
                    cellUpdate.setLong(2, Long.parseLong(cell.getId()));
                    updateOne(cellUpdate);
                }
            }
            for (PickTask task : completed) {
                Order order = task.getOrder();
                for (OrderItem item : order.getItems()) {
                    itemUpdate.setInt(1, item.getPickedQuantity());
                    itemUpdate.setLong(2, Long.parseLong(item.getId()));
                    updateOne(itemUpdate);
                }
                orderUpdate.setString(1, order.getStatus());
                orderUpdate.setLong(2, Long.parseLong(order.getId()));
                updateOne(orderUpdate);
                taskUpdate.setString(1, task.getStatus());
                taskUpdate.setObject(2, task.getStartedAt());
                taskUpdate.setObject(3, task.getFinishedAt());
                taskUpdate.setLong(4, Long.parseLong(task.getId()));
                updateOne(taskUpdate);
            }
        }
    }

    private static void updateOne(PreparedStatement statement) throws SQLException {
        if (statement.executeUpdate() != 1) {
            throw new SQLException("Не удалось сохранить одну из записей комплектации.");
        }
    }
}
