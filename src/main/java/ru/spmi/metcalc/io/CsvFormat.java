package ru.spmi.metcalc.io;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * CSV для Excel с русской локалью: разделитель «;», десятичная запятая, UTF-8 с BOM.
 * Значения с «;», кавычками или переводом строки заключаются в кавычки (RFC 4180).
 */
public class CsvFormat implements ExchangeFormat {
    private static final char SEP = ';';

    @Override public String title() { return "CSV (Excel, разделитель «;»)"; }
    @Override public String extension() { return "csv"; }

    @Override
    public void write(List<ExportRecord> records, Path file) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write('﻿');
            line(w, TableRows.header());
            for (ExportRecord r : records) line(w, TableRows.values(r));
        }
    }

    private static void line(BufferedWriter w, List<String> values) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(SEP);
            String v = values.get(i) == null ? "" : values.get(i);
            if (v.indexOf(SEP) >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0) {
                sb.append('"').append(v.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(v);
            }
        }
        w.write(sb.toString());
        w.write("\r\n");
    }

    @Override
    public List<ParsedRow> read(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) text = text.substring(1);
        char sep = text.indexOf(';') >= 0 || text.indexOf(',') < 0 ? ';' : ',';
        return TableRows.parse(split(text, sep));
    }

    /** Разбор CSV с учётом кавычек и переводов строк внутри значений. */
    static List<List<String>> split(String text, char sep) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == sep) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }
}
