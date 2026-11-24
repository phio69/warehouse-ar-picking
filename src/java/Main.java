import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * ООП-реализация процесса «Комплектация заказа на складе» (КТ3).
 * Точка входа: загружает склад и выполняет задания по всем заказам.
 */
public class Main {

    public static void main(String[] args) throws IOException {
        // вывод в UTF-8, чтобы русский текст корректно отображался в терминале
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        String dataDir = args.length > 0 ? args[0] : "data";

        Warehouse warehouse = Warehouse.load(dataDir);

        System.out.println("Комплектация заказов на складе (ООП-версия)");
        System.out.println("Загружено: товаров " + warehouse.getProducts().size()
                + ", ячеек " + warehouse.getCells().size()
                + ", заказов " + warehouse.getOrders().size()
                + ", позиций " + warehouse.countItems());

        List<Order> orders = warehouse.getOrders();
        for (int i = 0; i < orders.size(); i++) {
            Order order = orders.get(i);
            PickTask task = warehouse.findTask(order);
            if (task == null) {
                System.out.println("\nДля заказа " + order.getNumber() + " нет задания на комплектацию — пропуск");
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
        }
    }
}
