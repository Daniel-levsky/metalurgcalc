package ru.spmi.metcalc.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.spmi.metcalc.dao.SqliteDataStore;
import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.InputMode;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.report.PdfReports;
import ru.spmi.metcalc.repository.DataStore;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Журнал: отбор, права на удаление, генерация, импорт и экспорт всех форматов, PDF. */
class JournalServiceTest {
    private static DataStore store;
    private static JournalService journal;
    private static User admin;
    private static User student;
    @TempDir static Path dir;

    @BeforeAll
    static void setUp() {
        store = new SqliteDataStore("jdbc:sqlite::memory:");
        DataSeeder.seed(store);
        journal = new JournalService(store);
        admin = store.users().findByLogin("admin").orElseThrow();
        student = store.users().findByLogin("student").orElseThrow();
    }

    @AfterAll
    static void tearDown() { store.close(); }

    @Test
    @DisplayName("Поиск без учёта регистра и фильтры")
    void filters() {
        int all = journal.find(JournalService.Filter.ALL).size();
        List<JournalRow> slabs = journal.find(new JournalService.Filter("СЛЭБ", null, null, null, null, null, false));
        assertFalse(slabs.isEmpty());
        assertTrue(slabs.size() < all);
        assertTrue(slabs.stream().allMatch(r -> r.title().toLowerCase().contains("слэб")));
        List<JournalRow> issues = journal.find(new JournalService.Filter(null, null, null, null, null, null, true));
        assertTrue(issues.stream().noneMatch(r -> r.status() == CheckLevel.OK));
        List<JournalRow> st3 = journal.find(new JournalService.Filter(null, "Ст3сп", null, "admin", null, null, false));
        assertFalse(st3.isEmpty(), "контрольный пример администратора");
        assertTrue(st3.stream().allMatch(r -> r.grade().equals("Ст3сп") && r.author().equals("admin")));
    }

    @Test
    @DisplayName("Пользователь не может удалить чужой расчёт (E-045), свой — может")
    void deleteRights() {
        JournalRow adminRow = journal.find(new JournalService.Filter(null, null, null, "admin", null, null, false)).get(0);
        AppException e = assertThrows(AppException.class, () -> journal.delete(List.of(adminRow), student));
        assertEquals(ErrorCode.E045, e.code());
        JournalRow own = journal.find(new JournalService.Filter(null, null, null, "student", null, null, false)).get(0);
        int before = store.calculations().count();
        assertEquals(1, journal.delete(List.of(own), student));
        assertEquals(before - 1, store.calculations().count());
    }

    @Test
    @DisplayName("Генерация: N записей одной транзакцией; одно зерно — одни и те же данные")
    void generate() {
        int before = store.calculations().count();
        int[] last = {0};
        assertEquals(25, journal.generate(25, 7, admin, n -> last[0] = n));
        assertEquals(25, last[0]);
        assertEquals(before + 25, store.calculations().count());
        var a = new DataGenerator(7, store.references(), store.references().grades()).generate(5);
        var b = new DataGenerator(7, store.references(), store.references().grades()).generate(5);
        for (int i = 0; i < 5; i++) assertEquals(a.get(i).getTitle(), b.get(i).getTitle());
        assertThrows(AppException.class, () -> journal.generate(0, 1, admin, null));
    }

    @ParameterizedTest(name = "экспорт и импорт обратно: {0}")
    @ValueSource(strings = {"csv", "xlsx", "json"})
    void roundTrip(String ext) {
        List<JournalRow> rows = journal.find(JournalService.Filter.ALL).subList(0, 10);
        Path file = dir.resolve("export." + ext);
        assertEquals(10, journal.exportFile(rows, file));
        JournalService.ImportReport rep = journal.importFile(file, student);
        assertEquals(10, rep.total());
        assertEquals(10, rep.imported(), () -> String.join("\n", rep.errors()));
        CastingInput original = journal.open(rows.get(0).id());
        JournalRow newest = journal.find(JournalService.Filter.ALL).stream()
                .filter(r -> r.mode() == InputMode.FILE && r.title().equals(original.getTitle())).findFirst().orElseThrow();
        CastingInput back = journal.open(newest.id());
        assertEquals(original.getWidth(), back.getWidth(), 1e-9);
        assertEquals(original.getCastingSpeed(), back.getCastingSpeed(), 1e-9);
        assertEquals(original.getSteelGrade(), back.getSteelGrade());
        assertEquals(original.getNozzleType(), back.getNozzleType());
    }

    @Test
    @DisplayName("Импорт с ошибками: правильные строки сохраняются, ошибки — с номером строки")
    void importWithErrors() throws Exception {
        Path csv = dir.resolve("bad.csv");
        Files.writeString(csv, String.join("\r\n",
                "title;steelGrade;width;thickness;castingSpeed",
                "Хорошая строка;Ст3сп;1,3;0,16;1,3",
                "Не число;Ст3сп;1,3;abc;1,3",
                "Вне диапазона;Ст3сп;1,3;0,16;9",
                "",
                "Нет марки;Сталь-X;1,3;0,16;1,3"), StandardCharsets.UTF_8);
        int before = store.calculations().count();
        JournalService.ImportReport rep = journal.importFile(csv, student);
        assertEquals(4, rep.total());
        assertEquals(1, rep.imported());
        assertEquals(3, rep.errors().size());
        assertTrue(rep.errors().get(0).startsWith("E-052, строка 3"), rep.errors().get(0));
        assertTrue(rep.errors().get(1).contains("E-003"), rep.errors().get(1));
        assertTrue(rep.errors().get(2).contains("строка 6") && rep.errors().get(2).contains("Сталь-X"), rep.errors().get(2));
        assertEquals(before + 1, store.calculations().count());
    }

    @Test
    @DisplayName("Шаблон импорта загружается без ошибок; чужой формат — E-051")
    void template() throws Exception {
        for (String ext : List.of("csv", "xlsx", "json")) {
            Path t = dir.resolve("template." + ext);
            journal.writeTemplate(t);
            JournalService.ImportReport rep = journal.importFile(t, admin);
            assertEquals(1, rep.imported(), ext + ": " + rep.errors());
        }
        Path txt = dir.resolve("data.txt");
        Files.writeString(txt, "x");
        assertEquals(ErrorCode.E051, assertThrows(AppException.class, () -> journal.importFile(txt, admin)).code());
        Path fake = dir.resolve("fake.xlsx");
        Files.writeString(fake, "не excel");
        assertEquals(ErrorCode.E051, assertThrows(AppException.class, () -> journal.importFile(fake, admin)).code());
    }

    @Test
    @DisplayName("PDF: отчёт по расчёту и журнал содержат русский текст")
    void pdf() throws Exception {
        Path one = dir.resolve("report.pdf");
        PdfReports.calculation(new CalculationService(store).calculate(CastingInput.controlExample()), "Администратор", one);
        String text = text(one);
        assertTrue(text.contains("Отчёт по расчёту"), text.substring(0, Math.min(200, text.length())));
        assertTrue(text.contains("Ст3сп"));
        assertTrue(text.contains("Ход решения"));

        Path list = dir.resolve("journal.pdf");
        assertEquals(15, journal.exportFile(journal.find(JournalService.Filter.ALL).subList(0, 15), list));
        assertTrue(text(list).contains("Журнал расчётов"));
    }

    private static String text(Path pdf) throws Exception {
        PdfReader r = new PdfReader(Files.readAllBytes(pdf));
        try {
            StringBuilder sb = new StringBuilder();
            PdfTextExtractor ex = new PdfTextExtractor(r);
            for (int i = 1; i <= r.getNumberOfPages(); i++) sb.append(ex.getTextFromPage(i)).append('\n');
            return sb.toString();
        } finally {
            r.close();
        }
    }
}
