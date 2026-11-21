/** Товар (сущность product логической модели). */
public class Product {

    private final String id;
    private final String sku;
    private final String name;
    private final String unit;

    public Product(String id, String sku, String name, String unit) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.unit = unit;
    }

    public String getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getUnit() {
        return unit;
    }
}
