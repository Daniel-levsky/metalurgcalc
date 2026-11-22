package ru.spmi.metcalc.ui.calc;

import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.Check;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.MouldExitResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static ru.spmi.metcalc.util.Fmt.num;

/** Строки таблицы результатов: величина, обозначение, значение, единицы, пояснение и статус проверки. */
public final class ResultRows {

    /**
     * Строка таблицы.
     *
     * @param header true — заголовок этапа
     * @param level  статус (для заголовка не используется)
     * @param name   величина
     * @param symbol обозначение
     * @param value  значение
     * @param unit   единицы
     * @param note   пояснение или ограничение
     */
    public record Row(boolean header, CheckLevel level, String name, String symbol, String value, String unit, String note) { }

    private final List<Row> rows = new ArrayList<>();
    private final List<Check> checks;

    private ResultRows(List<Check> checks) { this.checks = checks; }

    /**
     * @param r результат расчёта
     * @return строки в порядке этапов
     */
    public static List<Row> of(CalculationResult r) {
        ResultRows b = new ResultRows(r.checks());
        b.caster(r.caster(), r.input().getCastingSpeed(), r.input().getThickness());
        b.mould(r.mouldExit());
        b.cooling(r.cooling(), r.input().getExitSurfaceTemp(), r.input().getAlpha0(), r.caster().strands());
        return b.rows;
    }

    private void caster(CasterResult c, double v, double b) {
        header("1. Параметры МНЛЗ (гл. 8)");
        row("Цикл разливки", "τр", num(c.castingCycle(), 1), "мин", "≤ τmax = " + num(c.maxCastingTime(), 1) + " мин (табл. 8.3)", ErrorCode.E010);
        row("Число ручьёв", "n", c.strands() + " (" + num(c.strandsRaw(), 2) + ")", "шт.", "по (8.2), округлено до целого", ErrorCode.E011);
        row("Массовая скорость разливки", "Gр", num(c.pouringRate(), 2), "т/мин", "(8.1)");
        row("Массовая скорость выхода заготовки", "Gз", num(c.billetRate(), 2), "т/мин", "на ручей (8.3)");
        row("Рекомендуемая скорость вытягивания", "v", num(c.speedMin(), 2) + "…" + num(c.speedMax(), 2), "м/мин",
                "задано v = " + num(v, 2) + " м/мин (табл. 8.1, 8.2)", ErrorCode.E012);
        double diff = c.liquidDepthStat() > 0 ? Math.abs(c.liquidDepth() - c.liquidDepthStat()) / c.liquidDepthStat() * 100 : 0;
        row("Глубина лунки жидкой фазы", "Lл", num(c.liquidDepth(), 1), "м",
                "по (8.4): " + num(c.liquidDepthStat(), 1) + " м, расхождение " + num(diff, 0) + " %", ErrorCode.E013, ErrorCode.E014);
        String[] t = c.casterType().title().split(",\\s*", 2);
        row("Рекомендуемый тип МНЛЗ", "", t[0].toLowerCase(), "",
                (t.length > 1 ? t[1] + ", " : "") + "Lл ≤ " + num(c.casterType().maxLiquidDepth(), 0) + " м", ErrorCode.E019);
        if (c.radius() > 0) {
            row("Радиус и высота МНЛЗ", "R = H", num(c.radius(), 1), "м", "≥ 42b = " + num(c.radiusMinPractice(), 1) + " м (8.9)",
                    ErrorCode.E015, ErrorCode.E016);
        } else {
            row("Высота вертикальной МНЛЗ", "H", num(c.height(), 1), "м", "радиус не нужен");
        }
    }

    private void mould(MouldExitResult m) {
        header("Стык: выход из кристаллизатора" + (m.estimated() ? "" : " (задано вручную)"));
        if (m.estimated()) {
            row("Температура ликвидус", "Tл", num(m.liquidusK() - 273, 0), "°C", num(m.liquidusK(), 0) + " K (9.21)");
            row("Температура кристаллизации", "Tкр", num(m.crystallizationC(), 0), "°C", "");
        }
        row("Температура поверхности на выходе", "Tп", num(m.surfaceTempC(), 0), "°C",
                m.estimated() ? "(9.20), норма 900…1400 °C" : "введено пользователем", ErrorCode.E017);
        row("Толщина твёрдой корочки", "δт", num(m.shellMm(), 1), "мм",
                m.estimated() ? "(9.28), τ = " + num(m.timeInMould(), 2) + " мин" : "введено пользователем", ErrorCode.E018);
    }

    private void cooling(CoolingResult z, double tpOut, double alpha0, int strands) {
        header("2. Зона вторичного охлаждения (гл. 10)");
        row("Теплосодержание на входе / выходе", "iн / iк", num(z.enthalpyIn(), 1) + " / " + num(z.enthalpyOut(), 1), "кДж/кг", "(10.4), (10.5)");
        row("Средняя температура поверхности", "T̄п", num(z.meanSurfaceTemp(), 0), "°C", "T″п = " + num(tpOut, 0) + " °C на выходе",
                ErrorCode.E022, ErrorCode.E023);
        row("Длина ЗВО", "lЗВО", num(z.zoneLength(), 2), "м", "", ErrorCode.E020);
        row("Поверхность заготовки в ЗВО", "F", num(z.area(), 2), "м²", "П = " + num(z.perimeter(), 2) + " м (10.7)");
        row("Средний коэффициент теплоотдачи", "αΣ", num(z.alphaSum(), 1), "Вт/(м²·К)", "α₀ = " + num(alpha0, 0) + " (10.3)", ErrorCode.E021);
        row("Плотность орошения", "g", num(z.specificWater(), 2), "м³/(м²·ч)", "(10.11)");
        String sides = z.waterOuter() > 0 ? "; R: " + num(z.waterOuter(), 1) + ", r: " + num(z.waterInner(), 1) : "";
        row("Расход воды на ручей", "Gв", num(z.waterFlow(), 1), "м³/ч", num(z.litresPerKg(), 2) + " л/кг" + sides);
        row("Участки ЗВО I / II / III", "l", Arrays.stream(z.sectionLengths()).mapToObj(x -> num(x, 2)).collect(Collectors.joining(" / ")), "м",
                "промежутков: " + Arrays.stream(z.rollGaps()).mapToObj(String::valueOf).collect(Collectors.joining(" / ")));
        row("Межроликовых промежутков", "mр", String.valueOf(z.rollGapsTotal()), "шт.", "(10.19)");
        row("Форсунок на ручей", "nф", String.valueOf(z.nozzles()), "шт.", "h = " + num(z.nozzleDistance(), 2) + " м (10.17)", ErrorCode.E024);
        row("Расход воды на МНЛЗ", "ΣGв", num(z.totalWater(), 1), "м³/ч", strands + " руч.");
        row("Форсунок на МНЛЗ", "Σnф", String.valueOf(z.totalNozzles()), "шт.", "");
    }

    private void header(String title) {
        rows.add(new Row(true, CheckLevel.OK, title, "", "", "", ""));
    }

    private void row(String name, String sym, String value, String unit, String note, ErrorCode... codes) {
        CheckLevel level = CheckLevel.OK;
        String msg = null;
        for (Check c : checks) {
            for (ErrorCode code : codes) {
                if (c.code() == code) {
                    level = level.worst(c.level());
                    if (c.level() != CheckLevel.OK || msg == null) msg = c.message();
                }
            }
        }
        rows.add(new Row(false, level, name, sym, value, unit, level != CheckLevel.OK && msg != null ? msg : note));
    }
}
