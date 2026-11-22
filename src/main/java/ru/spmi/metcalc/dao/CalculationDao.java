package ru.spmi.metcalc.dao;

import ru.spmi.metcalc.exception.DataAccessException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.CasterType;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.Check;
import ru.spmi.metcalc.model.CheckLevel;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.InputMode;
import ru.spmi.metcalc.model.JournalRow;
import ru.spmi.metcalc.model.MouldType;
import ru.spmi.metcalc.model.NozzleType;
import ru.spmi.metcalc.model.ZoneLengthMethod;
import ru.spmi.metcalc.repository.CalculationRepository;
import ru.spmi.metcalc.repository.ReferenceRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Журнал расчётов: сохранение (исходные данные + снимок результата + замечания) одной транзакцией,
 * чтение, поиск, удаление и статистика. Реализация {@link CalculationRepository} на SQLite.
 */
public class CalculationDao implements CalculationRepository {
    private static final String INSERT_CALC = """
            INSERT INTO calculations(user_id, created_at, title, input_mode, steel_grade_id, caster_type_id, mould_coef_id,
              carbon_pct, heat_mass, heat_cycle, cycle_ratio, billet_type, width, thickness, casting_speed, density,
              strands_override, estimate_mould_exit, mould_length, underfill, steel_conductivity, kz_temperature, kz_shell,
              surface_temp_manual, shell_manual, exit_surface_temp, water_temp, alpha0, coef_b, heat_capacity, latent_heat,
              zone_length_method, nozzle_type, nozzles_per_row, roll_step1, roll_step2, roll_step3, plume_margin)
            VALUES (?, COALESCE(?, datetime('now','localtime')), ?,?,?,?,(SELECT id FROM mould_coefficients WHERE code = ?),
              ?,?,?,?,?,?,?,?,?, ?,?,?,?,?,?,?, ?,?,?,?,?,?,?,?, ?,?,?,?,?,?,?)""";

    private final Database db;
    private final ReferenceRepository refs;

    /**
     * @param db   база данных
     * @param refs справочники (для поиска марки стали)
     */
    public CalculationDao(Database db, ReferenceRepository refs) {
        this.db = db;
        this.refs = refs;
    }

    /**
     * Сохраняет расчёт.
     *
     * @param r         результат расчёта
     * @param userId    автор или null
     * @param createdAt дата (гггг-ММ-дд чч:мм:сс) или null — текущая
     * @return идентификатор записи
     */
    public long save(CalculationResult r, Long userId, String createdAt) {
        return db.inTransaction(c -> insert(c, r, userId, createdAt));
    }

    /**
     * Сохраняет несколько расчётов одной транзакцией (генерация, импорт).
     *
     * @param results результаты
     * @param userId  автор
     * @param dates   даты для каждой записи (или null)
     * @return число сохранённых записей
     */
    public int saveAll(List<CalculationResult> results, Long userId, List<String> dates) {
        return db.inTransaction(c -> {
            for (int i = 0; i < results.size(); i++) insert(c, results.get(i), userId, dates == null ? null : dates.get(i));
            return results.size();
        });
    }

    private long insert(Connection c, CalculationResult r, Long userId, String createdAt) throws SQLException {
        CastingInput in = r.input();
        long id;
        try (PreparedStatement ps = c.prepareStatement(INSERT_CALC, Statement.RETURN_GENERATED_KEYS)) {
            int i = 1;
            if (userId == null) ps.setNull(i++, Types.INTEGER); else ps.setLong(i++, userId);
            ps.setString(i++, createdAt);
            ps.setString(i++, in.getTitle());
            ps.setString(i++, in.getMode().name());
            Long grade = refs.gradeId(in.getSteelGrade());
            if (grade == null) ps.setNull(i++, Types.INTEGER); else ps.setLong(i++, grade);
            if (in.getCasterTypeOverride() == null) ps.setNull(i++, Types.INTEGER); else ps.setInt(i++, in.getCasterTypeOverride().ordinal() + 1);
            ps.setString(i++, in.getMouldType().name());
            ps.setDouble(i++, in.getCarbon());
            ps.setDouble(i++, in.getHeatMass());
            ps.setDouble(i++, in.getHeatCycle());
            ps.setDouble(i++, in.getCycleRatio());
            ps.setString(i++, in.getBilletType().name());
            ps.setDouble(i++, in.getWidth());
            ps.setDouble(i++, in.getThickness());
            ps.setDouble(i++, in.getCastingSpeed());
            ps.setDouble(i++, in.getDensity());
            if (in.getStrandsOverride() == null) ps.setNull(i++, Types.INTEGER); else ps.setInt(i++, in.getStrandsOverride());
            ps.setInt(i++, in.isEstimateMouldExit() ? 1 : 0);
            ps.setDouble(i++, in.getMouldLength());
            ps.setDouble(i++, in.getUnderfill());
            ps.setDouble(i++, in.getSteelConductivity());
            ps.setDouble(i++, in.getKzTemperature());
            ps.setDouble(i++, in.getKzShell());
            ps.setDouble(i++, in.getSurfaceTempManual());
            ps.setDouble(i++, in.getShellManual());
            ps.setDouble(i++, in.getExitSurfaceTemp());
            ps.setDouble(i++, in.getWaterTemp());
            ps.setDouble(i++, in.getAlpha0());
            ps.setDouble(i++, in.getCoefB());
            ps.setDouble(i++, in.getHeatCapacity());
            ps.setDouble(i++, in.getLatentHeat());
            ps.setString(i++, in.getZoneLengthMethod().name());
            ps.setString(i++, in.getNozzleType().name());
            ps.setInt(i++, in.getNozzlesPerRow());
            ps.setDouble(i++, in.getRollStep1());
            ps.setDouble(i++, in.getRollStep2());
            ps.setDouble(i++, in.getRollStep3());
            ps.setDouble(i, in.getPlumeMargin());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                k.next();
                id = k.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO calc_results(calc_id, result_type_id, strands, strands_raw, liquid_depth, liquid_depth_stat, radius,
                  surface_temp, shell_mm, enthalpy_in, alpha_sum, specific_water, water_flow, roll_gaps_total, nozzles, status)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""")) {
            ps.setLong(1, id);
            ps.setInt(2, r.caster().casterType().ordinal() + 1);
            ps.setInt(3, r.caster().strands());
            ps.setDouble(4, r.caster().strandsRaw());
            ps.setDouble(5, r.caster().liquidDepth());
            ps.setDouble(6, r.caster().liquidDepthStat());
            ps.setDouble(7, r.caster().radius());
            ps.setDouble(8, r.mouldExit().surfaceTempC());
            ps.setDouble(9, r.mouldExit().shellMm());
            ps.setDouble(10, r.cooling().enthalpyIn());
            ps.setDouble(11, r.cooling().alphaSum());
            ps.setDouble(12, r.cooling().specificWater());
            ps.setDouble(13, r.cooling().waterFlow());
            ps.setInt(14, r.cooling().rollGapsTotal());
            ps.setInt(15, r.cooling().nozzles());
            ps.setString(16, r.status().name());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO calc_warnings(calc_id, code, level, message) VALUES (?,?,?,?)")) {
            for (Check ch : r.checks()) {
                ps.setLong(1, id);
                ps.setString(2, ch.code().code());
                ps.setString(3, ch.level().name());
                ps.setString(4, ch.message());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return id;
    }

    /** @return все строки журнала, новые сверху */
    public List<JournalRow> journal() { return search(null); }

    /**
     * Поиск в журнале по названию, марке или автору (оператор LIKE).
     *
     * @param text строка поиска или null — все записи
     * @return найденные строки, новые сверху
     */
    public List<JournalRow> search(String text) {
        String sql = "SELECT * FROM v_journal" + (text == null || text.isBlank() ? "" :
                " WHERE title LIKE ? OR grade LIKE ? OR author LIKE ?") + " ORDER BY created_at DESC, id DESC";
        List<JournalRow> out = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            if (text != null && !text.isBlank()) {
                String p = "%" + text.trim() + "%";
                ps.setString(1, p); ps.setString(2, p); ps.setString(3, p);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new JournalRow(rs.getLong("id"), rs.getString("created_at"), rs.getString("title"),
                            rs.getString("author"), InputMode.parse(rs.getString("input_mode")), rs.getString("grade"),
                            rs.getDouble("width"), rs.getDouble("thickness"), rs.getDouble("casting_speed"),
                            rs.getInt("strands"), rs.getDouble("liquid_depth"), rs.getDouble("radius"),
                            rs.getDouble("water_flow"), rs.getInt("nozzles"), CheckLevel.valueOf(rs.getString("status")),
                            rs.getString("caster_type")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение журнала", e);
        }
        return out;
    }

    /**
     * Загружает исходные данные сохранённого расчёта, чтобы открыть его во вкладке «Расчёт».
     *
     * @param id идентификатор
     * @return исходные данные, если запись есть
     */
    public Optional<CastingInput> load(long id) {
        String sql = """
                SELECT c.*, g.name AS grade, m.code AS mould_code, t.code AS type_code
                FROM calculations c
                JOIN mould_coefficients m ON m.id = c.mould_coef_id
                LEFT JOIN steel_grades g ON g.id = c.steel_grade_id
                LEFT JOIN caster_types t ON t.id = c.caster_type_id
                WHERE c.id = ?""";
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                CastingInput in = new CastingInput();
                in.setTitle(rs.getString("title"));
                in.setMode(InputMode.parse(rs.getString("input_mode")));
                in.setSteelGrade(rs.getString("grade"));
                in.setCarbon(rs.getDouble("carbon_pct"));
                String type = rs.getString("type_code");
                in.setCasterTypeOverride(type == null ? null : CasterType.valueOf(type));
                in.setMouldType(MouldType.valueOf(rs.getString("mould_code")));
                in.setHeatMass(rs.getDouble("heat_mass"));
                in.setHeatCycle(rs.getDouble("heat_cycle"));
                in.setCycleRatio(rs.getDouble("cycle_ratio"));
                in.setBilletType(BilletType.valueOf(rs.getString("billet_type")));
                in.setWidth(rs.getDouble("width"));
                in.setThickness(rs.getDouble("thickness"));
                in.setCastingSpeed(rs.getDouble("casting_speed"));
                in.setDensity(rs.getDouble("density"));
                int so = rs.getInt("strands_override");
                in.setStrandsOverride(rs.wasNull() ? null : so);
                in.setEstimateMouldExit(rs.getInt("estimate_mould_exit") == 1);
                in.setMouldLength(rs.getDouble("mould_length"));
                in.setUnderfill(rs.getDouble("underfill"));
                in.setSteelConductivity(rs.getDouble("steel_conductivity"));
                in.setKzTemperature(rs.getDouble("kz_temperature"));
                in.setKzShell(rs.getDouble("kz_shell"));
                in.setSurfaceTempManual(rs.getDouble("surface_temp_manual"));
                in.setShellManual(rs.getDouble("shell_manual"));
                in.setExitSurfaceTemp(rs.getDouble("exit_surface_temp"));
                in.setWaterTemp(rs.getDouble("water_temp"));
                in.setAlpha0(rs.getDouble("alpha0"));
                in.setCoefB(rs.getDouble("coef_b"));
                in.setHeatCapacity(rs.getDouble("heat_capacity"));
                in.setLatentHeat(rs.getDouble("latent_heat"));
                in.setZoneLengthMethod(ZoneLengthMethod.valueOf(rs.getString("zone_length_method")));
                in.setNozzleType(NozzleType.valueOf(rs.getString("nozzle_type")));
                in.setNozzlesPerRow(rs.getInt("nozzles_per_row"));
                in.setRollStep1(rs.getDouble("roll_step1"));
                in.setRollStep2(rs.getDouble("roll_step2"));
                in.setRollStep3(rs.getDouble("roll_step3"));
                in.setPlumeMargin(rs.getDouble("plume_margin"));
                return Optional.of(in);
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение расчёта " + id, e);
        }
    }

    /**
     * Удаляет расчёты; результаты и замечания удаляются каскадно (ON DELETE CASCADE).
     *
     * @param ids идентификаторы
     * @return число удалённых записей
     */
    public int delete(List<Long> ids) {
        return db.inTransaction(c -> {
            int n = 0;
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM calculations WHERE id = ?")) {
                for (long id : ids) {
                    ps.setLong(1, id);
                    n += ps.executeUpdate();
                }
            }
            return n;
        });
    }

    /** @return число записей в журнале */
    public int count() {
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT COUNT(*) FROM calculations");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "подсчёт записей", e);
        }
    }

    /**
     * Статистика по маркам стали (GROUP BY с агрегатными функциями) — для сводного отчёта.
     *
     * @return марка → {число расчётов, средняя Lл, средний расход воды}
     */
    public Map<String, double[]> statsByGrade() {
        String sql = """
                SELECT COALESCE(grade, '—') AS grade, COUNT(*) AS n, AVG(liquid_depth) AS ll, AVG(water_flow) AS w
                FROM v_journal GROUP BY grade ORDER BY n DESC""";
        Map<String, double[]> out = new LinkedHashMap<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.put(rs.getString("grade"), new double[]{rs.getInt("n"), rs.getDouble("ll"), rs.getDouble("w")});
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "статистика", e);
        }
        return out;
    }

    /**
     * @param id расчёт
     * @return замечания и ошибки сохранённого расчёта
     */
    public List<String[]> warnings(long id) {
        List<String[]> out = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT code, level, message FROM calc_warnings WHERE calc_id = ? ORDER BY id")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new String[]{rs.getString(1), rs.getString(2), rs.getString(3)});
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение замечаний", e);
        }
        return out;
    }
}
