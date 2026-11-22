package ru.spmi.metcalc.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.ErrorCode;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Проверка главы 10 по решённому примеру раздела 10.2. Входы ЗВО берутся как в книге
 * (Tп = 1091 °C, δт = 24,9 мм). Значения, зависящие от (10.4), проверяются по формуле —
 * в книге в этой формуле потерян множитель Cт.
 */
class SecondaryCoolingCalculatorTest {

    private static CastingInput bookInputs() {
        CastingInput in = CastingInput.controlExample();
        in.setEstimateMouldExit(false);
        in.setSurfaceTempManual(1091);
        in.setShellManual(24.9);
        return in;
    }

    @Test
    @DisplayName("Величины, где книга и формула совпадают: Gз, iк, Tп ср, П, lЗВО, F")
    void sameAsBook() {
        CoolingResult z = new CalculationPipeline().run(bookInputs()).cooling();
        assertEquals(32.9, z.billetRateKgS(), 0.05);
        assertEquals(822.8, z.enthalpyOut(), 0.1);
        assertEquals(996, z.meanSurfaceTemp(), 0.5);
        assertEquals(2.92, z.perimeter(), 1e-9);
        assertEquals(12.2, z.zoneLength(), 0.05);
        assertEquals(35.62, z.area(), 0.1);
    }

    @Test
    @DisplayName("Теплосодержание на входе по (10.4): 1073,5 кДж/кг (с δж = 0,0551 м без округления до 0,055)")
    void enthalpyByFormula() {
        CoolingResult z = new CalculationPipeline().run(bookInputs()).cooling();
        assertEquals(0.0551, z.liquidThickness(), 1e-4);
        assertEquals(1073.5, z.enthalpyIn(), 0.1);
    }

    @Test
    @DisplayName("Число 1361,8 из книги получается, если потерять Cт во втором слагаемом (10.4)")
    void bookErrorReproduced() {
        double v = SecondaryCoolingCalculator.enthalpyInBookVariant(0.678, 270, 1091, 1527, 0.0249, 0.055, 0.16);
        assertEquals(1361.8, v, 0.1);
        double correct = SecondaryCoolingCalculator.enthalpyIn(0.678, 270, 1091, 1527, 0.0249, 0.055, 0.16);
        assertEquals(1072.0, correct, 0.1);
    }

    @Test
    @DisplayName("Коэффициент теплоотдачи и расход воды по формуле: αΣ ≈ 236, g ≈ 2,6, Gв ≈ 92 м³/ч")
    void waterByFormula() {
        CoolingResult z = new CalculationPipeline().run(bookInputs()).cooling();
        assertEquals(235.9, z.alphaSum(), 1.5);
        assertEquals(2.59, z.specificWater(), 0.05);
        assertEquals(92.3, z.waterFlow(), 1.5);
        assertEquals(z.waterFlow() / 1.8, z.waterOuter(), 1e-9);
        assertEquals(0.8 * z.waterFlow() / 1.8, z.waterInner(), 1e-9);
        assertTrue(z.litresPerKg() > 0.5 && z.litresPerKg() < 1.5, "удельный расход воды правдоподобен");
    }

    @Test
    @DisplayName("Участки и форсунки как в книге: 9 + 18 + 5 = 32 промежутка, 128 форсунок")
    void rollsAndNozzles() {
        CoolingResult z = new CalculationPipeline().run(bookInputs()).cooling();
        assertArrayEquals(new int[]{9, 18, 5}, z.rollGaps());
        assertEquals(32, z.rollGapsTotal());
        assertEquals(128, z.nozzles());
        assertEquals(0.27, z.nozzleDistance(), 0.01);
    }

    @Test
    @DisplayName("Температура на выходе ниже 800 °C — ошибка E-022")
    void exitTooCold() {
        CastingInput in = bookInputs();
        in.setExitSurfaceTemp(750);
        CalculationResult r = new CalculationPipeline().run(in);
        assertTrue(r.checks().stream().anyMatch(c -> c.code() == ErrorCode.E022 && c.level() == CheckLevel.ERROR));
        assertEquals(CheckLevel.ERROR, r.status());
    }

    @Test
    @DisplayName("Если αΣ ≤ α₀, орошение не требуется: E-021 и нулевой расход")
    void noCoolingNeeded() {
        CastingInput in = bookInputs();
        in.setAlpha0(400);
        CoolingResult z = new CalculationPipeline().run(in).cooling();
        assertEquals(0, z.waterFlow(), 1e-9);
        assertFalse(z.coolingRequired());
    }
}
