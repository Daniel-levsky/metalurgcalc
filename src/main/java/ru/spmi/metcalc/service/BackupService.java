package ru.spmi.metcalc.service;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;

/**
 * Резервное копирование и восстановление базы. Доступно только администратору.
 * Перед восстановлением текущая база автоматически сохраняется («страховочная» копия),
 * поэтому ошибочное восстановление можно откатить.
 */
public class BackupService {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final DataStore store;
    private final Path folder;

    /**
     * @param store  хранилище
     * @param folder папка резервных копий (обычно %APPDATA%\MetCalc\backups)
     */
    public BackupService(DataStore store, Path folder) {
        this.store = store;
        this.folder = folder;
    }

    /**
     * Создаёт копию в папке резервных копий с отметкой времени в имени.
     *
     * @param user кто выполняет (должен быть администратором)
     * @return путь к созданному файлу
     */
    public Path backup(User user) {
        requireAdmin(user);
        createFolder();
        Path target = uniqueName("metcalc_");
        store.backupTo(target);
        store.users().audit(user.id(), "BACKUP", target.getFileName().toString());
        return target;
    }

    /**
     * Восстанавливает базу из копии. Сначала проверяет файл, затем сохраняет текущую базу
     * в страховочную копию и только после этого заменяет данные.
     *
     * @param user   кто выполняет (должен быть администратором)
     * @param source файл копии
     * @return путь к страховочной копии текущей базы
     */
    public Path restore(User user, Path source) {
        requireAdmin(user);
        store.validateBackup(source);
        createFolder();
        Path safety = uniqueName("before-restore_");
        store.backupTo(safety);
        store.restoreFrom(source);
        store.users().audit(user.id(), "RESTORE", source.getFileName() + " (страховочная копия " + safety.getFileName() + ")");
        return safety;
    }

    /** @return папка резервных копий */
    public Path folder() { return folder; }

    /** @return файлы резервных копий в папке, новые сверху */
    public List<Path> list() {
        if (!Files.isDirectory(folder)) return List.of();
        try (Stream<Path> s = Files.list(folder)) {
            return s.filter(p -> p.getFileName().toString().endsWith(".db"))
                    .sorted((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()))
                    .toList();
        } catch (IOException e) {
            throw new AppException(ErrorCode.E035, "чтение папки " + folder, e);
        }
    }

    /** Имя «префикс_дата_время.db»; если такое уже есть (две копии за секунду) — добавляется номер. */
    private Path uniqueName(String prefix) {
        String base = prefix + LocalDateTime.now().format(STAMP);
        Path p = folder.resolve(base + ".db");
        for (int i = 2; Files.exists(p); i++) p = folder.resolve(base + "_" + i + ".db");
        return p;
    }

    private void createFolder() {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new AppException(ErrorCode.E035, "не создана папка " + folder, e);
        }
    }

    private static void requireAdmin(User user) {
        if (user == null || !user.isAdmin()) throw new AppException(ErrorCode.E045, "резервное копирование");
    }
}
