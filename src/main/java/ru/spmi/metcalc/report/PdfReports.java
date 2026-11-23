package ru.spmi.metcalc.report;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.HeaderFooter;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import ru.spmi.metcalc.io.InputColumns;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.Check;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.model.SolutionStep;
import ru.spmi.metcalc.util.Fmt;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Отчёты PDF (OpenPDF): по одному расчёту и по журналу. Кириллица — встроенный шрифт Liberation Sans (SIL OFL).
 */
public final class PdfReports {
    private static final DateTimeFormatter NOW = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final Color ACCENT = new Color(0x26, 0x75, 0xBF);
    private static final Color HEAD_BG = new Color(0xEE, 0xF2, 0xF7);
    private static final Color MUTED = new Color(0x70, 0x70, 0x70);

    private static BaseFont regular;
    private static BaseFont bold;

    private PdfReports() { }

    private static synchronized void fonts() throws IOException {
        if (regular != null) return;
        regular = load("/fonts/LiberationSans-Regular.ttf");
        bold = load("/fonts/LiberationSans-Bold.ttf");
    }

    private static BaseFont load(String res) throws IOException {
        try (InputStream in = PdfReports.class.getResourceAsStream(res)) {
            if (in == null) throw new IOException("нет шрифта " + res);
            byte[] bytes = in.readAllBytes();
            return BaseFont.createFont(res.substring(res.lastIndexOf('/') + 1), BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
        } catch (DocumentException e) {
            throw new IOException(e);
        }
    }

    private static Font f(float size) { return new Font(regular, size); }
    private static Font b(float size) { return new Font(bold, size); }
    private static Font f(float size, Color c) { Font x = new Font(regular, size); x.setColor(c); return x; }

    /**
     * Отчёт по одному расчёту: исходные данные, результаты, замечания и ход решения.
     *
     * @param r      результат
     * @param author кто выполнил
     * @param file   куда сохранить
     * @throws IOException ошибка записи
     */
    public static void calculation(CalculationResult r, String author, Path file) throws IOException {
        fonts();
        Document doc = new Document(PageSize.A4, 50, 40, 40, 45);
        try (OutputStream out = Files.newOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            footer(doc);
            doc.open();
            doc.add(new Paragraph("Отчёт по расчёту МНЛЗ и зоны вторичного охлаждения", b(15)));
            doc.add(new Paragraph(r.input().getTitle(), f(11)));
            doc.add(new Paragraph("Сформирован " + LocalDateTime.now().format(NOW) + (author == null ? "" : " · выполнил: " + author)
                    + " · методичка О. К. Токового, главы 8 и 10", f(8.5f, MUTED)));

            heading(doc, "1. Исходные данные");
            PdfPTable in = new PdfPTable(new float[]{2.6f, 2.0f, 2.6f, 2.0f});
            in.setWidthPercentage(100);
            List<InputColumns.Column> cols = InputColumns.ALL.subList(1, InputColumns.ALL.size());
            for (InputColumns.Column c : cols) {
                in.addCell(cell(c.label().replaceAll("\\s*\\([A-Z_0-9, ]+\\)$", "").replaceAll("\\s*\\(пусто.*\\)$", ""),
                        f(8), Element.ALIGN_LEFT, null));
                in.addCell(cell(shown(c.key(), r.input()), b(8), Element.ALIGN_RIGHT, null));
            }
            if (cols.size() % 2 == 1) {
                in.addCell(cell("", f(8), Element.ALIGN_LEFT, null));
                in.addCell(cell("", f(8), Element.ALIGN_LEFT, null));
            }
            doc.add(in);

            heading(doc, "2. Результаты");
            PdfPTable t = new PdfPTable(new float[]{0.9f, 4.4f, 1.2f, 1.9f, 1.3f, 4.3f});
            t.setWidthPercentage(100);
            t.setHeaderRows(1);
            for (String h : new String[]{"", "Величина", "Обозн.", "Значение", "Ед.", "Пояснение / проверка"}) {
                t.addCell(cell(h, b(8), Element.ALIGN_CENTER, HEAD_BG));
            }
            for (ResultRows.Row row : ResultRows.of(r)) {
                if (row.header()) {
                    PdfPCell c = cell(row.name(), b(8.5f), Element.ALIGN_LEFT, HEAD_BG);
                    c.setColspan(6);
                    t.addCell(c);
                    continue;
                }
                t.addCell(cell(mark(row.level()), b(8, color(row.level())), Element.ALIGN_CENTER, null));
                t.addCell(cell(row.name(), f(8), Element.ALIGN_LEFT, null));
                t.addCell(cell(row.symbol(), f(8), Element.ALIGN_LEFT, null));
                t.addCell(cell(row.value(), b(8), Element.ALIGN_RIGHT, null));
                t.addCell(cell(row.unit(), f(8), Element.ALIGN_LEFT, null));
                t.addCell(cell(row.note(), f(7.5f, row.level() == CheckLevel.OK ? MUTED : color(row.level())), Element.ALIGN_LEFT, null));
            }
            doc.add(t);

            heading(doc, "3. Замечания");
            if (r.checks().isEmpty()) {
                doc.add(new Paragraph("Замечаний нет: все проверки пройдены.", f(9)));
            }
            for (Check c : r.checks()) {
                Paragraph p = new Paragraph();
                p.add(new Chunk(c.code().code() + " · " + c.code().title() + ". ", b(9, color(c.level()))));
                p.add(new Chunk(c.message() + ". ", f(9)));
                p.add(new Chunk("Что делать: " + c.code().recommendation(), f(8.5f, MUTED)));
                p.setSpacingAfter(4);
                doc.add(p);
            }

            heading(doc, "4. Ход решения");
            String stage = null;
            for (SolutionStep s : r.steps()) {
                if (!s.stage().equals(stage)) {
                    stage = s.stage();
                    Paragraph h = new Paragraph(stageTitle(stage), b(10, ACCENT));
                    h.setSpacingBefore(6);
                    h.setSpacingAfter(2);
                    doc.add(h);
                }
                Paragraph p = new Paragraph();
                p.setKeepTogether(true);
                String ref = s.formulaRef().isBlank() || "—".equals(s.formulaRef()) ? "" : "(" + s.formulaRef() + ") ";
                p.add(new Chunk(ref + s.title() + "\n", b(9)));
                p.add(new Chunk(s.formula() + "\n", f(9)));
                p.add(new Chunk(s.substitution() + " = ", f(9)));
                p.add(new Chunk(s.result(), b(9)));
                if ("10.4".equals(s.formulaRef())) {
                    p.add(new Chunk("\nВ примере методички iн = 1361,8 кДж/кг: во втором слагаемом потерян множитель Cт.", f(8, new Color(0xB0, 0x7A, 0x00))));
                }
                p.setSpacingAfter(5);
                doc.add(p);
            }

            doc.newPage();
            heading(doc, "5. Схема и графики");
            picture(doc, SchemeRenderer.image(r, SchemeRenderer.View.GENERAL, 1300, 820, 2));
            picture(doc, SchemeRenderer.image(r, SchemeRenderer.View.ZONES, 1300, 640, 2));
            doc.newPage();
            for (Charts.Kind k : new Charts.Kind[]{Charts.Kind.DEPTH_SPEED, Charts.Kind.TEMPERATURE}) {
                picture(doc, Charts.image(Charts.create(k, r, List.of(), Charts.Style.light()), 1100, 640, 2));
            }
            doc.close();
        } catch (DocumentException e) {
            throw new IOException(e);
        } finally {
            if (doc.isOpen()) doc.close();
        }
    }

    /**
     * Журнал расчётов таблицей на листах А4 альбомной ориентации.
     *
     * @param rows     строки
     * @param subtitle что выгружено (фильтр)
     * @param file     куда сохранить
     * @throws IOException ошибка записи
     */
    public static void journal(List<JournalRow> rows, String subtitle, Path file) throws IOException {
        fonts();
        Document doc = new Document(PageSize.A4.rotate(), 30, 30, 30, 40);
        try (OutputStream out = Files.newOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            footer(doc);
            doc.open();
            doc.add(new Paragraph("Журнал расчётов", b(15)));
            doc.add(new Paragraph((subtitle == null ? "" : subtitle + " · ") + "записей: " + rows.size()
                    + " · сформирован " + LocalDateTime.now().format(NOW), f(8.5f, MUTED)));
            doc.add(new Paragraph(" ", f(4)));
            String[] head = {"№", "Дата", "Расчёт", "Автор", "Ввод", "Марка", "Сечение, м", "v, м/мин", "n", "Lл, м", "R, м", "Gв, м³/ч", "nф", "Статус"};
            PdfPTable t = new PdfPTable(new float[]{0.6f, 1.5f, 3.6f, 1.1f, 1.0f, 1.2f, 1.2f, 0.9f, 0.4f, 0.8f, 0.8f, 0.9f, 0.6f, 1.1f});
            t.setWidthPercentage(100);
            t.setHeaderRows(1);
            for (String h : head) t.addCell(cell(h, b(7.5f), Element.ALIGN_CENTER, HEAD_BG));
            for (JournalRow j : rows) {
                t.addCell(cell(String.valueOf(j.id()), f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(date(j.createdAt()), f(7.5f), Element.ALIGN_LEFT, null));
                t.addCell(cell(j.title(), f(7.5f), Element.ALIGN_LEFT, null));
                t.addCell(cell(j.author() == null ? "" : j.author(), f(7.5f), Element.ALIGN_LEFT, null));
                t.addCell(cell(j.mode().toString(), f(7.5f), Element.ALIGN_LEFT, null));
                t.addCell(cell(j.grade(), f(7.5f), Element.ALIGN_LEFT, null));
                t.addCell(cell(Fmt.num(j.width(), 2) + " × " + Fmt.num(j.thickness(), 2), f(7.5f), Element.ALIGN_LEFT, null));
                t.addCell(cell(Fmt.num(j.speed(), 2), f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(String.valueOf(j.strands()), f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(Fmt.num(j.liquidDepth(), 1), f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(j.radius() > 0 ? Fmt.num(j.radius(), 1) : "—", f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(Fmt.num(j.waterFlow(), 1), f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(String.valueOf(j.nozzles()), f(7.5f), Element.ALIGN_RIGHT, null));
                t.addCell(cell(j.status().toString(), f(7.5f, color(j.status())), Element.ALIGN_LEFT, null));
            }
            doc.add(t);
            doc.close();
        } catch (DocumentException e) {
            throw new IOException(e);
        } finally {
            if (doc.isOpen()) doc.close();
        }
    }

    /**
     * Одна картинка (схема или график) на листе А4 альбомной ориентации.
     *
     * @param title заголовок
     * @param img   изображение
     * @param file  куда сохранить
     * @throws IOException ошибка записи
     */
    public static void image(String title, java.awt.image.BufferedImage img, Path file) throws IOException {
        fonts();
        Document doc = new Document(PageSize.A4.rotate(), 30, 30, 30, 40);
        try (OutputStream out = Files.newOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            footer(doc);
            doc.open();
            doc.add(new Paragraph(title, b(14)));
            doc.add(new Paragraph("Сформирован " + LocalDateTime.now().format(NOW), f(8.5f, MUTED)));
            com.lowagie.text.Image im = com.lowagie.text.Image.getInstance(img, null);
            im.scaleToFit(doc.getPageSize().getWidth() - 60, doc.getPageSize().getHeight() - 120);
            im.setAlignment(Element.ALIGN_CENTER);
            doc.add(im);
            doc.close();
        } catch (DocumentException e) {
            throw new IOException(e);
        } finally {
            if (doc.isOpen()) doc.close();
        }
    }

    /**
     * @param iso дата «гггг-ММ-дд чч:мм:сс»
     * @return «дд.ММ.гггг чч:мм»
     */
    public static String date(String iso) {
        if (iso == null || iso.length() < 16) return iso == null ? "" : iso;
        return iso.substring(8, 10) + "." + iso.substring(5, 7) + "." + iso.substring(0, 4) + " " + iso.substring(11, 16);
    }

    private static void picture(Document doc, java.awt.image.BufferedImage img) throws IOException, DocumentException {
        com.lowagie.text.Image im = com.lowagie.text.Image.getInstance(img, null);
        im.scaleToFit(doc.getPageSize().getWidth() - doc.leftMargin() - doc.rightMargin(), 330);
        im.setAlignment(Element.ALIGN_CENTER);
        im.setSpacingAfter(8);
        doc.add(im);
    }

    private static void footer(Document doc) {
        HeaderFooter footer = new HeaderFooter(new Phrase("Калькулятор металлурга: МНЛЗ · стр. ", f(7.5f, MUTED)), true);
        footer.setAlignment(Element.ALIGN_RIGHT);
        footer.setBorder(Rectangle.NO_BORDER);
        doc.setFooter(footer);
    }

    private static void heading(Document doc, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, b(12, ACCENT));
        p.setSpacingBefore(12);
        p.setSpacingAfter(5);
        doc.add(p);
    }

    private static PdfPCell cell(String text, Font font, int align, Color bg) {
        PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, font));
        c.setHorizontalAlignment(align);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(3);
        c.setBorderColor(new Color(0xD0, 0xD5, 0xDC));
        c.setBorderWidth(0.5f);
        if (bg != null) c.setBackgroundColor(bg);
        return c;
    }

    private static Font b(float size, Color c) {
        Font x = new Font(bold, size);
        x.setColor(c);
        return x;
    }

    private static String mark(CheckLevel l) {
        return "●";
    }

    /** Значение исходных данных для людей: перечисления — названием, пустые — пояснением. */
    private static String shown(String key, ru.spmi.metcalc.model.CastingInput in) {
        return switch (key) {
            case "billetType" -> in.getBilletType().title();
            case "mouldType" -> in.getMouldType().title();
            case "zoneLengthMethod" -> in.getZoneLengthMethod().toString();
            case "nozzleType" -> in.getNozzleType().title();
            case "casterType" -> in.getCasterTypeOverride() == null ? "автоматически" : in.getCasterTypeOverride().title();
            case "strands" -> in.getStrandsOverride() == null ? "по (8.2)" : String.valueOf(in.getStrandsOverride());
            default -> InputColumns.byKey(key).get().apply(in);
        };
    }

    private static Color color(CheckLevel l) {
        return switch (l) {
            case OK -> new Color(0x2E, 0x9E, 0x5B);
            case WARNING -> new Color(0xC0, 0x8A, 0x00);
            case ERROR -> new Color(0xD6, 0x45, 0x45);
        };
    }

    private static String stageTitle(String stage) {
        return switch (stage) {
            case "Гл. 8" -> "Основные параметры МНЛЗ (глава 8)";
            case "Стык" -> "Выход из кристаллизатора (формулы 9.20–9.28)";
            case "Гл. 10" -> "Тепловой расчёт зоны вторичного охлаждения (глава 10)";
            default -> stage;
        };
    }
}
