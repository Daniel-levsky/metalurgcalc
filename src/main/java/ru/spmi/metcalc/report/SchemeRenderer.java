package ru.spmi.metcalc.report;

import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.MouldExitResult;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

import static ru.spmi.metcalc.util.Fmt.num;

/**
 * Схемы МНЛЗ по результатам расчёта (Java2D, без Swing): общий вид в масштабе, развёртка участков ЗВО,
 * ряд форсунок поперёк заготовки. Одна и та же отрисовка используется во вкладке «Схемы», при экспорте PNG и в PDF-отчёте.
 */
public final class SchemeRenderer {

    /** Вид схемы. */
    public enum View {
        GENERAL("Общий вид МНЛЗ"), ZONES("Участки ЗВО"), NOZZLES("Ряд форсунок");

        private final String title;

        View(String title) { this.title = title; }

        @Override public String toString() { return title; }
    }

    /**
     * Цвета схемы (зависят от темы).
     *
     * @param bg    фон
     * @param fg    основной текст и линии
     * @param muted подписи и размерные линии
     * @param line  тонкие линии
     */
    public record Palette(Color bg, Color fg, Color muted, Color line) {
        /** @return светлая палитра для PNG и PDF */
        public static Palette light() {
            return new Palette(Color.WHITE, new Color(0x1F2328), new Color(0x6B7280), new Color(0xC9CED6));
        }
    }

    /**
     * Что показывать.
     *
     * @param dimensions размеры и подписи
     * @param rolls      ролики
     * @param liquid     жидкая фаза
     */
    public record Options(boolean dimensions, boolean rolls, boolean liquid) {
        /** Всё включено. */
        public static final Options ALL = new Options(true, true, true);
    }

    static final Color COPPER = new Color(0xC7793B);
    static final Color[] ZONE = {new Color(0x1D4ED8), new Color(0x0EA5E9), new Color(0x14B8A6)};
    static final Color LIQUID = new Color(0xEF4444);
    static final Color RUNOUT = new Color(0x9CA3AF);
    private static final String[] ROMAN = {"I", "II", "III"};

    private final Graphics2D g;
    private final int w;
    private final int h;
    private final CalculationResult r;
    private final Options o;
    private final Palette p;
    private final Font base;

    private SchemeRenderer(Graphics2D g, int w, int h, CalculationResult r, Options o, Palette p, Font base) {
        this.g = g;
        this.w = w;
        this.h = h;
        this.r = r;
        this.o = o;
        this.p = p;
        this.base = base;
    }

    /**
     * Рисует схему.
     *
     * @param g    куда
     * @param w    ширина области, px
     * @param h    высота области, px
     * @param r    результат расчёта
     * @param view вид
     * @param o    что показывать
     * @param p    цвета
     * @param base базовый шрифт
     */
    public static void paint(Graphics2D g, int w, int h, CalculationResult r, View view, Options o, Palette p, Font base) {
        Graphics2D gg = (Graphics2D) g.create();
        gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        gg.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        gg.setColor(p.bg());
        gg.fillRect(0, 0, w, h);
        SchemeRenderer s = new SchemeRenderer(gg, w, h, r, o, p, base);
        switch (view) {
            case GENERAL -> s.general();
            case ZONES -> s.zones();
            case NOZZLES -> s.nozzles();
        }
        gg.dispose();
    }

    /**
     * Схема картинкой (для PNG и PDF).
     *
     * @param r     результат
     * @param view  вид
     * @param w     ширина, px
     * @param h     высота, px
     * @param scale множитель чёткости (2 — для печати)
     * @return изображение
     */
    public static BufferedImage image(CalculationResult r, View view, int w, int h, double scale) {
        BufferedImage img = new BufferedImage((int) (w * scale), (int) (h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.scale(scale, scale);
        paint(g, w, h, r, view, Options.ALL, Palette.light(), new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.dispose();
        return img;
    }

    // ================================================================== общий вид

    private double radius;     // R, м (0 — вертикальная)
    private double scale;      // px на метр
    private double x0;
    private double y0;

    /** Точка оси заготовки на расстоянии s от мениска: дуга радиуса R, после четверти окружности — горизонталь. */
    private Point2D pt(double s) {
        if (radius <= 0) return new Point2D.Double(x0, y0 + s * scale);
        double arc = Math.PI * radius / 2;
        if (s > arc) return new Point2D.Double(x0 + radius * scale + (s - arc) * scale, y0 + radius * scale);
        double th = s / radius;
        return new Point2D.Double(x0 + (radius - radius * Math.cos(th)) * scale, y0 + radius * Math.sin(th) * scale);
    }

    /** Нормаль к оси (наружу дуги). */
    private Point2D nrm(double s) {
        if (radius <= 0) return new Point2D.Double(1, 0);
        double th = Math.min(s / radius, Math.PI / 2);
        return new Point2D.Double(-Math.cos(th), Math.sin(th));
    }

    private void general() {
        CastingInput in = r.input();
        CasterResult c = r.caster();
        CoolingResult z = r.cooling();
        radius = c.radius();
        double ll = c.liquidDepth();
        double lk = in.getMouldLength();
        double arc = radius > 0 ? Math.PI * radius / 2 : 0;
        double strandEnd = Math.max(ll, arc) + (radius > 0 ? 3 : 1.5);
        if (radius > 0) {
            double horiz = radius + Math.max(0, strandEnd - arc);
            scale = Math.min((w - 420) / horiz, (h - 190) / (radius + 0.6));
            x0 = 150;
            y0 = 120;
        } else {
            scale = (h - 190) / strandEnd;
            x0 = Math.max(260, w * 0.35);
            y0 = 120;
        }
        header(typeTitle() + " · " + c.strands() + " руч. · " + section() + " · v = " + num(in.getCastingSpeed(), 2) + " м/мин",
                "Построено в масштабе по результатам расчёта; толщина заготовки показана увеличенной");

        // ковш и промковш
        g.setColor(p.line());
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new RoundRectangle2D.Double(x0 - 44, y0 - 52, 70, 26, 8, 8));
        g.draw(new Rectangle2D.Double(x0 - 60, y0 - 20, 110, 10));
        g.setColor(p.muted());
        g.setFont(base.deriveFont(11f));
        g.drawString("ковш", (float) (x0 + 34), (float) (y0 - 34));
        g.drawString("промковш", (float) (x0 + 56), (float) (y0 - 11));

        double thick = 16;
        double[] bounds = new double[4];
        bounds[0] = lk;
        for (int i = 0; i < 3; i++) bounds[i + 1] = bounds[i] + z.sectionLengths()[i];
        strand(0, lk, thick + 8, COPPER);
        for (int i = 0; i < 3; i++) strand(bounds[i], bounds[i + 1], thick, ZONE[i]);
        strand(bounds[3], strandEnd, thick, RUNOUT);

        if (o.liquid()) {
            Path2D core = new Path2D.Double();
            int n = 90;
            for (int i = 0; i <= n; i++) {
                double s = ll * i / n;
                Point2D q = pt(s), nr = nrm(s);
                double half = (thick - 6) * Math.sqrt(Math.max(0, 1 - s / ll)) / 2;
                if (i == 0) core.moveTo(q.getX() + nr.getX() * half, q.getY() + nr.getY() * half);
                else core.lineTo(q.getX() + nr.getX() * half, q.getY() + nr.getY() * half);
            }
            for (int i = n; i >= 0; i--) {
                double s = ll * i / n;
                Point2D q = pt(s), nr = nrm(s);
                double half = (thick - 6) * Math.sqrt(Math.max(0, 1 - s / ll)) / 2;
                core.lineTo(q.getX() - nr.getX() * half, q.getY() - nr.getY() * half);
            }
            g.setColor(LIQUID);
            g.fill(core);
        }

        if (o.rolls()) {
            g.setColor(p.fg());
            for (int zi = 0; zi < 3; zi++) {
                int gaps = Math.max(1, z.rollGaps()[zi]);
                double step = z.sectionLengths()[zi] / gaps;
                for (int i = 0; i < gaps; i++) {
                    double s = bounds[zi] + step * i;
                    Point2D q = pt(s), nr = nrm(s);
                    double off = thick / 2 + 4;
                    double d = Math.max(3, Math.min(6, step * scale * 0.6));
                    g.fill(new Ellipse2D.Double(q.getX() + nr.getX() * off - d / 2, q.getY() + nr.getY() * off - d / 2, d, d));
                    g.fill(new Ellipse2D.Double(q.getX() - nr.getX() * off - d / 2, q.getY() - nr.getY() * off - d / 2, d, d));
                }
            }
        }

        // границы участков
        g.setColor(p.fg());
        g.setStroke(new BasicStroke(1.6f));
        for (int i = 0; i < 3; i++) {
            Point2D q = pt(bounds[i]), nr = nrm(bounds[i]);
            g.draw(new Line2D.Double(q.getX() - nr.getX() * 18, q.getY() - nr.getY() * 18, q.getX() + nr.getX() * 18, q.getY() + nr.getY() * 18));
        }
        g.setStroke(new BasicStroke(1f));

        if (o.dimensions()) {
            Font bold = base.deriveFont(Font.BOLD, 13f);
            if (radius > 0) {
                double cx = x0 + radius * scale, cy = y0;
                Point2D mid = pt(Math.min(ll, arc) * 0.78);
                g.setColor(p.muted());
                g.setStroke(dashed());
                g.draw(new Line2D.Double(cx, cy, mid.getX(), mid.getY()));
                g.fill(new Ellipse2D.Double(cx - 3, cy - 3, 6, 6));
                g.setStroke(new BasicStroke(1f));
                g.setFont(bold);
                g.setColor(p.fg());
                g.drawString("R = " + num(radius, 1) + " м", (float) ((cx + mid.getX()) / 2 + 10), (float) ((cy + mid.getY()) / 2));
            }
            double height = radius > 0 ? radius : c.height();
            double hx = x0 - 80;
            g.setColor(p.muted());
            g.draw(new Line2D.Double(hx, y0, hx, y0 + height * scale));
            g.draw(new Line2D.Double(hx - 5, y0, hx + 5, y0));
            g.draw(new Line2D.Double(hx - 5, y0 + height * scale, hx + 5, y0 + height * scale));
            AffineTransform at = g.getTransform();
            g.rotate(-Math.PI / 2, hx - 8, y0 + height * scale / 2);
            g.setColor(p.fg());
            g.setFont(base.deriveFont(13f));
            g.drawString("H = " + num(height, 1) + " м", (float) (hx - 40), (float) (y0 + height * scale / 2));
            g.setTransform(at);

            // подписи участков
            double[] frac = {0.5, 0.45, 0.5};
            double[] off = {70, 120, 70};
            for (int zi = 0; zi < 3; zi++) {
                double sm = bounds[zi] + z.sectionLengths()[zi] * frac[zi];
                Point2D q = pt(sm), nr = nrm(sm);
                double dir = radius > 0 ? -1 : 1;
                double lx = q.getX() + dir * nr.getX() * off[zi], ly = q.getY() + dir * nr.getY() * off[zi] + (radius > 0 ? 0 : (zi - 1) * 30);
                g.setColor(p.muted());
                g.draw(new Line2D.Double(q.getX() + dir * nr.getX() * 14, q.getY() + dir * nr.getY() * 14, lx, ly));
                g.setColor(p.fg());
                g.setFont(base.deriveFont(Font.BOLD, 12.5f));
                g.drawString("Участок " + ROMAN[zi], (float) lx + 6, (float) ly - 4);
                g.setFont(base.deriveFont(12f));
                g.drawString(num(z.sectionLengths()[zi], 2) + " м · " + z.rollGaps()[zi] + " промежутков · шаг "
                        + num(in.rollSteps()[zi], 2) + " м", (float) lx + 6, (float) ly + 13);
            }
            Point2D kOut = pt(lk);
            g.setFont(base.deriveFont(12f));
            g.setColor(COPPER.darker());
            g.drawString("кристаллизатор lк = " + num(lk, 1) + " м", (float) kOut.getX() + 24, (float) kOut.getY() - 22);
            Point2D end = pt(ll);
            g.setColor(LIQUID.darker());
            String endText = "конец жидкой фазы, Lл = " + num(ll, 1) + " м";
            if (radius > 0) g.drawString(endText, (float) end.getX() - 250, (float) end.getY() + 44);
            else g.drawString(endText, (float) (end.getX() - 24 - g.getFontMetrics().stringWidth(endText) - 70), (float) end.getY() + 4);
            Point2D tail = pt(strandEnd);
            g.setColor(p.fg());
            if (radius > 0) g.drawString("тянуще-правильная машина → резка", (float) tail.getX() - 230, (float) tail.getY() + 30);
            else g.drawString("тянущая клеть → резка", (float) tail.getX() + 24, (float) tail.getY());
        }

        legend(w - 260, 110, z);
    }

    private void legend(int lx, int ly, CoolingResult z) {
        g.setColor(p.fg());
        g.setFont(base.deriveFont(Font.BOLD, 13f));
        g.drawString("Вода в ЗВО на ручей", lx, ly);
        g.setFont(base.deriveFont(12f));
        String[] lines = z.waterOuter() > 0 && Math.abs(z.waterOuter() - z.waterInner()) > 1e-6
                ? new String[]{"Gв = " + num(z.waterFlow(), 1) + " м³/ч", "сторона R: " + num(z.waterOuter(), 1) + " м³/ч",
                "сторона r: " + num(z.waterInner(), 1) + " м³/ч", "форсунок: " + z.nozzles()}
                : new String[]{"Gв = " + num(z.waterFlow(), 1) + " м³/ч", "по сторонам поровну", "форсунок: " + z.nozzles()};
        for (int i = 0; i < lines.length; i++) g.drawString(lines[i], lx, ly + 22 + i * 19);
        Color[] cl = {COPPER, ZONE[0], ZONE[1], ZONE[2], LIQUID};
        String[] cn = {"кристаллизатор", "участок I (0,2·lЗВО)", "участок II (0,6·lЗВО)", "участок III (0,2·lЗВО)", "жидкая фаза"};
        int top = ly + 30 + lines.length * 19;
        for (int i = 0; i < cl.length; i++) {
            g.setColor(cl[i]);
            g.fillRoundRect(lx, top + i * 20, 14, 10, 3, 3);
            g.setColor(p.fg());
            g.drawString(cn[i], lx + 22, top + 10 + i * 20);
        }
    }

    private void strand(double s1, double s2, double width, Color col) {
        if (s2 <= s1) return;
        Path2D path = new Path2D.Double();
        int n = 60;
        for (int i = 0; i <= n; i++) {
            Point2D q = pt(s1 + (s2 - s1) * i / n);
            if (i == 0) path.moveTo(q.getX(), q.getY()); else path.lineTo(q.getX(), q.getY());
        }
        g.setColor(col);
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.draw(path);
        g.setStroke(new BasicStroke(1f));
    }

    // ================================================================== участки ЗВО

    private void zones() {
        CastingInput in = r.input();
        CasterResult c = r.caster();
        CoolingResult z = r.cooling();
        MouldExitResult m = r.mouldExit();
        header("Развёртка ЗВО · lЗВО = " + num(z.zoneLength(), 2) + " м · " + z.rollGapsTotal() + " межроликовых промежутков · " + z.nozzles() + " форсунок",
                "Ось заготовки распрямлена; длины по горизонтали в масштабе, толщина увеличена");
        double lk = in.getMouldLength();
        double total = lk + z.zoneLength();
        double left = 60, right = w - 60;
        double sc = (right - left) / total;
        double top = 170, thick = 70;
        double[] bounds = new double[4];
        bounds[0] = lk;
        for (int i = 0; i < 3; i++) bounds[i + 1] = bounds[i] + z.sectionLengths()[i];

        g.setColor(COPPER);
        g.fill(new Rectangle2D.Double(left, top, lk * sc, thick));
        for (int i = 0; i < 3; i++) {
            g.setColor(ZONE[i]);
            g.fill(new Rectangle2D.Double(left + bounds[i] * sc, top, z.sectionLengths()[i] * sc, thick));
        }
        if (o.liquid()) {
            double ll = c.liquidDepth();
            Path2D core = new Path2D.Double();
            int n = 100;
            double mid = top + thick / 2;
            for (int i = 0; i <= n; i++) {
                double s = Math.min(ll, total) * i / n;
                double half = (thick - 14) / 2 * Math.sqrt(Math.max(0, 1 - s / ll));
                if (i == 0) core.moveTo(left + s * sc, mid - half); else core.lineTo(left + s * sc, mid - half);
            }
            for (int i = n; i >= 0; i--) {
                double s = Math.min(ll, total) * i / n;
                double half = (thick - 14) / 2 * Math.sqrt(Math.max(0, 1 - s / ll));
                core.lineTo(left + s * sc, mid + half);
            }
            g.setColor(LIQUID);
            g.fill(core);
        }
        if (o.rolls()) {
            g.setColor(p.fg());
            for (int zi = 0; zi < 3; zi++) {
                int gaps = Math.max(1, z.rollGaps()[zi]);
                double step = z.sectionLengths()[zi] / gaps;
                double d = Math.max(4, Math.min(12, step * sc * 0.7));
                for (int i = 0; i <= gaps; i++) {
                    double x = left + (bounds[zi] + step * i) * sc;
                    g.fill(new Ellipse2D.Double(x - d / 2, top - d - 2, d, d));
                    g.fill(new Ellipse2D.Double(x - d / 2, top + thick + 2, d, d));
                }
            }
        }
        // границы и подписи участков
        g.setStroke(new BasicStroke(1.4f));
        for (int i = 0; i <= 3; i++) {
            double x = left + bounds[i] * sc;
            g.setColor(p.fg());
            g.draw(new Line2D.Double(x, top - 30, x, top + thick + 30));
        }
        g.draw(new Line2D.Double(left, top - 30, left, top + thick + 30));
        g.setStroke(new BasicStroke(1f));
        g.setFont(base.deriveFont(Font.BOLD, 12.5f));
        drawCentered("кристаллизатор", left + lk * sc / 2, top - 40, COPPER.darker());
        for (int i = 0; i < 3; i++) {
            drawCentered("Участок " + ROMAN[i], left + (bounds[i] + z.sectionLengths()[i] / 2) * sc, top - 40, p.fg());
        }
        if (o.dimensions()) {
            g.setFont(base.deriveFont(12f));
            double yDim = top + thick + 48;
            dimension(left, left + lk * sc, yDim, num(lk, 2) + " м");
            for (int i = 0; i < 3; i++) {
                dimension(left + bounds[i] * sc, left + bounds[i + 1] * sc, yDim, num(z.sectionLengths()[i], 2) + " м");
            }
            dimension(left, left + c.liquidDepth() * sc, yDim + 34, "Lл = " + num(c.liquidDepth(), 2) + " м");
        }

        // таблица по участкам
        int ni = in.getNozzlesPerRow();
        String[] head = {"", "Участок I", "Участок II", "Участок III", "Всего"};
        String[][] rows = new String[5][];
        rows[0] = new String[]{"Доля длины ЗВО", "0,2", "0,6", "0,2", "1,0"};
        rows[1] = new String[]{"Длина, м", num(z.sectionLengths()[0], 2), num(z.sectionLengths()[1], 2), num(z.sectionLengths()[2], 2), num(z.zoneLength(), 2)};
        rows[2] = new String[]{"Шаг роликов, м", num(in.getRollStep1(), 2), num(in.getRollStep2(), 2), num(in.getRollStep3(), 2), "—"};
        rows[3] = new String[]{"Межроликовых промежутков", "" + z.rollGaps()[0], "" + z.rollGaps()[1], "" + z.rollGaps()[2], "" + z.rollGapsTotal()};
        rows[4] = new String[]{"Форсунок (2·ni·m)", "" + 2 * ni * z.rollGaps()[0], "" + 2 * ni * z.rollGaps()[1], "" + 2 * ni * z.rollGaps()[2], "" + z.nozzles()};
        double ty = top + thick + 120;
        double[] cw = {230, 120, 120, 120, 120};
        double tx = left;
        g.setFont(base.deriveFont(Font.BOLD, 12.5f));
        double x = tx;
        for (int i = 0; i < head.length; i++) {
            g.setColor(i > 0 && i < 4 ? ZONE[i - 1] : p.fg());
            g.drawString(head[i], (float) x, (float) ty);
            x += cw[i];
        }
        g.setColor(p.line());
        g.draw(new Line2D.Double(tx, ty + 8, tx + sum(cw), ty + 8));
        g.setFont(base.deriveFont(12.5f));
        for (int rI = 0; rI < rows.length; rI++) {
            x = tx;
            for (int i = 0; i < rows[rI].length; i++) {
                g.setColor(i == 0 ? p.muted() : p.fg());
                g.drawString(rows[rI][i], (float) x, (float) (ty + 30 + rI * 24));
                x += cw[i];
            }
        }
        g.setColor(p.muted());
        g.setFont(base.deriveFont(12f));
        g.drawString("Tп на входе = " + num(m.surfaceTempC(), 0) + " °C → T″п на выходе = " + num(in.getExitSurfaceTemp(), 0)
                + " °C;  αΣ = " + num(z.alphaSum(), 1) + " Вт/(м²·К);  Gв = " + num(z.waterFlow(), 1) + " м³/ч на ручей", (float) tx,
                (float) (ty + 30 + rows.length * 24 + 14));
    }

    private static double sum(double[] a) {
        double s = 0;
        for (double x : a) s += x;
        return s;
    }

    private void dimension(double x1, double x2, double y, String text) {
        g.setColor(p.muted());
        g.draw(new Line2D.Double(x1, y, x2, y));
        g.draw(new Line2D.Double(x1, y - 5, x1, y + 5));
        g.draw(new Line2D.Double(x2, y - 5, x2, y + 5));
        g.setColor(p.fg());
        float tw = g.getFontMetrics().stringWidth(text);
        if (tw + 6 < x2 - x1) g.drawString(text, (float) ((x1 + x2) / 2 - tw / 2), (float) y - 6);
        else g.drawString(text, (float) ((x1 + x2) / 2 - tw / 2), (float) y + 18);
    }

    private void drawCentered(String text, double cx, double y, Color col) {
        g.setColor(col);
        float tw = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (float) (cx - tw / 2), (float) y);
    }

    // ================================================================== форсунки

    private void nozzles() {
        CastingInput in = r.input();
        CoolingResult z = r.cooling();
        int ni = in.getNozzlesPerRow();
        double b = in.getWidth(), t = in.getThickness();
        double beta = in.getNozzleType().angleDeg();
        double hgt = z.nozzleDistance();
        double margin = in.getPlumeMargin();
        header("Ряд форсунок поперёк заготовки · " + in.getNozzleType().title() + " · ni = " + ni + " с каждой стороны",
                "Расстояние до поверхности по (10.17): h = (B − 2δ) / (2·ni·tg(βэф/2)); факелы перекрывают всю ширину");
        double sc = Math.min((w - 260) / b, (h - 260) / (2 * hgt + t + 0.2));
        double cx = w / 2.0 - 80, cy = 120 + (h - 220) / 2.0;
        double slabW = b * sc, slabT = Math.max(18, t * sc);
        double sx = cx - slabW / 2, sy = cy - slabT / 2;
        g.setColor(new Color(0x64748B));
        g.fill(new Rectangle2D.Double(sx, sy, slabW, slabT));
        if (o.liquid()) {
            g.setColor(LIQUID);
            g.fill(new Rectangle2D.Double(sx + slabT * 0.25, sy + slabT * 0.25, slabW - slabT * 0.5, slabT * 0.5));
        }
        double usable = (b - 2 * margin) * sc;
        double cell = usable / ni;
        for (int side = -1; side <= 1; side += 2) {
            double ny = side < 0 ? sy - hgt * sc : sy + slabT + hgt * sc;
            double surf = side < 0 ? sy : sy + slabT;
            for (int i = 0; i < ni; i++) {
                double nx = sx + margin * sc + cell * (i + 0.5);
                Path2D plume = new Path2D.Double();
                plume.moveTo(nx, ny);
                plume.lineTo(nx - cell / 2, surf);
                plume.lineTo(nx + cell / 2, surf);
                plume.closePath();
                g.setColor(new Color(0x0EA5E9, false));
                g.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.28f));
                g.fill(plume);
                g.setComposite(java.awt.AlphaComposite.SrcOver);
                g.setColor(new Color(0x0284C7));
                g.draw(plume);
                g.setColor(p.fg());
                double nzW = 12, nzH = 16;
                g.fill(new Rectangle2D.Double(nx - nzW / 2, side < 0 ? ny - nzH : ny, nzW, nzH));
            }
            g.setFont(base.deriveFont(12f));
            g.setColor(p.muted());
            String sideName = z.waterOuter() > 0 && Math.abs(z.waterOuter() - z.waterInner()) > 1e-6
                    ? (side < 0 ? "сторона большого радиуса R: " + num(z.waterOuter(), 1) + " м³/ч" : "сторона малого радиуса r: " + num(z.waterInner(), 1) + " м³/ч")
                    : (side < 0 ? "верхняя сторона" : "нижняя сторона") + ": " + num(z.waterFlow() / 2, 1) + " м³/ч";
            g.drawString(sideName, (float) (sx + slabW + 30), (float) (side < 0 ? ny - 6 : ny + 18));
        }
        if (o.dimensions()) {
            g.setFont(base.deriveFont(12.5f));
            dimension(sx, sx + slabW, sy + slabT + hgt * sc + 50, "B = " + num(b, 2) + " м");
            // h
            double hx = sx - 40;
            double ny = sy - hgt * sc;
            g.setColor(p.muted());
            g.draw(new Line2D.Double(hx, ny, hx, sy));
            g.draw(new Line2D.Double(hx - 5, ny, hx + 5, ny));
            g.draw(new Line2D.Double(hx - 5, sy, hx + 5, sy));
            g.setColor(p.fg());
            String ht = "h = " + num(hgt, 2) + " м";
            g.drawString(ht, (float) (hx - g.getFontMetrics().stringWidth(ht) - 8), (float) ((ny + sy) / 2 + 4));
            // угол факела
            double nx = sx + margin * sc + cell * 0.5;
            g.setColor(p.fg());
            String bt = "βэф = " + num(beta, 0) + "°";
            g.drawString(bt, (float) (nx - g.getFontMetrics().stringWidth(bt) / 2.0), (float) (ny + Math.min(60, hgt * sc * 0.6)));
            g.setColor(p.muted());
            g.drawString("b = " + num(t, 2) + " м", (float) (sx + slabW + 30), (float) (sy + slabT / 2 + 4));
        }
        g.setFont(base.deriveFont(12.5f));
        g.setColor(p.fg());
        g.drawString("h = (B − 2δ) / (2·ni·tg(βэф/2)) = (" + num(b, 2) + " − 2·" + num(margin, 2) + ") / (2·" + ni + "·tg " + num(beta / 2, 0)
                + "°) = " + num(hgt, 2) + " м", 40, h - 40);
    }

    // ================================================================== общее

    private void header(String title, String sub) {
        g.setColor(p.fg());
        g.setFont(base.deriveFont(Font.BOLD, 15f));
        g.drawString(title, 24, 34);
        g.setColor(p.muted());
        g.setFont(base.deriveFont(12f));
        g.drawString(sub, 24, 54);
    }

    private String typeTitle() {
        return switch (r.caster().casterType()) {
            case VERTICAL -> "Вертикальная МНЛЗ";
            case RADIAL_SOLID, RADIAL_TWO_PHASE -> "Радиальная МНЛЗ";
            case CURVED -> "Криволинейная МНЛЗ (показана дугой R)";
        };
    }

    private String section() {
        CastingInput in = r.input();
        return (in.getBilletType() == ru.spmi.metcalc.model.BilletType.BLOOM ? "заготовка " : "слэб ")
                + num(in.getWidth(), 2) + " × " + num(in.getThickness(), 2) + " м";
    }

    private static BasicStroke dashed() {
        return new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{5, 4}, 0);
    }
}
