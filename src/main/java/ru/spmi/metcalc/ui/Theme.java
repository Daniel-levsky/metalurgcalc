package ru.spmi.metcalc.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.UIManager;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.prefs.Preferences;

/** Оформление FlatLaf: светлая/тёмная тема и размер шрифта. Выбор пользователя запоминается. */
public final class Theme {
    /** Базовый размер шрифта. */
    public static final int BASE_SIZE = 13;
    private static final Preferences PREFS = prefs();
    private static boolean dark = PREFS != null && PREFS.getBoolean("theme.dark", false);
    private static int size = PREFS == null ? BASE_SIZE : PREFS.getInt("font.size", BASE_SIZE);

    private Theme() { }

    /** Применяет сохранённую тему до создания первого окна. */
    public static void setup() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        JDialog.setDefaultLookAndFeelDecorated(true);
        apply();
    }

    private static void apply() {
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        String family = hasFont("Inter") ? "Inter" : UIManager.getFont("defaultFont") != null
                ? UIManager.getFont("defaultFont").getFamily() : Font.SANS_SERIF;
        UIManager.put("defaultFont", new Font(family, Font.PLAIN, size));
        UIManager.put("Component.arc", 8);
        UIManager.put("Button.arc", 8);
        UIManager.put("TextComponent.arc", 6);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("TitlePane.unifiedBackground", true);
    }

    /** @return true — тёмная тема */
    public static boolean isDark() { return dark; }

    /**
     * Переключает тему во всех открытых окнах.
     *
     * @param value true — тёмная
     */
    public static void setDark(boolean value) {
        dark = value;
        if (PREFS != null) PREFS.putBoolean("theme.dark", value);
        apply();
        FlatLaf.updateUI();
    }

    /**
     * Меняет размер шрифта на delta пунктов (10…20).
     *
     * @param delta +1 / −1; 0 — вернуть обычный
     */
    public static void changeSize(int delta) {
        size = delta == 0 ? BASE_SIZE : Math.max(10, Math.min(20, size + delta));
        if (PREFS != null) PREFS.putInt("font.size", size);
        apply();
        FlatLaf.updateUI();
    }

    private static boolean hasFont(String name) {
        return Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()).contains(name);
    }

    private static Preferences prefs() {
        try {
            return Preferences.userRoot().node("ru/spmi/metcalc");
        } catch (Exception e) {
            return null;
        }
    }

    private static java.util.List<java.awt.Image> icons;

    /** @return иконка программы в нескольких размерах (для заголовков окон и панели задач) */
    public static synchronized java.util.List<java.awt.Image> icons() {
        if (icons == null) {
            java.util.List<java.awt.Image> list = new java.util.ArrayList<>();
            for (int s : new int[]{16, 32, 48, 64, 128, 256}) {
                java.net.URL u = Theme.class.getResource("/icons/metcalc-" + s + ".png");
                if (u != null) list.add(new javax.swing.ImageIcon(u).getImage());
            }
            icons = list;
        }
        return icons;
    }

    /** @return хранилище настроек пользователя или null, если недоступно */
    public static Preferences preferences() { return PREFS; }
}
