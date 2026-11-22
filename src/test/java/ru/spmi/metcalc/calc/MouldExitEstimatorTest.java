package ru.spmi.metcalc.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.MouldExitResult;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка стыка по примеру 2 раздела 9.2.2: Tп = 1091 °C (1364 К), δ = 24,9 мм. */
class MouldExitEstimatorTest {

    @Test
    @DisplayName("Контрольный пример: температура поверхности и толщина корочки")
    void controlExample() {
        MouldExitResult r = new MouldExitEstimator().calculate(CastingInput.controlExample(), new CalcLog());
        assertEquals(1800, r.liquidusK(), 1e-9);
        assertEquals(1763.6, r.solidusK(), 0.01);
        assertEquals(1527, r.crystallizationC(), 1e-9);
        // в методичке 1091 °C; разница — округление τ до 0,69 мин в книге
        assertEquals(1091, r.surfaceTempC(), 1.5);
        assertEquals(24.9, r.shellMm(), 0.15);
    }

    @Test
    @DisplayName("Средне- и высокоуглеродистая сталь: Tкр = 0,96·Tл")
    void highCarbon() {
        CastingInput in = CastingInput.controlExample();
        in.setCarbon(0.35);
        MouldExitResult r = new MouldExitEstimator().calculate(in, new CalcLog());
        assertEquals(0.96 * (1812 - 80 * 0.35) - 273, r.crystallizationC(), 1e-9);
    }

    @Test
    @DisplayName("Ручной ввод: значения принимаются как есть")
    void manual() {
        CastingInput in = CastingInput.controlExample();
        in.setEstimateMouldExit(false);
        in.setSurfaceTempManual(1100);
        in.setShellManual(20);
        MouldExitResult r = new MouldExitEstimator().calculate(in, new CalcLog());
        assertEquals(1100, r.surfaceTempC());
        assertEquals(20, r.shellMm());
        assertFalse(r.estimated());
    }
}
