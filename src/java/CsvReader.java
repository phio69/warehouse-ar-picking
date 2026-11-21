import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Чтение CSV-файлов с разделителем «;»: первая строка — названия столбцов. */
public class CsvReader {

    private static final String SEPARATOR = ";";

    private final String dir;

    public CsvReader(String dir) {
        this.dir = dir;
    }

    /** Возвращает строки файла: каждая строка — словарь «столбец -> значение». */
    public List<Map<String, String>> read(String fileName) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(dir, fileName), StandardCharsets.UTF_8);
        List<Map<String, String>> rows = new ArrayList<>();
        if (lines.isEmpty()) {
            return rows;
        }
        String[] header = lines.get(0).replace("﻿", "").split(SEPARATOR, -1);
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            String[] values = line.split(SEPARATOR, -1);
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < header.length; c++) {
                row.put(header[c].trim(), c < values.length ? values[c].trim() : "");
            }
            rows.add(row);
        }
        return rows;
    }

    public static int toInt(String value) {
        return value == null || value.isEmpty() ? 0 : Integer.parseInt(value);
    }
}
