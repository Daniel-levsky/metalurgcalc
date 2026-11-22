package ru.spmi.metcalc.service;

import ru.spmi.metcalc.calc.CalculationPipeline;
import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.io.ExchangeFormat;
import ru.spmi.metcalc.io.ExportRecord;
import ru.spmi.metcalc.io.ParsedRow;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.model.SteelGrade;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.validation.InputValidator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

/**
 * Сценарий «Журнал»: поиск и фильтры, открытие, удаление с проверкой прав, генерация наборов данных,
 * импорт и экспорт файлов.
 */
public class JournalService {
    /** Предел генерации за один раз. */
    public static final int MAX_GENERATE = 5000;

    private final DataStore store;
    private final CalculationPipeline pipeline;

    /** @param store хранилище */
    public JournalService(DataStore store) {
        this.store = store;
        this.pipeline = new CalculationPipeline(store.references());
    }

    /**
     * Условия отбора журнала. Пустое поле — условие не применяется.
     *
     * @param text       подстрока в названии, марке или авторе (без учёта регистра)
     * @param grade      марка стали
     * @param casterType тип МНЛЗ
     * @param author     логин автора
     * @param from       дата с (включительно)
     * @param to         дата по (включительно)
     * @param onlyIssues только с замечаниями или ошибками
     */
    public record Filter(String text, String grade, String casterType, String author, LocalDate from, LocalDate to,
                         boolean onlyIssues) {
        /** Без ограничений. */
        public static final Filter ALL = new Filter(null, null, null, null, null, null, false);

        boolean test(JournalRow r) {
            if (text != null && !text.isBlank()) {
                String t = text.trim().toLowerCase(Locale.ROOT);
                if (!(low(r.title()).contains(t) || low(r.grade()).contains(t) || low(r.author()).contains(t))) return false;
            }
            if (grade != null && !grade.equals(r.grade())) return false;
            if (casterType != null && !casterType.equals(r.casterType())) return false;
            if (author != null && !author.equals(r.author())) return false;
            LocalDate d = r.createdAt() == null || r.createdAt().length() < 10 ? null : LocalDate.parse(r.createdAt().substring(0, 10));
            if (from != null && d != null && d.isBefore(from)) return false;
            if (to != null && d != null && d.isAfter(to)) return false;
            return !onlyIssues || r.status() != CheckLevel.OK;
        }

        private static String low(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }

        /** @return описание отбора для заголовка отчёта */
        public String describe() {
            List<String> p = new ArrayList<>();
            if (text != null && !text.isBlank()) p.add("поиск «" + text.trim() + "»");
            if (grade != null) p.add("марка " + grade);
            if (casterType != null) p.add(casterType.toLowerCase(Locale.ROOT));
            if (author != null) p.add("автор " + author);
            if (from != null || to != null) p.add("период " + (from == null ? "…" : from) + " — " + (to == null ? "…" : to));
            if (onlyIssues) p.add("только с замечаниями");
            return p.isEmpty() ? "все записи" : String.join(", ", p);
        }
    }

    /**
     * @param f условия отбора
     * @return строки журнала, новые сверху
     */
    public List<JournalRow> find(Filter f) {
        return store.calculations().journal().stream().filter(f::test).toList();
    }

    /**
     * @param id номер записи
     * @return исходные данные
     * @throws AppException E-032, если записи нет
     */
    public CastingInput open(long id) {
        return store.calculations().load(id).orElseThrow(() -> new AppException(ErrorCode.E032, "запись № " + id));
    }

    /**
     * Удаляет записи. Администратор — любые, пользователь — только свои.
     *
     * @param rows записи
     * @param user кто удаляет
     * @return сколько удалено
     * @throws AppException E-045, если среди записей есть чужие, а пользователь не администратор
     */
    public int delete(List<JournalRow> rows, User user) {
        if (rows.isEmpty()) return 0;
        if (!user.isAdmin()) {
            List<Long> foreign = rows.stream().filter(r -> !user.login().equals(r.author())).map(JournalRow::id).toList();
            if (!foreign.isEmpty()) {
                throw new AppException(ErrorCode.E045, "пользователь может удалять только свои расчёты; чужие записи: "
                        + foreign.stream().limit(10).map(String::valueOf).collect(Collectors.joining(", "))
                        + (foreign.size() > 10 ? "…" : ""));
            }
        }
        List<Long> ids = rows.stream().map(JournalRow::id).toList();
        int n = store.calculations().delete(ids);
        store.users().audit(user.id(), "DELETE", n + " записей: " + ids.stream().limit(20).map(String::valueOf).collect(Collectors.joining(",")));
        return n;
    }

    /**
     * Генерирует N наборов исходных данных, считает их и сохраняет одной транзакцией.
     *
     * @param count    сколько (1…{@value #MAX_GENERATE})
     * @param seed     зерно: одно и то же зерно даёт одни и те же данные
     * @param user     автор
     * @param progress сколько посчитано (для индикатора); может быть null
     * @return сколько сохранено
     */
    public int generate(int count, long seed, User user, IntConsumer progress) {
        if (count < 1 || count > MAX_GENERATE) {
            throw new ValidationException(ErrorCode.E003, "count", "количество: " + count + " — допустимо 1…" + MAX_GENERATE);
        }
        DataGenerator gen = new DataGenerator(seed, store.references(), store.references().grades());
        List<CalculationResult> results = new ArrayList<>(count);
        for (CastingInput in : gen.generate(count)) {
            results.add(pipeline.run(in));
            if (progress != null) progress.accept(results.size());
        }
        int n = store.calculations().saveAll(results, user.id(), null);
        store.users().audit(user.id(), "GENERATE", n + " расчётов, зерно " + seed);
        return n;
    }

    /**
     * Итог импорта.
     *
     * @param total    записей в файле
     * @param imported сохранено
     * @param errors   ошибки по строкам
     */
    public record ImportReport(int total, int imported, List<String> errors) { }

    /**
     * Импорт: каждая строка разбирается и проверяется; правильные считаются и сохраняются одной транзакцией,
     * ошибочные перечисляются в отчёте с номером строки (E-052).
     *
     * @param file файл CSV, XLSX или JSON
     * @param user автор
     * @return отчёт
     * @throws AppException E-050 (нет файла), E-051 (формат не распознан)
     */
    public ImportReport importFile(Path file, User user) {
        if (!Files.isRegularFile(file)) throw new AppException(ErrorCode.E050, file.toString());
        ExchangeFormat format = ExchangeFormat.byFile(file);
        if (format == null || !format.canRead()) {
            throw new AppException(ErrorCode.E051, file.getFileName() + " — поддерживаются .csv, .xlsx, .json");
        }
        List<ParsedRow> parsed;
        try {
            parsed = format.read(file);
        } catch (IOException | IllegalArgumentException e) {
            throw new AppException(ErrorCode.E051, file.getFileName() + ": " + e.getMessage(), e);
        }
        Set<String> grades = store.references().grades().stream().map(SteelGrade::name).collect(Collectors.toSet());
        List<String> errors = new ArrayList<>();
        List<CalculationResult> ok = new ArrayList<>();
        for (ParsedRow row : parsed) {
            String where = ErrorCode.E052.code() + ", строка " + row.line() + ": ";
            if (!row.ok()) {
                errors.add(where + row.error());
                continue;
            }
            CastingInput in = row.input();
            if (!grades.contains(in.getSteelGrade())) {
                errors.add(where + "марки «" + in.getSteelGrade() + "» нет в справочнике");
                continue;
            }
            List<ValidationException> v = InputValidator.validate(in);
            if (!v.isEmpty()) {
                errors.add(where + v.stream().map(e -> e.code().code() + " " + e.getMessage()).collect(Collectors.joining("; ")));
                continue;
            }
            ok.add(pipeline.run(in));
        }
        int n = ok.isEmpty() ? 0 : store.calculations().saveAll(ok, user.id(), null);
        store.users().audit(user.id(), "IMPORT", file.getFileName() + ": " + n + " из " + parsed.size());
        return new ImportReport(parsed.size(), n, errors);
    }

    /**
     * Экспорт записей журнала в файл; формат — по расширению.
     *
     * @param rows записи
     * @param file файл
     * @return сколько записей выгружено
     * @throws AppException E-051 (расширение), E-053 (не удалось записать)
     */
    public int exportFile(List<JournalRow> rows, Path file) {
        ExchangeFormat format = ExchangeFormat.byFile(file);
        if (format == null) throw new AppException(ErrorCode.E051, file.getFileName() + " — выберите .csv, .xlsx, .json или .pdf");
        List<ExportRecord> records = new ArrayList<>(rows.size());
        for (JournalRow r : rows) records.add(new ExportRecord(r, open(r.id())));
        try {
            format.write(records, file);
        } catch (IOException | RuntimeException e) {
            throw new AppException(ErrorCode.E053, file + ": " + e.getMessage(), e);
        }
        return records.size();
    }

    /**
     * Шаблон импорта: заголовок и одна строка — контрольный пример методички.
     *
     * @param file .csv, .xlsx или .json
     */
    public void writeTemplate(Path file) {
        ExchangeFormat format = ExchangeFormat.byFile(file);
        if (format == null || !format.canRead()) throw new AppException(ErrorCode.E051, file.getFileName() + " — шаблон бывает .csv, .xlsx, .json");
        try {
            format.write(List.of(new ExportRecord(null, CastingInput.controlExample())), file);
        } catch (IOException e) {
            throw new AppException(ErrorCode.E053, file.toString(), e);
        }
    }

    /** @return марки стали, встречающиеся в справочнике */
    public List<String> grades() { return store.references().grades().stream().map(SteelGrade::name).toList(); }

    /** @return логины авторов, встречающиеся в журнале */
    public List<String> authors() {
        return store.calculations().journal().stream().map(JournalRow::author).filter(a -> a != null).distinct().sorted().toList();
    }
}
