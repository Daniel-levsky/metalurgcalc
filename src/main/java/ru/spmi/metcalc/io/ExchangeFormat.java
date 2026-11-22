package ru.spmi.metcalc.io;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Формат файла обмена журналом. Новый формат = новый класс, остальной код не меняется.
 */
public interface ExchangeFormat {
    /** @return название для диалога выбора файла */
    String title();

    /** @return расширение без точки */
    String extension();

    /** @return true, если формат умеет читать (PDF — только выгрузка) */
    default boolean canRead() { return true; }

    /**
     * Записывает файл.
     *
     * @param records записи
     * @param file    путь
     * @throws IOException ошибка записи
     */
    void write(List<ExportRecord> records, Path file) throws IOException;

    /**
     * Читает файл.
     *
     * @param file путь
     * @return строки с исходными данными или ошибками разбора
     * @throws IOException ошибка чтения или неверная структура файла
     */
    List<ParsedRow> read(Path file) throws IOException;

    /** Все форматы обмена. */
    static List<ExchangeFormat> all() {
        return List.of(new CsvFormat(), new XlsxFormat(), new JsonFormat(), new PdfJournalFormat());
    }

    /**
     * @param file путь
     * @return формат по расширению или null
     */
    static ExchangeFormat byFile(Path file) {
        String name = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        for (ExchangeFormat f : all()) if (name.endsWith("." + f.extension())) return f;
        return null;
    }
}
