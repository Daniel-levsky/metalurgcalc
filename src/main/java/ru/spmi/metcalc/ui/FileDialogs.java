package ru.spmi.metcalc.ui;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.awt.Desktop;
import java.io.File;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.prefs.Preferences;

/** Диалоги выбора файлов: фильтры по формату, подстановка расширения, вопрос о перезаписи, последняя папка. */
public final class FileDialogs {
    private static final Map<String, String> NAMES = Map.of(
            "csv", "CSV — таблица для Excel (*.csv)",
            "xlsx", "Excel (*.xlsx)",
            "json", "JSON (*.json)",
            "pdf", "PDF (*.pdf)",
            "db", "Резервная копия MetCalc (*.db)",
            "png", "Рисунок PNG (*.png)");

    private FileDialogs() { }

    /**
     * @param parent окно
     * @param title  заголовок
     * @param exts   допустимые расширения
     * @return выбранный файл или null
     */
    public static Path open(Component parent, String title, String... exts) {
        JFileChooser fc = chooser(title, exts, true);
        if (fc.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        remember(fc.getSelectedFile());
        return fc.getSelectedFile().toPath();
    }

    /**
     * @param parent      окно
     * @param title       заголовок
     * @param defaultName имя по умолчанию
     * @param exts        форматы; первый — по умолчанию
     * @return путь с расширением выбранного формата или null
     */
    public static Path save(Component parent, String title, String defaultName, String... exts) {
        JFileChooser fc = chooser(title, exts, false);
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), defaultName));
        fc.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
            if (e.getNewValue() instanceof FileNameExtensionFilter f) {
                String name = defaultName.replaceAll("\\.[^.]+$", "") + "." + f.getExtensions()[0];
                fc.setSelectedFile(new File(fc.getCurrentDirectory(), name));
            }
        });
        if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return null;
        File file = fc.getSelectedFile();
        String ext = fc.getFileFilter() instanceof FileNameExtensionFilter f ? f.getExtensions()[0] : exts[0];
        if (!hasExt(file, exts)) file = new File(file.getPath() + "." + ext);
        if (file.exists() && JOptionPane.showConfirmDialog(parent, "Файл " + file.getName() + " уже есть. Заменить?",
                "Сохранение", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return null;
        remember(file);
        return file.toPath();
    }

    /**
     * Предлагает открыть созданный файл программой по умолчанию.
     *
     * @param parent окно
     * @param file   файл
     */
    public static void offerOpen(Component parent, Path file) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) return;
        int ok = JOptionPane.showConfirmDialog(parent, "Файл сохранён:\n" + file + "\n\nОткрыть его?", "Готово",
                JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            Desktop.getDesktop().open(file.toFile());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(parent, "Не удалось открыть файл: " + e.getMessage(), "Открытие", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static JFileChooser chooser(String title, String[] exts, boolean open) {
        Preferences p = Theme.preferences();
        String dir = p == null ? null : p.get("files.dir", null);
        JFileChooser fc = new JFileChooser(dir);
        fc.setDialogTitle(title);
        fc.setAcceptAllFileFilterUsed(false);
        if (open && exts.length > 1) {
            fc.addChoosableFileFilter(new FileNameExtensionFilter("Все поддерживаемые (" + String.join(", ", exts) + ")", exts));
        }
        for (String e : exts) fc.addChoosableFileFilter(new FileNameExtensionFilter(NAMES.getOrDefault(e, "*." + e), e));
        fc.setFileFilter(fc.getChoosableFileFilters()[0]);
        return fc;
    }

    private static boolean hasExt(File f, String[] exts) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        for (String e : exts) if (n.endsWith("." + e)) return true;
        return false;
    }

    private static void remember(File f) {
        Preferences p = Theme.preferences();
        if (p != null && f.getParentFile() != null) p.put("files.dir", f.getParentFile().getPath());
    }
}
