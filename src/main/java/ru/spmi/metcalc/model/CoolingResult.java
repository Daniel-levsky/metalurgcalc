package ru.spmi.metcalc.model;

/**
 * Результат теплового расчёта зоны вторичного охлаждения (глава 10 методички). Все величины — на один ручей,
 * кроме полей total*.
 *
 * @param billetRateKgS   производительность ручья Gз, кг/с
 * @param liquidThickness толщина жидкой фазы δж на входе в ЗВО, м
 * @param enthalpyIn      теплосодержание заготовки на входе iн, кДж/кг (10.4)
 * @param enthalpyOut     теплосодержание на выходе iк, кДж/кг (10.5)
 * @param meanSurfaceTemp средняя температура поверхности в ЗВО, °C (10.6)
 * @param perimeter       периметр заготовки П, м (10.8)
 * @param zoneLength      длина ЗВО lЗВО, м (10.9 или 10.10)
 * @param area            поверхность заготовки в ЗВО F, м² (10.7)
 * @param alphaSum        средний коэффициент теплоотдачи αΣ, Вт/(м²·К) (10.3)
 * @param specificWater   плотность орошения g, м³/(м²·ч) (10.11)
 * @param waterFlow       расход воды в ЗВО Gв, м³/ч (10.12)
 * @param waterOuter      расход на сторону большого радиуса GвR, м³/ч (10.14)
 * @param waterInner      расход на сторону малого радиуса Gвr, м³/ч (10.13)
 * @param sectionLengths  длины трёх участков ЗВО, м (10.18)
 * @param rollGaps        число межроликовых промежутков на участках (10.19)
 * @param rollGapsTotal   общее число межроликовых промежутков mр
 * @param nozzles         число форсунок на ручей nф (10.16)
 * @param nozzleDistance  расстояние от поверхности заготовки до форсунки h, м (10.17)
 * @param totalWater      расход воды на всю МНЛЗ, м³/ч
 * @param totalNozzles    число форсунок на всю МНЛЗ
 */
public record CoolingResult(double billetRateKgS, double liquidThickness, double enthalpyIn, double enthalpyOut,
                            double meanSurfaceTemp, double perimeter, double zoneLength, double area,
                            double alphaSum, double specificWater, double waterFlow, double waterOuter,
                            double waterInner, double[] sectionLengths, int[] rollGaps, int rollGapsTotal,
                            int nozzles, double nozzleDistance, double totalWater, int totalNozzles) {

    /** @return удельный расход воды, литров на килограмм стали */
    public double litresPerKg() { return billetRateKgS > 0 ? waterFlow / 3.6 / billetRateKgS : 0; }

    /** @return true, если орошение требуется (αΣ больше α₀ и расход положителен) */
    public boolean coolingRequired() { return specificWater > 0; }
}
