package ru.spmi.metcalc.io;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.spmi.metcalc.validation.InputValidator;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Книга Excel (Apache POI): лист «Расчёты» — первая строка ключи столбцов, далее по записи на строку;
 * лист «Столбцы» — что означает каждый ключ и допустимый диапазон.
 */
public class XlsxFormat implements ExchangeFormat {
    static {
        // Apache POI пишет через Log4j API; без реализации он печатает в консоль предупреждение — отключаем
        if (System.getProperty("log4j2.loggerContextFactory") == null) {
            System.setProperty("log4j2.loggerContextFactory", "org.apache.logging.log4j.simple.SimpleLoggerContextFactory");
        }
    }

    @Override public String title() { return "Excel (XLSX)"; }
    @Override public String extension() { return "xlsx"; }

    @Override
    public void write(List<ExportRecord> records, Path file) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(file)) {
            CellStyle head = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            head.setFont(bold);
            Sheet s = wb.createSheet("Расчёты");
            List<String> header = TableRows.header();
            Row h = s.createRow(0);
            for (int i = 0; i < header.size(); i++) {
                Cell c = h.createCell(i);
                c.setCellValue(header.get(i));
                c.setCellStyle(head);
            }
            int r = 1;
            for (ExportRecord rec : records) {
                Row row = s.createRow(r++);
                List<String> v = TableRows.values(rec);
                for (int i = 0; i < v.size(); i++) {
                    Cell c = row.createCell(i);
                    Double num = number(v.get(i));
                    if (num != null && !header.get(i).equals("title") && !header.get(i).equals("steelGrade")) c.setCellValue(num);
                    else c.setCellValue(v.get(i));
                }
            }
            s.createFreezePane(0, 1);
            for (int i = 0; i < header.size(); i++) s.setColumnWidth(i, Math.min(40, Math.max(10, header.get(i).length() + 2)) * 256);
            s.setColumnWidth(header.indexOf("title"), 40 * 256);

            Sheet d = wb.createSheet("Столбцы");
            Row dh = d.createRow(0);
            String[] titles = {"Ключ", "Что это", "Допустимо"};
            for (int i = 0; i < titles.length; i++) {
                Cell c = dh.createCell(i);
                c.setCellValue(titles[i]);
                c.setCellStyle(head);
            }
            int k = 1;
            for (InputColumns.Column c : InputColumns.ALL) {
                Row row = d.createRow(k++);
                row.createCell(0).setCellValue(c.key());
                row.createCell(1).setCellValue(c.label());
                String hint;
                try {
                    hint = InputValidator.rule(c.key()).hint();
                } catch (IllegalArgumentException e) {
                    hint = "";
                }
                row.createCell(2).setCellValue(hint);
            }
            d.setColumnWidth(0, 22 * 256);
            d.setColumnWidth(1, 60 * 256);
            d.setColumnWidth(2, 40 * 256);
            wb.write(out);
        }
    }

    private static Double number(String s) {
        if (s == null || s.isBlank() || !s.matches("-?\\d+(,\\d+)?")) return null;
        return Double.parseDouble(s.replace(',', '.'));
    }

    @Override
    public List<ParsedRow> read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file); Workbook wb = WorkbookFactory.create(in)) {
            Sheet s = wb.getSheetAt(0);
            List<List<String>> rows = new ArrayList<>();
            int width = 0;
            for (int r = 0; r <= s.getLastRowNum(); r++) {
                Row row = s.getRow(r);
                List<String> v = new ArrayList<>();
                if (row != null) {
                    if (r == 0) width = row.getLastCellNum();
                    for (int c = 0; c < width; c++) v.add(text(row.getCell(c)));
                }
                rows.add(v);
            }
            return TableRows.parse(rows);
        } catch (org.apache.poi.EmptyFileException | org.apache.poi.openxml4j.exceptions.NotOfficeXmlFileException e) {
            throw new IOException("файл не является книгой Excel", e);
        }
    }

    private static String text(Cell c) {
        if (c == null) return "";
        CellType t = c.getCellType() == CellType.FORMULA ? c.getCachedFormulaResultType() : c.getCellType();
        return switch (t) {
            case NUMERIC -> InputColumns.format(c.getNumericCellValue());
            case BOOLEAN -> c.getBooleanCellValue() ? "да" : "нет";
            case STRING -> c.getStringCellValue();
            default -> "";
        };
    }
}
