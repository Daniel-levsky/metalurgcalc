package ru.spmi.metcalc.ui;

import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.service.BackupService;
import ru.spmi.metcalc.service.CalculationService;
import ru.spmi.metcalc.service.JournalService;
import ru.spmi.metcalc.service.ReportService;
import ru.spmi.metcalc.ui.journal.JournalPanel;
import ru.spmi.metcalc.repository.ReferenceRepository;
import ru.spmi.metcalc.service.AdminService;
import ru.spmi.metcalc.ui.admin.ReferencesDialog;
import ru.spmi.metcalc.ui.admin.UsersDialog;
import ru.spmi.metcalc.ui.chart.ChartsPanel;
import ru.spmi.metcalc.ui.help.HelpFrame;
import ru.spmi.metcalc.ui.scheme.SchemePanel;
import ru.spmi.metcalc.ui.showcase.ShowcasePanel;
import ru.spmi.metcalc.ui.calc.CalcPanel;
import ru.spmi.metcalc.util.AppLog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Path;

/** Главное окно: меню, панель действий, пять вкладок и строка состояния. */
public class MainFrame extends JFrame {
    /** Версия программы. */
    public static final String VERSION = "1.0";

    private final User user;
    private final Path dbFile;
    private final CalculationService calcService;
    private final BackupService backups;

    /** Вкладки (открыты для тестов интерфейса). */
    final JTabbedPane tabs = new JTabbedPane();
    /** Вкладка «Расчёт». */
    final CalcPanel calc;
    /** Вкладка «Журнал». */
    final JournalPanel journal;
    private final ReportService reports = new ReportService();
    private final AdminService adminService;
    private final ReferenceRepository refs;
    /** Вкладка «Схемы». */
    final SchemePanel schemes;
    /** Вкладка «Графики». */
    final ChartsPanel charts;
    /** Вкладка «Витрина». */
    final ShowcasePanel showcase;
    private final JLabel statusLeft = Ui.muted(" ");
    private final JLabel statusRight = Ui.muted(" ");
    private final JLabel message = Ui.muted(" ");

    /**
     * @param store      хранилище
     * @param user       вошедший пользователь
     * @param dbFile     путь к файлу базы (для строки состояния)
     * @param backupDir  папка резервных копий
     */
    public MainFrame(DataStore store, User user, Path dbFile, Path backupDir) {
        super("Калькулятор металлурга: МНЛЗ");
        this.user = user;
        this.dbFile = dbFile;
        this.calcService = new CalculationService(store);
        this.backups = new BackupService(store, backupDir);
        this.adminService = new AdminService(store);
        this.refs = store.references();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImages(Theme.icons());

        calc = new CalcPanel(calcService, () -> user, this::say);
        journal = new JournalPanel(new JournalService(store), () -> user, this::say, (in, id) -> {
            tabs.setSelectedIndex(0);
            calc.open(in, id);
        });
        JournalService journalService = new JournalService(store);
        schemes = new SchemePanel(this::say);
        charts = new ChartsPanel(() -> journalService.find(JournalService.Filter.ALL), this::say);
        showcase = new ShowcasePanel(store.equipment(), eq -> {
            String what = calc.applyEquipment(eq);
            if (what != null) {
                tabs.setSelectedIndex(0);
                say("Подставлено из витрины: " + what + ". Нажмите «Рассчитать»");
            }
            return what;
        });
        calc.addResultListener(r -> {
            schemes.setResult(r);
            charts.setResult(r);
        });
        calc.setOnSaved(() -> {
            journal.reloadLists();
            journal.refresh();
        });
        setJMenuBar(menu());

        JToolBar tb = new JToolBar();
        tb.setFloatable(false);
        tb.setBorder(new EmptyBorder(6, 10, 6, 10));
        JButton run = Ui.primary("Рассчитать");
        run.setToolTipText("Проверить данные и выполнить расчёт (F5)");
        run.addActionListener(e -> calc.calculate());
        JButton save = new JButton("Сохранить");
        save.setToolTipText("Сохранить текущий расчёт в журнал (Ctrl+S)");
        save.addActionListener(e -> calc.save());
        JButton pdf = new JButton("Отчёт PDF");
        pdf.setToolTipText("Отчёт по текущему расчёту: исходные данные, результаты, замечания, ход решения (Ctrl+P)");
        pdf.addActionListener(e -> reportPdf());
        tb.add(run);
        tb.addSeparator(new Dimension(8, 0));
        tb.add(save);
        tb.addSeparator(new Dimension(8, 0));
        tb.add(pdf);
        tb.add(Box.createHorizontalGlue());
        tb.add(message);

        tabs.addTab("Расчёт", calc);
        tabs.addTab("Схемы", schemes);
        tabs.addTab("Графики", charts);
        tabs.addTab("Журнал", journal);
        tabs.addTab("Витрина", showcase);
        tabs.putClientProperty("JTabbedPane.tabHeight", 34);
        tabs.putClientProperty("JTabbedPane.tabAreaInsets", new Insets(0, 8, 0, 0));

        JPanel status = new JPanel(new BorderLayout());
        status.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground")), new EmptyBorder(5, 12, 5, 12)));
        status.add(statusLeft, BorderLayout.WEST);
        status.add(statusRight, BorderLayout.EAST);

        JPanel root = new JPanel(new BorderLayout());
        root.add(tb, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        root.add(status, BorderLayout.SOUTH);
        setContentPane(root);
        setSize(1440, 900);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);

        calc.loadExample();
        refreshStatus();
    }

    /** Сообщение справа на панели действий. */
    private void say(String text) {
        message.setText(text);
        refreshStatus();
    }

    private void refreshStatus() {
        int count;
        try {
            count = calcService.journalSize();
        } catch (RuntimeException e) {
            count = -1;
        }
        statusLeft.setText("Пользователь: " + user.fullName() + " (" + user.login() + (user.isAdmin() ? ", администратор" : "") + ")"
                + "   ·   записей в журнале: " + (count < 0 ? "?" : count) + "   ·   БД: " + dbFile);
        statusRight.setText("v" + VERSION + " · тема: " + (Theme.isDark() ? "тёмная" : "светлая"));
    }

    private JMenuBar menu() {
        JMenuBar mb = new JMenuBar();

        JMenu file = new JMenu("Файл");
        file.add(item("Новый расчёт (контрольный пример)", KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK), e -> calc.loadExample()));
        file.add(item("Сохранить в журнал", KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), e -> calc.save()));
        file.add(item("Импорт расчётов (CSV, XLSX, JSON)…", KeyStroke.getKeyStroke(KeyEvent.VK_I, InputEvent.CTRL_DOWN_MASK), e -> {
            tabs.setSelectedComponent(journal);
            journal.importFile();
        }));
        file.add(item("Экспорт журнала (CSV, XLSX, JSON, PDF)…", KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK), e -> {
            tabs.setSelectedComponent(journal);
            journal.exportFile();
        }));
        file.add(item("Шаблон импорта…", null, e -> journal.saveTemplate()));
        file.addSeparator();
        file.add(item("Отчёт PDF по расчёту…", KeyStroke.getKeyStroke(KeyEvent.VK_P, InputEvent.CTRL_DOWN_MASK), e -> reportPdf()));
        file.addSeparator();
        file.add(item("Сменить пользователя", null, e -> logout()));
        file.add(item("Выход", KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK), e -> dispose()));

        JMenu data = new JMenu("Данные");
        data.add(item("Рассчитать", KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), e -> calc.calculate()));
        data.add(item("Загрузить контрольный пример", null, e -> calc.loadExample()));
        data.add(item("Сгенерировать N расчётов…", KeyStroke.getKeyStroke(KeyEvent.VK_G, InputEvent.CTRL_DOWN_MASK), e -> {
            tabs.setSelectedComponent(journal);
            journal.generate();
        }));
        data.add(item("Журнал расчётов", KeyStroke.getKeyStroke(KeyEvent.VK_J, InputEvent.CTRL_DOWN_MASK), e -> tabs.setSelectedComponent(journal)));
        data.addSeparator();
        data.add(item(user.isAdmin() ? "Справочники (просмотр и правка)…" : "Справочники…", null,
                e -> new ReferencesDialog(this, adminService, user).setVisible(true)));

        JMenu admin = new JMenu("Администрирование");
        admin.setEnabled(user.isAdmin());
        admin.setToolTipText(user.isAdmin() ? null : "Доступно только администратору");
        admin.add(item("Создать резервную копию базы", null, e -> backup()));
        admin.add(item("Восстановить базу из копии…", null, e -> restore()));
        admin.add(item("Открыть папку резервных копий", null, e -> openBackupFolder()));
        admin.addSeparator();
        admin.add(item("Пользователи и журнал аудита…", null, e -> new UsersDialog(this, adminService, user).setVisible(true)));

        JMenu view = new JMenu("Вид");
        JRadioButtonMenuItem light = new JRadioButtonMenuItem("Светлая тема", !Theme.isDark());
        JRadioButtonMenuItem dark = new JRadioButtonMenuItem("Тёмная тема", Theme.isDark());
        Ui.group(light, dark);
        light.addActionListener(e -> { Theme.setDark(false); refreshStatus(); });
        dark.addActionListener(e -> { Theme.setDark(true); refreshStatus(); });
        view.add(light);
        view.add(dark);
        view.addSeparator();
        view.add(item("Крупнее", KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, InputEvent.CTRL_DOWN_MASK), e -> Theme.changeSize(1)));
        view.add(item("Мельче", KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, InputEvent.CTRL_DOWN_MASK), e -> Theme.changeSize(-1)));
        view.add(item("Обычный размер", KeyStroke.getKeyStroke(KeyEvent.VK_0, InputEvent.CTRL_DOWN_MASK), e -> Theme.changeSize(0)));

        JMenu help = new JMenu("Справка");
        help.add(item("Справочная система", KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), e -> HelpFrame.open(refs, helpTopic())));
        help.add(item("Блок-схема алгоритма", null, e -> HelpFrame.open(refs, "Блок-схема алгоритма (ГОСТ 19.701-90)")));
        help.add(item("Сообщения об ошибках", null, e -> HelpFrame.open(refs, "Сообщения об ошибках E-001…E-060")));
        help.addSeparator();
        help.add(item("О программе", null, e -> about()));

        mb.add(file);
        mb.add(data);
        mb.add(admin);
        mb.add(view);
        mb.add(help);
        return mb;
    }

    private static JMenuItem item(String text, KeyStroke key, ActionListener action) {
        JMenuItem i = new JMenuItem(text);
        if (key != null) i.setAccelerator(key);
        i.addActionListener(action);
        return i;
    }

    /** @return статья справки по текущей вкладке */
    private String helpTopic() {
        Component c = tabs.getSelectedComponent();
        if (c == journal) return "Журнал, фильтры, импорт и экспорт";
        if (c == schemes || c == charts) return "Схемы и графики";
        return "Первый расчёт за 5 шагов";
    }

    private void reportPdf() {
        if (calc.result() == null) {
            say("Сначала выполните расчёт (F5)");
            return;
        }
        String name = "отчёт_" + calc.result().input().getTitle().replaceAll("[\\\\/:*?\"<>|,=]+", "").replaceAll("\\s+", "_") + ".pdf";
        Path file = FileDialogs.save(this, "Отчёт PDF по расчёту", name, "pdf");
        if (file == null) return;
        try {
            reports.calculationPdf(calc.result(), user, file);
            say("Отчёт сохранён: " + file.getFileName());
            FileDialogs.offerOpen(this, file);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void backup() {
        try {
            Path p = backups.backup(user);
            AppLog.info("Резервная копия: " + p);
            say("Резервная копия создана: " + p.getFileName());
            JOptionPane.showMessageDialog(this, "Резервная копия создана:\n" + p, "Резервная копия", JOptionPane.INFORMATION_MESSAGE);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void restore() {
        JFileChooser fc = new JFileChooser(backups.list().isEmpty() ? null : backups.list().get(0).getParent().toFile());
        fc.setDialogTitle("Восстановить базу из резервной копии");
        fc.setFileFilter(new FileNameExtensionFilter("Резервные копии MetCalc (*.db)", "db"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path source = fc.getSelectedFile().toPath();
        int ok = JOptionPane.showConfirmDialog(this,
                "Текущие данные будут заменены данными из файла\n" + source.getFileName()
                        + "\n\nПеред заменой программа сохранит страховочную копию текущей базы. Продолжить?",
                "Восстановление базы", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        try {
            Path safety = backups.restore(user, source);
            AppLog.info("Восстановление из " + source + ", страховочная копия " + safety);
            say("База восстановлена из " + source.getFileName());
            JOptionPane.showMessageDialog(this, "База восстановлена.\nСтраховочная копия прежней базы:\n" + safety,
                    "Восстановление базы", JOptionPane.INFORMATION_MESSAGE);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void openBackupFolder() {
        try {
            java.nio.file.Files.createDirectories(backups.folder());
            java.awt.Desktop.getDesktop().open(backups.folder().toFile());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Папка резервных копий:\n" + backups.folder(), "Резервные копии", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void about() {
        JLabel l = new JLabel("<html><b>Калькулятор металлурга: МНЛЗ</b> · версия " + VERSION + "<br><br>"
                + "Расчёт основных параметров МНЛЗ (гл. 8) и тепловой расчёт зоны вторичного<br>"
                + "охлаждения (гл. 10) по методичке О. К. Токового «Производство стали и сплавов».<br><br>"
                + "Курсовая работа по дисциплине «Программирование», вариант 5.<br>"
                + "Выполнил: Могилевский Д. Д., гр. ИСТ-24-1. Руководитель: Гурко А. В.<br><br>"
                + "Java " + System.getProperty("java.version") + " · Swing + FlatLaf · SQLite</html>", SwingConstants.LEFT);
        JOptionPane.showMessageDialog(this, l, "О программе", JOptionPane.INFORMATION_MESSAGE);
    }

    private void logout() {
        AppLog.info("Выход пользователя " + user.login());
        loggingOut = true;
        dispose();
        if (onLogout != null) onLogout.run();
    }

    private Runnable onLogout;
    private boolean loggingOut;

    /** @return true, если окно закрыто командой «Сменить пользователя» */
    public boolean isLoggingOut() { return loggingOut; }

    /** @param r что сделать после «Сменить пользователя» (показать окно входа снова) */
    public void setOnLogout(Runnable r) { this.onLogout = r; }
}
