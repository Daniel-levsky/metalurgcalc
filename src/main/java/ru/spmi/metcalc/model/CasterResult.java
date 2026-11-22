package ru.spmi.metcalc.model;

/**
 * Результат расчёта основных параметров МНЛЗ (глава 8 методички).
 *
 * @param castingCycle    цикл разливки τр, мин
 * @param maxCastingTime  максимально допустимая продолжительность разливки τmax, мин (табл. 8.3)
 * @param strandsRaw      расчётное число ручьёв по (8.2) до округления
 * @param strands         принятое число ручьёв n
 * @param pouringRate     массовая скорость разливки Gр, т/мин (8.1)
 * @param billetRate      массовая скорость выхода заготовки Gз на ручей, т/мин (8.3)
 * @param liquidDepth     глубина лунки жидкой фазы Lл, м (8.5)
 * @param liquidDepthStat глубина лунки по среднестатистической формуле (8.4), м
 * @param casterType      рекомендуемый (или заданный) тип МНЛЗ
 * @param radius          радиус технологической оси R, м (0 для вертикальной МНЛЗ)
 * @param height          высота МНЛЗ H, м (для радиальной H = R, для вертикальной ≈ Lл)
 * @param radiusMinStrain минимальный радиус по относительному удлинению 22,8b, м (8.8)
 * @param radiusMinPractice минимальный практический радиус 42b, м (8.9)
 * @param speedMin        нижняя граница рекомендованной скорости, м/мин (табл. 8.1/8.2)
 * @param speedMax        верхняя граница рекомендованной скорости, м/мин
 */
public record CasterResult(double castingCycle, double maxCastingTime, double strandsRaw, int strands,
                           double pouringRate, double billetRate, double liquidDepth, double liquidDepthStat,
                           CasterType casterType, double radius, double height, double radiusMinStrain, double radiusMinPractice,
                           double speedMin, double speedMax) {
}
