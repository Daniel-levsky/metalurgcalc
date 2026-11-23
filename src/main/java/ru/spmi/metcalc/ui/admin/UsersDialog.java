package ru.spmi.metcalc.ui.admin;

import ru.spmi.metcalc.model.Role;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.service.AdminService;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.Ui;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Window;
import java.util.List;

/** Окно «Пользователи» (только администратор): роли, снятие блокировки, журнал аудита. */
public class UsersDialog extends JDialog {
    private final AdminService admin;
    private final User me;
    private final DefaultTableModel users = new DefaultTableModel(
            new Object[]{"Логин", "ФИО", "Роль", "Зарегистрирован", "Неудачных попыток", "Заблокирован до"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel audit = new DefaultTableModel(new Object[]{"Время", "Пользователь", "Действие", "Подробности"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable userTable = new JTable(users);
    private List<User> list = List.of();

    /**
     * @param owner окно-владелец
     * @param admin сервис администрирования
     * @param me    текущий администратор
     */
    public UsersDialog(Window owner, AdminService admin, User me) {
        super(owner, "Пользователи", ModalityType.APPLICATION_MODAL);
        this.admin = admin;
        this.me = me;
        userTable.setRowHeight(24);
        userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JButton toAdmin = new JButton("Сделать администратором");
        toAdmin.addActionListener(e -> role(Role.ADMIN));
        JButton toUser = new JButton("Сделать пользователем");
        toUser.addActionListener(e -> role(Role.USER));
        JButton unlock = new JButton("Снять блокировку");
        unlock.addActionListener(e -> unlock());
        JPanel up = new JPanel(new BorderLayout(0, 8));
        up.add(new JScrollPane(userTable), BorderLayout.CENTER);
        up.add(Ui.flow(toAdmin, toUser, unlock, Ui.muted("Собственную роль изменить нельзя — администратор в системе остаётся всегда.")), BorderLayout.SOUTH);
        JTable at = new JTable(audit);
        at.setRowHeight(22);
        at.getColumnModel().getColumn(3).setPreferredWidth(420);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Учётные записи", up);
        tabs.addTab("Журнал аудита", new JScrollPane(at));
        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(new EmptyBorder(10, 12, 10, 12));
        root.add(tabs);
        setContentPane(root);
        setSize(980, 560);
        setLocationRelativeTo(owner);
        reload();
    }

    private void reload() {
        try {
            list = admin.users();
            users.setRowCount(0);
            for (User u : list) {
                users.addRow(new Object[]{u.login(), u.fullName(), u.isAdmin() ? "администратор" : "пользователь", u.createdAt(),
                        u.failedAttempts(), u.lockedUntil() == null ? "" : u.lockedUntil().replace('T', ' ')});
            }
            audit.setRowCount(0);
            for (String[] a : admin.audit(500)) audit.addRow(a);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private User selected() {
        int i = userTable.getSelectedRow();
        return i < 0 ? null : list.get(userTable.convertRowIndexToModel(i));
    }

    private void role(Role r) {
        User u = selected();
        if (u == null) return;
        try {
            admin.setRole(me, u, r);
            reload();
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private void unlock() {
        User u = selected();
        if (u == null) return;
        try {
            admin.unlock(me, u);
            reload();
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }
}
