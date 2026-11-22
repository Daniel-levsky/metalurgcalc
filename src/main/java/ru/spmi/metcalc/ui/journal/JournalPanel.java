package ru.spmi.metcalc.ui.journal;

import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.report.PdfReports;
import ru.spmi.metcalc.service.JournalService;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.FileDialogs;
import ru.spmi.metcalc.ui.Ui;
import ru.spmi.metcalc.util.Fmt;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Вкладка «Журнал»: поиск и фильтры, сортировка щелчком по заголовку, открытие, удаление,
 * генерация, импорт и экспорт.
 */
public class JournalPanel extends JPanel {
    private static final String ALL_GRADES = "Все марки";
    private static final String ALL_TYPES = "Все типы МНЛЗ";
    private static final String ALL_AUTHORS = "Все авторы";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final JournalService service;
    private final Supplier<User> user;
    private final Consumer<String> status;
    private final BiConsumer<CastingInput, Long> openInCalc;

    private final JTextField search = new JTextField(22);
    private final JComboBox<String> grade = new JComboBox<>();
    private final JComboBox<String> casterType = new JComboBox<>();
    private final JComboBox<String> author = new JComboBox<>();
    private final JTextField from = new JTextField(8);
    private final JTextField to = new JTextField(8);
    private final JCheckBox onlyIssues = new JCheckBox("Только с замечаниями");
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    private final TableRowSorter<Model> sorter = new TableRowSorter<>(model);
    private final JLabel footer = Ui.muted(" ");
    private final Timer debounce = new Timer(250, e -> refresh());
    private int total;
    private boolean loading;

    /**
     * @param service    сервис журнала
     * @param user       текущий пользователь
     * @param status     сообщения в строку окна
     * @param openInCalc открыть расчёт на вкладке «Расчёт»: исходные данные и номер записи
     */
    public JournalPanel(JournalService service, Supplier<User> user, Consumer<String> status, BiConsumer<CastingInput, Long> openInCalc) {
        super(new BorderLayout(0, 8));
        this.service = service;
        this.user = user;
        this.status = status;
        this.openInCalc = openInCalc;
        setBorder(new EmptyBorder(10, 14, 8, 14));
        debounce.setRepeats(false);
        add(top(), BorderLayout.NORTH);
        add(tablePane(), BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        reloadLists();
        refresh();
    }

    // ------------------------------------------------------------------ компоновка

    private JComponent top() {
        JPanel head = new JPanel(new BorderLayout());
        head.add(Ui.label("Журнал расчётов", "h3"), BorderLayout.WEST);
        JButton open = new JButton("Открыть");
        open.setToolTipText("Открыть выделенный расчёт на вкладке «Расчёт» (Enter, двойной щелчок)");
        open.addActionListener(e -> openSelected());
        JButton gen = new JButton("Сгенерировать…");
        gen.addActionListener(e -> generate());
        JButton imp = new JButton("Импорт…");
        imp.addActionListener(e -> importFile());
        JButton exp = new JButton("Экспорт…");
        exp.addActionListener(e -> exportFile());
        JButton del = new JButton("Удалить");
        del.setForeground(Ui.BAD);
        del.setToolTipText("Удалить выделенные записи (Delete)");
        del.addActionListener(e -> deleteSelected());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        for (JButton b : List.of(open, gen, imp, exp, del)) buttons.add(b);
        head.add(buttons, BorderLayout.EAST);

        search.putClientProperty("JTextField.placeholderText", "Поиск: название, марка, автор…");
        search.putClientProperty("JTextField.showClearButton", true);
        from.putClientProperty("JTextField.placeholderText", "дд.мм.гггг");
        to.putClientProperty("JTextField.placeholderText", "дд.мм.гггг");
        casterType.addItem(ALL_TYPES);
        for (CasterType t : CasterType.values()) casterType.addItem(t.title());
        casterType.setPrototypeDisplayValue("Все типы МНЛЗ   ");
        JButton reset = new JButton("Сбросить");
        reset.addActionListener(e -> resetFilters());

        JPanel filters = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 0, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        filters.add(search, c);
        c.weightx = 0;
        for (JComponent comp : List.of(grade, casterType, author, new JLabel("с"), from, new JLabel("по"), to, onlyIssues, reset)) {
            filters.add(comp, c);
        }

        DocumentListener later = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { debounce.restart(); }
            @Override public void removeUpdate(DocumentEvent e) { debounce.restart(); }
            @Override public void changedUpdate(DocumentEvent e) { debounce.restart(); }
        };
        search.getDocument().addDocumentListener(later);
        from.getDocument().addDocumentListener(later);
        to.getDocument().addDocumentListener(later);
        for (JComboBox<String> cb : List.of(grade, casterType, author)) cb.addActionListener(e -> { if (!loading) refresh(); });
        onlyIssues.addActionListener(e -> refresh());

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.add(head, BorderLayout.NORTH);
        p.add(filters, BorderLayout.CENTER);
        return p;
    }

    private JComponent tablePane() {
        table.setRowSorter(sorter);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.DESCENDING)));
        sorter.addRowSorterListener(e -> updateFooter());
        table.setRowHeight(26);
        table.setAutoCreateRowSorter(false);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) updateFooter(); });
        int[] w = {48, 120, 300, 90, 80, 80, 100, 70, 36, 60, 60, 80, 50, 110};
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        Renderer r = new Renderer();
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setCellRenderer(r);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) openSelected();
            }

            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
        });
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
        table.getActionMap().put("open", action(this::openSelected));
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        table.getActionMap().put("delete", action(this::deleteSelected));
        return new JScrollPane(table);
    }

    private static AbstractAction action(Runnable r) {
        return new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { r.run(); }
        };
    }

    private void popup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int row = table.rowAtPoint(e.getPoint());
        if (row >= 0 && !table.isRowSelected(row)) table.setRowSelectionInterval(row, row);
        JPopupMenu m = new JPopupMenu();
        JMenuItem open = new JMenuItem("Открыть в «Расчёте»");
        open.addActionListener(ev -> openSelected());
        JMenuItem exp = new JMenuItem("Экспорт выделенных…");
        exp.addActionListener(ev -> exportFile());
        JMenuItem del = new JMenuItem("Удалить");
        del.addActionListener(ev -> deleteSelected());
        m.add(open);
        m.add(exp);
        m.addSeparator();
        m.add(del);
        m.show(table, e.getX(), e.getY());
    }

    // ------------------------------------------------------------------ данные

    /** Перечитывает журнал с текущими фильтрами. */
    public void refresh() {
        try {
            JournalService.Filter f = filter();
            List<JournalRow> rows = service.find(f);
            total = service.find(JournalService.Filter.ALL).size();
            model.set(rows);
            updateFooter();
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    /** Обновляет списки марок и авторов в фильтрах. */
    public void reloadLists() {
        loading = true;
        try {
            Object g = grade.getSelectedItem(), a = author.getSelectedItem();
            grade.removeAllItems();
            grade.addItem(ALL_GRADES);
            for (String s : service.grades()) grade.addItem(s);
            author.removeAllItems();
            author.addItem(ALL_AUTHORS);
            for (String s : service.authors()) author.addItem(s);
            grade.setSelectedItem(g == null ? ALL_GRADES : g);
            author.setSelectedItem(a == null ? ALL_AUTHORS : a);
        } finally {
            loading = false;
        }
    }

    private JournalService.Filter filter() {
        LocalDate d1 = date(from), d2 = date(to);
        return new JournalService.Filter(search.getText(),
                ALL_GRADES.equals(grade.getSelectedItem()) ? null : (String) grade.getSelectedItem(),
                ALL_TYPES.equals(casterType.getSelectedItem()) ? null : (String) casterType.getSelectedItem(),
                ALL_AUTHORS.equals(author.getSelectedItem()) ? null : (String) author.getSelectedItem(),
                d1, d2, onlyIssues.isSelected());
    }

    private static LocalDate date(JTextField f) {
        String t = f.getText().trim();
        f.putClientProperty("JComponent.outline", null);
        if (t.isEmpty()) return null;
        try {
            return LocalDate.parse(t, DATE);
        } catch (DateTimeParseException e) {
            f.putClientProperty("JComponent.outline", "error");
            f.setToolTipText("E-002: дата в формате дд.мм.гггг, например 01.11.2026");
            return null;
        }
    }

    private void resetFilters() {
        loading = true;
        search.setText("");
        grade.setSelectedIndex(0);
        casterType.setSelectedIndex(0);
        author.setSelectedIndex(0);
        from.setText("");
        to.setText("");
        onlyIssues.setSelected(false);
        loading = false;
        refresh();
    }

    private void updateFooter() {
        List<JournalRow> sel = selected();
        double water = 0;
        int n = 0;
        for (int i = 0; i < table.getRowCount(); i++) {
            JournalRow r = model.row(table.convertRowIndexToModel(i));
            if (r.waterFlow() > 0) {
                water += r.waterFlow();
                n++;
            }
        }
        String sort = "";
        List<? extends RowSorter.SortKey> keys = sorter.getSortKeys();
        if (!keys.isEmpty()) {
            RowSorter.SortKey k = keys.get(0);
            sort = " · сортировка: " + Model.COLS[k.getColumn()].toLowerCase() + (k.getSortOrder() == SortOrder.ASCENDING ? " ↑" : " ↓")
                    + " (щёлкните заголовок столбца)";
        }
        footer.setText("Показано " + table.getRowCount() + " из " + total + " · выделено " + sel.size()
                + (n > 0 ? " · средний расход воды в ЗВО " + Fmt.num(water / n, 1) + " м³/ч" : "") + sort);
    }

    private List<JournalRow> selected() {
        List<JournalRow> out = new ArrayList<>();
        for (int i : table.getSelectedRows()) out.add(model.row(table.convertRowIndexToModel(i)));
        return out;
    }

    private List<JournalRow> shown() {
        List<JournalRow> out = new ArrayList<>();
        for (int i = 0; i < table.getRowCount(); i++) out.add(model.row(table.convertRowIndexToModel(i)));
        return out;
    }

    // ------------------------------------------------------------------ действия

    private void openSelected() {
        List<JournalRow> sel = selected();
        if (sel.isEmpty()) {
            status.accept("Выделите строку журнала");
            return;
        }
        JournalRow r = sel.get(0);
        try {
            openInCalc.accept(service.open(r.id()), r.id());
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void deleteSelected() {
        List<JournalRow> sel = selected();
        if (sel.isEmpty()) {
            status.accept("Выделите записи для удаления");
            return;
        }
        String what = sel.size() == 1 ? "запись № " + sel.get(0).id() + " «" + sel.get(0).title() + "»" : sel.size() + " записей";
        int ok = JOptionPane.showConfirmDialog(this, "Удалить " + what + "?\nРезультаты и замечания будут удалены вместе с записью.",
                "Удаление", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        try {
            int n = service.delete(sel, user.get());
            status.accept("Удалено записей: " + n);
            reloadLists();
            refresh();
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    /** Генерация N расчётов с выбранным зерном. */
    public void generate() {
        JSpinner count = new JSpinner(new SpinnerNumberModel(100, 1, JournalService.MAX_GENERATE, 10));
        JSpinner seed = new JSpinner(new SpinnerNumberModel((int) (System.currentTimeMillis() % 100000), 0, Integer.MAX_VALUE, 1));
        ((JSpinner.DefaultEditor) seed.getEditor()).getTextField().setColumns(8);
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(4, 0, 4, 10);
        p.add(new JLabel("Сколько расчётов"), c);
        c.gridx = 1;
        p.add(count, c);
        c.gridx = 0;
        c.gridy = 1;
        p.add(new JLabel("Зерно генератора"), c);
        c.gridx = 1;
        p.add(seed, c);
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        p.add(Ui.muted("<html>Одно и то же зерно даёт одни и те же данные.<br>Сечения, марки, агрегаты — типовые; скорость подбирается<br>"
                + "по табл. 8.1–8.3, у части расчётов — выше рекомендованной.</html>"), c);
        if (JOptionPane.showConfirmDialog(this, p, "Генерация расчётов", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
                != JOptionPane.OK_OPTION) return;
        int n = (Integer) count.getValue();
        long s = ((Integer) seed.getValue()).longValue();
        new SwingWorker<Integer, Integer>() {
            @Override
            protected Integer doInBackground() {
                return service.generate(n, s, user.get(), this::publish);
            }

            @Override
            protected void process(List<Integer> chunks) {
                status.accept("Генерация: " + chunks.get(chunks.size() - 1) + " из " + n + "…");
            }

            @Override
            protected void done() {
                try {
                    int saved = get();
                    status.accept("Сгенерировано и сохранено: " + saved + " (зерно " + s + ")");
                    reloadLists();
                    refresh();
                } catch (Exception e) {
                    ErrorDialog.show(JournalPanel.this, e.getCause() != null ? e.getCause() : e);
                }
            }
        }.execute();
    }

    /** Импорт файла CSV, XLSX или JSON. */
    public void importFile() {
        Path file = FileDialogs.open(this, "Импорт расчётов", "csv", "xlsx", "json");
        if (file == null) return;
        status.accept("Импорт " + file.getFileName() + "…");
        new SwingWorker<JournalService.ImportReport, Void>() {
            @Override
            protected JournalService.ImportReport doInBackground() {
                return service.importFile(file, user.get());
            }

            @Override
            protected void done() {
                try {
                    JournalService.ImportReport rep = get();
                    status.accept("Импорт: сохранено " + rep.imported() + " из " + rep.total());
                    reloadLists();
                    refresh();
                    showImportReport(file, rep);
                } catch (Exception e) {
                    status.accept("Импорт не выполнен");
                    ErrorDialog.show(JournalPanel.this, e.getCause() != null ? e.getCause() : e);
                }
            }
        }.execute();
    }

    private void showImportReport(Path file, JournalService.ImportReport rep) {
        String head = "Файл: " + file.getFileName() + "\nЗаписей в файле: " + rep.total() + "\nСохранено в журнал: " + rep.imported()
                + "\nС ошибками (пропущены): " + rep.errors().size();
        if (rep.errors().isEmpty()) {
            JOptionPane.showMessageDialog(this, head, "Импорт завершён", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JTextArea area = new JTextArea(head + "\n\n" + String.join("\n", rep.errors()));
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setCaretPosition(0);
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(620, 320));
        JOptionPane.showMessageDialog(this, sp, "Импорт завершён с ошибками", JOptionPane.WARNING_MESSAGE);
    }

    /** Экспорт выделенных записей (если выделено больше одной) или всех показанных. */
    public void exportFile() {
        List<JournalRow> sel = selected();
        List<JournalRow> rows = sel.size() > 1 ? sel : shown();
        if (rows.isEmpty()) {
            status.accept("Нечего выгружать: журнал пуст или скрыт фильтрами");
            return;
        }
        String name = "журнал_" + LocalDate.now() + ".xlsx";
        Path file = FileDialogs.save(this, "Экспорт журнала (" + rows.size() + " записей)", name, "xlsx", "csv", "json", "pdf");
        if (file == null) return;
        status.accept("Экспорт…");
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                return service.exportFile(rows, file);
            }

            @Override
            protected void done() {
                try {
                    int n = get();
                    status.accept("Выгружено " + n + " записей в " + file.getFileName());
                    FileDialogs.offerOpen(JournalPanel.this, file);
                } catch (Exception e) {
                    status.accept("Экспорт не выполнен");
                    ErrorDialog.show(JournalPanel.this, e.getCause() != null ? e.getCause() : e);
                }
            }
        }.execute();
    }

    /** Сохраняет шаблон импорта. */
    public void saveTemplate() {
        Path file = FileDialogs.save(this, "Шаблон импорта", "шаблон_импорта_MetCalc.xlsx", "xlsx", "csv", "json");
        if (file == null) return;
        try {
            service.writeTemplate(file);
            status.accept("Шаблон сохранён: " + file.getFileName());
            FileDialogs.offerOpen(this, file);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    // ------------------------------------------------------------------ модель и отрисовка

    /** Модель таблицы: числа отдаются числами, чтобы сортировка была числовой. */
    private static final class Model extends AbstractTableModel {
        static final String[] COLS = {"№", "Дата", "Расчёт", "Автор", "Ввод", "Марка", "Сечение, м", "v, м/мин", "n",
                "Lл, м", "R, м", "Gв, м³/ч", "nф", "Статус"};
        private List<JournalRow> rows = List.of();

        void set(List<JournalRow> r) {
            rows = r;
            fireTableDataChanged();
        }

        JournalRow row(int i) { return rows.get(i); }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }

        @Override
        public Class<?> getColumnClass(int c) {
            return switch (c) {
                case 0 -> Long.class;
                case 7, 9, 10, 11 -> Double.class;
                case 8, 12 -> Integer.class;
                case 13 -> CheckLevel.class;
                default -> String.class;
            };
        }

        @Override
        public Object getValueAt(int r, int c) {
            JournalRow j = rows.get(r);
            return switch (c) {
                case 0 -> j.id();
                case 1 -> j.createdAt();
                case 2 -> j.title();
                case 3 -> j.author() == null ? "" : j.author();
                case 4 -> j.mode().toString();
                case 5 -> j.grade();
                case 6 -> Fmt.num(j.width(), 2) + " × " + Fmt.num(j.thickness(), 2);
                case 7 -> j.speed();
                case 8 -> j.strands();
                case 9 -> j.liquidDepth();
                case 10 -> j.radius();
                case 11 -> j.waterFlow();
                case 12 -> j.nozzles();
                default -> j.status();
            };
        }
    }

    private static final class Renderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            Object shown = v;
            if (v instanceof Double d) {
                shown = col == 10 && d <= 0 ? "—" : Fmt.num(d, col == 7 ? 2 : 1);
            } else if (col == 1 && v instanceof String s) {
                shown = PdfReports.date(s);
            } else if (v instanceof CheckLevel l) {
                shown = l.toString();
            }
            super.getTableCellRendererComponent(t, shown, sel, false, row, col);
            setIcon(v instanceof CheckLevel l ? Ui.dot(Ui.color(l)) : null);
            setHorizontalAlignment(v instanceof Number ? RIGHT : LEFT);
            if (!sel) setForeground(col == 13 && v == CheckLevel.ERROR ? Ui.BAD : t.getForeground());
            setToolTipText(col == 2 ? String.valueOf(v) : null);
            return this;
        }
    }

    /**
     * Для снимков экрана: поставить текст поиска и выделить две строки.
     *
     * @param text текст поиска
     */
    public void demo(String text) {
        search.setText(text);
        refresh();
        if (table.getRowCount() > 2) table.setRowSelectionInterval(1, 2);
    }
}
