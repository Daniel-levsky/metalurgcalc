package ru.spmi.metcalc.repository;

import ru.spmi.metcalc.model.Equipment;

import java.util.List;

/** Хранилище витрины оборудования. */
public interface EquipmentRepository {

    /** @return всё оборудование с параметрами */
    List<Equipment> findAll();

    /** @return названия категорий */
    List<String> categories();
}
