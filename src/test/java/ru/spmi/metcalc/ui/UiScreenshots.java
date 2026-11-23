package ru.spmi.metcalc.ui;

import ru.spmi.metcalc.dao.SqliteDataStore;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.DataStore;
import ru.spmi.metcalc.service.AuthService;
import ru.spmi.metcalc.service.DataSeeder;
import ru.spmi.metcalc.ui.calc.CalcPanel;
import ru.spmi.metcalc.ui.calc.NumField;

import javax.imageio.ImageIO;
import javax.swing.JRootPane;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Снимки экранов для проверки интерфейса и для пояснительной записки (не тест JUnit — запускается вручную):
 * {@code java -cp ... ru.spmi.metcalc.ui.UiScreenshots <папка>}.
 */
public final class UiScreenshots {
    private static File out;

    private UiScreenshots() { }

    public static void main(String[] args) throws Exception {
        out = new File(args.length > 0 ? args[0] : "screenshots");
        out.mkdirs();
        Path dir = Files.createTempDirectory("metcalc-shots");
        DataStore store = new SqliteDataStore(dir.resolve("metcalc.db"));
        DataSeeder.seed(store);
        AuthService auth = new AuthService(store.users());
        SwingUtilities.invokeAndWait(Theme::setup);

        LoginDialog[] ld = new LoginDialog[1];
        SwingUtilities.invokeAndWait(() -> { ld[0] = new LoginDialog(auth); ld[0].setModal(false); ld[0].setVisible(true); });
        shot(ld[0], "01_login");
        SwingUtilities.invokeAndWait(() -> {
            try { auth.login("student", "wrongpass1".toCharArray()); } catch (RuntimeException e) {
                ld[0].fillDemo(false, "<html>" + ((ru.spmi.metcalc.exception.AppException) e).code().code() + ": "
                        + ((ru.spmi.metcalc.exception.AppException) e).code().title() + " (" + e.getMessage() + ")</html>");
            }
        });
        shot(ld[0], "02_login_error");
        SwingUtilities.invokeAndWait(() -> ld[0].fillDemo(true, null));
        shot(ld[0], "03_registration");
        SwingUtilities.invokeAndWait(ld[0]::dispose);

        User admin = store.users().findByLogin("admin").orElseThrow();
        MainFrame[] f = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> { f[0] = new MainFrame(store, admin, dir.resolve("metcalc.db"), dir.resolve("backups")); f[0].setVisible(true); });
        shot(f[0], "04_calc");

        SwingUtilities.invokeAndWait(() -> {
            field(f[0].calc, "speed").setText("1,9");
            f[0].calc.calculate();
        });
        Thread.sleep(800);
        SwingUtilities.invokeAndWait(() -> selectBottomTab(f[0].calc, 1));
        shot(f[0], "05_calc_warnings");

        SwingUtilities.invokeAndWait(() -> {
            selectBottomTab(f[0].calc, 0);
            field(f[0].calc, "thickness").setText("0,5");
            field(f[0].calc, "waterTemp").setText("abc");
            f[0].calc.calculate();
        });
        shot(f[0], "06_calc_validation");

        SwingUtilities.invokeAndWait(() -> { f[0].tabs.setSelectedIndex(3); f[0].journal.demo(""); });
        shot(f[0], "08_journal");
        SwingUtilities.invokeAndWait(() -> f[0].journal.demo("09г2с"));
        shot(f[0], "09_journal_search");
        SwingUtilities.invokeAndWait(() -> { f[0].journal.demo(""); f[0].tabs.setSelectedIndex(0); });

        SwingUtilities.invokeAndWait(() -> { f[0].calc.loadExample(); f[0].tabs.setSelectedIndex(1); });
        String[] sv = {"10_scheme_general", "11_scheme_zones", "12_scheme_nozzles"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            SwingUtilities.invokeAndWait(() -> f[0].schemes.select(ru.spmi.metcalc.report.SchemeRenderer.View.values()[k]));
            shot(f[0], sv[i]);
        }
        SwingUtilities.invokeAndWait(() -> f[0].tabs.setSelectedIndex(2));
        ru.spmi.metcalc.report.Charts.Kind[] ks = {ru.spmi.metcalc.report.Charts.Kind.DEPTH_SPEED, ru.spmi.metcalc.report.Charts.Kind.TEMPERATURE,
                ru.spmi.metcalc.report.Charts.Kind.JOURNAL_SCATTER};
        for (int i = 0; i < ks.length; i++) {
            int k = i;
            SwingUtilities.invokeAndWait(() -> f[0].charts.select(ks[k]));
            shot(f[0], "13_chart_" + i);
        }
        SwingUtilities.invokeAndWait(() -> f[0].tabs.setSelectedIndex(4));
        shot(f[0], "14_showcase");

        ru.spmi.metcalc.ui.help.HelpFrame[] hf = new ru.spmi.metcalc.ui.help.HelpFrame[1];
        SwingUtilities.invokeAndWait(() -> { hf[0] = new ru.spmi.metcalc.ui.help.HelpFrame(store.references()); hf[0].setVisible(true);
            hf[0].show("Коэффициент теплоотдачи (10.3)"); });
        shot(hf[0], "15_help_formula");
        SwingUtilities.invokeAndWait(() -> hf[0].show("Теплосодержание заготовки (10.4)–(10.6)"));
        shot(hf[0], "16_help_enthalpy");
        SwingUtilities.invokeAndWait(() -> hf[0].show("Блок-схема алгоритма (ГОСТ 19.701-90)"));
        shot(hf[0], "17_help_flowchart");
        SwingUtilities.invokeAndWait(() -> hf[0].show("Таблицы методички 8.1–8.3, 9.1"));
        shot(hf[0], "18_help_tables");
        SwingUtilities.invokeAndWait(hf[0]::dispose);
        javax.imageio.ImageIO.write(ru.spmi.metcalc.ui.help.Flowchart.image(1.5), "png", new File(out, "19_flowchart_full.png"));

        ru.spmi.metcalc.service.AdminService as = new ru.spmi.metcalc.service.AdminService(store);
        javax.swing.JDialog[] dl = new javax.swing.JDialog[1];
        SwingUtilities.invokeAndWait(() -> { dl[0] = new ru.spmi.metcalc.ui.admin.ReferencesDialog(f[0], as, admin); dl[0].setModal(false); dl[0].setVisible(true);
            ((javax.swing.JTabbedPane) ((javax.swing.JPanel) dl[0].getContentPane()).getComponent(0)).setSelectedIndex(2); });
        shot(dl[0], "20_references");
        SwingUtilities.invokeAndWait(dl[0]::dispose);
        SwingUtilities.invokeAndWait(() -> { dl[0] = new ru.spmi.metcalc.ui.admin.UsersDialog(f[0], as, admin); dl[0].setModal(false); dl[0].setVisible(true); });
        shot(dl[0], "21_users");
        SwingUtilities.invokeAndWait(dl[0]::dispose);

        SwingUtilities.invokeAndWait(() -> { f[0].tabs.setSelectedIndex(0); f[0].calc.loadExample(); Theme.setDark(true); });
        shot(f[0], "07_calc_dark");
        SwingUtilities.invokeAndWait(() -> f[0].tabs.setSelectedIndex(1));
        shot(f[0], "22_scheme_dark");
        SwingUtilities.invokeAndWait(() -> Theme.setDark(false));
        System.exit(0);
    }

    private static NumField field(CalcPanel p, String name) {
        try {
            Field fl = CalcPanel.class.getDeclaredField(name);
            fl.setAccessible(true);
            return (NumField) fl.get(p);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void selectBottomTab(CalcPanel p, int i) {
        try {
            Field fl = CalcPanel.class.getDeclaredField("bottom");
            fl.setAccessible(true);
            ((javax.swing.JTabbedPane) fl.get(p)).setSelectedIndex(i);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void shot(Window w, String name) throws Exception {
        Thread.sleep(700);
        BufferedImage[] img = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            JRootPane rp = ((RootPaneContainer) w).getRootPane();
            int width = rp.getWidth(), height = rp.getHeight();
            img[0] = new BufferedImage(width * 2, height * 2, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img[0].createGraphics();
            g.scale(2, 2);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            rp.printAll(g);
            g.dispose();
        });
        ImageIO.write(img[0], "png", new File(out, name + ".png"));
        System.out.println("saved " + name);
    }
}
