package ru.spmi.metcalc.calc;

import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.MouldExitResult;

import static ru.spmi.metcalc.util.Fmt.num;

/**
 * Стык между главами 8 и 10: температура поверхности заготовки и толщина твёрдой корочки на выходе
 * из кристаллизатора. Эти величины нужны тепловому расчёту ЗВО; по умолчанию они оцениваются
 * по формулам (9.20)–(9.22) и (9.28) методички, но пользователь может ввести их вручную.
 */
public class MouldExitEstimator {
    /** Этап в ходе решения. */
    public static final String STAGE = "Стык";
    /** Смещение шкалы Кельвина, принятое в методичке. */
    public static final double KELVIN = 273;
    /** Граница низкоуглеродистой стали, % C: ниже неё Tкр = Tл, иначе Tкр = 0,96·Tл. */
    public static final double LOW_CARBON = 0.2;

    /**
     * Выполняет оценку или принимает введённые значения.
     *
     * @param in  исходные данные
     * @param log ход решения и проверки
     * @return состояние заготовки на выходе из кристаллизатора
     */
    public MouldExitResult calculate(CastingInput in, CalcLog log) {
        double c = in.getCarbon(), v = in.getCastingSpeed();
        double tl = 1812 - 80 * c;               // (9.21), К
        double ts = 1787 - 156 * c;              // (9.22), К
        double tkr = c < LOW_CARBON ? tl : 0.96 * tl;
        log.step(STAGE, "9.21", "Температура ликвидус", "Tл = 1812 − 80·[C]",
                "Tл = 1812 − 80·" + num(c, 2), num(tl, 0) + " К (" + num(tl - KELVIN, 0) + " °C)");
        log.step(STAGE, "—", "Температура кристаллизации", c < LOW_CARBON ? "Tкр = Tл при [C] < 0,2 %" : "Tкр = 0,96·Tл при [C] ≥ 0,2 %",
                c < LOW_CARBON ? "Tкр = " + num(tl, 0) : "Tкр = 0,96·" + num(tl, 0), num(tkr - KELVIN, 0) + " °C");

        double la = in.getMouldLength() - in.getUnderfill();
        double q = in.getMouldType().a() * 1000 * Math.pow(v, in.getMouldType().m());
        double tau = la / v;
        double tp, shell;
        if (in.isEstimateMouldExit()) {
            log.step(STAGE, "9.22", "Температура солидус", "Tс = 1787 − 156·[C]",
                    "Tс = 1787 − 156·" + num(c, 2), num(ts, 0) + " К");
            log.step(STAGE, "9.11", "Плотность теплового потока", "q = A·v^m",
                    "q = " + num(in.getMouldType().a(), 0) + "·" + num(v, 2) + "^" + num(in.getMouldType().m(), 3), num(q / 1000, 1) + " кВт/м²");
            double kzT = in.getKzTemperature() / 1000; // мм/мин^0,5 → м/мин^0,5
            double tpK = ts - q / (2 * in.getSteelConductivity()) * kzT * Math.sqrt(la / v);
            tp = tpK - KELVIN;
            log.step(STAGE, "9.20", "Температура поверхности на выходе из кристаллизатора", "Tп = Tс − A·v^m / (2·λм) · kз · (lа/v)^0,5",
                    "Tп = " + num(ts, 0) + " − " + num(q, 0) + " / (2·" + num(in.getSteelConductivity(), 0) + ") · " + num(kzT, 3) + " · (" + num(la, 2) + "/" + num(v, 2) + ")^0,5",
                    num(tpK, 0) + " К (" + num(tp, 0) + " °C)");
            shell = in.getKzShell() * Math.sqrt(tau);
            log.step(STAGE, "9.28", "Толщина твёрдой корочки", "δт = kз·√τ,  τ = lа / v",
                    "δт = " + num(in.getKzShell(), 0) + "·√(" + num(la, 2) + " / " + num(v, 2) + ")", num(shell, 1) + " мм");
        } else {
            tp = in.getSurfaceTempManual();
            shell = in.getShellManual();
            log.step(STAGE, "—", "Выход из кристаллизатора (введено вручную)", "Tп, δт",
                    "Tп = " + num(tp, 0) + " °C, δт = " + num(shell, 1) + " мм", "приняты");
        }
        if (tp < 900 || tp > 1400) {
            log.check(ErrorCode.E017, CheckLevel.WARNING, "Tп = " + num(tp, 0) + " °C вне 900…1400 °C");
        }
        if (shell / 1000 >= in.getThickness() / 2) {
            log.check(ErrorCode.E018, CheckLevel.ERROR, "δт = " + num(shell, 1) + " мм ≥ b/2 = " + num(in.getThickness() * 500, 0) + " мм");
        }
        return new MouldExitResult(in.isEstimateMouldExit(), tl, ts, tkr - KELVIN, la, q, tp, tau, shell);
    }
}
