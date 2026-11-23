package ru.spmi.metcalc.ui.showcase;

import ru.spmi.metcalc.model.Equipment;
import ru.spmi.metcalc.repository.EquipmentRepository;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.Ui;

import java.awt.AlphaComposite;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Вкладка «Витрина оборудования»: каталог из базы, карточка с описанием и параметрами, подстановка в расчёт. */
public class ShowcasePanel extends JPanel {
    private static final String ALL = "Все категории";

    private final EquipmentRepository repo;
    private final Function<Equipment, String> useInCalc;
    private final JComboBox<String> category = new JComboBox<>();
    private final JTextField search = new JTextField(18);
    private final DefaultListModel<Equipment> listModel = new DefaultListModel<>();
    private final JList<Equipment> list = new JList<>(listModel);
    private final JLabel detCategory = Ui.muted(" ");
    private final JLabel detTitle = Ui.label(" ", "h2");
    private final JLabel detDesc = new JLabel();
    private final Pict big = new Pict(true);
    private final DefaultTableModel spec = new DefaultTableModel(new Object[]{"Параметр", "Значение"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JButton use = Ui.primary("Использовать в расчёте");
    private List<Equipment> all = List.of();

    /**
     * @param repo      хранилище витрины
     * @param useInCalc подставить оборудование в расчёт; возвращает описание подстановки или null
     */
    public ShowcasePanel(EquipmentRepository repo, Function<Equipment, String> useInCalc) {
        super(new BorderLayout());
        this.repo = repo;
        this.useInCalc = useInCalc;
        setBorder(new EmptyBorder(10, 14, 10, 14));
        JPanel head = new JPanel(new BorderLayout());
        head.add(Ui.label("Витрина оборудования", "h3"), BorderLayout.WEST);
        search.putClientProperty("JTextField.placeholderText", "Поиск по каталогу…");
        search.putClientProperty("JTextField.showClearButton", true);
        head.add(Ui.flow(new JLabel("Категория:"), category, search), BorderLayout.EAST);
        head.setBorder(new EmptyBorder(0, 0, 10, 0));
        add(head, BorderLayout.NORTH);

        list.setCellRenderer((l, it, i, sel, foc) -> card(l, it, sel));
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showDetails(list.getSelectedValue()); });
        JScrollPane lsp = new JScrollPane(list);
        lsp.setPreferredSize(new Dimension(400, 100));

        JPanel det = new JPanel(new BorderLayout(0, 12));
        det.setBorder(new EmptyBorder(4, 20, 4, 4));
        JPanel title = new JPanel(new BorderLayout());
        title.add(detCategory, BorderLayout.NORTH);
        title.add(detTitle, BorderLayout.CENTER);
        det.add(title, BorderLayout.NORTH);
        JPanel mid = new JPanel(new GridLayout(1, 2, 18, 0));
        big.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
        mid.add(big);
        JPanel info = new JPanel(new BorderLayout(0, 10));
        info.add(detDesc, BorderLayout.NORTH);
        JTable st = new JTable(spec);
        st.setRowHeight(26);
        st.getColumnModel().getColumn(0).setPreferredWidth(220);
        st.getColumnModel().getColumn(1).setPreferredWidth(260);
        info.add(new JScrollPane(st), BorderLayout.CENTER);
        use.addActionListener(e -> {
            Equipment eq = list.getSelectedValue();
            if (eq != null) useInCalc.apply(eq);
        });
        info.add(Ui.flow(use), BorderLayout.SOUTH);
        mid.add(info);
        det.add(mid, BorderLayout.CENTER);

        JSplitPane sp = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, lsp, det);
        sp.setBorder(null);
        sp.setDividerLocation(400);
        add(sp, BorderLayout.CENTER);

        category.addActionListener(e -> filter());
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filter(); }
            @Override public void removeUpdate(DocumentEvent e) { filter(); }
            @Override public void changedUpdate(DocumentEvent e) { filter(); }
        });
        reload();
    }

    /** Перечитывает каталог из базы. */
    public void reload() {
        try {
            all = repo.findAll();
            category.removeAllItems();
            category.addItem(ALL + " (" + all.size() + ")");
            for (String c : repo.categories()) category.addItem(c);
            filter();
            if (!listModel.isEmpty()) list.setSelectedIndex(Math.min(1, listModel.size() - 1));
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void filter() {
        Object cat = category.getSelectedItem();
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        Equipment keep = list.getSelectedValue();
        listModel.clear();
        for (Equipment e : all) {
            if (cat != null && !cat.toString().startsWith(ALL) && !cat.equals(e.category())) continue;
            String text = (e.name() + " " + e.subtitle() + " " + e.description()).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !text.contains(q)) continue;
            listModel.addElement(e);
        }
        if (keep != null && listModel.contains(keep)) list.setSelectedValue(keep, true);
        else if (!listModel.isEmpty()) list.setSelectedIndex(0);
        else showDetails(null);
    }

    private void showDetails(Equipment e) {
        spec.setRowCount(0);
        if (e == null) {
            detCategory.setText(" ");
            detTitle.setText("Ничего не найдено");
            detDesc.setText("");
            big.kind = null;
            big.repaint();
            use.setEnabled(false);
            return;
        }
        detCategory.setText(e.category());
        detTitle.setText(e.name());
        detDesc.setText("<html><div style='width:330px'>" + (e.subtitle() == null ? "" : "<b>" + e.subtitle() + "</b><br><br>")
                + (e.description() == null ? "" : e.description()) + "</div></html>");
        for (String[] p : e.params()) spec.addRow(new Object[]{p[0], p[1]});
        big.kind = e.picture();
        big.repaint();
        use.setEnabled(e.picture() != null);
        use.setToolTipText(useHint(e.picture()));
    }

    private static String useHint(String pic) {
        if (pic == null) return null;
        return switch (pic) {
            case "CONVERTER", "EAF" -> "Подставить садку и цикл плавки";
            case "LADLE" -> "Подставить вместимость ковша как садку";
            case "MOULD" -> "Выбрать этот тип кристаллизатора";
            case "NOZZLE_FLAT", "NOZZLE_ROUND" -> "Выбрать этот тип форсунок";
            default -> "Задать этот тип МНЛЗ";
        };
    }

    private static Component card(JList<? extends Equipment> l, Equipment it, boolean sel) {
        JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setBorder(new EmptyBorder(8, 10, 8, 10));
        p.setBackground(sel ? UIManager.getColor("List.selectionBackground") : l.getBackground());
        Pict ic = new Pict(false);
        ic.kind = it.picture();
        ic.setPreferredSize(new Dimension(46, 46));
        p.add(ic, BorderLayout.WEST);
        JPanel t = new JPanel(new GridLayout(3, 1));
        t.setOpaque(false);
        Color fg = sel ? UIManager.getColor("List.selectionForeground") : UIManager.getColor("Label.foreground");
        Color muted = sel ? fg : UIManager.getColor("Label.disabledForeground");
        JLabel c = Ui.label(it.category().toUpperCase(Locale.ROOT), "mini");
        c.setForeground(muted);
        JLabel n = new JLabel(it.name());
        n.setFont(n.getFont().deriveFont(Font.BOLD));
        n.setForeground(fg);
        JLabel s = Ui.label(it.subtitle() == null ? "" : it.subtitle(), "small");
        s.setForeground(muted);
        t.add(c);
        t.add(n);
        t.add(s);
        p.add(t, BorderLayout.CENTER);
        return p;
    }

    /** Пиктограммы оборудования, нарисованные Java2D по коду из базы. */
    static final class Pict extends JComponent {
        private final boolean large;
        String kind;

        Pict(boolean large) {
            this.large = large;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (large) {
                g.setColor(UIManager.getColor("Table.background"));
                g.fillRect(0, 0, w, h);
            } else {
                g.setColor(new Color(0x3B82F6));
                g.setComposite(AlphaComposite.SrcOver.derive(0.12f));
                g.fillRoundRect(0, 0, w, h, 12, 12);
                g.setComposite(AlphaComposite.SrcOver);
            }
            if (kind == null) {
                g.dispose();
                return;
            }
            double s = Math.min(w, h) * (large ? 0.8 : 1);
            g.translate((w - s) / 2, (h - s) / 2);
            g.scale(s / 100.0, s / 100.0);
            Color steel = new Color(0x3B82F6), copper = new Color(0xC7793B), red = new Color(0xEF4444), dark = UIManager.getColor("Label.foreground");
            g.setStroke(new BasicStroke(large ? 3f : 6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (kind) {
                case "VERTICAL" -> {
                    g.setColor(copper);
                    g.draw(new Line2D.Double(50, 14, 50, 30));
                    g.setColor(steel);
                    g.draw(new Line2D.Double(50, 30, 50, 86));
                    if (large) rollers(g, dark, true);
                }
                case "RADIAL", "CURVED" -> {
                    g.setColor(copper);
                    g.draw(new Arc2D.Double(22, -40, 116, 116, 180, 12, Arc2D.OPEN));
                    g.setColor(steel);
                    g.draw(new Arc2D.Double(22, -40, 116, 116, 192, 78, Arc2D.OPEN));
                    g.setColor(new Color(0x9CA3AF));
                    g.draw(new Line2D.Double(80, 76, 96, 76));
                    if (large) rollers(g, dark, false);
                }
                case "MOULD" -> {
                    g.setColor(copper);
                    g.draw(new Rectangle2D.Double(30, 22, 40, 56));
                    g.setColor(red);
                    g.fill(new Rectangle2D.Double(40, 26, 20, 44));
                }
                case "NOZZLE_FLAT", "NOZZLE_ROUND" -> {
                    g.setColor(dark);
                    g.fill(new Rectangle2D.Double(44, 14, 12, 22));
                    g.setColor(steel);
                    g.setComposite(AlphaComposite.SrcOver.derive(0.6f));
                    int spread = "NOZZLE_FLAT".equals(kind) ? 34 : 18;
                    g.fill(new Polygon(new int[]{50, 50 - spread, 50 + spread}, new int[]{36, 84, 84}, 3));
                    g.setComposite(AlphaComposite.SrcOver);
                }
                case "CONVERTER", "EAF" -> {
                    g.setColor(dark);
                    if ("EAF".equals(kind)) {
                        g.draw(new Rectangle2D.Double(24, 34, 52, 48));
                        for (int x : new int[]{38, 50, 62}) g.draw(new Line2D.Double(x, 12, x, 40));
                    } else {
                        g.draw(new Path2D.Double(new Polygon(new int[]{30, 70, 78, 70, 30, 22}, new int[]{20, 20, 50, 82, 82, 50}, 6)));
                    }
                    g.setColor(red);
                    g.fill(new Ellipse2D.Double(34, 58, 32, 16));
                }
                default -> {
                    g.setColor(dark);
                    g.draw(new Path2D.Double(new Polygon(new int[]{24, 76, 68, 32}, new int[]{24, 24, 80, 80}, 4)));
                    g.setColor(red);
                    g.fill(new Rectangle2D.Double(33, 40, 34, 34));
                }
            }
            g.dispose();
        }

        private static void rollers(Graphics2D g, Color c, boolean vertical) {
            g.setColor(c);
            for (int i = 0; i <= 10; i++) {
                if (vertical) {
                    double y = 34 + i * 5;
                    g.fill(new Ellipse2D.Double(44, y - 1, 2.2, 2.2));
                    g.fill(new Ellipse2D.Double(54, y - 1, 2.2, 2.2));
                } else {
                    double a = Math.toRadians(196 + i * 6.5);
                    for (double r : new double[]{53, 63}) g.fill(new Ellipse2D.Double(80 + r * Math.cos(a) - 1.1, 18 - r * Math.sin(a) - 1.1, 2.2, 2.2));
                }
            }
        }
    }
}
