package ru.spmi.metcalc.validation;

import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.ErrorCode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Проверка исходных данных расчёта. Диапазоны полей взяты из методички (там, где она их даёт)
 * или из физического смысла величины.
 */
public final class InputValidator {
    private static final Map<String, FieldRule> RULES = new LinkedHashMap<>();

    static {
        add("heatMass", "Садка агрегата M", 10, 400, "т", "табл. 8.3");
        add("heatCycle", "Цикл плавки τпл", 20, 120, "мин", "");
        add("cycleRatio", "Кратность цикла разливки k", 0.5, 3, "", "разд. 8.1.1");
        add("width", "Ширина B", 0.08, 2.6, "м", "");
        add("thickness", "Толщина b", 0.08, 0.40, "м", "табл. 8.1, 8.2");
        add("carbon", "Содержание углерода [C]", 0.01, 1.5, "%", "табл. 9.2");
        add("castingSpeed", "Скорость вытягивания v", 0.3, 6.0, "м/мин", "разд. 8.1.1");
        add("density", "Плотность литой стали ρ", 6900, 7900, "кг/м³", "");
        add("mouldLength", "Длина кристаллизатора lк", 0.7, 1.2, "м", "разд. 9.2");
        add("underfill", "Недолив до верхней кромки", 0.05, 0.15, "м", "разд. 9.1");
        add("steelConductivity", "Теплопроводность стали λм", 15, 45, "Вт/(м·К)", "");
        add("kzTemperature", "kз для температуры", 20, 35, "мм/мин^½", "разд. 9.2");
        add("kzShell", "kз для корочки", 20, 35, "мм/мин^½", "разд. 9.2");
        add("surfaceTempManual", "Tп на выходе из кристаллизатора", 800, 1450, "°C", "разд. 9.2");
        add("shellManual", "δт на выходе из кристаллизатора", 3, 80, "мм", "");
        add("exitSurfaceTemp", "T″п на выходе из ЗВО", 700, 1200, "°C", "разд. 10.1");
        add("waterTemp", "Температура воды Tв", 5, 40, "°C", "");
        add("alpha0", "Начальный коэффициент α₀", 100, 200, "Вт/(м²·К)", "разд. 10.1");
        add("coefB", "Опытный коэффициент B", 20, 120, "", "разд. 10.1");
        add("heatCapacity", "Теплоёмкость стали Cт", 0.5, 0.9, "кДж/(кг·К)", "");
        add("latentHeat", "Теплота кристаллизации ΔL", 200, 320, "кДж/кг", "");
        add("nozzlesPerRow", "Форсунок в ряду с каждой стороны", 1, 6, "шт.", "рис. 10.3");
        add("rollStep1", "Шаг роликов, участок I", 0.1, 1.0, "м", "рис. 10.4");
        add("rollStep2", "Шаг роликов, участок II", 0.1, 1.0, "м", "рис. 10.4");
        add("rollStep3", "Шаг роликов, участок III", 0.1, 1.0, "м", "рис. 10.4");
        add("plumeMargin", "Отступ факела от кромки δ", 0, 0.3, "м", "(10.17)");
    }

    private InputValidator() { }

    private static void add(String field, String label, double min, double max, String unit, String src) {
        RULES.put(field, new FieldRule(field, label, min, max, unit, src));
    }

    /**
     * @param field имя поля
     * @return правило для поля
     * @throws IllegalArgumentException если правила нет
     */
    public static FieldRule rule(String field) {
        FieldRule r = RULES.get(field);
        if (r == null) throw new IllegalArgumentException("Нет правила для поля " + field);
        return r;
    }

    /** @return все правила в порядке формы */
    public static Map<String, FieldRule> rules() { return Map.copyOf(RULES); }

    /**
     * Проверяет все поля объекта и связи между ними.
     *
     * @param in исходные данные
     * @return список ошибок; пустой — данные корректны
     */
    public static List<ValidationException> validate(CastingInput in) {
        List<ValidationException> errors = new ArrayList<>();
        test(errors, "heatMass", in.getHeatMass());
        test(errors, "heatCycle", in.getHeatCycle());
        test(errors, "cycleRatio", in.getCycleRatio());
        test(errors, "width", in.getWidth());
        test(errors, "thickness", in.getThickness());
        test(errors, "carbon", in.getCarbon());
        test(errors, "castingSpeed", in.getCastingSpeed());
        test(errors, "density", in.getDensity());
        test(errors, "mouldLength", in.getMouldLength());
        test(errors, "underfill", in.getUnderfill());
        test(errors, "steelConductivity", in.getSteelConductivity());
        test(errors, "kzTemperature", in.getKzTemperature());
        test(errors, "kzShell", in.getKzShell());
        if (!in.isEstimateMouldExit()) {
            test(errors, "surfaceTempManual", in.getSurfaceTempManual());
            test(errors, "shellManual", in.getShellManual());
        }
        test(errors, "exitSurfaceTemp", in.getExitSurfaceTemp());
        test(errors, "waterTemp", in.getWaterTemp());
        test(errors, "alpha0", in.getAlpha0());
        test(errors, "coefB", in.getCoefB());
        test(errors, "heatCapacity", in.getHeatCapacity());
        test(errors, "latentHeat", in.getLatentHeat());
        test(errors, "nozzlesPerRow", in.getNozzlesPerRow());
        test(errors, "rollStep1", in.getRollStep1());
        test(errors, "rollStep2", in.getRollStep2());
        test(errors, "rollStep3", in.getRollStep3());
        test(errors, "plumeMargin", in.getPlumeMargin());

        if (in.getThickness() > in.getWidth()) {
            errors.add(new ValidationException(ErrorCode.E004, "thickness", "b = " + in.getThickness() + " м больше B = " + in.getWidth() + " м"));
        }
        BilletType expected = BilletType.bySection(in.getWidth(), in.getThickness());
        if (in.getBilletType() != expected) {
            errors.add(new ValidationException(ErrorCode.E005, "billetType", "для сечения " + in.getWidth() + " × " + in.getThickness()
                    + " м подходит тип «" + expected.title() + "»"));
        }
        if (in.getMouldLength() - in.getUnderfill() <= 0) {
            errors.add(new ValidationException(ErrorCode.E003, "underfill", "недолив больше длины кристаллизатора"));
        }
        return errors;
    }

    private static void test(List<ValidationException> errors, String field, double v) {
        try {
            rule(field).check(v);
        } catch (ValidationException e) {
            errors.add(e);
        }
    }
}
