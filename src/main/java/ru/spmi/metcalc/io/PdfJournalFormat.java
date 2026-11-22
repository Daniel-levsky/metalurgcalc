package ru.spmi.metcalc.io;

import ru.spmi.metcalc.report.PdfReports;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Выгрузка журнала в PDF (только запись). */
public class PdfJournalFormat implements ExchangeFormat {
    @Override public String title() { return "PDF (таблица для печати)"; }
    @Override public String extension() { return "pdf"; }
    @Override public boolean canRead() { return false; }

    @Override
    public void write(List<ExportRecord> records, Path file) throws IOException {
        PdfReports.journal(records.stream().map(ExportRecord::row).toList(), "Выгрузка журнала", file);
    }

    @Override
    public List<ParsedRow> read(Path file) {
        throw new UnsupportedOperationException("PDF не загружается обратно");
    }
}
