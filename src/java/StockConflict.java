/** Конфликт позиции заказа с остатками (результат алгоритма 1). */
public class StockConflict {

    public static final String NOT_PLACED = "товар не размещен на складе";
    public static final String NOT_ENOUGH = "недостаточно товара";

    private final OrderItem item;
    private final int available;
    private final String reason;

    public StockConflict(OrderItem item, int available, String reason) {
        this.item = item;
        this.available = available;
        this.reason = reason;
    }

    public OrderItem getItem() {
        return item;
    }

    public int getRequired() {
        return item.getQuantity();
    }

    public int getAvailable() {
        return available;
    }

    public String getReason() {
        return reason;
    }
}
