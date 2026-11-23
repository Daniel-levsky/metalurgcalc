package ru.spmi.metcalc.ui;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.security.PasswordPolicy;
import ru.spmi.metcalc.service.AuthService;
import ru.spmi.metcalc.util.AppLog;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.prefs.Preferences;

/**
 * Окно входа и регистрации. Возвращает вошедшего пользователя или null, если окно закрыто.
 * Пароль читается из JPasswordField как char[] и затирается после проверки.
 */
public final class LoginDialog extends JDialog {
    private static final String[] STRENGTH = {"очень слабый", "слабый", "средний", "надёжный", "очень надёжный"};

    private final AuthService auth;
    private User result;

    private final JTextField login = new JTextField(22);
    private final JPasswordField password = new JPasswordField(22);
    private final JCheckBox remember = new JCheckBox("Запомнить логин", true);
    private final JLabel loginError = errorLabel();

    private final JTextField regLogin = new JTextField(22);
    private final JTextField regName = new JTextField(22);
    private final JPasswordField regPassword = new JPasswordField(22);
    private final JPasswordField regRepeat = new JPasswordField(22);
    private final JProgressBar strength = new JProgressBar(0, 4);
    private final JLabel strengthText = Ui.label(" ", "small");
    private final JLabel regError = errorLabel();

    /** Вкладки «Вход» и «Регистрация» (открыты для тестов интерфейса). */
    final JTabbedPane tabs = new JTabbedPane();

    /** @param auth сервис входа */
    public LoginDialog(AuthService auth) {
        super((java.awt.Frame) null, "Вход — Калькулятор металлурга", true);
        this.auth = auth;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImages(Theme.icons());

        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(new EmptyBorder(22, 30, 22, 30));
        JPanel head = new JPanel(new GridLayout(2, 1));
        head.add(Ui.label("Калькулятор металлурга: МНЛЗ", "h2"));
        head.add(Ui.muted("Расчёт параметров МНЛЗ и зоны вторичного охлаждения"));
        head.setBorder(new EmptyBorder(0, 0, 16, 0));
        root.add(head, BorderLayout.NORTH);

        tabs.addTab("Вход", Ui.top(loginForm()));
        tabs.addTab("Регистрация", Ui.top(registrationForm()));
        tabs.addChangeListener(e -> getRootPane().setDefaultButton(tabs.getSelectedIndex() == 0 ? loginButton : regButton));
        root.add(tabs, BorderLayout.CENTER);

        JLabel foot = Ui.label("Пароли хранятся только в виде хеша PBKDF2-SHA256 с солью", "small");
        foot.setForeground(UIManager.getColor("Label.disabledForeground"));
        foot.setBorder(new EmptyBorder(12, 0, 0, 0));
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);

        Preferences p = Theme.preferences();
        String saved = p == null ? "" : p.get("login.last", "");
        login.setText(saved);
        getRootPane().setDefaultButton(loginButton);
        setSize(560, 520);
        setResizable(false);
        setLocationRelativeTo(null);
        if (!saved.isEmpty()) addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) { password.requestFocusInWindow(); }
        });
    }

    private final JButton loginButton = Ui.primary("Войти");
    private final JButton regButton = Ui.primary("Зарегистрироваться");

    private JPanel loginForm() {
        JPanel p = form();
        row(p, 0, "Логин", login);
        password.putClientProperty("JPasswordField.showRevealButton", true);
        row(p, 1, "Пароль", password);
        wide(p, 2, remember);
        loginButton.setPreferredSize(new Dimension(300, 36));
        loginButton.addActionListener(e -> doLogin());
        wide(p, 3, loginButton);
        wide(p, 4, loginError);
        return p;
    }

    private JPanel registrationForm() {
        JPanel p = form();
        regLogin.setToolTipText("3–32 символа: латинские буквы, цифры, точка, дефис, подчёркивание");
        row(p, 0, "Логин", regLogin);
        row(p, 1, "ФИО", regName);
        regPassword.putClientProperty("JPasswordField.showRevealButton", true);
        regPassword.setToolTipText("Не короче " + PasswordPolicy.MIN_LENGTH + " символов, буквы и цифры");
        row(p, 2, "Пароль", regPassword);
        JPanel sp = new JPanel(new BorderLayout(0, 4));
        strength.setPreferredSize(new Dimension(10, 6));
        sp.add(strength, BorderLayout.NORTH);
        sp.add(strengthText, BorderLayout.CENTER);
        wide(p, 3, sp);
        row(p, 4, "Повтор пароля", regRepeat);
        regButton.setPreferredSize(new Dimension(300, 36));
        regButton.addActionListener(e -> doRegister());
        wide(p, 5, regButton);
        wide(p, 6, regError);
        regPassword.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateStrength(); }
            @Override public void removeUpdate(DocumentEvent e) { updateStrength(); }
            @Override public void changedUpdate(DocumentEvent e) { updateStrength(); }
        });
        updateStrength();
        return p;
    }

    private void updateStrength() {
        char[] pw = regPassword.getPassword();
        int s = PasswordPolicy.strength(pw);
        boolean ok = PasswordPolicy.isAcceptable(pw);
        java.util.Arrays.fill(pw, '\0');
        strength.setValue(pw.length == 0 ? 0 : s);
        java.awt.Color c = !ok ? Ui.BAD : s >= 3 ? Ui.GOOD : Ui.WARN;
        strength.setForeground(c);
        strengthText.setForeground(pw.length == 0 ? UIManager.getColor("Label.disabledForeground") : c);
        strengthText.setText(pw.length == 0 ? "Не короче " + PasswordPolicy.MIN_LENGTH + " символов, буквы и цифры"
                : "Пароль: " + STRENGTH[s] + (ok ? "" : " — нужны 8+ символов, буквы и цифры"));
    }

    private void doLogin() {
        loginError.setText(" ");
        try {
            User u = auth.login(login.getText().trim(), password.getPassword());
            Preferences p = Theme.preferences();
            if (p != null) p.put("login.last", remember.isSelected() ? u.login() : "");
            AppLog.info("Вход: " + u.login());
            finish(u);
        } catch (AppException ex) {
            showError(loginError, ex);
            password.setText("");
            password.requestFocusInWindow();
        }
    }

    private void doRegister() {
        regError.setText(" ");
        try {
            User u = auth.register(regLogin.getText().trim(), regName.getText().trim(), regPassword.getPassword(), regRepeat.getPassword());
            AppLog.info("Регистрация: " + u.login());
            finish(u);
        } catch (AppException ex) {
            showError(regError, ex);
            if (ex.code() == ErrorCode.E043 || ex.code() == ErrorCode.E044) {
                regPassword.setText("");
                regRepeat.setText("");
            }
        }
    }

    private void finish(User u) {
        result = u;
        dispose();
    }

    private static void showError(JLabel target, AppException ex) {
        String msg = ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")";
        target.setIcon(Ui.dot(Ui.BAD));
        target.setText("<html>" + ex.code().code() + ": " + ex.code().title() + msg + "</html>");
    }

    /** Открывает окно и ждёт входа. @return пользователь или null, если окно закрыто */
    public User showAndWait() {
        setVisible(true);
        return result;
    }

    private static JLabel errorLabel() {
        JLabel l = new JLabel(" ", null, SwingConstants.LEFT);
        l.setForeground(Ui.BAD);
        return l;
    }

    private static JPanel form() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(new EmptyBorder(18, 16, 16, 16));
        return p;
    }

    private static void row(JPanel p, int y, String label, JComponent f) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.insets = new Insets(5, 0, 5, 12);
        c.anchor = GridBagConstraints.WEST;
        p.add(new JLabel(label), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        p.add(f, c);
    }

    private static void wide(JPanel p, int y, JComponent f) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.gridx = 1;
        c.insets = new Insets(6, 0, 4, 0);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        p.add(f, c);
    }

    /** Для скриншотов: заполняет поля примером. */
    void fillDemo(boolean register, String error) {
        if (register) {
            tabs.setSelectedIndex(1);
            regLogin.setText("daniil");
            regName.setText("Могилевский Даниил Денисович");
            regPassword.setText("Mnlz2026steel");
            regRepeat.setText("Mnlz2026steel");
        } else {
            login.setText("student");
            password.setText("wrongpass1");
            if (error != null) {
                loginError.setIcon(Ui.dot(Ui.BAD));
                loginError.setText(error);
            }
        }
    }
}
