import java.util.List;

/** Комплектовщик сразу наводит камеру на нужную ячейку. */
public class ExactScanner implements MarkerScanner {

    @Override
    public List<String> scan(RouteStep step, int stepNo) {
        return List.of(step.getCell().getMarker());
    }
}
