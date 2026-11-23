package ru.spmi.metcalc.ui.help;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * Блок-схема алгоритма расчёта по ГОСТ 19.701-90: «терминатор» (начало, конец), «данные» (параллелограмм),
 * «процесс» (прямоугольник), «предопределённый процесс» (прямоугольник с двойными боковыми линиями),
 * «решение» (ромб), «документ» и «запоминаемые данные». Ширина символа к высоте — 2:1, как требует стандарт.
 */
public class Flowchart extends JComponent {
    enum Shape { TERMINATOR, DATA, PROCESS, PREDEFINED, DECISION, DOCUMENT, STORAGE }

    /** Символ схемы: номер, форма, текст, ветвь «нет»/«да» вправо. */
    record Node(int n, Shape shape, String text, String sideText, Shape sideShape, String yes, String no, boolean sideLoopsBack, int skip) {
        Node(int n, Shape shape, String text, String sideText, Shape sideShape, String yes, String no, boolean sideLoopsBack) {
            this(n, shape, text, sideText, sideShape, yes, no, sideLoopsBack, 0);
        }
    }

    static final List<Node> NODES = List.of(
            new Node(1, Shape.TERMINATOR, "Начало", null, null, null, null, false),
            new Node(2, Shape.DATA, "Ввод исходных данных: M, τпл, k, B, b, марка, [C], v, lк, T″п, Tв, α₀, B, форсунки, шаг роликов", null, null, null, null, false),
            new Node(3, Shape.DECISION, "Данные в допустимых пределах?", "Сообщение E-001…E-005, подсветка поля", Shape.DOCUMENT, "да", "нет", true),
            new Node(4, Shape.PROCESS, "τр = k·τпл; n по (8.2); Gр по (8.1); Gз по (8.3)", null, null, null, null, false),
            new Node(5, Shape.PROCESS, "Lл по (8.5) и (8.4); сравнение, E-014 при расхождении > 30 %", null, null, null, null, false),
            new Node(6, Shape.DECISION, "Есть тип МНЛЗ с Lл ≤ Lmax?", "Ошибка E-013: уменьшить v или b", Shape.PROCESS, "да", "нет", false),
            new Node(7, Shape.PROCESS, "Тип МНЛЗ (8.1.1); R = H = max(2Lл/π; 42b) по (8.7)–(8.9)", null, null, null, null, false),
            new Node(8, Shape.DECISION, "Оценивать выход из кристаллизатора?", "Tп и δт заданы пользователем", Shape.DATA, "да", "нет", false, 1),
            new Node(9, Shape.PREDEFINED, "Tл (9.21), Tс (9.22), q (9.11), Tп (9.20), δт (9.28)", null, null, null, null, false),
            new Node(10, Shape.PROCESS, "iн (10.4), iк (10.5), T̄п (10.6), lЗВО (10.9 или 10.10), F (10.7)", null, null, null, null, false),
            new Node(11, Shape.PROCESS, "αΣ = Gз·(iн − iк) / (F·(T̄п − Tв))  (10.3)", null, null, null, null, false),
            new Node(12, Shape.DECISION, "αΣ > α₀?", "Замечание E-021: орошение не требуется, g = 0", Shape.PROCESS, "да", "нет", false),
            new Node(13, Shape.PROCESS, "g (10.11), Gв = g·F (10.12), GвR и Gвr (10.13), (10.14)", null, null, null, null, false),
            new Node(14, Shape.PROCESS, "Участки 0,2/0,6/0,2 (10.18), промежутки (10.19), nф (10.16), h (10.17)", null, null, null, null, false),
            new Node(15, Shape.DECISION, "Сохранять в журнал?", "Запись в базу одной транзакцией", Shape.STORAGE, "нет", "да", false),
            new Node(16, Shape.DOCUMENT, "Вывод результатов, хода решения и замечаний", null, null, null, null, false),
            new Node(17, Shape.TERMINATOR, "Конец", null, null, null, null, false));

    private static final int W = 280;
    private static final int H = 64;
    private static final int GAP = 34;
    private static final int CX = 300;
    private static final int SIDE_X = 640;
    private static final int TOP = 30;

    /** Создаёт компонент нужного размера. */
    public Flowchart() {
        setPreferredSize(chartSize());
    }

    /** @return размер схемы */
    public static Dimension chartSize() {
        return new Dimension(SIDE_X + W / 2 + 40, TOP + NODES.size() * (H + GAP) + 20);
    }

    @Override
    protected void paintComponent(Graphics g) {
        paint((Graphics2D) g, UIManager.getColor("Table.background"), UIManager.getColor("Label.foreground"),
                UIManager.getFont("defaultFont"));
    }

    /**
     * @param scale множитель чёткости
     * @return схема картинкой на белом фоне (для PNG и записки)
     */
    public static BufferedImage image(double scale) {
        Dimension d = chartSize();
        BufferedImage img = new BufferedImage((int) (d.width * scale), (int) (d.height * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.scale(scale, scale);
        paint(g, Color.WHITE, new Color(0x1F2328), new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.dispose();
        return img;
    }

    private static void paint(Graphics2D g, Color bg, Color fg, Font font) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Dimension d = chartSize();
        g.setColor(bg);
        g.fillRect(0, 0, d.width, d.height);
        g.setStroke(new BasicStroke(1.4f));
        Font f = font.deriveFont(12.5f);
        for (int i = 0; i < NODES.size(); i++) {
            Node n = NODES.get(i);
            double y = TOP + i * (H + GAP);
            shape(g, n.shape(), CX - W / 2.0, y, W, H, fg);
            text(g, n.text(), CX, y, W, H, n.shape(), fg, f);
            number(g, n.n(), CX - W / 2.0, y, fg, font);
            if (i + 1 < NODES.size()) {
                arrow(g, CX, y + H, CX, y + H + GAP, fg);
                if (n.yes() != null) label(g, n.yes(), CX + 8, y + H + 14, fg, font);
            }
            if (n.sideText() != null) {
                double sy = y;
                shape(g, n.sideShape(), SIDE_X - W / 2.0, sy, W, H, fg);
                text(g, n.sideText(), SIDE_X, sy, W, H, n.sideShape(), fg, f);
                arrow(g, CX + W / 2.0, y + H / 2.0, SIDE_X - W / 2.0, y + H / 2.0, fg);
                label(g, n.no(), CX + W / 2.0 + 10, y + H / 2.0 - 6, fg, font);
                if (n.sideLoopsBack()) {
                    // возврат к вводу данных
                    double backY = TOP + (i - 1) * (H + GAP) + H / 2.0;
                    g.setColor(fg);
                    g.draw(new Line2D.Double(SIDE_X, sy, SIDE_X, backY));
                    arrow(g, SIDE_X, backY, CX + W / 2.0 - 12, backY, fg);
                } else {
                    // слияние с основной линией ниже
                    double joinY = y + (n.skip() + 1) * (H + GAP) - GAP / 2.0;
                    g.setColor(fg);
                    g.draw(new Line2D.Double(SIDE_X, sy + H, SIDE_X, joinY));
                    arrow(g, SIDE_X, joinY, CX + 2, joinY, fg);
                }
            }
        }
    }

    private static void shape(Graphics2D g, Shape s, double x, double y, double w, double h, Color fg) {
        g.setColor(fg);
        switch (s) {
            case TERMINATOR -> g.draw(new RoundRectangle2D.Double(x + w * 0.15, y + h * 0.15, w * 0.7, h * 0.7, h * 0.7, h * 0.7));
            case PROCESS -> g.draw(new Rectangle2D.Double(x, y, w, h));
            case PREDEFINED -> {
                g.draw(new Rectangle2D.Double(x, y, w, h));
                g.draw(new Line2D.Double(x + 12, y, x + 12, y + h));
                g.draw(new Line2D.Double(x + w - 12, y, x + w - 12, y + h));
            }
            case DATA -> {
                Path2D p = new Path2D.Double();
                p.moveTo(x + 18, y);
                p.lineTo(x + w, y);
                p.lineTo(x + w - 18, y + h);
                p.lineTo(x, y + h);
                p.closePath();
                g.draw(p);
            }
            case DECISION -> {
                Path2D p = new Path2D.Double();
                p.moveTo(x + w / 2, y);
                p.lineTo(x + w, y + h / 2);
                p.lineTo(x + w / 2, y + h);
                p.lineTo(x, y + h / 2);
                p.closePath();
                g.draw(p);
            }
            case DOCUMENT -> {
                Path2D p = new Path2D.Double();
                p.moveTo(x, y);
                p.lineTo(x + w, y);
                p.lineTo(x + w, y + h - 8);
                p.curveTo(x + w * 0.75, y + h - 22, x + w * 0.5, y + h + 8, x + w * 0.25, y + h - 2);
                p.curveTo(x + w * 0.12, y + h - 8, x + w * 0.05, y + h - 8, x, y + h - 4);
                p.closePath();
                g.draw(p);
            }
            case STORAGE -> {
                Path2D p = new Path2D.Double();
                p.moveTo(x + 16, y);
                p.lineTo(x + w, y);
                p.quadTo(x + w - 16, y + h / 2, x + w, y + h);
                p.lineTo(x + 16, y + h);
                p.quadTo(x, y + h / 2, x + 16, y);
                g.draw(p);
            }
        }
    }

    private static void text(Graphics2D g, String text, double cx, double y, double w, double h, Shape s, Color fg, Font f) {
        g.setColor(fg);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        double maxW = s == Shape.DECISION ? w * 0.62 : w - 34;
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String t = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(t) > maxW && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(t);
            }
        }
        lines.add(line.toString());
        double total = lines.size() * fm.getHeight();
        double ty = y + (h - total) / 2 + fm.getAscent();
        for (String l : lines) {
            g.drawString(l, (float) (cx - fm.stringWidth(l) / 2.0), (float) ty);
            ty += fm.getHeight();
        }
    }

    private static void number(Graphics2D g, int n, double x, double y, Color fg, Font font) {
        g.setColor(fg);
        g.setFont(font.deriveFont(10.5f));
        g.drawString(String.valueOf(n), (float) x - 18, (float) y + 12);
    }

    private static void label(Graphics2D g, String text, double x, double y, Color fg, Font font) {
        if (text == null) return;
        g.setColor(fg);
        g.setFont(font.deriveFont(Font.ITALIC, 11.5f));
        g.drawString(text, (float) x, (float) y);
    }

    private static void arrow(Graphics2D g, double x1, double y1, double x2, double y2, Color fg) {
        g.setColor(fg);
        g.draw(new Line2D.Double(x1, y1, x2, y2));
        double a = Math.atan2(y2 - y1, x2 - x1);
        Path2D head = new Path2D.Double();
        head.moveTo(x2, y2);
        head.lineTo(x2 - 9 * Math.cos(a - 0.4), y2 - 9 * Math.sin(a - 0.4));
        head.lineTo(x2 - 9 * Math.cos(a + 0.4), y2 - 9 * Math.sin(a + 0.4));
        head.closePath();
        g.fill(head);
    }
}
