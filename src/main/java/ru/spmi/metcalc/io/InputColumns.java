package ru.spmi.metcalc.io;

import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.MouldType;
import ru.spmi.metcalc.model.NozzleType;
import ru.spmi.metcalc.model.ZoneLengthMethod;
import ru.spmi.metcalc.util.Fmt;

import java.text.ParseException;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Столбцы файлов обмена (CSV, XLSX): одно описание на все форматы. Ключ столбца совпадает с именем
 * свойства {@link CastingInput}. При импорте отсутствующие столбцы берутся из контрольного примера,
 * поэтому файл может содержать только нужные поля.
 */
public final class InputColumns {

    /**
     * Столбец.
     *
     * @param key   ключ (заголовок в файле)
     * @param label подпись для людей
     * @param get   чтение значения в текст
     * @param set   запись текста в объект; бросает IllegalArgumentException с понятным сообщением
     */
    public record Column(String key, String label, Function<CastingInput, String> get, BiConsumer<CastingInput, String> set) { }

    /** Все столбцы в порядке шаблона. */
    public static final List<Column> ALL = List.of(
            text("title", "Название", CastingInput::getTitle, CastingInput::setTitle),
            text("steelGrade", "Марка стали", CastingInput::getSteelGrade, CastingInput::setSteelGrade),
            en("billetType", "Тип заготовки (SLAB_WIDE, SLAB_NARROW, BLOOM)", BilletType.class, CastingInput::getBilletType, CastingInput::setBilletType),
            num("heatMass", "Садка M, т", CastingInput::getHeatMass, CastingInput::setHeatMass),
            num("heatCycle", "Цикл плавки τпл, мин", CastingInput::getHeatCycle, CastingInput::setHeatCycle),
            num("cycleRatio", "Кратность цикла разливки k", CastingInput::getCycleRatio, CastingInput::setCycleRatio),
            num("width", "Ширина B, м", CastingInput::getWidth, CastingInput::setWidth),
            num("thickness", "Толщина b, м", CastingInput::getThickness, CastingInput::setThickness),
            num("carbon", "Углерод [C], %", CastingInput::getCarbon, CastingInput::setCarbon),
            num("castingSpeed", "Скорость v, м/мин", CastingInput::getCastingSpeed, CastingInput::setCastingSpeed),
            num("density", "Плотность ρ, кг/м³", CastingInput::getDensity, CastingInput::setDensity),
            new Column("strands", "Число ручьёв (пусто — по 8.2)",
                    in -> in.getStrandsOverride() == null ? "" : String.valueOf(in.getStrandsOverride()),
                    (in, s) -> in.setStrandsOverride(s.isBlank() ? null : (int) parseNum("strands", s))),
            new Column("casterType", "Тип МНЛЗ (пусто — автоматически)",
                    in -> in.getCasterTypeOverride() == null ? "" : in.getCasterTypeOverride().name(),
                    (in, s) -> in.setCasterTypeOverride(s.isBlank() ? null : parseEnum("casterType", CasterType.class, s))),
            new Column("estimateMouldExit", "Оценить выход из кристаллизатора (да/нет)",
                    in -> in.isEstimateMouldExit() ? "да" : "нет",
                    (in, s) -> in.setEstimateMouldExit(parseBool("estimateMouldExit", s))),
            num("mouldLength", "Длина кристаллизатора lк, м", CastingInput::getMouldLength, CastingInput::setMouldLength),
            num("underfill", "Недолив, м", CastingInput::getUnderfill, CastingInput::setUnderfill),
            en("mouldType", "Кристаллизатор (SMOOTH_CURVED, SMOOTH_VERTICAL, PROFILED_VERTICAL)", MouldType.class, CastingInput::getMouldType, CastingInput::setMouldType),
            num("steelConductivity", "λм, Вт/(м·К)", CastingInput::getSteelConductivity, CastingInput::setSteelConductivity),
            num("kzTemperature", "kз для температуры", CastingInput::getKzTemperature, CastingInput::setKzTemperature),
            num("kzShell", "kз для корочки", CastingInput::getKzShell, CastingInput::setKzShell),
            num("surfaceTempManual", "Tп вручную, °C", CastingInput::getSurfaceTempManual, CastingInput::setSurfaceTempManual),
            num("shellManual", "δт вручную, мм", CastingInput::getShellManual, CastingInput::setShellManual),
            num("exitSurfaceTemp", "T″п на выходе из ЗВО, °C", CastingInput::getExitSurfaceTemp, CastingInput::setExitSurfaceTemp),
            num("waterTemp", "Температура воды, °C", CastingInput::getWaterTemp, CastingInput::setWaterTemp),
            num("alpha0", "α₀, Вт/(м²·К)", CastingInput::getAlpha0, CastingInput::setAlpha0),
            num("coefB", "Коэффициент B", CastingInput::getCoefB, CastingInput::setCoefB),
            num("heatCapacity", "Cт, кДж/(кг·К)", CastingInput::getHeatCapacity, CastingInput::setHeatCapacity),
            num("latentHeat", "ΔL, кДж/кг", CastingInput::getLatentHeat, CastingInput::setLatentHeat),
            en("zoneLengthMethod", "Длина ЗВО (BY_LIQUID_DEPTH, BY_RADIUS)", ZoneLengthMethod.class, CastingInput::getZoneLengthMethod, CastingInput::setZoneLengthMethod),
            en("nozzleType", "Форсунки (FLAT_100, FLAT_110, ROUND_60)", NozzleType.class, CastingInput::getNozzleType, CastingInput::setNozzleType),
            new Column("nozzlesPerRow", "Форсунок в ряду", in -> String.valueOf(in.getNozzlesPerRow()),
                    (in, s) -> in.setNozzlesPerRow((int) parseNum("nozzlesPerRow", s))),
            num("rollStep1", "Шаг роликов I, м", CastingInput::getRollStep1, CastingInput::setRollStep1),
            num("rollStep2", "Шаг роликов II, м", CastingInput::getRollStep2, CastingInput::setRollStep2),
            num("rollStep3", "Шаг роликов III, м", CastingInput::getRollStep3, CastingInput::setRollStep3),
            num("plumeMargin", "Отступ факела δ, м", CastingInput::getPlumeMargin, CastingInput::setPlumeMargin));

    private InputColumns() { }

    /**
     * @param key ключ
     * @return столбец или null
     */
    public static Column byKey(String key) {
        String k = key == null ? "" : key.trim().replace("﻿", "");
        for (Column c : ALL) if (c.key().equalsIgnoreCase(k)) return c;
        return null;
    }

    /**
     * Число в текст для файла: без разделителя тысяч, десятичная запятая, лишние нули отброшены.
     *
     * @param v значение
     * @return строка
     */
    public static String format(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e12) return String.valueOf((long) v);
        String s = String.format(Locale.ROOT, "%.6f", v).replaceAll("0+$", "");
        return s.replace('.', ',');
    }

    private static Column num(String key, String label, Function<CastingInput, Double> get, BiConsumer<CastingInput, Double> set) {
        return new Column(key, label, in -> format(get.apply(in)), (in, s) -> set.accept(in, parseNum(key, s)));
    }

    private static Column text(String key, String label, Function<CastingInput, String> get, BiConsumer<CastingInput, String> set) {
        return new Column(key, label, in -> get.apply(in) == null ? "" : get.apply(in), (in, s) -> set.accept(in, s.trim()));
    }

    private static <E extends Enum<E>> Column en(String key, String label, Class<E> type, Function<CastingInput, E> get, BiConsumer<CastingInput, E> set) {
        return new Column(key, label, in -> get.apply(in).name(), (in, s) -> set.accept(in, parseEnum(key, type, s)));
    }

    static double parseNum(String key, String s) {
        try {
            return Fmt.parse(s);
        } catch (ParseException | RuntimeException e) {
            throw new IllegalArgumentException(key + ": «" + s.trim() + "» не является числом");
        }
    }

    private static <E extends Enum<E>> E parseEnum(String key, Class<E> type, String s) {
        String v = s.trim();
        for (E e : type.getEnumConstants()) {
            if (e.name().equalsIgnoreCase(v) || e.toString().equalsIgnoreCase(v)) return e;
        }
        throw new IllegalArgumentException(key + ": неизвестное значение «" + v + "»");
    }

    private static boolean parseBool(String key, String s) {
        String v = s.trim().toLowerCase(Locale.ROOT);
        if (List.of("да", "true", "1", "yes").contains(v)) return true;
        if (List.of("нет", "false", "0", "no").contains(v)) return false;
        throw new IllegalArgumentException(key + ": ожидается «да» или «нет», а не «" + s.trim() + "»");
    }
}
