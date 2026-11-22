package ru.spmi.metcalc.ui.calc;

import ru.spmi.metcalc.ui.Ui;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Блок формы: заголовок и сетка «подпись — поле — единицы», под числовым полем — строка ошибки. */
class Section extends JPanel {
    private final JPanel grid = new JPanel(new GridBagLayout());
    private int row;

    Section(String title, String hint) {
        super(new BorderLayout());
        setOpaque(false);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.label(title, "h4"), BorderLayout.WEST);
        if (hint != null) {
            JLabel h = Ui.label(hint, "small");
            h.setForeground(UIManager.getColor("Label.disabledForeground"));
            head.add(h, BorderLayout.SOUTH);
        }
        head.setBorder(new EmptyBorder(0, 0, 6, 0));
        add(head, BorderLayout.NORTH);
        grid.setOpaque(false);
        add(grid, BorderLayout.CENTER);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIManager.getColor("Separator.foreground")),
                new EmptyBorder(12, 4, 14, 4)));
    }

    <T extends JComponent> T add(String label, T field, String unit) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row++;
        c.insets = new Insets(3, 0, 3, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        JLabel lb = new JLabel(label);
        lb.setPreferredSize(new Dimension(212, lb.getPreferredSize().height));
        lb.setLabelFor(field);
        if (field.getToolTipText() != null) lb.setToolTipText(field.getToolTipText());
        grid.add(lb, c);
        c.gridx = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        if (field instanceof JComboBox<?> || field instanceof JSpinner) {
            c.fill = GridBagConstraints.HORIZONTAL;
            field.setPreferredSize(new Dimension(196, field.getPreferredSize().height));
        } else if (field instanceof JTextField tf) {
            tf.setColumns(7);
        }
        grid.add(field, c);
        c.gridx = 2;
        c.insets = new Insets(3, 0, 3, 0);
        JLabel u = Ui.muted(unit == null ? "" : unit);
        u.setPreferredSize(new Dimension(72, u.getPreferredSize().height));
        grid.add(u, c);
        if (field instanceof NumField nf) addWide(nf.error);
        return field;
    }

    void addWide(JComponent comp) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row++;
        c.gridx = 0;
        c.gridwidth = 3;
        c.insets = new Insets(1, 0, 3, 0);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        grid.add(comp, c);
    }
}
