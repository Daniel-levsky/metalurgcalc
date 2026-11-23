package ru.spmi.metcalc.ui.admin;

import ru.spmi.metcalc.model.SteelGrade;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.repository.TableData;
import ru.spmi.metcalc.service.AdminService;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.Ui;
import ru.spmi.metcalc.util.Fmt;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Window;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Окно «Справочники»: марки стали с составом и таблицы методички. Скорости (8.1, 8.2) и предельное время
 * разливки (8.3) администратор может править — расчёт сразу берёт новые значения из базы.
 */
public class ReferencesDialog extends JDialog {
    private static final Map<String, String> HEADERS = Map.ofEntries(
            Map.entry("size_mm", "Сторона, мм"), Map.entry("thickness_mm", "Толщина, мм"), Map.entry("group_id", "Группа сталей"),
            Map.entry("v_min", "v мин, м/мин"), Map.entry("v_max", "v макс, м/мин"), Map.entry("capacity_t", "Вместимость ковша, т"),
            Map.entry("max_cast_min", "τmax, мин"), Map.entry("code", "Код"), Map.entry("name", "Название"),
            Map.entry("max_liquid_len_m", "Lmax, м"), Map.entry("b_coef_min", "B мин"), Map.entry("b_coef_max", "B макс"),
            Map.entry("caster_type_id", "Тип МНЛЗ"), Map.entry("mould_kind", "Кристаллизатор"), Map.entry("a", "A, кВт/м²"),
            Map.entry("m", "m"), Map.entry("id", "№"), Map.entry("symbol", "Символ"), Map.entry("description", "Описание"));

    private final AdminService admin;
    private final User user;

    /**
     * @param owner окно-владелец
     * @param admin сервис администрирования
     * @param user  текущий пользователь (править может только администратор)
     */
    public ReferencesDialog(Window owner, AdminService admin, User user) {
        super(owner, "Справочники", ModalityType.APPLICATION_MODAL);
        this.admin = admin;
        this.user = user;
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Марки стали", grades());
        tabs.addTab("8.1 Скорость: сортовые", table("billet_speeds", true));
        tabs.addTab("8.2 Скорость: слябы", table("slab_speeds", true));
        tabs.addTab("8.3 Время разливки", table("ladle_limits", true));
        tabs.addTab("Типы МНЛЗ", table("caster_types", false));
        tabs.addTab("9.1 Кристаллизаторы", table("mould_coefficients", false));
        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setBorder(new EmptyBorder(10, 12, 10, 12));
        root.add(tabs, BorderLayout.CENTER);
        JLabel hint = Ui.muted(user.isAdmin()
                ? "Значения таблиц 8.1–8.3 можно изменить двойным щелчком; расчёт сразу берёт их из базы. Каждое изменение пишется в журнал аудита."
                : "Просмотр. Изменять таблицы может только администратор.");
        root.add(hint, BorderLayout.SOUTH);
        setContentPane(root);
        setSize(900, 560);
        setLocationRelativeTo(owner);
    }

    private JScrollPane grades() {
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Марка", "Стандарт", "Группа", "C", "Si", "Mn", "Cr", "Ni", "Прочие", "Описание"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        try {
            for (SteelGrade g : admin.gradesList()) {
                Map<String, Double> c = new LinkedHashMap<>(g.composition());
                Object[] row = {g.name(), g.standard(), g.groupName(), pct(c.remove("C")), pct(c.remove("Si")), pct(c.remove("Mn")),
                        pct(c.remove("Cr")), pct(c.remove("Ni")), rest(c), g.description()};
                m.addRow(row);
            }
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
        JTable t = new JTable(m);
        t.setRowHeight(24);
        t.setAutoCreateRowSorter(true);
        t.getColumnModel().getColumn(9).setPreferredWidth(260);
        return new JScrollPane(t);
    }

    private static String pct(Double v) { return v == null ? "" : Fmt.num(v, 2); }

    private static String rest(Map<String, Double> c) {
        StringBuilder sb = new StringBuilder();
        c.forEach((k, v) -> sb.append(sb.length() > 0 ? ", " : "").append(k).append(" ").append(Fmt.num(v, 2)));
        return sb.toString();
    }

    private JScrollPane table(String name, boolean editable) {
        TableData data;
        try {
            data = admin.table(name);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
            data = new TableData(new String[0], List.of());
        }
        Model model = new Model(name, data, editable && user.isAdmin());
        JTable t = new JTable(model);
        t.setRowHeight(24);
        return new JScrollPane(t);
    }

    private final class Model extends AbstractTableModel {
        private final String table;
        private final TableData data;
        private final boolean editable;
        private final List<String> keys;

        Model(String table, TableData data, boolean editable) {
            this.table = table;
            this.data = data;
            this.editable = editable;
            this.keys = switch (table) {
                case "billet_speeds" -> List.of("size_mm");
                case "slab_speeds" -> List.of("group_id", "thickness_mm");
                case "ladle_limits" -> List.of("capacity_t");
                default -> List.of();
            };
        }

        @Override public int getRowCount() { return data.rows().size(); }
        @Override public int getColumnCount() { return data.columns().length; }
        @Override public String getColumnName(int c) { return HEADERS.getOrDefault(data.columns()[c], data.columns()[c]); }
        @Override
        public Object getValueAt(int r, int c) {
            Object v = data.rows().get(r)[c];
            return v instanceof Number n ? (Object) n.doubleValue() : v;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return !data.rows().isEmpty() && data.rows().get(0)[c] instanceof Number ? Double.class : String.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            String col = data.columns()[c];
            return editable && (col.equals("v_min") || col.equals("v_max") || col.equals("max_cast_min"));
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            try {
                double value = Fmt.parse(String.valueOf(v));
                Map<String, Double> key = new LinkedHashMap<>();
                for (String k : keys) key.put(k, ((Number) data.rows().get(r)[List.of(data.columns()).indexOf(k)]).doubleValue());
                admin.updateReference(user, table, key, data.columns()[c], value);
                data.rows().get(r)[c] = value;
                fireTableCellUpdated(r, c);
            } catch (java.text.ParseException e) {
                ErrorDialog.show(ReferencesDialog.this, new ru.spmi.metcalc.exception.AppException(ru.spmi.metcalc.model.ErrorCode.E002, "«" + v + "»"));
            } catch (RuntimeException e) {
                ErrorDialog.show(ReferencesDialog.this, e);
            }
        }
    }
}
