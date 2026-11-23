package ru.spmi.metcalc.ui.help;

import org.scilab.forge.jlatexmath.TeXConstants;
import org.scilab.forge.jlatexmath.TeXFormula;
import org.scilab.forge.jlatexmath.TeXIcon;
import ru.spmi.metcalc.model.SolutionStep;
import ru.spmi.metcalc.repository.ReferenceRepository;
import ru.spmi.metcalc.repository.TableData;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.FileDialogs;
import ru.spmi.metcalc.ui.Ui;
import ru.spmi.metcalc.util.Fmt;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Окно справки: дерево тем с поиском и статья с формулами (JLaTeXMath), таблицами и блок-схемой. */
public class HelpFrame extends JFrame {
    private static HelpFrame instance;

    private final ReferenceRepository refs;
    private final List<HelpContent.Article> articles = HelpContent.articles();
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode("Справка");
    private final DefaultTreeModel treeModel = new DefaultTreeModel(root);
    private final JTree tree = new JTree(treeModel);
    private final JTextField search = new JTextField();
    private final JPanel article = new JPanel();
    private final JScrollPane articleScroll = new JScrollPane(article);

    /**
     * Открывает справку на статье (одно окно на всю программу).
     *
     * @param refs  справочники (для таблиц)
     * @param title заголовок статьи или null
     */
    public static void open(ReferenceRepository refs, String title) {
        if (instance == null || !instance.isDisplayable()) instance = new HelpFrame(refs);
        instance.setVisible(true);
        instance.toFront();
        if (title != null) instance.show(title);
    }

    /** @param refs справочники */
    public HelpFrame(ReferenceRepository refs) {
        super("Справка — Калькулятор металлурга");
        this.refs = refs;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImages(ru.spmi.metcalc.ui.Theme.icons());
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setRowHeight(26);
        tree.addTreeSelectionListener(e -> {
            if (tree.getLastSelectedPathComponent() instanceof DefaultMutableTreeNode n && n.getUserObject() instanceof Item it) {
                render(it.article());
            }
        });
        search.putClientProperty("JTextField.placeholderText", "Поиск по справке…");
        search.putClientProperty("JTextField.showClearButton", true);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { fillTree(); }
            @Override public void removeUpdate(DocumentEvent e) { fillTree(); }
            @Override public void changedUpdate(DocumentEvent e) { fillTree(); }
        });
        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.setBorder(new EmptyBorder(10, 10, 10, 6));
        left.add(search, BorderLayout.NORTH);
        JScrollPane treeScroll = new JScrollPane(tree);
        treeScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        left.add(treeScroll, BorderLayout.CENTER);
        left.setPreferredSize(new Dimension(340, 100));

        article.setLayout(new BoxLayout(article, BoxLayout.Y_AXIS));
        article.setBorder(new EmptyBorder(16, 26, 16, 26));
        articleScroll.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, UIManager.getColor("Component.borderColor")));
        articleScroll.getVerticalScrollBar().setUnitIncrement(16);
        JSplitPane sp = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, articleScroll);
        sp.setBorder(null);
        sp.setDividerLocation(340);
        setContentPane(sp);
        setSize(1240, 820);
        setLocationRelativeTo(null);
        fillTree();
        show(articles.get(0).title());
    }

    private record Item(HelpContent.Article article) {
        @Override public String toString() { return article.title(); }
    }

    private void fillTree() {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        root.removeAllChildren();
        Map<String, DefaultMutableTreeNode> groups = new LinkedHashMap<>();
        for (HelpContent.Article a : articles) {
            if (!q.isEmpty() && !a.plain().toLowerCase(Locale.ROOT).contains(q)) continue;
            groups.computeIfAbsent(a.group(), g -> {
                DefaultMutableTreeNode n = new DefaultMutableTreeNode(g);
                root.add(n);
                return n;
            }).add(new DefaultMutableTreeNode(new Item(a)));
        }
        treeModel.reload();
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
    }

    /**
     * Показывает статью по заголовку.
     *
     * @param title заголовок
     */
    public void show(String title) {
        for (int i = 0; i < root.getChildCount(); i++) {
            DefaultMutableTreeNode g = (DefaultMutableTreeNode) root.getChildAt(i);
            for (int j = 0; j < g.getChildCount(); j++) {
                DefaultMutableTreeNode n = (DefaultMutableTreeNode) g.getChildAt(j);
                if (((Item) n.getUserObject()).article().title().equals(title)) {
                    TreePath p = new TreePath(n.getPath());
                    tree.setSelectionPath(p);
                    java.awt.Rectangle r = tree.getPathBounds(p);
                    if (r != null) tree.scrollRectToVisible(new java.awt.Rectangle(0, r.y, 1, r.height));
                    return;
                }
            }
        }
    }

    private void render(HelpContent.Article a) {
        article.removeAll();
        Color bg = UIManager.getColor("Table.background");
        article.setBackground(bg);
        article.add(Ui.muted(a.group() + "  ›  " + a.title()));
        article.add(Box.createVerticalStrut(4));
        article.add(Ui.label(a.title(), "h1"));
        article.add(Box.createVerticalStrut(10));
        for (HelpContent.Block b : a.blocks()) {
            JComponent c = switch (b) {
                case HelpContent.Text t -> text(t.html());
                case HelpContent.Heading h -> Ui.label(h.text(), "h4");
                case HelpContent.Formula f -> tex(f.tex(), 22);
                case HelpContent.Example e -> example(e.ref());
                case HelpContent.Note n -> note(n.html());
                case HelpContent.Table t -> table(t.head(), t.rows());
                case HelpContent.Special s -> special(s.what());
            };
            if (c == null) continue;
            c.setAlignmentX(0);
            article.add(c);
            article.add(Box.createVerticalStrut(10));
        }
        article.revalidate();
        article.repaint();
        SwingUtilities.invokeLater(() -> articleScroll.getVerticalScrollBar().setValue(0));
    }

    private static JLabel text(String html) {
        JLabel l = new JLabel("<html><div style='width:540px'>" + html + "</div></html>");
        l.setFont(l.getFont().deriveFont(l.getFont().getSize2D() + 1f));
        return l;
    }

    private static JComponent tex(String formula, float size) {
        try {
            TeXIcon ic = new TeXFormula(formula).createTeXIcon(TeXConstants.STYLE_DISPLAY, size);
            ic.setForeground(UIManager.getColor("Label.foreground"));
            JLabel l = new JLabel(ic);
            l.setBorder(new EmptyBorder(4, 24, 4, 0));
            return l;
        } catch (RuntimeException e) {
            return text("<code>" + formula + "</code>");
        }
    }

    private static JComponent example(String ref) {
        SolutionStep s = HelpContent.step(ref);
        if (s == null) return null;
        JLabel l = new JLabel("<html><div style='width:540px'><span style='color:gray'>Контрольный пример:</span> "
                + s.substitution() + " = <b>" + s.result() + "</b></div></html>");
        l.setBorder(new EmptyBorder(0, 24, 0, 0));
        return l;
    }

    private static JComponent note(String html) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0xFFF4D6));
        p.setBorder(new EmptyBorder(10, 14, 10, 14));
        JLabel l = new JLabel("<html><div style='width:500px'>" + html + "</div></html>");
        l.setForeground(Color.BLACK);
        p.add(l);
        p.setMaximumSize(new Dimension(760, p.getPreferredSize().height));
        return p;
    }

    private static JComponent table(String[] head, List<String[]> rows) {
        DefaultTableModel m = new DefaultTableModel(head, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (String[] r : rows) m.addRow(r);
        JTable t = new JTable(m);
        t.setRowHeight(24);
        if (head.length == 3 && head[0].equals("Код")) {
            t.getColumnModel().getColumn(0).setPreferredWidth(60);
            t.getColumnModel().getColumn(1).setPreferredWidth(300);
            t.getColumnModel().getColumn(2).setPreferredWidth(420);
        }
        JScrollPane sp = new JScrollPane(t);
        int h = Math.min(520, 30 + rows.size() * 24);
        sp.setPreferredSize(new Dimension(780, h));
        sp.setMaximumSize(new Dimension(780, h));
        return sp;
    }

    private JComponent special(String what) {
        if ("flowchart".equals(what)) {
            JPanel p = new JPanel(new BorderLayout(0, 8));
            p.setOpaque(false);
            JButton png = new JButton("Сохранить блок-схему в PNG");
            png.addActionListener(e -> {
                Path f = FileDialogs.save(this, "Блок-схема алгоритма", "блок-схема_MetCalc.png", "png");
                if (f == null) return;
                try {
                    ImageIO.write(Flowchart.image(2), "png", f.toFile());
                    FileDialogs.offerOpen(this, f);
                } catch (Exception ex) {
                    ErrorDialog.show(this, ex);
                }
            });
            p.add(Ui.flow(png), BorderLayout.NORTH);
            Flowchart fc = new Flowchart();
            p.add(fc, BorderLayout.CENTER);
            p.setMaximumSize(new Dimension(Flowchart.chartSize().width, Flowchart.chartSize().height + 50));
            return p;
        }
        if ("tables".equals(what)) {
            JPanel p = new JPanel();
            p.setOpaque(false);
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            String[][] spec = {
                    {"billet_speeds", "Таблица 8.1. Скорость разливки сортовых заготовок", "Сторона, мм", "v мин, м/мин", "v макс, м/мин"},
                    {"slab_speeds", "Таблица 8.2. Скорость разливки слябов (группа 1 — [C] < 0,6 %, группа 2 — высокоуглеродистые)",
                            "Группа", "Толщина, мм", "v мин, м/мин", "v макс, м/мин"},
                    {"ladle_limits", "Таблица 8.3. Допустимая продолжительность разливки из ковша", "Вместимость ковша, т", "τmax, мин"},
                    {"mould_coefficients", "Таблица 9.1. Коэффициенты кристаллизатора q = A·v^m", "№", "Код", "Тип МНЛЗ (№)", "Кристаллизатор", "A, кВт/м²", "m"}};
            for (String[] s : spec) {
                try {
                    TableData d = refs.table(s[0]);
                    JLabel h = Ui.label(s[1], "h4");
                    h.setAlignmentX(0);
                    p.add(h);
                    p.add(Box.createVerticalStrut(4));
                    String[] head = s[2] == null ? d.columns() : java.util.Arrays.copyOfRange(s, 2, s.length);
                    List<String[]> rows = new java.util.ArrayList<>();
                    for (Object[] r : d.rows()) {
                        String[] out = new String[s[2] == null ? r.length : head.length];
                        for (int i = 0; i < out.length; i++) out[i] = r[i] instanceof Number n ? Fmt.num(n.doubleValue(), n.doubleValue() == Math.rint(n.doubleValue()) ? 0 : 2) : String.valueOf(r[i]);
                        rows.add(out);
                    }
                    JComponent t = table(head, rows);
                    t.setAlignmentX(0);
                    p.add(t);
                    p.add(Box.createVerticalStrut(12));
                } catch (RuntimeException ex) {
                    p.add(text("Таблица недоступна: " + ex.getMessage()));
                }
            }
            return p;
        }
        return null;
    }

}
