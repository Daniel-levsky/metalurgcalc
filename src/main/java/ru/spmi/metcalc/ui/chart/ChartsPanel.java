package ru.spmi.metcalc.ui.chart;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.report.Charts;
import ru.spmi.metcalc.report.PdfReports;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.FileDialogs;
import ru.spmi.metcalc.ui.Ui;

import javax.imageio.ImageIO;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Вкладка «Графики»: графики по текущему расчёту и по журналу (JFreeChart), экспорт PNG и PDF. */
public class ChartsPanel extends JPanel {
    private final Supplier<List<JournalRow>> journal;
    private final Consumer<String> status;
    private final JList<Charts.Kind> kinds = new JList<>(Charts.Kind.values());
    private final ChartPanel holder = new ChartPanel(null);
    private CalculationResult result;

    /**
     * @param journal строки журнала для графиков по журналу
     * @param status  сообщения в строку окна
     */
    public ChartsPanel(Supplier<List<JournalRow>> journal, Consumer<String> status) {
        super(new BorderLayout());
        this.journal = journal;
        this.status = status;
        JPanel opts = new JPanel();
        opts.setLayout(new BoxLayout(opts, BoxLayout.Y_AXIS));
        opts.setBorder(new EmptyBorder(14, 14, 14, 14));
        opts.add(Ui.label("График", "h4"));
        opts.add(Box.createVerticalStrut(6));
        kinds.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        kinds.setSelectedIndex(0);
        kinds.setVisibleRowCount(Charts.Kind.values().length);
        kinds.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) rebuild(); });
        kinds.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                super.getListCellRendererComponent(l, v, i, s, f);
                setBorder(new EmptyBorder(5, 6, 5, 6));
                return this;
            }
        });
        opts.add(kinds);
        opts.add(Box.createVerticalStrut(18));
        JButton png = new JButton("Экспорт PNG");
        png.addActionListener(e -> export(false));
        JButton pdf = new JButton("Экспорт PDF");
        pdf.addActionListener(e -> export(true));
        opts.add(png);
        opts.add(Box.createVerticalStrut(6));
        opts.add(pdf);
        opts.add(Box.createVerticalStrut(18));
        opts.add(Ui.muted("<html>Колёсико мыши и рамка —<br>масштаб; правая кнопка —<br>меню графика.</html>"));
        opts.add(Box.createVerticalGlue());
        for (Component c : opts.getComponents()) ((JComponent) c).setAlignmentX(0);
        opts.setPreferredSize(new Dimension(290, 100));
        add(opts, BorderLayout.WEST);
        holder.setBorder(new EmptyBorder(10, 10, 10, 14));
        holder.setMouseWheelEnabled(true);
        add(holder, BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override public void componentShown(ComponentEvent e) { rebuild(); }
        });
    }

    /** @param r новый результат расчёта */
    public void setResult(CalculationResult r) {
        this.result = r;
        if (isShowing()) rebuild();
    }

    /**
     * Для снимков экрана.
     *
     * @param k вид графика
     */
    public void select(Charts.Kind k) {
        kinds.setSelectedValue(k, true);
        rebuild();
    }

    private Charts.Style style() {
        return new Charts.Style(UIManager.getColor("Table.background"), UIManager.getColor("Label.foreground"),
                UIManager.getColor("Component.borderColor"), UIManager.getFont("defaultFont"));
    }

    private JFreeChart build(Charts.Style st) {
        Charts.Kind k = kinds.getSelectedValue();
        if (k == null || (result == null && !k.usesJournal())) return null;
        return Charts.create(k, result, k.usesJournal() ? journal.get() : List.of(), st);
    }

    /** Перестраивает выбранный график. */
    public void rebuild() {
        try {
            JFreeChart ch = build(style());
            holder.setChart(ch);
            holder.setBackground(UIManager.getColor("Table.background"));
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void export(boolean pdf) {
        JFreeChart ch = build(Charts.Style.light());
        if (ch == null) {
            status.accept("Сначала выполните расчёт (F5)");
            return;
        }
        Charts.Kind k = kinds.getSelectedValue();
        String name = "график_" + k.name().toLowerCase() + (pdf ? ".pdf" : ".png");
        Path file = FileDialogs.save(this, "Экспорт графика", name, pdf ? "pdf" : "png");
        if (file == null) return;
        try {
            var img = Charts.image(ch, 1200, 720, 2);
            if (pdf) PdfReports.image(k.toString(), img, file);
            else ImageIO.write(img, "png", file.toFile());
            status.accept("График сохранён: " + file.getFileName());
            FileDialogs.offerOpen(this, file);
        } catch (Exception e) {
            ErrorDialog.show(this, new ru.spmi.metcalc.exception.AppException(ru.spmi.metcalc.model.ErrorCode.E053, file + ": " + e.getMessage(), e));
        }
    }
}
