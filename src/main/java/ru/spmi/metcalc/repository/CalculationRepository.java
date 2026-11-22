package ru.spmi.metcalc.repository;

import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.JournalRow;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Хранилище журнала расчётов. */
public interface CalculationRepository {

    /**
     * @param r         результат расчёта
     * @param userId    автор или null
     * @param createdAt дата или null — текущая
     * @return идентификатор записи
     */
    long save(CalculationResult r, Long userId, String createdAt);

    /**
     * Сохраняет пакет расчётов атомарно: либо все, либо ни одного.
     *
     * @param results результаты
     * @param userId  автор
     * @param dates   даты или null
     * @return число сохранённых записей
     */
    int saveAll(List<CalculationResult> results, Long userId, List<String> dates);

    /** @return все строки журнала, новые сверху */
    List<JournalRow> journal();

    /**
     * @param text строка поиска по названию, марке, автору; null — все
     * @return найденные строки
     */
    List<JournalRow> search(String text);

    /**
     * @param id идентификатор
     * @return исходные данные сохранённого расчёта
     */
    Optional<CastingInput> load(long id);

    /**
     * @param ids идентификаторы
     * @return число удалённых записей (с результатами и замечаниями)
     */
    int delete(List<Long> ids);

    /** @return число записей */
    int count();

    /** @return марка → {число расчётов, средняя Lл, средний расход воды} */
    Map<String, double[]> statsByGrade();

    /**
     * @param id расчёт
     * @return замечания {код, уровень, сообщение}
     */
    List<String[]> warnings(long id);
}
