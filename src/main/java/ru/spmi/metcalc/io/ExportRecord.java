package ru.spmi.metcalc.io;

import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.JournalRow;

/**
 * Запись журнала для выгрузки: краткие результаты и полные исходные данные (чтобы файл можно было загрузить обратно).
 *
 * @param row   строка журнала
 * @param input исходные данные расчёта
 */
public record ExportRecord(JournalRow row, CastingInput input) { }
