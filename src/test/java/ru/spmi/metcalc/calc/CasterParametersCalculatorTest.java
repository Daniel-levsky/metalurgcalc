package ru.spmi.metcalc.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.ErrorCode;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка главы 8 по решённому примеру методички (раздел 8.2): ответ n = 1; Lл = 13,2 м; R = H = 8,4 м. */
class CasterParametersCalculatorTest {
    private final CasterParametersCalculator calc = new CasterParametersCalculator(new MethodologyTables());

    @Test
    @DisplayName("Контрольный пример: число ручьёв, глубина лунки, радиус")
    void controlExample() {
        CalcLog log = new CalcLog();
        CasterResult r = calc.calculate(CastingInput.controlExample(), log);
        assertEquals(67.5, r.castingCycle(), 1e-9);
        assertEquals(1.05, r.strandsRaw(), 0.005);
        assertEquals(1, r.strands());
        assertEquals(13.2, r.liquidDepth(), 0.05);
        assertEquals(11.3, r.liquidDepthStat(), 0.05);
        assertEquals(8.4, r.radius(), 0.05);
        assertEquals(6.7, r.radiusMinPractice(), 0.05);
        assertEquals(CasterType.RADIAL_SOLID, r.casterType());
        assertTrue(r.castingCycle() <= r.maxCastingTime(), "67,5 мин не больше τmax для ковша 140 т");
    }

    @Test
    @DisplayName("Округление числа ручьёв: 1,05 → 1 допустимо, 1,26 → 1 даёт замечание E-011")
    void roundedStrandsWarning() {
        CalcLog log = new CalcLog();
        calc.calculate(CastingInput.controlExample(), log);
        assertTrue(log.checks().stream().noneMatch(c -> c.code() == ErrorCode.E011), "как в методичке: 1,05 → 1");
        CastingInput in = CastingInput.controlExample();
        in.setCycleRatio(1.25);
        CalcLog log2 = new CalcLog();
        CasterResult r = calc.calculate(in, log2);
        assertEquals(1, r.strands());
        assertTrue(log2.checks().stream().anyMatch(c -> c.code() == ErrorCode.E011));
    }

    @Test
    @DisplayName("Радиус не меньше 42b: для толстой заготовки принимается 42b")
    void radiusAtLeast42b() {
        CastingInput in = CastingInput.controlExample();
        in.setWidth(0.30);
        in.setThickness(0.30);
        in.setBilletType(ru.spmi.metcalc.model.BilletType.BLOOM);
        in.setCastingSpeed(0.68);
        in.setCasterTypeOverride(CasterType.RADIAL_SOLID);
        CasterResult r = calc.calculate(in, new CalcLog());
        assertEquals(42 * 0.30, r.radius(), 1e-9);
        assertTrue(r.radius() >= 2 * r.liquidDepth() / Math.PI);
    }

    @Test
    @DisplayName("Слишком высокая скорость: замечание E-012")
    void tooFastCasting() {
        CastingInput in = CastingInput.controlExample();
        in.setCastingSpeed(2.5);
        CalcLog log = new CalcLog();
        calc.calculate(in, log);
        assertTrue(log.checks().stream().anyMatch(c -> c.code() == ErrorCode.E012));
    }

    @Test
    @DisplayName("Вертикальная МНЛЗ: радиуса нет, высота ≈ Lл")
    void verticalHasNoRadius() {
        CastingInput in = CastingInput.controlExample();
        in.setCastingSpeed(0.8);
        CasterResult r = calc.calculate(in, new CalcLog());
        assertEquals(CasterType.VERTICAL, r.casterType());
        assertEquals(0, r.radius());
        assertEquals(r.liquidDepth(), r.height(), 1e-9);
    }

    @Test
    @DisplayName("Выбор типа: вертикальная исключается при v > 0,9 м/мин")
    void typeChoice() {
        assertEquals(CasterType.VERTICAL, CasterParametersCalculator.chooseType(12, 0.8));
        assertEquals(CasterType.RADIAL_SOLID, CasterParametersCalculator.chooseType(12, 1.3));
        assertEquals(CasterType.RADIAL_TWO_PHASE, CasterParametersCalculator.chooseType(25, 1.0));
        assertEquals(CasterType.CURVED, CasterParametersCalculator.chooseType(34, 1.0));
        assertNull(CasterParametersCalculator.chooseType(40, 1.0));
    }

    @Test
    @DisplayName("Интерполяция табл. 8.3: 140 т → 81,7 мин")
    void ladleTable() {
        assertEquals(81.67, new MethodologyTables().maxCastingTime(140), 0.01);
        assertEquals(40, new MethodologyTables().maxCastingTime(5), 1e-9);
    }
}
