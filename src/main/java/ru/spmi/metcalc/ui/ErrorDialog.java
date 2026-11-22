package ru.spmi.metcalc.ui;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.util.AppLog;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Component;

/**
 * Окна сообщений об ошибках: код из каталога, суть, подробности и что делать.
 * Непредвиденные исключения перехватываются глобально, пишутся в metcalc.log со стеком
 * и показываются как E-060 — программа не «падает» молча.
 */
public final class ErrorDialog {
    private ErrorDialog() { }

    /** Устанавливает глобальный обработчик необработанных исключений. */
    public static void installGlobalHandler() {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            AppLog.error("Необработанное исключение в потоке " + t.getName(), e);
            SwingUtilities.invokeLater(() -> show(null, e));
        });
    }

    /**
     * Показывает ошибку.
     *
     * @param parent окно-владелец
     * @param e      исключение
     */
    public static void show(Component parent, Throwable e) {
        AppException app = e instanceof AppException a ? a
                : e.getCause() instanceof AppException a2 ? a2
                : new AppException(ErrorCode.E060, e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()), e);
        if (app.code() == ErrorCode.E060 || app.getCause() != null) AppLog.error(app.code().code() + " " + app.getMessage(), e);
        int type = app.code() == ErrorCode.E060 || app.code().name().startsWith("E03") ? JOptionPane.ERROR_MESSAGE : JOptionPane.WARNING_MESSAGE;
        JOptionPane.showMessageDialog(parent, app.userText(), app.code().code() + " — " + app.code().title(), type);
    }
}
