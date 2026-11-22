package ru.spmi.metcalc.dao;

import ru.spmi.metcalc.exception.DataAccessException;
import ru.spmi.metcalc.model.Equipment;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.repository.EquipmentRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Реализация {@link EquipmentRepository} на SQLite. */
public class EquipmentDao implements EquipmentRepository {
    private final Database db;

    /** @param db база данных */
    public EquipmentDao(Database db) { this.db = db; }

    /** @return всё оборудование с параметрами, по категориям */
    public List<Equipment> findAll() {
        String sql = """
                SELECT e.*, c.name AS category, p.name AS pname, p.value AS pvalue
                FROM equipment e
                JOIN equipment_categories c ON c.id = e.category_id
                LEFT JOIN equipment_params p ON p.equipment_id = e.id
                ORDER BY c.id, e.id, p.ord""";
        Map<Long, Equipment> map = new LinkedHashMap<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong("id");
                Equipment e = map.get(id);
                if (e == null) {
                    double cap = rs.getDouble("capacity_t");
                    Double capacity = rs.wasNull() ? null : cap;
                    double cyc = rs.getDouble("cycle_min");
                    Double cycle = rs.wasNull() ? null : cyc;
                    e = new Equipment(id, rs.getString("category"), rs.getString("name"), rs.getString("subtitle"),
                            rs.getString("description"), rs.getString("picture"), capacity, cycle, new ArrayList<>());
                    map.put(id, e);
                }
                if (rs.getString("pname") != null) e.params().add(new String[]{rs.getString("pname"), rs.getString("pvalue")});
            }
        } catch (SQLException ex) {
            throw new DataAccessException(ErrorCode.E030, "чтение витрины", ex);
        }
        return new ArrayList<>(map.values());
    }

    /** @return названия категорий */
    public List<String> categories() {
        List<String> out = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT name FROM equipment_categories ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(rs.getString(1));
        } catch (SQLException e) {
            throw new DataAccessException(ErrorCode.E030, "чтение категорий", e);
        }
        return out;
    }
}
