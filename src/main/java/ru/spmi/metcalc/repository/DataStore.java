package ru.spmi.metcalc.repository;

import java.nio.file.Path;

/**
 * Точка доступа ко всем хранилищам приложения. Конкретная СУБД скрыта за этим интерфейсом:
 * сейчас это SQLite ({@code SqliteDataStore}); для другой СУБД достаточно новой реализации,
 * сервисы и интерфейс пользователя менять не нужно.
 */
public interface DataStore extends AutoCloseable {

    /** @return учётные записи */
    UserRepository users();

    /** @return справочники */
    ReferenceRepository references();

    /** @return журнал расчётов */
    CalculationRepository calculations();

    /** @return витрина оборудования */
    EquipmentRepository equipment();

    /** @return true, если хранилище создано при этом запуске и его нужно заполнить начальными данными */
    boolean isNew();

    /**
     * Создаёт полную копию данных в файле.
     *
     * @param target файл копии (не должен существовать)
     */
    void backupTo(Path target);

    /**
     * Проверяет, что файл — целая резервная копия этой программы подходящей версии.
     *
     * @param source файл копии
     * @throws ru.spmi.metcalc.exception.AppException E-034, если файл не подходит
     */
    void validateBackup(Path source);

    /**
     * Заменяет текущие данные содержимым резервной копии.
     *
     * @param source проверенный файл копии
     */
    void restoreFrom(Path source);

    @Override
    void close();
}
