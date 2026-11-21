import java.util.List;

/**
 * Сканер AR-маркеров: какие маркеры камера считает на шаге маршрута.
 * Реализации: ExactScanner (сразу нужная ячейка) и MistakeScanner (сначала соседняя).
 */
public interface MarkerScanner {

    /**
     * @param step   текущий шаг маршрута
     * @param stepNo номер шага, начиная с 0
     * @return маркеры в порядке сканирования; последний — маркер нужной ячейки
     */
    List<String> scan(RouteStep step, int stepNo);
}
