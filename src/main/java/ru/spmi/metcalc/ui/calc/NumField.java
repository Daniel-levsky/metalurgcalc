package ru.spmi.metcalc.ui.calc;

import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.ui.Ui;
import ru.spmi.metcalc.util.Fmt;
import ru.spmi.metcalc.validation.FieldRule;
import ru.spmi.metcalc.validation.InputValidator;

import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Числовое поле формы, привязанное к правилу {@link FieldRule}: подсказка с допустимым диапазоном,
 * проверка при каждом изменении, красная рамка и текст ошибки под полем.
 */
public class NumField extends JTextField {
    private final FieldRule rule;
    private final int minDigits;
    private final int digits;
    /** Строка ошибки под полем (скрыта, пока ошибки нет). */
    final JLabel error = new JLabel(" ");
    private final java.util.List<Runnable> listeners = new java.util.ArrayList<>();
    private boolean silent;

    /**
     * @param field  имя свойства CastingInput (ключ правила в InputValidator)
     * @param digits знаков после запятой при выводе значения
     */
    public NumField(String field, int digits) {
        this(field, digits, digits);
    }

    /**
     * @param field     имя свойства CastingInput
     * @param minDigits сколько знаков после запятой показывать всегда
     * @param digits    сколько знаков показывать максимум (лишние нули отбрасываются)
     */
    public NumField(String field, int minDigits, int digits) {
        super(7);
        this.rule = InputValidator.rule(field);
        this.minDigits = minDigits;
        this.digits = digits;
        setHorizontalAlignment(RIGHT);
        setToolTipText(rule.hint());
        error.setForeground(Ui.BAD);
        error.putClientProperty("FlatLaf.styleClass", "small");
        error.setHorizontalAlignment(SwingConstants.LEFT);
        error.setVisible(false);
        getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { changed(); }
            @Override public void removeUpdate(DocumentEvent e) { changed(); }
            @Override public void changedUpdate(DocumentEvent e) { changed(); }
        });
    }

    private void changed() {
        if (silent) return;
        check();
        listeners.forEach(Runnable::run);
    }

    /** @return правило поля */
    public FieldRule rule() { return rule; }

    /** @param r действие после каждой правки (можно добавить несколько) */
    public void onChange(Runnable r) { listeners.add(r); }

    /**
     * Проверяет поле и показывает ошибку.
     *
     * @return значение или null, если оно некорректно
     */
    public Double check() {
        if (!isEnabled() || !isEditable()) {
            markError(null);
            return null;
        }
        try {
            double v = rule.parse(getText());
            markError(null);
            return v;
        } catch (ValidationException e) {
            markError(e.code().code() + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Значение для расчёта.
     *
     * @return число
     * @throws ValidationException если поле заполнено неверно
     */
    public double value() {
        try {
            double v = rule.parse(getText());
            markError(null);
            return v;
        } catch (ValidationException e) {
            markError(e.code().code() + ": " + e.getMessage());
            throw e;
        }
    }

    /**
     * Записывает значение без запуска обработчиков.
     *
     * @param v число
     */
    public void set(double v) {
        silent = true;
        String t = Fmt.num(v, digits);
        int comma = t.indexOf(',');
        if (comma >= 0) {
            int keep = comma + 1 + minDigits;
            int end = t.length();
            while (end > keep && t.charAt(end - 1) == '0') end--;
            if (end == comma + 1) end = comma;
            t = t.substring(0, end);
        }
        setText(t);
        silent = false;
        markError(null);
    }

    /**
     * Показывает или убирает ошибку.
     *
     * @param text текст ошибки или null
     */
    public void markError(String text) {
        putClientProperty("JComponent.outline", text == null ? null : "error");
        error.setText(text == null ? " " : "<html>" + text + "</html>");
        error.setVisible(text != null);
    }
}
