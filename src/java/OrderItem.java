/** Позиция заказа (сущность order_item): какой товар и сколько нужно собрать. */
public class OrderItem {

    private final String id;
    private final Product product;
    private final int quantity;
    private int pickedQuantity;

    public OrderItem(String id, Product product, int quantity, int pickedQuantity) {
        this.id = id;
        this.product = product;
        this.quantity = quantity;
        this.pickedQuantity = pickedQuantity;
    }

    /** Запомнить, сколько товара фактически отобрано. */
    public void confirmPick(int taken) {
        pickedQuantity = taken;
    }

    /** Позиция собрана полностью. */
    public boolean isComplete() {
        return pickedQuantity == quantity;
    }

    public String getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getPickedQuantity() {
        return pickedQuantity;
    }

    public int getRemainingQuantity() {
        return quantity - pickedQuantity;
    }
}
