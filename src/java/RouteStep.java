import java.util.Comparator;

/** Шаг маршрута: позиция заказа и ячейка, из которой ее нужно взять. */
public class RouteStep {

    /** Порядок обхода: сначала зона, затем ряд, затем ярус (compareSteps из КТ2). */
    public static final Comparator<RouteStep> ROUTE_ORDER = Comparator
            .comparing((RouteStep s) -> s.getCell().getZone())
            .thenComparingInt(s -> s.getCell().getRow())
            .thenComparingInt(s -> s.getCell().getLevel());

    private final OrderItem item;
    private final Cell cell;

    public RouteStep(OrderItem item, Cell cell) {
        this.item = item;
        this.cell = cell;
    }

    /** Операция «Сверить ячейку с заданием». */
    public boolean checkCell(String scannedMarker) {
        return cell.hasMarker(scannedMarker);
    }

    public OrderItem getItem() {
        return item;
    }

    public Cell getCell() {
        return cell;
    }
}
