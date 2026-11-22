package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;

import static ru.spmi.metcalc.util.Fmt.num;

/**
 * Расчёт основных параметров МНЛЗ по главе 8 методички (Токовой О.К., 2013):
 * число ручьёв, глубина лунки жидкой фазы, тип машины, радиус и высота.
 */
public class CasterParametersCalculator {
    /** Этап в ходе решения. */
    public static final String STAGE = "Гл. 8";
    /** Допустимое расхождение глубины лунки по (8.4) и (8.5), доли. */
    public static final double DEPTH_MISMATCH = 0.30;
    /** Радиус, больше которого установка плохо вписывается в цех, м. */
    public static final double MAX_SHOP_RADIUS = 12.0;
    /** Допустимое округление числа ручьёв вниз (как в методичке: 1,05 → 1). */
    public static final double ROUND_DOWN_TOLERANCE = 0.1;

    private final ReferenceTables tables;

    /** @param tables справочные таблицы 8.1–8.3 */
    public CasterParametersCalculator(ReferenceTables tables) {
        this.tables = tables;
    }

    /**
     * Выполняет расчёт.
     *
     * @param in  исходные данные
     * @param log ход решения и проверки
     * @return результат главы 8
     */
    public CasterResult calculate(CastingInput in, CalcLog log) {
        double m = in.getHeatMass(), b = in.getThickness(), w = in.getWidth(), v = in.getCastingSpeed(), rho = in.getDensity();
        double kz = in.getBilletType().solidificationFactor();

        // цикл разливки, кратный циклу плавки
        double tauR = in.getCycleRatio() * in.getHeatCycle();
        double tauMax = tables.maxCastingTime(m);
        log.step(STAGE, "—", "Цикл разливки", "τр = k·τпл",
                "τр = " + num(in.getCycleRatio(), 2) + "·" + num(in.getHeatCycle(), 1), num(tauR, 1) + " мин");
        if (tauR > tauMax) {
            log.check(ErrorCode.E010, CheckLevel.ERROR, "τр = " + num(tauR, 1) + " мин больше допустимых "
                    + num(tauMax, 1) + " мин для ковша " + num(m, 0) + " т (табл. 8.3)");
        }

        // рекомендованная скорость
        double[] vr = tables.recommendedSpeed(in.getBilletType(), w, b, in.getCarbon());
        if (v > vr[1] * 1.0001) {
            log.check(ErrorCode.E012, CheckLevel.WARNING, "v = " + num(v, 2) + " м/мин выше рекомендованной "
                    + num(vr[0], 2) + "…" + num(vr[1], 2) + " м/мин (табл. 8.1, 8.2)");
        }

        // число ручьёв (8.2); в методичке в знаменатель подставлен цикл разливки
        double nRaw = m * 1000 / (w * b * rho * v * tauR);
        int n = in.getStrandsOverride() != null ? in.getStrandsOverride() : Math.max(1, (int) Math.round(nRaw));
        log.step(STAGE, "8.2", "Число ручьёв", "n = M / (B·b·ρ·v·τр)",
                "n = " + num(m * 1000, 0) + " / (" + num(w, 2) + "·" + num(b, 2) + "·" + num(rho, 0) + "·" + num(v, 2) + "·" + num(tauR, 1) + ")",
                num(nRaw, 2) + " → принято n = " + n);
        if (in.getStrandsOverride() == null && nRaw - n > ROUND_DOWN_TOLERANCE) {
            log.check(ErrorCode.E011, CheckLevel.WARNING, "расчётное n = " + num(nRaw, 2) + " округлено вниз до " + n
                    + ": разливка плавки займёт больше τр");
        }

        // массовые скорости (8.1), (8.3)
        double gr = m / (0.9 * n * tauR);
        double gz = w * b * rho * v / 1000;
        log.step(STAGE, "8.1", "Массовая скорость разливки", "Gр = M / (0,9·n·τр)",
                "Gр = " + num(m, 0) + " / (0,9·" + n + "·" + num(tauR, 1) + ")", num(gr, 2) + " т/мин");
        log.step(STAGE, "8.3", "Массовая скорость выхода заготовки", "Gз = B·b·ρ·v",
                "Gз = " + num(w, 2) + "·" + num(b, 2) + "·" + num(rho, 0) + "·" + num(v, 2), num(gz, 2) + " т/мин");

        // глубина лунки (8.5) и сравнение со среднестатистической (8.4)
        double ll = kz * b * m * 1000 / (0.9 * n * w * tauR * rho);
        double llStat = kz * b * b * v;
        log.step(STAGE, "8.5", "Глубина лунки жидкой фазы", "Lл = kз·b·M / (0,9·n·B·τр·ρ)",
                "Lл = " + num(kz, 0) + "·" + num(b, 2) + "·" + num(m * 1000, 0) + " / (0,9·" + n + "·" + num(w, 2) + "·" + num(tauR, 1) + "·" + num(rho, 0) + ")",
                num(ll, 1) + " м");
        log.step(STAGE, "8.4", "Глубина лунки по среднестатистическим данным", "Lл = kз·b²·v",
                "Lл = " + num(kz, 0) + "·" + num(b, 2) + "²·" + num(v, 2), num(llStat, 1) + " м");
        if (Math.abs(ll - llStat) / ll > DEPTH_MISMATCH) {
            log.check(ErrorCode.E014, CheckLevel.WARNING, "Lл по (8.5) = " + num(ll, 1) + " м, по (8.4) = "
                    + num(llStat, 1) + " м — расхождение " + num(Math.abs(ll - llStat) / ll * 100, 0) + " %");
        }

        // тип МНЛЗ
        CasterType type = in.getCasterTypeOverride() != null ? in.getCasterTypeOverride() : chooseType(ll, v);
        if (type == null) {
            type = CasterType.CURVED;
            log.check(ErrorCode.E013, CheckLevel.ERROR, "Lл = " + num(ll, 1) + " м больше 35 м — предела криволинейных МНЛЗ");
        } else if (ll > type.maxLiquidDepth()) {
            log.check(ErrorCode.E013, CheckLevel.ERROR, "Lл = " + num(ll, 1) + " м больше предела "
                    + num(type.maxLiquidDepth(), 0) + " м для типа «" + type.title() + "»");
        }
        if (type == CasterType.VERTICAL && v > CasterType.VERTICAL_MAX_SPEED) {
            log.check(ErrorCode.E019, CheckLevel.WARNING, "v = " + num(v, 2) + " м/мин больше 0,9 м/мин для вертикальной МНЛЗ");
        }
        log.step(STAGE, "8.1.1", "Тип МНЛЗ", "наименьший тип, у которого Lл ≤ Lmax",
                "Lл = " + num(ll, 1) + " м, v = " + num(v, 2) + " м/мин", type.title());

        // радиус и высота (8.6)–(8.9)
        double rSolid = 2 * ll / Math.PI;
        double r22 = 22.8 * b, r42 = 42 * b;
        double r = radius(type, ll, b);
        if (type == CasterType.VERTICAL) {
            log.step(STAGE, "—", "Высота вертикальной МНЛЗ", "H ≈ Lл (радиуса нет)", "Lл = " + num(ll, 1) + " м", num(ll, 1) + " м");
        } else {
            log.step(STAGE, "8.7", "Радиус по условию полного затвердевания", "R = H = 2·Lл / π",
                    "R = 2·" + num(ll, 2) + " / 3,1416", num(rSolid, 1) + " м");
            log.step(STAGE, "8.9", "Минимальный практический радиус", "R ≥ 42·b", "42·" + num(b, 2), num(r42, 1) + " м");
            if (type == CasterType.RADIAL_SOLID) {
                log.step(STAGE, "8.7–8.9", "Принятые радиус и высота МНЛЗ", "R = H = max(2Lл/π; 42b)",
                        "max(" + num(rSolid, 1) + "; " + num(r42, 1) + ")", num(r, 1) + " м");
            } else {
                log.step(STAGE, "8.9", "Принятый радиус (жидкая фаза выходит за дугу)", "R = max(42b; min(2Lл/π; 12 м))",
                        "max(" + num(r42, 1) + "; min(" + num(rSolid, 1) + "; 12))", num(r, 1) + " м");
            }
            if (rSolid < r42) {
                log.check(ErrorCode.E015, CheckLevel.OK, "2Lл/π = " + num(rSolid, 1) + " м меньше 42b — принят R = " + num(r42, 1) + " м");
            }
            if (r > MAX_SHOP_RADIUS + 1e-9) {
                log.check(ErrorCode.E016, CheckLevel.WARNING, "R = " + num(r, 1) + " м больше 12 м");
            }
        }
        double height = type == CasterType.VERTICAL ? ll : r;
        return new CasterResult(tauR, tauMax, nRaw, n, gr, gz, ll, llStat, type, r, height, r22, r42, vr[0], vr[1]);
    }

    /**
     * Радиус технологической оси МНЛЗ.
     * <ul>
     *   <li>вертикальная — радиуса нет (0);</li>
     *   <li>радиальная с выпрямлением затвердевшей заготовки — металл должен затвердеть на дуге: R = max(2Lл/π; 42b);</li>
     *   <li>двухфазное и дифференцированное выпрямление — жидкая фаза выходит за дугу, радиус берётся
     *       не меньше 42b и не больше 12 м, если позволяет толщина.</li>
     * </ul>
     *
     * @param type        тип МНЛЗ
     * @param liquidDepth глубина лунки, м
     * @param thickness   толщина заготовки, м
     * @return радиус, м
     */
    public static double radius(CasterType type, double liquidDepth, double thickness) {
        double rSolid = 2 * liquidDepth / Math.PI, r42 = 42 * thickness;
        return switch (type) {
            case VERTICAL -> 0;
            case RADIAL_SOLID -> Math.max(rSolid, r42);
            default -> Math.max(r42, Math.min(rSolid, MAX_SHOP_RADIUS));
        };
    }

    /**
     * Выбирает наименьший подходящий тип МНЛЗ по глубине лунки и скорости.
     *
     * @param liquidDepth глубина лунки, м
     * @param speed       скорость вытягивания, м/мин
     * @return тип МНЛЗ или null, если не подходит ни один
     */
    public static CasterType chooseType(double liquidDepth, double speed) {
        for (CasterType t : CasterType.values()) {
            if (t == CasterType.VERTICAL && speed > CasterType.VERTICAL_MAX_SPEED) continue;
            if (liquidDepth <= t.maxLiquidDepth()) return t;
        }
        return null;
    }
}
