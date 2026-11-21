import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Заказ клиента (сущность order). Позиции принадлежат заказу и без него не существуют. */
public class Order {

    public static final String STATUS_ASSEMBLED = "собран";

    private final String id;
    private final String number;
    private final String createdAt;
    private String status;
    private final List<OrderItem> items = new ArrayList<>();

    public Order(String id, String number, String createdAt, String status) {
        this.id = id;
        this.number = number;
        this.createdAt = createdAt;
        this.status = status;
    }

    public OrderItem addItem(String itemId, Product product, int quantity, int pickedQuantity) {
        OrderItem item = new OrderItem(itemId, product, quantity, pickedQuantity);
        items.add(item);
        return item;
    }

    /** Заказ собран и передан в зону контроля. */
    public void markAssembled() {
        status = STATUS_ASSEMBLED;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public String getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getStatus() {
        return status;
    }
}
