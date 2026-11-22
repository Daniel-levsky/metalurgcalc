package ru.spmi.metcalc.io;

import ru.spmi.metcalc.model.CastingInput;

/**
 * Строка файла импорта после разбора.
 *
 * @param line  номер строки (записи) в файле, с 1 — для сообщений об ошибках
 * @param input исходные данные или null, если строка не разобрана
 * @param error текст ошибки или null
 */
public record ParsedRow(int line, CastingInput input, String error) {
    /** @return true, если строка разобрана без ошибок */
    public boolean ok() { return error == null; }
}
