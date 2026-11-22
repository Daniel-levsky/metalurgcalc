package ru.spmi.metcalc.app;

import ru.spmi.metcalc.dao.SqliteDataStore;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.service.AuthService;
import ru.spmi.metcalc.service.DataSeeder;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.LoginDialog;
import ru.spmi.metcalc.ui.MainFrame;
import ru.spmi.metcalc.ui.Theme;
import ru.spmi.metcalc.util.AppLog;
import ru.spmi.metcalc.util.AppPaths;

import javax.swing.SwingUtilities;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;

/**
 * Точка входа. Открывает (или создаёт и заполняет) базу %APPDATA%\MetCalc\metcalc.db,
 * показывает окно входа, затем главное окно.
 */
public final class Main {
    private static DataStore store;

    private Main() { }

    /** @param args не используются */
    public static void main(String[] args) {
        Path db = AppPaths.database();
        AppLog.init(AppPaths.logFile());
        AppLog.info("Запуск MetCalc " + MainFrame.VERSION + ", Java " + System.getProperty("java.version") + ", БД " + db);
        ErrorDialog.installGlobalHandler();
        SwingUtilities.invokeLater(() -> {
            Theme.setup();
            try {
                store = new SqliteDataStore(db);
                if (store.isNew()) {
                    AppLog.info("Создана новая база, заполнение справочников и журнала");
                    DataSeeder.seed(store);
                }
            } catch (RuntimeException e) {
                ErrorDialog.show(null, e);
                System.exit(1);
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> store.close()));
            showLogin(db);
        });
    }

    private static void showLogin(Path db) {
        User user = new LoginDialog(new AuthService(store.users())).showAndWait();
        if (user == null) {
            AppLog.info("Окно входа закрыто — завершение");
            System.exit(0);
        }
        MainFrame frame = new MainFrame(store, user, db, AppPaths.backups());
        frame.setOnLogout(() -> SwingUtilities.invokeLater(() -> showLogin(db)));
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (!frame.isLoggingOut()) System.exit(0);
            }
        });
        frame.setVisible(true);
    }
}
