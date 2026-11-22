package ru.spmi.metcalc.model;

/**
 * Состояние заготовки на выходе из кристаллизатора — стык между главами 8 и 10
 * (формулы 9.20–9.22, 9.28 методички).
 *
 * @param estimated          true — значения рассчитаны по формулам, false — введены пользователем
 * @param liquidusK          температура ликвидус Tл, К (9.21)
 * @param solidusK           температура солидус Tс, К (9.22)
 * @param crystallizationC   расчётная температура кристаллизации Tкр, °C
 * @param activeHeight       активная высота кристаллизатора lа, м
 * @param heatFlux           плотность теплового потока q = A·v^m, Вт/м² (9.11)
 * @param surfaceTempC       температура поверхности заготовки на выходе Tп, °C (9.20)
 * @param timeInMould        время пребывания в кристаллизаторе τ, мин
 * @param shellMm            толщина твёрдой корочки δт, мм (9.28)
 */
public record MouldExitResult(boolean estimated, double liquidusK, double solidusK, double crystallizationC,
                              double activeHeight, double heatFlux, double surfaceTempC, double timeInMould,
                              double shellMm) {
}
