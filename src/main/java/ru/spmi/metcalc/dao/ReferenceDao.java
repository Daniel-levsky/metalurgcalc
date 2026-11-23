package ru.spmi.metcalc.dao;

import ru.spmi.metcalc.calc.MethodologyTables;
import ru.spmi.metcalc.exception.DataAccessException;
import ru.spmi.metcalc.model.BilletType;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.SteelGrade;
import ru.spmi.metcalc.repository.ReferenceRepository;
import ru.spmi.metcalc.repository.TableData;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Справочники: марки стали с составом и таблицы методички 8.1–8.3.
 * Реализация {@link ReferenceRepository} на SQLite; расчёт берёт таблицы 8.1–8.3 прямо из БД.
 */
public class ReferenceDao implements ReferenceRepository {
    private final Database db;

    /** @param db база данных */
    public ReferenceDao(Database db) { this.db = db; }

    /** @return марки стали с химическим составом, по названию */
    public List<SteelGrade> grades() {
        String sql = """
                SELECT g.id, g.name, g.standard, g.group_id, sg.name AS group_name, g.description, e.symbol, c.content_pct
                FROM steel_grades g
                JOIN steel_groups sg ON sg.id = g.group_id
                LEFT JOIN grade_composition c ON c.grade_id = g.id
                LEFT JOIN elements e ON e.id = c.element_id
                ORDER BY g.id, e.id""";
        Map<Long, SteelGrade> map = new LinkedHashMap<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong("id");
                SteelGrade g = map.computeIfAbsent(id, k -> {
                    try {
                        return new SteelGrade(k, rs.getString("name"), rs.getString("standard"), rs.getInt("group_id"),
                                rs.getString("group_name"), rs.getString("description"), new LinkedHashMap<>());
                    } catch (SQLException e) {
                        throw new IllegalStateException(e);
                    }
                });
                String sym = rs.getString("symbol");
                if (sym != null) g.composition().put(sym, rs.getDouble("content_pct"));
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение марок стали", e);
        }
        return new ArrayList<>(map.values());
    }

    /**
     * @param name марка
     * @return идентификатор марки или null
     */
    public Long gradeId(String name) {
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT id FROM steel_grades WHERE name = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "поиск марки", e);
        }
    }

    /**
     * Читает любую справочную таблицу целиком для окна «Справочники».
     *
     * @param table имя таблицы из белого списка
     * @return заголовки и строки
     */
    public TableData table(String table) {
        if (!List.of("billet_speeds", "slab_speeds", "ladle_limits", "caster_types", "mould_coefficients", "elements", "steel_groups").contains(table)) {
            throw new IllegalArgumentException("таблица не разрешена: " + table);
        }
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT * FROM " + table); ResultSet rs = ps.executeQuery()) {
            int n = rs.getMetaData().getColumnCount();
            String[] cols = new String[n];
            for (int i = 0; i < n; i++) cols[i] = rs.getMetaData().getColumnName(i + 1);
            List<Object[]> rows = new ArrayList<>();
            while (rs.next()) {
                Object[] r = new Object[n];
                for (int i = 0; i < n; i++) r[i] = rs.getObject(i + 1);
                rows.add(r);
            }
            return new TableData(cols, rows);
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение таблицы " + table, e);
        }
    }

    /** Изменяемые таблицы: ключевые столбцы и столбцы значений. */
    private static final Map<String, List<List<String>>> EDITABLE = Map.of(
            "billet_speeds", List.of(List.of("size_mm"), List.of("v_min", "v_max")),
            "slab_speeds", List.of(List.of("group_id", "thickness_mm"), List.of("v_min", "v_max")),
            "ladle_limits", List.of(List.of("capacity_t"), List.of("max_cast_min")));

    @Override
    public void updateValue(String table, Map<String, Double> key, String column, double value) {
        List<List<String>> spec = EDITABLE.get(table);
        if (spec == null || !spec.get(1).contains(column) || !key.keySet().equals(new java.util.HashSet<>(spec.get(0)))) {
            throw new IllegalArgumentException("изменение не разрешено: " + table + "." + column);
        }
        StringBuilder sql = new StringBuilder("UPDATE " + table + " SET " + column + " = ? WHERE ");
        List<String> keys = spec.get(0);
        for (int i = 0; i < keys.size(); i++) sql.append(i > 0 ? " AND " : "").append(keys.get(i)).append(" = ?");
        try (PreparedStatement ps = db.connection().prepareStatement(sql.toString())) {
            ps.setDouble(1, value);
            for (int i = 0; i < keys.size(); i++) ps.setDouble(i + 2, key.get(keys.get(i)));
            if (ps.executeUpdate() != 1) throw new DataAccessException(ErrorCode.E032, table + " " + key, null);
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E031, "изменение " + table, e);
        }
    }

    @Override
    public double maxCastingTime(double ladleCapacityT) {
        double[][] t = pairs("SELECT capacity_t, max_cast_min FROM ladle_limits ORDER BY capacity_t");
        return MethodologyTables.interpolate(t[0], t[1], ladleCapacityT);
    }

    @Override
    public double[] recommendedSpeed(BilletType type, double widthM, double thicknessM, double carbonPct) {
        double mm = thicknessM * 1000;
        if (type == BilletType.BLOOM) {
            double[][] t = triples("SELECT size_mm, v_min, v_max FROM billet_speeds ORDER BY size_mm", null);
            return new double[]{MethodologyTables.interpolate(t[0], t[1], mm), MethodologyTables.interpolate(t[0], t[2], mm)};
        }
        int group = carbonPct >= MethodologyTables.HIGH_CARBON ? 2 : 1;
        double[][] t = triples("SELECT thickness_mm, v_min, v_max FROM slab_speeds WHERE group_id = ? ORDER BY thickness_mm", group);
        return new double[]{MethodologyTables.interpolate(t[0], t[1], mm), MethodologyTables.interpolate(t[0], t[2], mm)};
    }

    private double[][] pairs(String sql) {
        double[][] t = triples(sql.replace(" FROM", ", 0 FROM"), null);
        return new double[][]{t[0], t[1]};
    }

    private double[][] triples(String sql, Integer param) {
        List<double[]> rows = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            if (param != null) ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(new double[]{rs.getDouble(1), rs.getDouble(2), rs.getDouble(3)});
            }
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение справочной таблицы", e);
        }
        double[][] out = new double[3][rows.size()];
        for (int i = 0; i < rows.size(); i++) for (int j = 0; j < 3; j++) out[j][i] = rows.get(i)[j];
        return out;
    }
}
