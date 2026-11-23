package ru.spmi.metcalc.ui.calc;

import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterResult;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.Check;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.CoolingResult;
import ru.spmi.metcalc.model.Equipment;
import ru.spmi.metcalc.model.InputMode;
import ru.spmi.metcalc.model.MouldType;
import ru.spmi.metcalc.model.NozzleType;
import ru.spmi.metcalc.model.SteelGrade;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.model.ZoneLengthMethod;
import ru.spmi.metcalc.report.ResultRows;
import ru.spmi.metcalc.service.CalculationService;
import ru.spmi.metcalc.ui.ErrorDialog;
import ru.spmi.metcalc.ui.Ui;
import ru.spmi.metcalc.util.Fmt;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static ru.spmi.metcalc.util.Fmt.num;

/**
 * Вкладка «Расчёт»: слева форма исходных данных с проверкой каждого поля, справа сводка,
 * таблица результатов, ход решения и замечания.
 */
public class CalcPanel extends JPanel {
    private static final String MANUAL = "— задать вручную —";
    private static final String AUTO = "определить автоматически";

    private final CalculationService service;
    private final Supplier<User> user;
    private final Consumer<String> status;

    private final Map<String, NumField> fields = new LinkedHashMap<>();
    private CastingInput current = CastingInput.controlExample();
    private CalculationResult result;
    private Long savedId;
    private boolean loading;

    // ----- форма -----
    private final JComboBox<Object> furnace = new JComboBox<>();
    private final NumField heatMass = field("heatMass", 0, 1);
    private final NumField heatCycle = field("heatCycle", 0, 1);
    private final NumField cycleRatio = field("cycleRatio", 1, 2);
    private final JComboBox<Object> strands = new JComboBox<>();
    private final JRadioButton slabWide = new JRadioButton("слэб B > 1200");
    private final JRadioButton slabNarrow = new JRadioButton("слэб B ≤ 1200");
    private final JRadioButton bloom = new JRadioButton("сортовая");
    private final JLabel typeError = new JLabel(" ");
    private final NumField width = field("width", 2, 3);
    private final NumField thickness = field("thickness", 2, 3);
    private final JComboBox<SteelGrade> grade = new JComboBox<>();
    private final NumField carbon = field("carbon", 2, 3);
    private final NumField speed = field("castingSpeed", 2, 2);
    private final JLabel speedHint = Ui.label(" ", "small");
    private final JCheckBox speedFromTable = new JCheckBox("Брать скорость из табл. 8.1 / 8.2 (середина диапазона)");
    private final JComboBox<Object> casterType = new JComboBox<>();
    private final JCheckBox estimate = new JCheckBox("Оценить по формулам 9.20 и 9.28", true);
    private final NumField mouldLength = field("mouldLength", 1, 2);
    private final NumField underfill = field("underfill", 2, 3);
    private final JComboBox<MouldType> mouldType = new JComboBox<>(MouldType.values());
    private final NumField kzT = field("kzTemperature", 0, 1);
    private final NumField kzShell = field("kzShell", 0, 1);
    private final NumField tpManual = field("surfaceTempManual", 0, 0);
    private final NumField shellManual = field("shellManual", 1, 1);
    private final NumField exitTemp = field("exitSurfaceTemp", 0, 0);
    private final NumField waterTemp = field("waterTemp", 0, 1);
    private final NumField alpha0 = field("alpha0", 0, 1);
    private final NumField coefB = field("coefB", 0, 1);
    private final JRadioButton byDepth = new JRadioButton(ZoneLengthMethod.BY_LIQUID_DEPTH.toString(), true);
    private final JRadioButton byRadius = new JRadioButton(ZoneLengthMethod.BY_RADIUS.toString());
    private final JComboBox<NozzleType> nozzleType = new JComboBox<>(NozzleType.values());
    private final JSpinner nozzlesPerRow = new JSpinner(new SpinnerNumberModel(2, 1, 6, 1));
    private final NumField roll1 = field("rollStep1", 2, 3);
    private final NumField roll2 = field("rollStep2", 2, 3);
    private final NumField roll3 = field("rollStep3", 2, 3);
    private final NumField density = field("density", 0, 0);
    private final NumField conductivity = field("steelConductivity", 0, 1);
    private final NumField heatCapacity = field("heatCapacity", 3, 3);
    private final NumField latentHeat = field("latentHeat", 0, 0);
    private final NumField plumeMargin = field("plumeMargin", 2, 3);
    private final JCheckBox autoSave = new JCheckBox("Сохранять в журнал", true);
    private final JLabel formStatus = new JLabel(" ");

    // ----- результаты -----
    private final JLabel resultStatus = new JLabel(" ");
    private final Ui.Card cardType = new Ui.Card("Тип МНЛЗ");
    private final Ui.Card cardStrands = new Ui.Card("Ручьёв");
    private final Ui.Card cardWater = new Ui.Card("Вода в ЗВО на ручей");
    private final Ui.Card cardNozzles = new Ui.Card("Форсунок на ручей");
    private final RowsModel rowsModel = new RowsModel();
    private final JTable table = new JTable(rowsModel);
    private final JEditorPane solution = new JEditorPane("text/html", "");
    private final JPanel checksList = new JPanel();
    private final JTabbedPane bottom = new JTabbedPane();

    /**
     * @param service сервис расчёта
     * @param user    текущий пользователь
     * @param status  вывод сообщений в строку состояния окна
     */
    public CalcPanel(CalculationService service, Supplier<User> user, Consumer<String> status) {
        super(new BorderLayout());
        this.service = service;
        this.user = user;
        this.status = status;
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildForm(), buildResults());
        split.setDividerLocation(530);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);
        loadLists();
        fill(current);
    }

    private static NumField field(String field, int min, int max) { return new NumField(field, min, max); }

    // =====================================================================================
    // Форма
    // =====================================================================================

    private JComponent buildForm() {
        for (NumField f : List.of(heatMass, heatCycle, cycleRatio, width, thickness, carbon, speed, mouldLength, underfill,
                kzT, kzShell, tpManual, shellManual, exitTemp, waterTemp, alpha0, coefB, roll1, roll2, roll3,
                density, conductivity, heatCapacity, latentHeat, plumeMargin)) {
            fields.put(f.rule().field(), f);
        }
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(new EmptyBorder(6, 14, 10, 12));

        Section s1 = new Section("Сталеплавильный агрегат и ковш", null);
        s1.add("Агрегат из витрины", furnace, null);
        s1.add("Садка агрегата M", heatMass, "т");
        s1.add("Цикл плавки τпл", heatCycle, "мин");
        s1.add("Кратность цикла разливки k", cycleRatio, "× τпл");
        s1.add("Число ручьёв n", strands, null);
        col.add(left(s1));

        Section s2 = new Section("Заготовка и сталь", null);
        Ui.group(slabWide, slabNarrow, bloom);
        s2.addWide(Ui.flow(slabWide, slabNarrow, bloom));
        typeError.setForeground(Ui.BAD);
        typeError.putClientProperty("FlatLaf.styleClass", "small");
        typeError.setVisible(false);
        s2.addWide(typeError);
        s2.add("Ширина B", width, "м");
        s2.add("Толщина b", thickness, "м");
        s2.add("Марка стали", grade, null);
        s2.add("Углерод [C]", carbon, "%");
        s2.add("Скорость вытягивания v", speed, "м/мин");
        speedHint.setForeground(UIManager.getColor("Label.disabledForeground"));
        s2.addWide(speedHint);
        s2.addWide(speedFromTable);
        s2.add("Тип МНЛЗ", casterType, null);
        col.add(left(s2));

        Section s3 = new Section("Выход из кристаллизатора", "Нужен для расчёта ЗВО; по умолчанию оценивается по (9.20) и (9.28)");
        s3.addWide(estimate);
        s3.add("Длина кристаллизатора lк", mouldLength, "м");
        s3.add("Недолив до верхней кромки", underfill, "м");
        s3.add("Тип кристаллизатора (A, m)", mouldType, null);
        s3.add("kз для температуры (9.20)", kzT, "мм/мин^½");
        s3.add("kз для корочки (9.28)", kzShell, "мм/мин^½");
        s3.add("Tп на выходе", tpManual, "°C");
        s3.add("δт на выходе", shellManual, "мм");
        col.add(left(s3));

        Section s4 = new Section("Зона вторичного охлаждения", null);
        s4.add("T″п на выходе из ЗВО", exitTemp, "°C");
        s4.add("Температура воды Tв", waterTemp, "°C");
        s4.add("Начальный коэффициент α₀", alpha0, "Вт/(м²·К)");
        s4.add("Опытный коэффициент B", coefB, "");
        Ui.group(byDepth, byRadius);
        s4.addWide(Ui.flow(new JLabel("Длина ЗВО:"), byDepth, byRadius));
        s4.add("Форсунки", nozzleType, null);
        s4.add("Форсунок в ряду с каждой стороны", nozzlesPerRow, "шт.");
        s4.add("Шаг роликов, участок I", roll1, "м");
        s4.add("Шаг роликов, участок II", roll2, "м");
        s4.add("Шаг роликов, участок III", roll3, "м");
        col.add(left(s4));

        Section s5 = new Section("Свойства стали и прочее", "Значения методички; менять обычно не нужно");
        s5.add("Плотность литой стали ρ", density, "кг/м³");
        s5.add("Теплопроводность λм", conductivity, "Вт/(м·К)");
        s5.add("Теплоёмкость Cт", heatCapacity, "кДж/(кг·К)");
        s5.add("Теплота кристаллизации ΔL", latentHeat, "кДж/кг");
        s5.add("Отступ факела от кромки δ", plumeMargin, "м");
        col.add(left(s5));

        JButton calc = Ui.primary("Рассчитать  F5");
        calc.addActionListener(e -> calculate());
        JButton reset = new JButton("Контрольный пример");
        reset.setToolTipText("Вернуть исходные данные контрольного примера методички");
        reset.addActionListener(e -> loadExample());
        JPanel actions = Ui.flow(calc, reset, autoSave);
        actions.setBorder(new EmptyBorder(12, 0, 4, 0));
        col.add(left(actions));
        formStatus.setBorder(new EmptyBorder(0, 8, 0, 0));
        col.add(left(formStatus));
        col.add(Box.createVerticalGlue());

        wireForm();

        JScrollPane sp = new JScrollPane(col);
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(0);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height + 600));
        return c;
    }

    private void wireForm() {
        strands.addItem(AUTO + " (8.2)");
        for (int i = 1; i <= 8; i++) strands.addItem(i);
        casterType.addItem(AUTO);
        for (CasterType t : CasterType.values()) casterType.addItem(t);
        casterType.setRenderer(shortRenderer());
        mouldType.setRenderer(shortRenderer());

        furnace.addActionListener(e -> {
            if (loading) return;
            if (furnace.getSelectedItem() instanceof Equipment eq) {
                heatMass.set(eq.capacityT());
                heatCycle.set(eq.cycleMin());
            }
            heatMass.setEditable(!(furnace.getSelectedItem() instanceof Equipment));
            heatCycle.setEditable(!(furnace.getSelectedItem() instanceof Equipment));
        });
        grade.addActionListener(e -> {
            if (loading) return;
            if (grade.getSelectedItem() instanceof SteelGrade g) carbon.set(g.carbon());
            updateSpeedHint();
        });
        Runnable section = () -> {
            if (loading) return;
            Double b = width.check(), t = thickness.check();
            if (b != null && t != null) select(BilletType.bySection(b, t));
            updateSpeedHint();
        };
        width.onChange(section);
        thickness.onChange(section);
        carbon.onChange(this::updateSpeedHint);
        for (JRadioButton r : List.of(slabWide, slabNarrow, bloom)) r.addActionListener(e -> updateSpeedHint());
        speedFromTable.addActionListener(e -> {
            speed.setEditable(!speedFromTable.isSelected());
            updateSpeedHint();
        });
        estimate.addActionListener(e -> updateEstimate());
        speed.onChange(this::updateSpeedHint);

        // любая правка после расчёта делает результаты устаревшими
        for (NumField f : fields.values()) f.onChange(this::markStale);
        for (JComboBox<?> c : List.of(furnace, strands, grade, casterType, mouldType, nozzleType)) c.addActionListener(e -> markStale());
        for (javax.swing.AbstractButton b : List.of(slabWide, slabNarrow, bloom, speedFromTable, estimate, byDepth, byRadius)) {
            b.addActionListener(e -> markStale());
        }
        nozzlesPerRow.addChangeListener(e -> markStale());
    }

    private static DefaultListCellRenderer shortRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, index, sel, focus);
                if (index < 0 && value != null) {
                    String s = value.toString();
                    setText(s.length() > 28 ? s.substring(0, 27) + "…" : s);
                    setToolTipText(s);
                }
                return this;
            }
        };
    }

    private void loadLists() {
        loading = true;
        try {
            for (Equipment e : service.furnaces()) furnace.addItem(e);
            furnace.addItem(MANUAL);
            for (SteelGrade g : service.grades()) grade.addItem(g);
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        } finally {
            loading = false;
        }
    }

    private void select(BilletType t) {
        (t == BilletType.SLAB_WIDE ? slabWide : t == BilletType.SLAB_NARROW ? slabNarrow : bloom).setSelected(true);
    }

    private BilletType billetType() {
        return slabWide.isSelected() ? BilletType.SLAB_WIDE : slabNarrow.isSelected() ? BilletType.SLAB_NARROW : BilletType.BLOOM;
    }

    /** Подсказка с рекомендованной скоростью по таблицам 8.1 / 8.2; при включённом флажке подставляет её. */
    private void updateSpeedHint() {
        if (loading) return;
        Double b = width.check(), t = thickness.check(), c = carbon.check();
        if (b == null || t == null || c == null) {
            speedHint.setText(" ");
            return;
        }
        try {
            double[] r = service.recommendedSpeed(billetType(), b, t, c);
            String table = billetType() == BilletType.BLOOM ? "табл. 8.1" : "табл. 8.2";
            if (speedFromTable.isSelected()) speed.set(Math.round((r[0] + r[1]) / 2 * 100) / 100.0);
            Double v = speed.check();
            boolean high = v != null && v > r[1] + 1e-9;
            speedHint.setForeground(high ? Ui.WARN : UIManager.getColor("Label.disabledForeground"));
            speedHint.setText("Рекомендуется " + Fmt.num(r[0], 2) + "…" + Fmt.num(r[1], 2) + " м/мин (" + table + ")"
                    + (high ? " — задано больше, будет замечание E-012" : ""));
        } catch (RuntimeException e) {
            speedHint.setText(" ");
        }
    }

    /** Отмечает, что показанные результаты не соответствуют изменённым исходным данным. */
    private void markStale() {
        if (loading || result == null) return;
        resultStatus.setIcon(Ui.dot(UIManager.getColor("Label.disabledForeground")));
        resultStatus.setText("Исходные данные изменены — нажмите «Рассчитать» (F5)");
    }

    private void updateEstimate() {
        boolean est = estimate.isSelected();
        for (NumField f : List.of(mouldLength, underfill, kzT, kzShell)) f.setEnabled(est);
        mouldType.setEnabled(est);
        tpManual.setEditable(!est);
        shellManual.setEditable(!est);
        tpManual.setToolTipText(est ? "Рассчитывается по (9.20)" : tpManual.rule().hint());
        shellManual.setToolTipText(est ? "Рассчитывается по (9.28)" : shellManual.rule().hint());
        tpManual.check();
        shellManual.check();
    }

    /**
     * Заполняет форму исходными данными.
     *
     * @param in исходные данные
     */
    public void fill(CastingInput in) {
        loading = true;
        try {
            current = in.copy();
            selectFurnace(in.getHeatMass(), in.getHeatCycle());
            heatMass.set(in.getHeatMass());
            heatCycle.set(in.getHeatCycle());
            boolean fromShowcase = furnace.getSelectedItem() instanceof Equipment;
            heatMass.setEditable(!fromShowcase);
            heatCycle.setEditable(!fromShowcase);
            cycleRatio.set(in.getCycleRatio());
            strands.setSelectedIndex(in.getStrandsOverride() == null ? 0 : in.getStrandsOverride());
            select(in.getBilletType());
            width.set(in.getWidth());
            thickness.set(in.getThickness());
            selectGrade(in.getSteelGrade());
            carbon.set(in.getCarbon());
            speed.set(in.getCastingSpeed());
            speedFromTable.setSelected(false);
            speed.setEditable(true);
            if (in.getCasterTypeOverride() == null) casterType.setSelectedIndex(0); else casterType.setSelectedItem(in.getCasterTypeOverride());
            estimate.setSelected(in.isEstimateMouldExit());
            mouldLength.set(in.getMouldLength());
            underfill.set(in.getUnderfill());
            mouldType.setSelectedItem(in.getMouldType());
            kzT.set(in.getKzTemperature());
            kzShell.set(in.getKzShell());
            tpManual.set(in.getSurfaceTempManual());
            shellManual.set(in.getShellManual());
            exitTemp.set(in.getExitSurfaceTemp());
            waterTemp.set(in.getWaterTemp());
            alpha0.set(in.getAlpha0());
            coefB.set(in.getCoefB());
            (in.getZoneLengthMethod() == ZoneLengthMethod.BY_RADIUS ? byRadius : byDepth).setSelected(true);
            nozzleType.setSelectedItem(in.getNozzleType());
            nozzlesPerRow.setValue(in.getNozzlesPerRow());
            roll1.set(in.getRollStep1());
            roll2.set(in.getRollStep2());
            roll3.set(in.getRollStep3());
            density.set(in.getDensity());
            conductivity.set(in.getSteelConductivity());
            heatCapacity.set(in.getHeatCapacity());
            latentHeat.set(in.getLatentHeat());
            plumeMargin.set(in.getPlumeMargin());
            typeError.setVisible(false);
            formStatus.setText(" ");
        } finally {
            loading = false;
        }
        updateEstimate();
        updateSpeedHint();
    }

    private void selectFurnace(double mass, double cycle) {
        for (int i = 0; i < furnace.getItemCount(); i++) {
            if (furnace.getItemAt(i) instanceof Equipment e && Math.abs(e.capacityT() - mass) < 1e-6 && Math.abs(e.cycleMin() - cycle) < 1e-6) {
                furnace.setSelectedIndex(i);
                return;
            }
        }
        furnace.setSelectedItem(MANUAL);
    }

    private void selectGrade(String name) {
        for (int i = 0; i < grade.getItemCount(); i++) {
            if (grade.getItemAt(i).name().equals(name)) {
                grade.setSelectedIndex(i);
                return;
            }
        }
    }

    /**
     * Читает форму. Ошибки отмечаются у полей.
     *
     * @return исходные данные или null, если есть ошибки ввода
     */
    public CastingInput readInput() {
        List<ValidationException> errors = new ArrayList<>();
        CastingInput in = current.copy();
        in.setMode(InputMode.MANUAL);
        in.setHeatMass(read(heatMass, errors, in.getHeatMass()));
        in.setHeatCycle(read(heatCycle, errors, in.getHeatCycle()));
        in.setCycleRatio(read(cycleRatio, errors, in.getCycleRatio()));
        in.setStrandsOverride(strands.getSelectedItem() instanceof Integer n ? n : null);
        in.setBilletType(billetType());
        in.setWidth(read(width, errors, in.getWidth()));
        in.setThickness(read(thickness, errors, in.getThickness()));
        if (grade.getSelectedItem() instanceof SteelGrade g) in.setSteelGrade(g.name());
        in.setCarbon(read(carbon, errors, in.getCarbon()));
        in.setCastingSpeed(read(speed, errors, in.getCastingSpeed()));
        in.setCasterTypeOverride(casterType.getSelectedItem() instanceof CasterType t ? t : null);
        in.setEstimateMouldExit(estimate.isSelected());
        in.setMouldLength(read(mouldLength, errors, in.getMouldLength()));
        in.setUnderfill(read(underfill, errors, in.getUnderfill()));
        in.setMouldType((MouldType) mouldType.getSelectedItem());
        in.setKzTemperature(read(kzT, errors, in.getKzTemperature()));
        in.setKzShell(read(kzShell, errors, in.getKzShell()));
        if (!estimate.isSelected()) {
            in.setSurfaceTempManual(read(tpManual, errors, in.getSurfaceTempManual()));
            in.setShellManual(read(shellManual, errors, in.getShellManual()));
        }
        in.setExitSurfaceTemp(read(exitTemp, errors, in.getExitSurfaceTemp()));
        in.setWaterTemp(read(waterTemp, errors, in.getWaterTemp()));
        in.setAlpha0(read(alpha0, errors, in.getAlpha0()));
        in.setCoefB(read(coefB, errors, in.getCoefB()));
        in.setZoneLengthMethod(byRadius.isSelected() ? ZoneLengthMethod.BY_RADIUS : ZoneLengthMethod.BY_LIQUID_DEPTH);
        in.setNozzleType((NozzleType) nozzleType.getSelectedItem());
        in.setNozzlesPerRow((Integer) nozzlesPerRow.getValue());
        in.setRollStep1(read(roll1, errors, in.getRollStep1()));
        in.setRollStep2(read(roll2, errors, in.getRollStep2()));
        in.setRollStep3(read(roll3, errors, in.getRollStep3()));
        in.setDensity(read(density, errors, in.getDensity()));
        in.setSteelConductivity(read(conductivity, errors, in.getSteelConductivity()));
        in.setHeatCapacity(read(heatCapacity, errors, in.getHeatCapacity()));
        in.setLatentHeat(read(latentHeat, errors, in.getLatentHeat()));
        in.setPlumeMargin(read(plumeMargin, errors, in.getPlumeMargin()));
        in.setTitle(title(in));

        typeError.setVisible(false);
        if (errors.isEmpty()) {
            for (ValidationException e : service.validate(in)) {
                errors.add(e);
                if ("billetType".equals(e.field())) {
                    typeError.setText("<html>" + e.code().code() + ": " + e.getMessage() + "</html>");
                    typeError.setVisible(true);
                } else if (fields.containsKey(e.field())) {
                    fields.get(e.field()).markError(e.code().code() + ": " + e.getMessage());
                }
            }
        }
        if (!errors.isEmpty()) {
            formStatus.setIcon(Ui.dot(Ui.BAD));
            formStatus.setForeground(Ui.BAD);
            formStatus.setText(errors.size() == 1 ? "Исправьте поле, отмеченное красным" : "Исправьте поля, отмеченные красным: " + errors.size());
            status.accept("Расчёт не выполнен: " + errors.get(0).code().code() + " — " + formStatus.getText().toLowerCase());
            JComponent first = fields.get(errors.get(0).field());
            if (first != null) {
                first.requestFocusInWindow();
                first.scrollRectToVisible(first.getBounds());
            }
            return null;
        }
        formStatus.setIcon(null);
        formStatus.setText(" ");
        return in;
    }

    private static double read(NumField f, List<ValidationException> errors, double fallback) {
        try {
            return f.value();
        } catch (ValidationException e) {
            errors.add(e);
            return fallback;
        }
    }

    private static String title(CastingInput in) {
        String kind = switch (in.getBilletType()) {
            case SLAB_WIDE, SLAB_NARROW -> "Слэб";
            case BLOOM -> "Заготовка";
        };
        return kind + " " + Math.round(in.getWidth() * 1000) + "×" + Math.round(in.getThickness() * 1000) + ", " + in.getSteelGrade()
                + ", v = " + Fmt.num(in.getCastingSpeed(), 2);
    }

    // =====================================================================================
    // Действия
    // =====================================================================================

    /** Проверяет форму, считает и (если включено) сохраняет в журнал. */
    public void calculate() {
        CastingInput in = readInput();
        if (in == null) return;
        boolean save = autoSave.isSelected();
        status.accept("Расчёт…");
        new SwingWorker<Object[], Void>() {
            @Override
            protected Object[] doInBackground() {
                CalculationResult r = service.calculate(in);
                Long id = save ? service.save(r, user.get()) : null;
                return new Object[]{r, id};
            }

            @Override
            protected void done() {
                try {
                    Object[] o = get();
                    current = in;
                    show((CalculationResult) o[0], (Long) o[1]);
                    if (o[1] != null) onSaved.run();
                } catch (java.util.concurrent.ExecutionException e) {
                    status.accept("Расчёт не выполнен");
                    ErrorDialog.show(CalcPanel.this, e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    /** Сохраняет последний результат в журнал, если он ещё не сохранён. */
    public void save() {
        if (result == null) {
            status.accept("Сначала выполните расчёт (F5)");
            return;
        }
        if (savedId != null) {
            status.accept("Этот расчёт уже в журнале: запись № " + savedId);
            return;
        }
        try {
            savedId = service.save(result, user.get());
            status.accept("Сохранено в журнал: запись № " + savedId);
            onSaved.run();
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    /** Загружает контрольный пример методички и сразу считает его (без сохранения). */
    public void loadExample() {
        fill(CastingInput.controlExample());
        CastingInput in = readInput();
        if (in == null) return;
        try {
            show(service.calculate(in), null);
            status.accept("Загружен контрольный пример методички (слэб 1,30 × 0,16 м, Ст3сп)");
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    /**
     * Открывает расчёт из журнала: заполняет форму и пересчитывает (запись в журнале не меняется).
     *
     * @param in исходные данные записи
     * @param id номер записи
     */
    public void open(CastingInput in, long id) {
        fill(in);
        CastingInput read = readInput();
        if (read == null) {
            status.accept("Запись № " + id + " открыта, но данные не проходят проверку — исправьте поля");
            return;
        }
        try {
            show(service.calculate(read), id);
            status.accept("Открыт расчёт № " + id + " из журнала");
        } catch (RuntimeException e) {
            ErrorDialog.show(this, e);
        }
    }

    private Runnable onSaved = () -> { };
    private final List<Consumer<CalculationResult>> resultListeners = new ArrayList<>();

    /** @param l кому сообщать о новом результате (схемы, графики) */
    public void addResultListener(Consumer<CalculationResult> l) {
        resultListeners.add(l);
        if (result != null) l.accept(result);
    }

    /**
     * Подставляет параметры оборудования из витрины в форму.
     *
     * @param e оборудование
     * @return что подставлено (для сообщения) или null, если подставлять нечего
     */
    public String applyEquipment(Equipment e) {
        String pic = e.picture() == null ? "" : e.picture();
        switch (pic) {
            case "CONVERTER", "EAF" -> {
                for (int i = 0; i < furnace.getItemCount(); i++) {
                    if (furnace.getItemAt(i) instanceof Equipment f && f.id() == e.id()) furnace.setSelectedIndex(i);
                }
                return "агрегат «" + e.name() + "»: M = " + Fmt.num(e.capacityT(), 0) + " т, τпл = " + Fmt.num(e.cycleMin(), 0) + " мин";
            }
            case "LADLE" -> {
                furnace.setSelectedItem(MANUAL);
                heatMass.set(e.capacityT());
                return "ковш «" + e.name() + "»: садка M = " + Fmt.num(e.capacityT(), 0) + " т";
            }
            case "VERTICAL" -> casterType.setSelectedItem(CasterType.VERTICAL);
            case "RADIAL" -> casterType.setSelectedItem(e.subtitle() != null && e.subtitle().contains("двухфаз")
                    ? CasterType.RADIAL_TWO_PHASE : CasterType.RADIAL_SOLID);
            case "CURVED" -> casterType.setSelectedItem(CasterType.CURVED);
            case "MOULD" -> mouldType.setSelectedItem(e.name().startsWith("Профил") ? MouldType.PROFILED_VERTICAL
                    : e.subtitle() != null && e.subtitle().contains("вертик") ? MouldType.SMOOTH_VERTICAL : MouldType.SMOOTH_CURVED);
            case "NOZZLE_FLAT" -> nozzleType.setSelectedItem(NozzleType.FLAT_100);
            case "NOZZLE_ROUND" -> nozzleType.setSelectedItem(NozzleType.ROUND_60);
            default -> {
                return null;
            }
        }
        return e.name() + " — " + (pic.startsWith("NOZZLE") ? "тип форсунок" : pic.equals("MOULD") ? "тип кристаллизатора" : "тип МНЛЗ");
    }

    /** @param r что сделать после сохранения в журнал (обновить вкладку «Журнал») */
    public void setOnSaved(Runnable r) { this.onSaved = r; }

    /** @return последний результат или null */
    public CalculationResult result() { return result; }

    // =====================================================================================
    // Результаты
    // =====================================================================================

    private JComponent buildResults() {
        JPanel right = new JPanel(new BorderLayout(0, 10));
        right.setBorder(new EmptyBorder(10, 12, 10, 14));

        JPanel cards = new JPanel(new GridLayout(1, 4, 10, 0));
        cards.setOpaque(false);
        cards.add(cardType);
        cards.add(cardStrands);
        cards.add(cardWater);
        cards.add(cardNozzles);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.label("Результаты", "h3"), BorderLayout.WEST);
        head.add(resultStatus, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(cards, BorderLayout.CENTER);
        right.add(top, BorderLayout.NORTH);

        table.setRowHeight(24);
        table.setShowHorizontalLines(true);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        int[] w = {26, 250, 64, 120, 80, 280};
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        table.getColumnModel().getColumn(0).setMaxWidth(28);
        RowRenderer renderer = new RowRenderer();
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setCellRenderer(renderer);
        JScrollPane tsp = new JScrollPane(table);

        solution.setEditable(false);
        JScrollPane ssp = new JScrollPane(solution);
        JPanel solPanel = new JPanel(new BorderLayout(0, 4));
        JButton copy = new JButton("Копировать");
        copy.setToolTipText("Скопировать ход решения как текст");
        copy.addActionListener(e -> copySolution());
        JPanel bar = new JPanel(new BorderLayout());
        bar.add(Ui.muted("Формулы методички с подставленными числами"), BorderLayout.WEST);
        bar.add(copy, BorderLayout.EAST);
        bar.setBorder(new EmptyBorder(4, 4, 0, 4));
        solPanel.add(bar, BorderLayout.NORTH);
        solPanel.add(ssp, BorderLayout.CENTER);

        checksList.setLayout(new BoxLayout(checksList, BoxLayout.Y_AXIS));
        checksList.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane csp = new JScrollPane(Ui.top(checksList));
        csp.setBorder(null);

        bottom.addTab("Ход решения", solPanel);
        bottom.addTab("Замечания", csp);
        bottom.setPreferredSize(new Dimension(100, 250));

        JSplitPane vs = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tsp, bottom);
        vs.setResizeWeight(0.62);
        vs.setBorder(null);
        right.add(vs, BorderLayout.CENTER);
        return right;
    }

    private void show(CalculationResult r, Long id) {
        result = r;
        savedId = id;
        CasterResult c = r.caster();
        CoolingResult z = r.cooling();
        String type = c.casterType().title().split("[, ]", 2)[0];
        cardType.set(type, c.radius() > 0 ? "R = H = " + num(c.radius(), 1) + " м" : "H = " + num(c.height(), 1) + " м");
        cardStrands.set(String.valueOf(c.strands()), "Lл = " + num(c.liquidDepth(), 1) + " м");
        cardWater.set(num(z.waterFlow(), 1) + " м³/ч", "αΣ = " + num(z.alphaSum(), 0) + " Вт/(м²·К)");
        cardNozzles.set(String.valueOf(z.nozzles()), z.rollGapsTotal() + " промежутков");

        long warn = r.count(CheckLevel.WARNING), err = r.count(CheckLevel.ERROR);
        resultStatus.setIcon(Ui.dot(Ui.color(r.status())));
        resultStatus.setText(plural(warn, "замечание", "замечания", "замечаний") + " · " + plural(err, "ошибка", "ошибки", "ошибок"));
        rowsModel.set(ResultRows.of(r));
        solution.setText(SolutionHtml.of(r.steps()));
        solution.setCaretPosition(0);
        fillChecks(r.checks());
        bottom.setTitleAt(1, "Замечания (" + (warn + err) + ")");

        if (r.mouldExit().estimated()) {
            loading = true;
            tpManual.set(r.mouldExit().surfaceTempC());
            shellManual.set(r.mouldExit().shellMm());
            loading = false;
        }
        for (Consumer<CalculationResult> l : resultListeners) l.accept(r);
        status.accept(id != null ? "Расчёт выполнен и сохранён в журнал: запись № " + id
                : "Расчёт выполнен" + (r.status() == CheckLevel.ERROR ? " с ошибками — см. «Замечания»" : ""));
    }

    private void fillChecks(List<Check> checks) {
        checksList.removeAll();
        boolean any = false;
        for (Check c : checks) {
            JLabel l = new JLabel("<html><b>" + c.code().code() + " · " + c.code().title() + "</b><br>" + escape(c.message())
                    + "<br><span style='color:gray'>Что делать: " + escape(c.code().recommendation()) + "</span></html>",
                    Ui.dot(Ui.color(c.level())), JLabel.LEFT);
            l.setVerticalTextPosition(JLabel.TOP);
            l.setBorder(new EmptyBorder(4, 0, 8, 0));
            l.setAlignmentX(0);
            checksList.add(l);
            any = true;
        }
        if (!any) {
            JLabel ok = new JLabel("Замечаний нет: все проверки пройдены", Ui.dot(Ui.GOOD), JLabel.LEFT);
            checksList.add(ok);
        }
        checksList.revalidate();
        checksList.repaint();
    }

    private void copySolution() {
        if (result == null) return;
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(SolutionHtml.plain(result.steps())), null);
        status.accept("Ход решения скопирован в буфер обмена");
    }

    static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String plural(long n, String one, String few, String many) {
        long m10 = n % 10, m100 = n % 100;
        String w = m10 == 1 && m100 != 11 ? one : m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14) ? few : many;
        return n + " " + w;
    }

    /** Модель таблицы результатов. */
    private static final class RowsModel extends AbstractTableModel {
        private static final String[] COLS = {"", "Величина", "Обозн.", "Значение", "Ед.", "Пояснение / проверка"};
        private List<ResultRows.Row> rows = List.of();

        void set(List<ResultRows.Row> r) {
            rows = r;
            fireTableDataChanged();
        }

        ResultRows.Row row(int i) { return rows.get(i); }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            ResultRows.Row row = rows.get(r);
            return switch (c) {
                case 0 -> "";
                case 1 -> row.name();
                case 2 -> row.symbol();
                case 3 -> row.value();
                case 4 -> row.unit();
                default -> row.note();
            };
        }
    }

    /** Отрисовка строк: заголовки этапов жирным, статус цветной точкой, значение жирным справа. */
    private final class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, row, col);
            ResultRows.Row r = rowsModel.row(row);
            Font f = t.getFont();
            setIcon(null);
            setToolTipText(null);
            setHorizontalAlignment(col == 3 ? RIGHT : LEFT);
            setForeground(sel ? t.getSelectionForeground() : t.getForeground());
            if (r.header()) {
                setFont(f.deriveFont(Font.BOLD));
                if (!sel) setBackground(UIManager.getColor("TableHeader.background"));
                return this;
            }
            if (!sel) setBackground(t.getBackground());
            setFont(col == 3 ? f.deriveFont(Font.BOLD) : f);
            if (col == 0) {
                setIcon(Ui.dot(Ui.color(r.level())));
                setHorizontalAlignment(CENTER);
            }
            if (col == 5) {
                if (!sel) setForeground(r.level() == CheckLevel.OK ? UIManager.getColor("Label.disabledForeground") : Ui.color(r.level()));
                setToolTipText(r.note());
            }
            return this;
        }
    }
}
