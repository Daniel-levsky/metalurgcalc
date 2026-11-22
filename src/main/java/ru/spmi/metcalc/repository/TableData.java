package ru.spmi.metcalc.repository;

import java.util.List;

/**
 * Содержимое справочной таблицы для показа в JTable.
 *
 * @param columns имена столбцов
 * @param rows    строки
 */
public record TableData(String[] columns, List<Object[]> rows) {
}
