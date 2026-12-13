import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * ООП-реализация процесса «Комплектация заказа на складе» (КТ3).
 * Точка входа: загружает склад и выполняет задания по всем заказам.
 */
public class Main {

    public static void main(String[] args) throws IOException, SQLException {
        // вывод в UTF-8, чтобы русский текст корректно отображался в терминале
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        if (args.length > 0 && "--postgres".equals(args[0])) {
            if (args.length != 1) {
                throw new IllegalArgumentException("Для PostgreSQL укажите только --postgres.");
            }
            int completed = PostgresStorage.run(Main::processOrders);
            System.out.println("Сохранено в PostgreSQL. Закрыто заданий: " + completed);
        } else {
            String dataDir = args.length > 0 ? args[0] : "data";
            processOrders(Warehouse.load(dataDir));
        }
    }

    private static List<PickTask> processOrders(Warehouse warehouse) {
        System.out.println("Комплектация заказов на складе (ООП-версия)");
        System.out.println("Загружено: товаров " + warehouse.getProducts().size()
                + ", ячеек " + warehouse.getCells().size()
                + ", заказов " + warehouse.getOrders().size()
                + ", позиций " + warehouse.countItems());

        List<PickTask> completed = new ArrayList<>();
        List<Order> orders = warehouse.getOrders();
        for (int i = 0; i < orders.size(); i++) {
            Order order = orders.get(i);
            if (Order.STATUS_ASSEMBLED.equals(order.getStatus())) {
                System.out.println("\nЗаказ " + order.getNumber() + " уже собран — пропуск");
                continue;
            }
            PickTask task = warehouse.findTask(order);
            if (task == null) {
                System.out.println("\nДля заказа " + order.getNumber() + " нет задания на комплектацию — пропуск");
                continue;
            }
            if (task.isFinished()) {
                System.out.println("\nЗадание №" + task.getId() + " уже завершено — пропуск");
                continue;
            }
            Employee picker = task.getPicker();
            if (picker == null) {
                System.out.println("\nДля задания №" + task.getId() + " не найден комплектовщик — пропуск");
                continue;
            }
            if (!picker.canPick()) {
                System.out.println("\nЗадание №" + task.getId() + " назначено сотруднику " + picker.getFullName()
                        + " (" + picker.getRole() + "), он не может комплектовать — пропуск");
                continue;
            }
            // в первом заказе показываем ошибку сканирования на втором шаге маршрута
            MarkerScanner scanner = (i == 0)
                    ? new MistakeScanner(warehouse.getCells(), 1)
                    : new ExactScanner();
            task.execute(warehouse, scanner);
            completed.add(task);
        }
        return completed;
    }
}
