import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Задание на комплектацию (сущность pick_task).
 * Методы соответствуют задачам BPMN-диаграммы из таблицы автоматизируемых операций.
 */
public class PickTask {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String id;
    private final Order order;
    private final Employee picker;
    private String status;
    private String startedAt = "";
    private String finishedAt = "";
    private List<RouteStep> route = new ArrayList<>();
    private final List<Shortage> shortages = new ArrayList<>();

    public PickTask(String id, Order order, Employee picker, String status) {
        this.id = id;
        this.order = order;
        this.picker = picker;
        this.status = status;
    }

    /** Весь сценарий одного заказа: задачи BPMN-диаграммы по порядку (processOrder из КТ2). */
    public void execute(Warehouse warehouse, MarkerScanner scanner) {
        String pickerName = picker != null ? picker.getFullName() : "не назначен";
        System.out.println("\n=== Заказ " + order.getNumber() + ", задание №" + id
                + ", комплектовщик: " + pickerName + " ===");

        // 1. Сформировать задание на комплектацию
        form(warehouse);

        // 2–4. Обход ячеек по маршруту
        for (int s = 0; s < route.size(); s++) {
            RouteStep step = route.get(s);

            // Сверить ячейку с заданием: сканируем маркеры, пока не попадем в нужную ячейку
            for (String marker : scanner.scan(step, s)) {
                boolean correct = step.checkCell(marker);
                System.out.println("  [Сверить ячейку с заданием] маркер " + marker + " — "
                        + (correct ? "ячейка " + step.getCell().getCode() + " верная"
                                   : "НЕ ТА ЯЧЕЙКА, нужна " + step.getCell().getCode()));
                if (correct) {
                    break;
                }
            }

            // Взять товар из ячейки: сколько есть, но не больше, чем нужно
            OrderItem item = step.getItem();
            int required = item.getQuantity();
            Cell cell = step.getCell();
            int taken = cell.take(required);

            // Ищем дополнительные ячейки только при нехватке товара в основной
            if (taken < required) {
                for (Cell extra : warehouse.cellsOf(item.getProduct())) {
                    if (extra == cell) {
                        continue;
                    }
                    int more = extra.take(required - taken);
                    if (more <= 0) {
                        continue;
                    }
                    taken += more;
                    System.out.println("  [Добор из другой ячейки] " + extra.getCode() + ": взято " + more
                            + " " + item.getProduct().getUnit() + ", в ячейке осталось " + extra.getQuantity());
                    if (taken == required) {
                        break;
                    }
                }
            }

            // Если товара не хватило и после добора — зафиксировать недостачу
            if (taken < required) {
                registerShortage(step.getCell().getCode(), item, taken);
            }
            confirmPick(step, taken);
        }

        // Позиции, для которых на складе не нашлось ячейки, тоже фиксируются как недостача
        for (OrderItem item : order.getItems()) {
            if (!isInRoute(item)) {
                registerShortage("нет ячейки", item, 0);
            }
        }

        // Доставить заказ в зону контроля, закрыть задание
        finish();
        printSummary();
    }

    /** Операция «Сформировать задание на комплектацию». */
    public void form(Warehouse warehouse) {
        System.out.println("[Сформировать задание на комплектацию]");

        List<StockConflict> conflicts = warehouse.checkStock(order.getItems());
        if (conflicts.isEmpty()) {
            System.out.println("  Проверка остатков: конфликтов нет");
        } else {
            System.out.println("  Проверка остатков: найдено конфликтов — " + conflicts.size());
            for (StockConflict c : conflicts) {
                Product product = c.getItem().getProduct();
                System.out.println("    ! " + product.getName() + ": нужно " + c.getRequired()
                        + ", в ячейках " + c.getAvailable() + " " + product.getUnit() + " (" + c.getReason() + ")");
            }
        }

        route = warehouse.buildRoute(order.getItems());
        List<String> codes = new ArrayList<>();
        for (RouteStep step : route) {
            codes.add(step.getCell().getCode());
        }
        System.out.println("  Маршрут обхода, ячеек " + route.size() + ": " + String.join(" -> ", codes));

        status = "в работе";
        startedAt = now();
    }

    /** Операция «Зафиксировать недостачу». */
    public void registerShortage(String cellCode, OrderItem item, int taken) {
        int missing = item.getQuantity() - taken;
        Product product = item.getProduct();
        shortages.add(new Shortage(cellCode, product, missing));
        System.out.println("  [Зафиксировать недостачу] " + cellCode + ": " + product.getName()
                + " — не хватает " + missing + " " + product.getUnit());
    }

    /** Операция «Отметить позицию как выполненную». */
    public void confirmPick(RouteStep step, int taken) {
        OrderItem item = step.getItem();
        Cell cell = step.getCell();
        item.confirmPick(taken);
        Product product = item.getProduct();
        System.out.println("  [Отметить позицию как выполненную] " + product.getName() + ": отобрано "
                + taken + " из " + item.getQuantity() + " " + product.getUnit()
                + ", в ячейке " + cell.getCode() + " осталось " + cell.getQuantity());
    }

    /** Закрыть задание: статус зависит от того, были ли недостачи. */
    public void finish() {
        finishedAt = now();
        status = shortages.isEmpty() ? "собрано" : "собрано с недостачей";
        order.markAssembled();
    }

    /** Вывод итога по заданию. */
    public void printSummary() {
        int complete = 0;
        for (OrderItem item : order.getItems()) {
            if (item.isComplete()) {
                complete++;
            }
        }
        System.out.println("Итог: задание №" + id + " — " + status
                + "; полностью собрано позиций: " + complete + " из " + order.getItems().size());
        for (Shortage s : shortages) {
            System.out.println("  Недостача: " + s.getCellCode() + ", " + s.getProduct().getName()
                    + " — " + s.getMissing() + " " + s.getProduct().getUnit());
        }
        System.out.println("  Начато: " + startedAt + ", закончено: " + finishedAt);
    }

    private boolean isInRoute(OrderItem item) {
        for (RouteStep step : route) {
            if (step.getItem() == item) {
                return true;
            }
        }
        return false;
    }

    private static String now() {
        return LocalDateTime.now().format(TIME_FORMAT);
    }

    public String getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public Employee getPicker() {
        return picker;
    }

    public String getStatus() {
        return status;
    }

    public List<RouteStep> getRoute() {
        return Collections.unmodifiableList(route);
    }

    public List<Shortage> getShortages() {
        return Collections.unmodifiableList(shortages);
    }
}
