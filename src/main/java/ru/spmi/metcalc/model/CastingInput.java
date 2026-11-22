package ru.spmi.metcalc.model;

/**
 * Исходные данные одного расчёта: глава 8 (параметры МНЛЗ), стык (выход из кристаллизатора)
 * и глава 10 (зона вторичного охлаждения). Значения по умолчанию — контрольный пример методички
 * (слябы 1,3 × 0,16 м, сталь Ст3сп, конвертер 140 т).
 */
public class CastingInput {
    // ----- общие -----
    private String title = "Контрольный пример: слэб 1300×160, Ст3сп";
    private InputMode mode = InputMode.MANUAL;

    // ----- агрегат и ковш -----
    private double heatMass = 140;          // садка M, т
    private double heatCycle = 45;          // цикл плавки τпл, мин
    private double cycleRatio = 1.5;        // кратность цикла разливки k

    // ----- заготовка и сталь -----
    private BilletType billetType = BilletType.SLAB_WIDE;
    private double width = 1.30;            // B, м
    private double thickness = 0.16;        // b, м
    private String steelGrade = "Ст3сп";
    private double carbon = 0.15;           // [C], %
    private double castingSpeed = 1.30;     // v, м/мин
    private double density = 7300;          // ρ, кг/м³
    private Integer strandsOverride;        // null — определить по (8.2)
    private CasterType casterTypeOverride;  // null — определить по глубине лунки

    // ----- выход из кристаллизатора -----
    private boolean estimateMouldExit = true;
    private double mouldLength = 1.0;       // lк, м
    private double underfill = 0.1;         // расстояние от мениска до верхней кромки, м
    private MouldType mouldType = MouldType.SMOOTH_CURVED;
    private double steelConductivity = 27;  // λм, Вт/(м·К)
    private double kzTemperature = 25;      // kз в (9.20), мм/мин^0,5
    private double kzShell = 30;            // kз в (9.28), мм/мин^0,5
    private double surfaceTempManual = 1091;// Tп, °C — если оценка выключена
    private double shellManual = 24.9;      // δт, мм — если оценка выключена

    // ----- зона вторичного охлаждения -----
    private double exitSurfaceTemp = 900;   // T″п, °C
    private double waterTemp = 20;          // Tв, °C
    private double alpha0 = 140;            // α₀, Вт/(м²·К)
    private double coefB = 37;              // опытный коэффициент B
    private double heatCapacity = 0.678;    // Cт, кДж/(кг·К)
    private double latentHeat = 270;        // ΔL, кДж/кг
    private ZoneLengthMethod zoneLengthMethod = ZoneLengthMethod.BY_LIQUID_DEPTH;
    private NozzleType nozzleType = NozzleType.FLAT_100;
    private int nozzlesPerRow = 2;          // форсунок в ряду с каждой стороны
    private double rollStep1 = 0.29, rollStep2 = 0.41, rollStep3 = 0.52; // шаг роликов по участкам, м
    private double plumeMargin = 0;         // δ в (10.17), м

    /** @return новый объект с данными контрольного примера методички */
    public static CastingInput controlExample() { return new CastingInput(); }

    /** @return независимая копия */
    public CastingInput copy() {
        CastingInput c = new CastingInput();
        c.title = title; c.mode = mode;
        c.heatMass = heatMass; c.heatCycle = heatCycle; c.cycleRatio = cycleRatio;
        c.billetType = billetType; c.width = width; c.thickness = thickness; c.steelGrade = steelGrade;
        c.carbon = carbon; c.castingSpeed = castingSpeed; c.density = density;
        c.strandsOverride = strandsOverride; c.casterTypeOverride = casterTypeOverride;
        c.estimateMouldExit = estimateMouldExit; c.mouldLength = mouldLength; c.underfill = underfill;
        c.mouldType = mouldType; c.steelConductivity = steelConductivity; c.kzTemperature = kzTemperature;
        c.kzShell = kzShell; c.surfaceTempManual = surfaceTempManual; c.shellManual = shellManual;
        c.exitSurfaceTemp = exitSurfaceTemp; c.waterTemp = waterTemp; c.alpha0 = alpha0; c.coefB = coefB;
        c.heatCapacity = heatCapacity; c.latentHeat = latentHeat; c.zoneLengthMethod = zoneLengthMethod;
        c.nozzleType = nozzleType; c.nozzlesPerRow = nozzlesPerRow;
        c.rollStep1 = rollStep1; c.rollStep2 = rollStep2; c.rollStep3 = rollStep3; c.plumeMargin = plumeMargin;
        return c;
    }

    /** @return шаги роликов по трём участкам ЗВО, м */
    public double[] rollSteps() { return new double[]{rollStep1, rollStep2, rollStep3}; }

    // ----- геттеры и сеттеры -----
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public InputMode getMode() { return mode; }
    public void setMode(InputMode mode) { this.mode = mode; }
    public double getHeatMass() { return heatMass; }
    public void setHeatMass(double heatMass) { this.heatMass = heatMass; }
    public double getHeatCycle() { return heatCycle; }
    public void setHeatCycle(double heatCycle) { this.heatCycle = heatCycle; }
    public double getCycleRatio() { return cycleRatio; }
    public void setCycleRatio(double cycleRatio) { this.cycleRatio = cycleRatio; }
    public BilletType getBilletType() { return billetType; }
    public void setBilletType(BilletType billetType) { this.billetType = billetType; }
    public double getWidth() { return width; }
    public void setWidth(double width) { this.width = width; }
    public double getThickness() { return thickness; }
    public void setThickness(double thickness) { this.thickness = thickness; }
    public String getSteelGrade() { return steelGrade; }
    public void setSteelGrade(String steelGrade) { this.steelGrade = steelGrade; }
    public double getCarbon() { return carbon; }
    public void setCarbon(double carbon) { this.carbon = carbon; }
    public double getCastingSpeed() { return castingSpeed; }
    public void setCastingSpeed(double castingSpeed) { this.castingSpeed = castingSpeed; }
    public double getDensity() { return density; }
    public void setDensity(double density) { this.density = density; }
    public Integer getStrandsOverride() { return strandsOverride; }
    public void setStrandsOverride(Integer strandsOverride) { this.strandsOverride = strandsOverride; }
    public CasterType getCasterTypeOverride() { return casterTypeOverride; }
    public void setCasterTypeOverride(CasterType casterTypeOverride) { this.casterTypeOverride = casterTypeOverride; }
    public boolean isEstimateMouldExit() { return estimateMouldExit; }
    public void setEstimateMouldExit(boolean estimateMouldExit) { this.estimateMouldExit = estimateMouldExit; }
    public double getMouldLength() { return mouldLength; }
    public void setMouldLength(double mouldLength) { this.mouldLength = mouldLength; }
    public double getUnderfill() { return underfill; }
    public void setUnderfill(double underfill) { this.underfill = underfill; }
    public MouldType getMouldType() { return mouldType; }
    public void setMouldType(MouldType mouldType) { this.mouldType = mouldType; }
    public double getSteelConductivity() { return steelConductivity; }
    public void setSteelConductivity(double steelConductivity) { this.steelConductivity = steelConductivity; }
    public double getKzTemperature() { return kzTemperature; }
    public void setKzTemperature(double kzTemperature) { this.kzTemperature = kzTemperature; }
    public double getKzShell() { return kzShell; }
    public void setKzShell(double kzShell) { this.kzShell = kzShell; }
    public double getSurfaceTempManual() { return surfaceTempManual; }
    public void setSurfaceTempManual(double surfaceTempManual) { this.surfaceTempManual = surfaceTempManual; }
    public double getShellManual() { return shellManual; }
    public void setShellManual(double shellManual) { this.shellManual = shellManual; }
    public double getExitSurfaceTemp() { return exitSurfaceTemp; }
    public void setExitSurfaceTemp(double exitSurfaceTemp) { this.exitSurfaceTemp = exitSurfaceTemp; }
    public double getWaterTemp() { return waterTemp; }
    public void setWaterTemp(double waterTemp) { this.waterTemp = waterTemp; }
    public double getAlpha0() { return alpha0; }
    public void setAlpha0(double alpha0) { this.alpha0 = alpha0; }
    public double getCoefB() { return coefB; }
    public void setCoefB(double coefB) { this.coefB = coefB; }
    public double getHeatCapacity() { return heatCapacity; }
    public void setHeatCapacity(double heatCapacity) { this.heatCapacity = heatCapacity; }
    public double getLatentHeat() { return latentHeat; }
    public void setLatentHeat(double latentHeat) { this.latentHeat = latentHeat; }
    public ZoneLengthMethod getZoneLengthMethod() { return zoneLengthMethod; }
    public void setZoneLengthMethod(ZoneLengthMethod zoneLengthMethod) { this.zoneLengthMethod = zoneLengthMethod; }
    public NozzleType getNozzleType() { return nozzleType; }
    public void setNozzleType(NozzleType nozzleType) { this.nozzleType = nozzleType; }
    public int getNozzlesPerRow() { return nozzlesPerRow; }
    public void setNozzlesPerRow(int nozzlesPerRow) { this.nozzlesPerRow = nozzlesPerRow; }
    public double getRollStep1() { return rollStep1; }
    public void setRollStep1(double rollStep1) { this.rollStep1 = rollStep1; }
    public double getRollStep2() { return rollStep2; }
    public void setRollStep2(double rollStep2) { this.rollStep2 = rollStep2; }
    public double getRollStep3() { return rollStep3; }
    public void setRollStep3(double rollStep3) { this.rollStep3 = rollStep3; }
    public double getPlumeMargin() { return plumeMargin; }
    public void setPlumeMargin(double plumeMargin) { this.plumeMargin = plumeMargin; }
}
