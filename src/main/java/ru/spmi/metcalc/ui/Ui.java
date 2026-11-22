package ru.spmi.metcalc.ui;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import ru.spmi.metcalc.model.CheckLevel;

/** Общие элементы оформления окон. */
public final class Ui {
    /** Цвет «норма». */
    public static final Color GOOD = new Color(0x2E9E5B);
    /** Цвет «замечание». */
    public static final Color WARN = new Color(0xE0A100);
    /** Цвет «ошибка». */
    public static final Color BAD = new Color(0xD64545);
    /** Акцентный цвет главных кнопок. */
    public static final Color ACCENT = new Color(0x2675BF);

    private Ui() { }

    /**
     * @param text    текст
     * @param styleClass класс FlatLaf: h1…h4, large, small
     * @return подпись
     */
    public static JLabel label(String text, String styleClass) {
        JLabel l = new JLabel(text);
        l.putClientProperty("FlatLaf.styleClass", styleClass);
        return l;
    }

    /**
     * @param text текст
     * @return подпись приглушённым цветом
     */
    public static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(UIManager.getColor("Label.disabledForeground"));
        return l;
    }

    /**
     * @param text надпись
     * @return главная (синяя) кнопка
     */
    public static JButton primary(String text) {
        JButton b = new JButton(text);
        b.putClientProperty("FlatLaf.style", "font: bold; background: #2675BF; foreground: #FFFFFF; borderColor: #2675BF;"
                + " hoverBackground: #2F80CC; pressedBackground: #1F64A6; focusedBackground: #2675BF");
        return b;
    }

    /**
     * @param cs элементы
     * @return строка элементов слева направо
     */
    public static JPanel flow(Component... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        for (Component c : cs) p.add(c);
        return p;
    }

    /**
     * @param bs переключатели
     * @return группа с единственным выбором
     */
    public static ButtonGroup group(AbstractButton... bs) {
        ButtonGroup g = new ButtonGroup();
        for (AbstractButton b : bs) g.add(b);
        return g;
    }

    /**
     * @param level уровень проверки
     * @return цвет уровня
     */
    public static Color color(CheckLevel level) {
        return switch (level) {
            case OK -> GOOD;
            case WARNING -> WARN;
            case ERROR -> BAD;
        };
    }

    /**
     * @param c цвет
     * @return круглая цветная метка статуса
     */
    public static Icon dot(Color c) {
        return new Icon() {
            @Override
            public void paintIcon(Component comp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(c);
                g2.fillOval(x, y + 1, 9, 9);
                g2.dispose();
            }

            @Override public int getIconWidth() { return 10; }
            @Override public int getIconHeight() { return 11; }
        };
    }

    /**
     * Карточка сводки: заголовок, крупное значение, пояснение.
     */
    public static final class Card extends JPanel {
        private final JLabel value = label("—", "h2");
        private final JLabel sub = label(" ", "small");

        /** @param title заголовок карточки */
        public Card(String title) {
            super(new java.awt.GridLayout(3, 1));
            putClientProperty("FlatLaf.style", "arc: 12; background: lighten($Panel.background,3%)");
            add(muted(title));
            add(value);
            sub.setForeground(UIManager.getColor("Label.disabledForeground"));
            add(sub);
        }

        @Override
        public void updateUI() {
            super.updateUI();
            setBorder(BorderFactory.createCompoundBorder(
                    new com.formdev.flatlaf.ui.FlatLineBorder(new java.awt.Insets(1, 1, 1, 1),
                            UIManager.getColor("Component.borderColor"), 1, 12),
                    new EmptyBorder(8, 12, 8, 12)));
        }

        /**
         * @param v значение
         * @param s пояснение
         */
        public void set(String v, String s) {
            value.setText(v);
            sub.setText(s == null || s.isEmpty() ? " " : s);
        }
    }

    /**
     * @param c компонент
     * @return панель с компонентом, прижатым к верху
     */
    public static JPanel top(JComponent c) {
        JPanel p = new JPanel(new BorderLayout());
        p.add(c, BorderLayout.NORTH);
        return p;
    }
}
