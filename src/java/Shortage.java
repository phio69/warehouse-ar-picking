/** Зафиксированная недостача: где и какого товара не хватило. */
public class Shortage {

    private final String cellCode;
    private final Product product;
    private final int missing;

    public Shortage(String cellCode, Product product, int missing) {
        this.cellCode = cellCode;
        this.product = product;
        this.missing = missing;
    }

    public String getCellCode() {
        return cellCode;
    }

    public Product getProduct() {
        return product;
    }

    public int getMissing() {
        return missing;
    }
}
