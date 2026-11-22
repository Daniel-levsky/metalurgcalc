package ru.spmi.metcalc.io;

import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.InputMode;
import ru.spmi.metcalc.model.JournalRow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Общая логика табличных форматов (CSV, XLSX): заголовок, строка записи, разбор строки. */
final class TableRows {
    /** Служебные столбцы и краткие результаты — при импорте пропускаются. */
    static final List<String> META = List.of("id", "createdAt", "author", "res_status", "res_casterType", "res_strands",
            "res_liquidDepth", "res_radius", "res_waterFlow", "res_nozzles");

    private TableRows() { }

    static List<String> header() {
        List<String> h = new ArrayList<>(META);
        for (InputColumns.Column c : InputColumns.ALL) h.add(c.key());
        return h;
    }

    static List<String> values(ExportRecord r) {
        JournalRow j = r.row();
        List<String> v = new ArrayList<>();
        if (j == null) {
            for (int i = 0; i < META.size(); i++) v.add("");
        } else {
            v.add(String.valueOf(j.id()));
            v.add(j.createdAt());
            v.add(j.author() == null ? "" : j.author());
            v.add(j.status().name());
            v.add(j.casterType() == null ? "" : j.casterType());
            v.add(String.valueOf(j.strands()));
            v.add(InputColumns.format(round(j.liquidDepth(), 2)));
            v.add(InputColumns.format(round(j.radius(), 2)));
            v.add(InputColumns.format(round(j.waterFlow(), 1)));
            v.add(String.valueOf(j.nozzles()));
        }
        for (InputColumns.Column c : InputColumns.ALL) v.add(c.get().apply(r.input()));
        return v;
    }

    /**
     * Разбирает строки таблицы: первая — ключи столбцов.
     *
     * @param rows строки файла
     * @return разобранные записи (пустые строки пропускаются)
     */
    static List<ParsedRow> parse(List<List<String>> rows) {
        if (rows.isEmpty()) throw new IllegalArgumentException("файл пуст");
        List<String> keys = rows.get(0);
        int known = 0;
        for (String k : keys) if (InputColumns.byKey(k) != null) known++;
        if (known == 0) throw new IllegalArgumentException("в первой строке нет ни одного известного столбца (см. шаблон импорта)");
        List<ParsedRow> out = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            if (r.stream().allMatch(s -> s == null || s.isBlank())) continue;
            Map<String, String> values = new LinkedHashMap<>();
            for (int c = 0; c < keys.size() && c < r.size(); c++) values.put(keys.get(c), r.get(c) == null ? "" : r.get(c));
            out.add(toInput(i + 1, values));
        }
        return out;
    }

    static ParsedRow toInput(int line, Map<String, String> values) {
        CastingInput in = CastingInput.controlExample();
        in.setTitle("Импорт, строка " + line);
        try {
            for (Map.Entry<String, String> e : values.entrySet()) {
                InputColumns.Column col = InputColumns.byKey(e.getKey());
                if (col == null) continue;
                String v = e.getValue();
                if (v.isBlank() && !col.key().equals("strands") && !col.key().equals("casterType")) continue;
                col.set().accept(in, v);
            }
            in.setMode(InputMode.FILE);
            return new ParsedRow(line, in, null);
        } catch (IllegalArgumentException ex) {
            return new ParsedRow(line, null, ex.getMessage());
        }
    }

    private static double round(double x, int d) {
        double p = Math.pow(10, d);
        return Math.round(x * p) / p;
    }
}
