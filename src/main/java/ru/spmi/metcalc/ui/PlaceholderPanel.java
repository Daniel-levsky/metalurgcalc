package ru.spmi.metcalc.ui;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.GridBagLayout;

/** Заглушка вкладки, которая будет сделана на следующих этапах. */
public class PlaceholderPanel extends JPanel {
    /**
     * @param what  что будет на вкладке
     * @param stage на каком этапе
     */
    public PlaceholderPanel(String what, String stage) {
        super(new GridBagLayout());
        JLabel l = new JLabel("<html><div style='text-align:center'>" + what + "<br><br>"
                + "<span style='color:gray'>Вкладка появится на " + stage.replace("этап", "этапе") + "</span></div></html>",
                SwingConstants.CENTER);
        l.putClientProperty("FlatLaf.styleClass", "large");
        add(l);
    }
}
