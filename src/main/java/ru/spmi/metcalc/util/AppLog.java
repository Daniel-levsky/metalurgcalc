package ru.spmi.metcalc.util;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Журнал работы программы metcalc.log (стандартный java.util.logging): запуск, вход, ошибки
 * со стеком вызовов. Файл ограничен 1 МБ (при переполнении начинается заново).
 */
public final class AppLog {
    private static final Logger LOG = Logger.getLogger("ru.spmi.metcalc");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private AppLog() { }

    /**
     * Подключает запись в файл.
     *
     * @param file путь к metcalc.log
     */
    public static void init(Path file) {
        try {
            FileHandler h = new FileHandler(file.toString().replace("%", "%%"), 1_000_000, 1, true);
            h.setEncoding("UTF-8");
            h.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord r) {
                    StringBuilder sb = new StringBuilder()
                            .append(LocalDateTime.now().format(TIME)).append(' ')
                            .append(r.getLevel().getName()).append("  ")
                            .append(formatMessage(r)).append(System.lineSeparator());
                    if (r.getThrown() != null) {
                        java.io.StringWriter sw = new java.io.StringWriter();
                        r.getThrown().printStackTrace(new java.io.PrintWriter(sw));
                        sb.append(sw);
                    }
                    return sb.toString();
                }
            });
            LOG.addHandler(h);
            LOG.setUseParentHandlers(false);
        } catch (IOException | SecurityException e) {
            System.err.println("Журнал metcalc.log недоступен: " + e.getMessage());
        }
    }

    /** @param msg событие */
    public static void info(String msg) { LOG.info(msg); }

    /**
     * @param msg событие
     * @param e   исключение (стек попадёт в журнал)
     */
    public static void error(String msg, Throwable e) { LOG.log(Level.SEVERE, msg, e); }
}
