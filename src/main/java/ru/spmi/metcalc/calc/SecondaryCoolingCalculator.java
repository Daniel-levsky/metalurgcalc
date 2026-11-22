package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.MouldExitResult;
import ru.spmi.metcalc.model.ZoneLengthMethod;

import static ru.spmi.metcalc.util.Fmt.num;

/**
 * Тепловой расчёт зоны вторичного охлаждения по главе 10 методички: средний коэффициент теплоотдачи,
 * расход воды, участки, межроликовые промежутки и форсунки.
 * <p>
 * Формула (10.4) применяется как написана. В решённом примере методички (с. 71) во втором слагаемом
 * потерян множитель Cт, поэтому там iн = 1361,8 кДж/кг вместо 1072,0 — см. {@link #enthalpyInBookVariant}.
 */
public class SecondaryCoolingCalculator {
    /** Этап в ходе решения. */
    public static final String STAGE = "Гл. 10";
    /** Доли участков ЗВО в безразмерном времени затвердевания (10.18). */
    public static final double[] SECTION_SHARES = {0.2, 0.6, 0.2};
    /** Минимальная температура поверхности на выходе из ЗВО, °C. */
    public static final double MIN_EXIT_TEMP = 800;

    /**
     * Выполняет расчёт.
     *
     * @param in    исходные данные
     * @param cast  результат главы 8
     * @param mould состояние на выходе из кристаллизатора
     * @param log   ход решения и проверки
     * @return результат главы 10
     */
    public CoolingResult calculate(CastingInput in, CasterResult cast, MouldExitResult mould, CalcLog log) {
        double b = in.getThickness(), w = in.getWidth(), ct = in.getHeatCapacity();
        double tp = mould.surfaceTempC(), tkr = mould.crystallizationC(), tpOut = in.getExitSurfaceTemp();
        double shell = mould.shellMm() / 1000;

        double gz = cast.billetRate() * 1000 / 60;
        log.step(STAGE, "8.3", "Производительность ручья", "Gз = B·b·ρ·v / 60",
                "Gз = " + num(w, 2) + "·" + num(b, 2) + "·" + num(in.getDensity(), 0) + "·" + num(in.getCastingSpeed(), 2) + " / 60", num(gz, 1) + " кг/с");

        double liquid = b / 2 - shell;
        double mid = (tp + tkr) / 2;
        double iN = enthalpyIn(ct, in.getLatentHeat(), tp, tkr, shell, liquid, b);
        log.step(STAGE, "10.4", "Теплосодержание заготовки на входе в ЗВО",
                "iн = Cт·(Tп+Tкр)/2·δт/(b/2) + δж/(b/2)·(ΔL + Cт·(Tп+Tкр)/2)",
                "iн = " + num(ct, 3) + "·" + num(mid, 1) + "·" + num(shell, 4) + "/" + num(b / 2, 2) + " + " + num(liquid, 4) + "/" + num(b / 2, 2)
                        + "·(" + num(in.getLatentHeat(), 0) + " + " + num(ct, 3) + "·" + num(mid, 1) + ")",
                num(iN, 1) + " кДж/кг");
        double iK = ct * (tpOut + tkr) / 2;
        log.step(STAGE, "10.5", "Теплосодержание затвердевшей заготовки на выходе", "iк = Cт·(T″п + Tкр)/2",
                "iк = " + num(ct, 3) + "·(" + num(tpOut, 0) + " + " + num(tkr, 0) + ")/2", num(iK, 1) + " кДж/кг");
        double tMean = (tp + tpOut) / 2;
        log.step(STAGE, "10.6", "Средняя температура поверхности в ЗВО", "Tп ср = (Tп + T″п)/2",
                "(" + num(tp, 0) + " + " + num(tpOut, 0) + ")/2", num(tMean, 0) + " °C");

        if (tpOut < MIN_EXIT_TEMP) {
            log.check(ErrorCode.E022, CheckLevel.ERROR, "T″п = " + num(tpOut, 0) + " °C ниже 800 °C");
        }
        if (tpOut >= tp) {
            log.check(ErrorCode.E023, CheckLevel.ERROR, "T″п = " + num(tpOut, 0) + " °C не ниже Tп = " + num(tp, 0) + " °C");
        }

        double perimeter = 2 * (w + b);
        // (10.10) имеет смысл только для МНЛЗ с дугой; для вертикальной берётся (10.9)
        boolean byRadius = in.getZoneLengthMethod() == ZoneLengthMethod.BY_RADIUS && cast.radius() > 0;
        double lZone = byRadius
                ? 2 * Math.PI * cast.radius() / 4 - in.getMouldLength()
                : cast.liquidDepth() - in.getMouldLength();
        log.step(STAGE, byRadius ? "10.10" : "10.9", "Длина ЗВО",
                byRadius ? "lЗВО = 2πR/4 − lк" : "lЗВО = Lл − lк",
                byRadius
                        ? "2·3,1416·" + num(cast.radius(), 2) + "/4 − " + num(in.getMouldLength(), 2)
                        : num(cast.liquidDepth(), 2) + " − " + num(in.getMouldLength(), 2),
                num(lZone, 2) + " м");
        if (lZone <= 0) {
            log.check(ErrorCode.E020, CheckLevel.ERROR, "lЗВО = " + num(lZone, 2) + " м");
            lZone = 0;
        }
        double area = perimeter * lZone;
        log.step(STAGE, "10.7", "Поверхность заготовки в ЗВО", "F = П·lЗВО,  П = 2(B + b)",
                "F = " + num(perimeter, 2) + "·" + num(lZone, 2), num(area, 2) + " м²");

        double alpha = area > 0 ? gz * (iN - iK) * 1000 / (area * (tMean - in.getWaterTemp())) : 0;
        log.step(STAGE, "10.3", "Средний коэффициент теплоотдачи", "αΣ = Gз·(iн − iк) / (F·(Tп ср − Tв))",
                "αΣ = " + num(gz, 1) + "·(" + num(iN, 1) + " − " + num(iK, 1) + ")·10³ / (" + num(area, 2) + "·(" + num(tMean, 0) + " − " + num(in.getWaterTemp(), 0) + "))",
                num(alpha, 1) + " Вт/(м²·К)");

        double g = (alpha - in.getAlpha0()) / in.getCoefB();
        if (g <= 0) {
            log.check(ErrorCode.E021, CheckLevel.WARNING, "αΣ = " + num(alpha, 1) + " ≤ α₀ = " + num(in.getAlpha0(), 0) + " Вт/(м²·К)");
            g = 0;
        }
        log.step(STAGE, "10.11", "Плотность орошения", "g = (αΣ − α₀) / B",
                "g = (" + num(alpha, 1) + " − " + num(in.getAlpha0(), 0) + ") / " + num(in.getCoefB(), 0), num(g, 2) + " м³/(м²·ч)");
        double water = g * area;
        log.step(STAGE, "10.12", "Расход воды в ЗВО", "Gв = g·F", "Gв = " + num(g, 2) + "·" + num(area, 2), num(water, 1) + " м³/ч");

        boolean curved = cast.casterType().isCurved();
        double outer = curved ? water / 1.8 : water / 2;
        double inner = curved ? 0.8 * water / 1.8 : water / 2;
        log.step(STAGE, "10.13–10.14", "Расход по сторонам заготовки", curved ? "GвR = Gв/1,8;  Gвr = 0,8·Gв/1,8" : "по сторонам поровну",
                "Gв = " + num(water, 1), "R: " + num(outer, 1) + " м³/ч, r: " + num(inner, 1) + " м³/ч");

        double[] steps = in.rollSteps();
        double[] lens = new double[3];
        int[] gaps = new int[3];
        int total = 0;
        for (int i = 0; i < 3; i++) {
            lens[i] = SECTION_SHARES[i] * lZone;
            gaps[i] = lens[i] > 0 ? (int) Math.ceil(lens[i] / steps[i] - 1e-9) : 0;
            total += gaps[i];
            log.step(STAGE, "10.18–10.19", "Участок " + "I".repeat(i + 1),
                    "lᵢ = kτ·lЗВО;  mᵢ = lᵢ / lр",
                    num(SECTION_SHARES[i], 1) + "·" + num(lZone, 2) + " = " + num(lens[i], 2) + " м;  " + num(lens[i], 2) + " / " + num(steps[i], 2),
                    gaps[i] + " промежутков");
        }
        int nozzles = 2 * in.getNozzlesPerRow() * total;
        log.step(STAGE, "10.16", "Число форсунок на ручей", "nф = 2·ni·mр",
                "nф = 2·" + in.getNozzlesPerRow() + "·" + total, nozzles + " шт.");
        double beta = Math.toRadians(in.getNozzleType().angleDeg());
        double h = (w - 2 * in.getPlumeMargin()) / (2 * in.getNozzlesPerRow() * Math.tan(beta / 2));
        log.step(STAGE, "10.17", "Расстояние от заготовки до форсунки", "h = (B − 2δ) / (2·ni·tg(βэф/2))",
                "h = (" + num(w, 2) + " − 2·" + num(in.getPlumeMargin(), 2) + ") / (2·" + in.getNozzlesPerRow() + "·tg " + num(in.getNozzleType().angleDeg() / 2, 0) + "°)",
                num(h, 2) + " м");

        if (in.getBilletType() == BilletType.BLOOM && b < 0.22) {
            log.check(ErrorCode.E024, CheckLevel.WARNING, "сторона " + num(b * 1000, 0) + " мм < 220 мм");
        }
        int n = cast.strands();
        return new CoolingResult(gz, liquid, iN, iK, tMean, perimeter, lZone, area, alpha, g, water, outer, inner,
                lens, gaps, total, nozzles, h, water * n, nozzles * n);
    }

    /**
     * Теплосодержание заготовки на входе в ЗВО по формуле (10.4).
     *
     * @param ct     теплоёмкость твёрдой стали, кДж/(кг·К)
     * @param dL     теплота кристаллизации, кДж/кг
     * @param tp     температура поверхности, °C
     * @param tkr    температура кристаллизации, °C
     * @param shell  толщина корочки, м
     * @param liquid толщина жидкой фазы, м
     * @param b      толщина заготовки, м
     * @return iн, кДж/кг
     */
    public static double enthalpyIn(double ct, double dL, double tp, double tkr, double shell, double liquid, double b) {
        double mid = (tp + tkr) / 2;
        return ct * mid * shell / (b / 2) + liquid / (b / 2) * (dL + ct * mid);
    }

    /**
     * Вариант (10.4) с ошибкой решённого примера методички: во втором слагаемом нет множителя Cт.
     * Используется только в тесте, чтобы показать происхождение числа 1361,8 кДж/кг.
     *
     * @param ct     теплоёмкость твёрдой стали
     * @param dL     теплота кристаллизации
     * @param tp     температура поверхности, °C
     * @param tkr    температура кристаллизации, °C
     * @param shell  толщина корочки, м
     * @param liquid толщина жидкой фазы, м
     * @param b      толщина заготовки, м
     * @return iн «как в книге», кДж/кг
     */
    public static double enthalpyInBookVariant(double ct, double dL, double tp, double tkr, double shell, double liquid, double b) {
        double mid = (tp + tkr) / 2;
        return ct * mid * shell / (b / 2) + liquid / (b / 2) * (dL + mid);
    }
}
