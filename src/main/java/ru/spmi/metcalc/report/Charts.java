package ru.spmi.metcalc.report;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.annotations.XYPointerAnnotation;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.block.BlockBorder;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.title.TextTitle;
import org.jfree.chart.ui.RectangleAnchor;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.chart.ui.TextAnchor;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.model.MouldExitResult;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static ru.spmi.metcalc.util.Fmt.num;

/** Графики (JFreeChart) по текущему расчёту и по журналу. Без Swing — используются во вкладке, в PNG и в PDF. */
public final class Charts {

    /** Вид графика. */
    public enum Kind {
        DEPTH_SPEED("Глубина лунки от скорости (8.4)", false),
        SHELL("Рост твёрдой корочки по длине (9.28)", false),
        TEMPERATURE("Температура поверхности по длине", false),
        SECTIONS("Участки ЗВО: промежутки и форсунки", false),
        JOURNAL_SCATTER("Журнал: скорость и расход воды", true),
        JOURNAL_GRADES("Журнал: расчёты по маркам стали", true);

        private final String title;
        private final boolean journal;

        Kind(String title, boolean journal) {
            this.title = title;
            this.journal = journal;
        }

        /** @return true — строится по журналу, а не по текущему расчёту */
        public boolean usesJournal() { return journal; }

        @Override public String toString() { return title; }
    }

    /**
     * Оформление.
     *
     * @param bg   фон
     * @param fg   текст и оси
     * @param grid линии сетки
     * @param font базовый шрифт
     */
    public record Style(Color bg, Color fg, Color grid, Font font) {
        /** @return светлое оформление для PNG и PDF */
        public static Style light() {
            return new Style(Color.WHITE, new Color(0x1F2328), new Color(0xE3E6EA), new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        }
    }

    static final Color[] SERIES = {new Color(0x2563EB), new Color(0x0D9488), new Color(0x9333EA), new Color(0xEA580C)};
    static final Color CURRENT = new Color(0xDC2626);
    static final Color LIMIT = new Color(0x9CA3AF);

    private Charts() { }

    /**
     * @param kind    вид
     * @param r       текущий расчёт (для графиков по расчёту)
     * @param journal строки журнала (для графиков по журналу)
     * @param style   оформление
     * @return график
     */
    public static JFreeChart create(Kind kind, CalculationResult r, List<JournalRow> journal, Style style) {
        JFreeChart ch = switch (kind) {
            case DEPTH_SPEED -> depthSpeed(r, style);
            case SHELL -> shell(r, style);
            case TEMPERATURE -> temperature(r, style);
            case SECTIONS -> sections(r, style);
            case JOURNAL_SCATTER -> scatter(journal, r, style);
            case JOURNAL_GRADES -> grades(journal, style);
        };
        decorate(ch, style);
        return ch;
    }

    /**
     * Картинка графика.
     *
     * @param chart график
     * @param w     ширина, px
     * @param h     высота, px
     * @param scale множитель чёткости
     * @return изображение
     */
    public static BufferedImage image(JFreeChart chart, int w, int h, double scale) {
        BufferedImage img = new BufferedImage((int) (w * scale), (int) (h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.scale(scale, scale);
        chart.draw(g, new Rectangle2D.Double(0, 0, w, h));
        g.dispose();
        return img;
    }

    // ------------------------------------------------------------------ по расчёту

    private static JFreeChart depthSpeed(CalculationResult r, Style st) {
        CastingInput in = r.input();
        double kz = in.getBilletType().solidificationFactor();
        double vNow = in.getCastingSpeed();
        double vMax = Math.max(2.5, vNow * 1.3);
        TreeSet<Double> bs = new TreeSet<>();
        bs.add(round(in.getThickness()));
        double[] extra = in.getBilletType() == BilletType.BLOOM ? new double[]{0.15, 0.20, 0.30} : new double[]{0.16, 0.20, 0.25};
        for (double b : extra) if (bs.size() < 3) bs.add(b);
        XYSeriesCollection ds = new XYSeriesCollection();
        for (double b : bs) {
            XYSeries s = new XYSeries("b = " + num(b, 2) + " м" + (Math.abs(b - in.getThickness()) < 1e-6 ? " (текущая)" : ""));
            for (double v = 0.3; v <= vMax + 1e-9; v += 0.05) s.add(v, kz * b * b * v);
            ds.addSeries(s);
        }
        XYSeries cur = new XYSeries("текущий расчёт: по (8.4) и (8.5)");
        cur.add(vNow, r.caster().liquidDepthStat());
        cur.add(vNow, r.caster().liquidDepth());
        ds.addSeries(cur);
        JFreeChart ch = ChartFactory.createXYLineChart("Глубина лунки жидкой фазы Lл = kз·b²·v (8.4), kз = " + num(kz, 0),
                "Скорость вытягивания v, м/мин", "Глубина лунки Lл, м", ds, PlotOrientation.VERTICAL, true, true, false);
        XYPlot p = ch.getXYPlot();
        XYLineAndShapeRenderer rd = new XYLineAndShapeRenderer(true, false);
        for (int i = 0; i < bs.size(); i++) {
            rd.setSeriesPaint(i, SERIES[i]);
            rd.setSeriesStroke(i, new BasicStroke(i == 0 ? 2.6f : 1.8f));
        }
        int c = bs.size();
        rd.setSeriesLinesVisible(c, false);
        rd.setSeriesShapesVisible(c, true);
        rd.setSeriesShape(c, new Ellipse2D.Double(-6, -6, 12, 12));
        rd.setSeriesPaint(c, CURRENT);
        p.setRenderer(rd);
        double top = Math.max(40, Math.max(r.caster().liquidDepth(), r.caster().liquidDepthStat()) * 1.15);
        ((NumberAxis) p.getRangeAxis()).setRange(0, top);
        ((NumberAxis) p.getDomainAxis()).setRange(0.3, vMax);
        for (CasterType t : CasterType.values()) {
            p.addRangeMarker(limit(t.maxLiquidDepth(), t.title().split(",")[0].toLowerCase() + " — " + num(t.maxLiquidDepth(), 0) + " м", st));
        }
        XYPointerAnnotation a = new XYPointerAnnotation("Lл = " + num(r.caster().liquidDepth(), 1) + " м (8.5), "
                + num(r.caster().liquidDepthStat(), 1) + " м (8.4)", vNow, r.caster().liquidDepth(), -Math.PI / 4);
        pointer(a, st);
        p.addAnnotation(a);
        return ch;
    }

    private static JFreeChart shell(CalculationResult r, Style st) {
        CastingInput in = r.input();
        double v = in.getCastingSpeed(), kz = in.getKzShell();
        double ll = r.caster().liquidDepth();
        double half = in.getThickness() * 500;
        XYSeriesCollection ds = new XYSeriesCollection();
        XYSeries s = new XYSeries("δ = kз·√(x/v), kз = " + num(kz, 0) + " мм/мин^½");
        double xEnd = ll * 1.1;
        for (int i = 0; i <= 120; i++) {
            double x = xEnd * i / 120;
            s.add(x, Math.min(half, kz * Math.sqrt(x / v)));
        }
        ds.addSeries(s);
        XYSeries mould = new XYSeries("выход из кристаллизатора: δт = " + num(r.mouldExit().shellMm(), 1) + " мм");
        mould.add(in.getMouldLength(), r.mouldExit().shellMm());
        ds.addSeries(mould);
        JFreeChart ch = ChartFactory.createXYLineChart("Рост твёрдой корочки по длине заготовки (закон квадратного корня, 9.28)",
                "Расстояние от мениска x, м", "Толщина корочки δ, мм", ds, PlotOrientation.VERTICAL, true, true, false);
        XYPlot p = ch.getXYPlot();
        XYLineAndShapeRenderer rd = new XYLineAndShapeRenderer(true, false);
        rd.setSeriesPaint(0, SERIES[0]);
        rd.setSeriesStroke(0, new BasicStroke(2.6f));
        rd.setSeriesLinesVisible(1, false);
        rd.setSeriesShapesVisible(1, true);
        rd.setSeriesShape(1, new Ellipse2D.Double(-6, -6, 12, 12));
        rd.setSeriesPaint(1, CURRENT);
        p.setRenderer(rd);
        ((NumberAxis) p.getRangeAxis()).setRange(0, half * 1.15);
        p.addRangeMarker(limit(half, "полное затвердевание: δ = b/2 = " + num(half, 0) + " мм", st));
        ValueMarker lk = vertical(limit(in.getMouldLength(), "lк = " + num(in.getMouldLength(), 1) + " м", st));
        p.addDomainMarker(lk);
        ValueMarker llm = vertical(limit(ll, "Lл = " + num(ll, 1) + " м", st));
        llm.setPaint(CURRENT);
        p.addDomainMarker(llm);
        return ch;
    }

    private static JFreeChart temperature(CalculationResult r, Style st) {
        CastingInput in = r.input();
        MouldExitResult m = r.mouldExit();
        CoolingResult z = r.cooling();
        double v = in.getCastingSpeed();
        double lk = in.getMouldLength();
        XYSeriesCollection ds = new XYSeriesCollection();
        XYSeries mould = new XYSeries("в кристаллизаторе (9.20)");
        if (m.estimated()) {
            double q = in.getMouldType().a() * 1000 * Math.pow(v, in.getMouldType().m());
            double k = q / (2 * in.getSteelConductivity()) * in.getKzTemperature() / 1000;
            for (int i = 0; i <= 60; i++) {
                double la = m.activeHeight() * i / 60;
                mould.add(in.getUnderfill() + la, m.solidusK() - k * Math.sqrt(la / v) - 273);
            }
        } else {
            mould.add(lk, m.surfaceTempC());
        }
        ds.addSeries(mould);
        XYSeries zone = new XYSeries("в ЗВО (линейно от Tп до T″п, как в 10.6)");
        zone.add(lk, m.surfaceTempC());
        zone.add(lk + z.zoneLength(), in.getExitSurfaceTemp());
        ds.addSeries(zone);
        JFreeChart ch = ChartFactory.createXYLineChart("Температура поверхности заготовки по длине МНЛЗ",
                "Расстояние от верхней кромки кристаллизатора x, м", "Температура поверхности, °C", ds, PlotOrientation.VERTICAL, true, true, false);
        XYPlot p = ch.getXYPlot();
        XYLineAndShapeRenderer rd = new XYLineAndShapeRenderer(true, !m.estimated());
        rd.setSeriesPaint(0, new Color(0xC7793B));
        rd.setSeriesStroke(0, new BasicStroke(2.6f));
        rd.setSeriesPaint(1, SERIES[0]);
        rd.setSeriesStroke(1, new BasicStroke(2.6f));
        p.setRenderer(rd);
        ((NumberAxis) p.getRangeAxis()).setRange(600, Math.max(1550, m.solidusK() - 273 + 40));
        p.addRangeMarker(limit(z.meanSurfaceTemp(), "средняя в ЗВО T̄п = " + num(z.meanSurfaceTemp(), 0) + " °C", st));
        ValueMarker low = limit(800, "не ниже 800 °C (E-022)", st);
        low.setPaint(CURRENT);
        p.addRangeMarker(low);
        p.addDomainMarker(vertical(limit(lk, "выход из кристаллизатора", st)));
        return ch;
    }

    private static JFreeChart sections(CalculationResult r, Style st) {
        CoolingResult z = r.cooling();
        int ni = r.input().getNozzlesPerRow();
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        String[] names = {"I", "II", "III"};
        for (int i = 0; i < 3; i++) {
            String cat = "Участок " + names[i] + " · " + num(z.sectionLengths()[i], 2) + " м";
            ds.addValue(z.rollGaps()[i], "межроликовых промежутков", cat);
            ds.addValue(2 * ni * z.rollGaps()[i], "форсунок (2·ni·m)", cat);
        }
        JFreeChart ch = ChartFactory.createBarChart("Участки ЗВО: lЗВО = " + num(z.zoneLength(), 2) + " м, всего форсунок " + z.nozzles(),
                null, "Количество, шт.", ds, PlotOrientation.VERTICAL, true, true, false);
        CategoryPlot p = ch.getCategoryPlot();
        BarRenderer br = (BarRenderer) p.getRenderer();
        br.setBarPainter(new StandardBarPainter());
        br.setShadowVisible(false);
        br.setSeriesPaint(0, SERIES[1]);
        br.setSeriesPaint(1, SERIES[0]);
        br.setItemMargin(0.05);
        br.setDefaultItemLabelGenerator(new org.jfree.chart.labels.StandardCategoryItemLabelGenerator());
        br.setDefaultItemLabelsVisible(true);
        br.setDefaultItemLabelPaint(st.fg());
        br.setDefaultItemLabelFont(st.font().deriveFont(12f));
        return ch;
    }

    // ------------------------------------------------------------------ по журналу

    private static JFreeChart scatter(List<JournalRow> rows, CalculationResult r, Style st) {
        XYSeriesCollection ds = new XYSeriesCollection();
        Map<CheckLevel, XYSeries> by = new LinkedHashMap<>();
        for (CheckLevel l : CheckLevel.values()) by.put(l, new XYSeries(l.toString(), false, true));
        for (JournalRow j : rows) by.get(j.status()).add(j.speed(), j.waterFlow());
        for (XYSeries s : by.values()) ds.addSeries(s);
        XYSeries cur = new XYSeries("текущий расчёт");
        if (r != null) cur.add(r.input().getCastingSpeed(), r.cooling().waterFlow());
        ds.addSeries(cur);
        JFreeChart ch = ChartFactory.createScatterPlot("Журнал: скорость вытягивания и расход воды в ЗВО (" + rows.size() + " расчётов)",
                "Скорость вытягивания v, м/мин", "Расход воды на ручей Gв, м³/ч", ds, PlotOrientation.VERTICAL, true, true, false);
        XYPlot p = ch.getXYPlot();
        XYLineAndShapeRenderer rd = new XYLineAndShapeRenderer(false, true);
        Color[] col = {new Color(0x2E9E5B), new Color(0xE0A100), new Color(0xD64545)};
        for (int i = 0; i < 3; i++) {
            rd.setSeriesPaint(i, col[i]);
            rd.setSeriesShape(i, new Ellipse2D.Double(-4, -4, 8, 8));
        }
        rd.setSeriesPaint(3, Color.BLACK.equals(st.bg()) ? Color.WHITE : st.fg());
        rd.setSeriesShape(3, new Rectangle2D.Double(-6, -6, 12, 12));
        p.setRenderer(rd);
        return ch;
    }

    private static JFreeChart grades(List<JournalRow> rows, Style st) {
        Map<String, int[]> count = new LinkedHashMap<>();
        Map<String, double[]> water = new LinkedHashMap<>();
        for (JournalRow j : rows) {
            String g = j.grade() == null ? "—" : j.grade();
            count.computeIfAbsent(g, k -> new int[1])[0]++;
            water.computeIfAbsent(g, k -> new double[1])[0] += j.waterFlow();
        }
        List<String> order = new ArrayList<>(count.keySet());
        order.sort((a, b) -> count.get(b)[0] - count.get(a)[0]);
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (String g : order) ds.addValue(count.get(g)[0], "расчётов", g);
        JFreeChart ch = ChartFactory.createBarChart("Журнал: число расчётов по маркам стали (" + rows.size() + " всего)",
                null, "Расчётов, шт.", ds, PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot p = ch.getCategoryPlot();
        BarRenderer br = (BarRenderer) p.getRenderer();
        br.setBarPainter(new StandardBarPainter());
        br.setShadowVisible(false);
        br.setSeriesPaint(0, SERIES[0]);
        br.setMaximumBarWidth(0.06);
        br.setDefaultItemLabelGenerator(new org.jfree.chart.labels.StandardCategoryItemLabelGenerator());
        br.setDefaultItemLabelsVisible(true);
        br.setDefaultItemLabelPaint(st.fg());
        StringBuilder sub = new StringBuilder("Средний расход воды, м³/ч: ");
        for (int i = 0; i < Math.min(6, order.size()); i++) {
            String g = order.get(i);
            sub.append(i > 0 ? " · " : "").append(g).append(" ").append(num(water.get(g)[0] / count.get(g)[0], 1));
        }
        TextTitle t = new TextTitle(sub.toString(), st.font().deriveFont(12f));
        t.setPaint(st.fg());
        ch.addSubtitle(t);
        return ch;
    }

    // ------------------------------------------------------------------ оформление

    private static void decorate(JFreeChart ch, Style st) {
        Font f = st.font();
        ch.setBackgroundPaint(st.bg());
        ch.setAntiAlias(true);
        ch.setTextAntiAlias(true);
        ch.getTitle().setFont(f.deriveFont(Font.BOLD, 15f));
        ch.getTitle().setPaint(st.fg());
        if (ch.getLegend() != null) {
            ch.getLegend().setBackgroundPaint(st.bg());
            ch.getLegend().setItemPaint(st.fg());
            ch.getLegend().setItemFont(f.deriveFont(12f));
            ch.getLegend().setFrame(BlockBorder.NONE);
        }
        if (ch.getPlot() instanceof XYPlot p) {
            p.setBackgroundPaint(st.bg());
            p.setDomainGridlinePaint(st.grid());
            p.setRangeGridlinePaint(st.grid());
            p.setOutlineVisible(false);
            for (ValueAxis ax : new ValueAxis[]{p.getDomainAxis(), p.getRangeAxis()}) axis(ax, st);
            p.setAxisOffset(RectangleInsets.ZERO_INSETS);
        } else if (ch.getPlot() instanceof CategoryPlot p) {
            p.setBackgroundPaint(st.bg());
            p.setRangeGridlinePaint(st.grid());
            p.setOutlineVisible(false);
            axis(p.getRangeAxis(), st);
            CategoryAxis ca = p.getDomainAxis();
            ca.setTickLabelFont(f.deriveFont(12f));
            ca.setTickLabelPaint(st.fg());
            ca.setAxisLinePaint(st.grid());
            ca.setMaximumCategoryLabelWidthRatio(1.6f);
            ((NumberAxis) p.getRangeAxis()).setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        }
    }

    private static void axis(ValueAxis ax, Style st) {
        ax.setLabelFont(st.font().deriveFont(12.5f));
        ax.setLabelPaint(st.fg());
        ax.setTickLabelFont(st.font().deriveFont(11.5f));
        ax.setTickLabelPaint(st.fg());
        ax.setAxisLinePaint(st.grid());
        ax.setTickMarkPaint(st.grid());
        if (ax instanceof NumberAxis n) n.setNumberFormatOverride(java.text.NumberFormat.getNumberInstance(new java.util.Locale("ru")));
    }

    private static ValueMarker limit(double value, String label, Style st) {
        Stroke dash = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{5, 4}, 0);
        ValueMarker m = new ValueMarker(value, LIMIT, dash);
        m.setLabel(label);
        m.setLabelFont(st.font().deriveFont(11.5f));
        m.setLabelPaint(st.fg());
        m.setLabelAnchor(RectangleAnchor.TOP_LEFT);
        m.setLabelTextAnchor(TextAnchor.BOTTOM_LEFT);
        m.setLabelBackgroundColor(new Color(0, 0, 0, 0));
        m.setLabelOffset(new RectangleInsets(2, 8, 2, 2));
        return m;
    }

    private static ValueMarker vertical(ValueMarker m) {
        m.setLabelAnchor(RectangleAnchor.TOP_RIGHT);
        m.setLabelTextAnchor(TextAnchor.TOP_LEFT);
        m.setLabelOffset(new RectangleInsets(6, 4, 2, 2));
        return m;
    }

    private static void pointer(XYPointerAnnotation a, Style st) {
        a.setFont(st.font().deriveFont(Font.BOLD, 12f));
        a.setPaint(st.fg());
        a.setArrowPaint(st.fg());
        a.setTipRadius(8);
        a.setBaseRadius(50);
        a.setTextAnchor(TextAnchor.BOTTOM_LEFT);
    }

    private static double round(double x) { return Math.round(x * 1000) / 1000.0; }
}
