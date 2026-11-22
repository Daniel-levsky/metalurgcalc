package ru.spmi.metcalc.util;

import java.nio.file.Files;
import java.nio.file.Path;

/** Папка данных программы: %APPDATA%\MetCalc в Windows, ~/.metcalc в остальных ОС. */
public final class AppPaths {
    private AppPaths() { }

    /** @return папка данных (создаётся при необходимости) */
    public static Path dataDir() {
        String appData = System.getenv("APPDATA");
        Path dir = appData != null && !appData.isBlank()
                ? Path.of(appData, "MetCalc")
                : Path.of(System.getProperty("user.home"), ".metcalc");
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
            // ошибка всплывёт при открытии БД с понятным кодом E-030
        }
        return dir;
    }

    /** @return путь к файлу базы данных */
    public static Path database() { return dataDir().resolve("metcalc.db"); }

    /** @return папка резервных копий базы */
    public static Path backups() { return dataDir().resolve("backups"); }

    /** @return путь к файлу журнала работы */
    public static Path logFile() { return dataDir().resolve("metcalc.log"); }
}
