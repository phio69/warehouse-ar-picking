/** Ячейка хранения (сущность cell): адрес, AR-маркер, товар и его остаток. */
public class Cell {

    private final String id;
    private final String code;
    private final String zone;
    private final int row;
    private final int level;
    private final String marker;
    private final Product product;
    private int quantity;

    public Cell(String id, String code, String zone, int row, int level,
                String marker, Product product, int quantity) {
        this.id = id;
        this.code = code;
        this.zone = zone;
        this.row = row;
        this.level = level;
        this.marker = marker;
        this.product = product;
        this.quantity = quantity;
    }

    /** Хранится ли в ячейке данный товар. */
    public boolean holds(Product other) {
        return product != null && product.getId().equals(other.getId());
    }

    /** Совпадает ли отсканированный маркер с маркером ячейки. */
    public boolean hasMarker(String scannedMarker) {
        return marker.equals(scannedMarker);
    }

    /** Взять товар: сколько есть, но не больше, чем нужно. Возвращает взятое количество. */
    public int take(int required) {
        int taken = Math.min(required, quantity);
        quantity -= taken;
        return taken;
    }

    public String getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getZone() {
        return zone;
    }

    public int getRow() {
        return row;
    }

    public int getLevel() {
        return level;
    }

    public String getMarker() {
        return marker;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }
}
