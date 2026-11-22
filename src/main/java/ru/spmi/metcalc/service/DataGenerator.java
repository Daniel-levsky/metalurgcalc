package ru.spmi.metcalc.service;

import ru.spmi.metcalc.calc.ReferenceTables;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.InputMode;
import ru.spmi.metcalc.model.NozzleType;
import ru.spmi.metcalc.model.SteelGrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Генерация реалистичных исходных данных: сечения, садки и скорости берутся из диапазонов таблиц
 * методички, марки стали — из справочника. Одинаковое зерно даёт одинаковые наборы (воспроизводимость).
 */
public class DataGenerator {
    /** Типовые сечения слябов и блюмов, м: {B, b}. */
    static final double[][] SECTIONS = {
            {1.30, 0.16}, {1.55, 0.17}, {1.10, 0.25}, {1.80, 0.25}, {1.20, 0.20}, {1.50, 0.20}, {2.00, 0.25},
            {0.25, 0.25}, {0.30, 0.30}, {0.20, 0.20}};
    /** Садки агрегатов, т, и их циклы плавки, мин. */
    static final double[][] UNITS = {{100, 40}, {130, 45}, {140, 45}, {145, 45}, {160, 50}, {250, 55}, {120, 60}};
    static final double[] RATIOS = {1.0, 1.5, 2.0};

    private final Random rnd;
    private final ReferenceTables tables;
    private final List<SteelGrade> grades;

    /**
     * @param seed   зерно генератора
     * @param tables таблицы рекомендованных скоростей
     * @param grades марки стали
     */
    public DataGenerator(long seed, ReferenceTables tables, List<SteelGrade> grades) {
        this.rnd = new Random(seed);
        this.tables = tables;
        this.grades = grades;
    }

    /**
     * @param count сколько наборов создать
     * @return исходные данные с режимом «генерация»
     */
    public List<CastingInput> generate(int count) {
        List<CastingInput> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) out.add(next());
        return out;
    }

    /** @return один случайный набор исходных данных */
    public CastingInput next() {
        CastingInput in = new CastingInput();
        SteelGrade g = grades.get(rnd.nextInt(grades.size()));
        double[] s = SECTIONS[rnd.nextInt(SECTIONS.length)];
        double[] u = UNITS[rnd.nextInt(UNITS.length)];
        in.setMode(InputMode.GENERATED);
        in.setSteelGrade(g.name());
        in.setCarbon(round(g.carbon() * (0.9 + 0.2 * rnd.nextDouble()), 3));
        in.setWidth(s[0]);
        in.setThickness(s[1]);
        in.setBilletType(BilletType.bySection(s[0], s[1]));
        in.setHeatMass(u[0]);
        in.setHeatCycle(u[1]);
        // кратность цикла выбирается из допустимых по табл. 8.3 (τр = k·τпл ≤ τmax)
        double tauMax = tables.maxCastingTime(u[0]);
        List<Double> ok = new ArrayList<>();
        for (double k : RATIOS) if (k * u[1] <= tauMax) ok.add(k);
        in.setCycleRatio(ok.isEmpty() ? 1.0 : ok.get(rnd.nextInt(ok.size())));
        double[] v = tables.recommendedSpeed(in.getBilletType(), s[0], s[1], in.getCarbon());
        // Как подбирает технолог: число ручьёв n такое, чтобы скорость, согласованная с выпуском плавки
        // (Gр = Gз, раздел 8.1.1), попала в рекомендованный диапазон. Иногда скорость берётся выше
        // рекомендованной — чтобы журнал содержал и замечания.
        double speed = v[0] + (v[1] - v[0]) * rnd.nextDouble();
        double tauR = in.getCycleRatio() * u[1];
        for (int n = 1; n <= 8; n++) {
            double vn = u[0] * 1000 / (s[0] * s[1] * in.getDensity() * n * tauR);
            if (vn >= v[0] * 0.95 && vn <= v[1] * 1.02) {
                speed = vn * (0.99 + 0.02 * rnd.nextDouble());
                break;
            }
        }
        if (rnd.nextDouble() < 0.1) speed += 0.3;
        in.setCastingSpeed(round(speed, 2));
        in.setMouldLength(round(0.8 + 0.1 * rnd.nextInt(4), 1));
        in.setExitSurfaceTemp(850 + 25 * rnd.nextInt(5));
        in.setAlpha0(130 + 5 * rnd.nextInt(5));
        in.setCoefB(34 + rnd.nextInt(7));
        in.setNozzleType(in.getBilletType() == BilletType.BLOOM ? NozzleType.ROUND_60 : NozzleType.FLAT_100);
        in.setNozzlesPerRow(in.getBilletType() == BilletType.BLOOM ? 1 : (s[0] > 1.6 ? 3 : 2));
        in.setTitle((in.getBilletType() == BilletType.BLOOM ? "Блюм " : "Слэб ") + Math.round(s[0] * 1000) + "×"
                + Math.round(s[1] * 1000) + ", " + g.name() + ", v = " + ru.spmi.metcalc.util.Fmt.num(in.getCastingSpeed(), 2));
        return in;
    }

    private static double round(double x, int digits) {
        double p = Math.pow(10, digits);
        return Math.round(x * p) / p;
    }
}
