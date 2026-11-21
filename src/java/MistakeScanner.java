import java.util.ArrayList;
import java.util.List;

/** Имитация ошибки: на заданном шаге сначала сканируется чужая ячейка, затем нужная. */
public class MistakeScanner implements MarkerScanner {

    private final List<Cell> cells;
    private final int mistakeStep;

    public MistakeScanner(List<Cell> cells, int mistakeStep) {
        this.cells = cells;
        this.mistakeStep = mistakeStep;
    }

    @Override
    public List<String> scan(RouteStep step, int stepNo) {
        List<String> scans = new ArrayList<>();
        if (stepNo == mistakeStep) {
            for (Cell cell : cells) {
                if (!step.checkCell(cell.getMarker())) {
                    scans.add(cell.getMarker());
                    break;
                }
            }
        }
        scans.add(step.getCell().getMarker());
        return scans;
    }
}
