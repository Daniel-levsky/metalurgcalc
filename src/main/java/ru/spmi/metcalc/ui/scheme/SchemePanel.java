package ru.spmi.metcalc.ui.scheme;

import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.report.PdfReports;
import ru.spmi.metcalc.report.SchemeRenderer;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.FileDialogs;
import ru.spmi.metcalc.ui.Ui;

import javax.imageio.ImageIO;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Вкладка «Схемы»: три вида схемы по последнему расчёту, экспорт PNG и PDF. */
public class SchemePanel extends JPanel {
    private final Consumer<String> status;
    private final JRadioButton general = new JRadioButton(SchemeRenderer.View.GENERAL.toString(), true);
    private final JRadioButton zones = new JRadioButton(SchemeRenderer.View.ZONES.toString());
    private final JRadioButton nozzles = new JRadioButton(SchemeRenderer.View.NOZZLES.toString());
    private final JCheckBox dims = new JCheckBox("Размеры и подписи", true);
    private final JCheckBox rolls = new JCheckBox("Ролики", true);
    private final JCheckBox liquid = new JCheckBox("Жидкую фазу", true);
    private final Canvas canvas = new Canvas();
    private CalculationResult result;

    /** @param status сообщения в строку окна */
    public SchemePanel(Consumer<String> status) {
        super(new BorderLayout());
        this.status = status;
        JPanel opts = new JPanel();
        opts.setLayout(new BoxLayout(opts, BoxLayout.Y_AXIS));
        opts.setBorder(new EmptyBorder(14, 14, 14, 14));
        opts.add(Ui.label("Схема", "h4"));
        Ui.group(general, zones, nozzles);
        for (JRadioButton b : new JRadioButton[]{general, zones, nozzles}) {
            b.addActionListener(e -> canvas.repaint());
            opts.add(b);
        }
        opts.add(Box.createVerticalStrut(14));
        opts.add(Ui.label("Показать", "h4"));
        for (JCheckBox c : new JCheckBox[]{dims, rolls, liquid}) {
            c.addActionListener(e -> canvas.repaint());
            opts.add(c);
        }
        opts.add(Box.createVerticalStrut(18));
        JButton png = new JButton("Экспорт PNG");
        png.addActionListener(e -> export(false));
        JButton pdf = new JButton("Экспорт PDF");
        pdf.addActionListener(e -> export(true));
        opts.add(png);
        opts.add(Box.createVerticalStrut(6));
        opts.add(pdf);
        opts.add(Box.createVerticalStrut(18));
        opts.add(Ui.muted("<html>Схема строится по<br>последнему расчёту<br>на вкладке «Расчёт».</html>"));
        opts.add(Box.createVerticalGlue());
        for (Component c : opts.getComponents()) ((JComponent) c).setAlignmentX(0);
        opts.setPreferredSize(new Dimension(230, 100));
        add(opts, BorderLayout.WEST);
        add(canvas, BorderLayout.CENTER);
    }

    /** @param r новый результат расчёта */
    public void setResult(CalculationResult r) {
        this.result = r;
        canvas.repaint();
    }

    /**
     * Для снимков экрана.
     *
     * @param view вид
     */
    public void select(SchemeRenderer.View view) {
        (view == SchemeRenderer.View.GENERAL ? general : view == SchemeRenderer.View.ZONES ? zones : nozzles).setSelected(true);
        canvas.repaint();
    }

    private SchemeRenderer.View view() {
        return general.isSelected() ? SchemeRenderer.View.GENERAL : zones.isSelected() ? SchemeRenderer.View.ZONES : SchemeRenderer.View.NOZZLES;
    }

    private void export(boolean pdf) {
        if (result == null) {
            status.accept("Сначала выполните расчёт (F5)");
            return;
        }
        String name = "схема_" + view().toString().replace(' ', '_') + (pdf ? ".pdf" : ".png");
        Path file = FileDialogs.save(this, "Экспорт схемы", name, pdf ? "pdf" : "png");
        if (file == null) return;
        try {
            var img = SchemeRenderer.image(result, view(), 1400, 880, 2);
            if (pdf) PdfReports.image(view() + " — " + result.input().getTitle(), img, file);
            else ImageIO.write(img, "png", file.toFile());
            status.accept("Схема сохранена: " + file.getFileName());
            FileDialogs.offerOpen(this, file);
        } catch (Exception e) {
            ErrorDialog.show(this, new ru.spmi.metcalc.exception.AppException(ru.spmi.metcalc.model.ErrorCode.E053, file + ": " + e.getMessage(), e));
        }
    }

    private final class Canvas extends JComponent {
        @Override
        protected void paintComponent(Graphics g) {
            SchemeRenderer.Palette p = new SchemeRenderer.Palette(UIManager.getColor("Table.background"),
                    UIManager.getColor("Label.foreground"), UIManager.getColor("Label.disabledForeground"),
                    UIManager.getColor("Component.borderColor"));
            if (result == null) {
                g.setColor(p.bg());
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(p.muted());
                g.drawString("Выполните расчёт — схема появится здесь", 30, 40);
                return;
            }
            SchemeRenderer.paint((Graphics2D) g, getWidth(), getHeight(), result, view(),
                    new SchemeRenderer.Options(dims.isSelected(), rolls.isSelected(), liquid.isSelected()), p, UIManager.getFont("defaultFont"));
            g.setColor(p.line());
            g.drawLine(0, 0, 0, getHeight());
        }
    }
}
