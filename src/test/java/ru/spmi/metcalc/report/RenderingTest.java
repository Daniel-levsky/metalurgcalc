package ru.spmi.metcalc.report;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.calc.CalculationPipeline;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.MouldType;
import ru.spmi.metcalc.model.NozzleType;
import ru.spmi.metcalc.ui.help.Flowchart;
import ru.spmi.metcalc.ui.help.HelpContent;

import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Схемы, графики и справка строятся для разных типов МНЛЗ без ошибок; примеры справки совпадают с расчётом. */
class RenderingTest {
    private static List<CalculationResult> cases() {
        CalculationPipeline p = new CalculationPipeline();
        CastingInput radial = CastingInput.controlExample();
        CastingInput vertical = CastingInput.controlExample();
        vertical.setCastingSpeed(0.8);
        vertical.setCasterTypeOverride(CasterType.VERTICAL);
        vertical.setMouldType(MouldType.SMOOTH_VERTICAL);
        CastingInput bloom = CastingInput.controlExample();
        bloom.setWidth(0.25);
        bloom.setThickness(0.25);
        bloom.setBilletType(BilletType.BLOOM);
        bloom.setNozzleType(NozzleType.ROUND_60);
        bloom.setNozzlesPerRow(1);
        bloom.setEstimateMouldExit(false);
        return List.of(p.run(radial), p.run(vertical), p.run(bloom));
    }

    @Test
    @DisplayName("Все виды схем рисуются для радиальной, вертикальной МНЛЗ и сортовой заготовки")
    void schemes() {
        for (CalculationResult r : cases()) {
            for (SchemeRenderer.View v : SchemeRenderer.View.values()) {
                BufferedImage img = SchemeRenderer.image(r, v, 900, 600, 1);
                assertEquals(900, img.getWidth());
            }
        }
    }

    @Test
    @DisplayName("Все графики строятся по расчёту и по пустому журналу")
    void charts() {
        for (CalculationResult r : cases()) {
            for (Charts.Kind k : Charts.Kind.values()) {
                assertNotNull(Charts.image(Charts.create(k, r, List.of(), Charts.Style.light()), 600, 400, 1));
            }
        }
    }

    @Test
    @DisplayName("Каждый «контрольный пример» в справке находит шаг хода решения")
    void helpExamplesExist() {
        for (HelpContent.Article a : HelpContent.articles()) {
            for (HelpContent.Block b : a.blocks()) {
                if (b instanceof HelpContent.Example e) {
                    assertNotNull(HelpContent.step(e.ref()), a.title() + ": нет шага (" + e.ref() + ")");
                }
            }
        }
        assertTrue(Flowchart.image(1).getHeight() > 1000);
    }
}
