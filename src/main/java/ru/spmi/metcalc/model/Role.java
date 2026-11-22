package ru.spmi.metcalc.model;

/** Роль пользователя: администратор управляет справочниками и учётными записями. */
public enum Role {
    ADMIN(1, "admin"), USER(2, "user");

    private final int id;
    private final String title;

    Role(int id, String title) { this.id = id; this.title = title; }

    /** @return идентификатор роли в таблице roles */
    public int id() { return id; }

    /** @return название роли */
    public String title() { return title; }

    /**
     * @param id идентификатор из БД
     * @return роль
     */
    public static Role byId(int id) { return id == 1 ? ADMIN : USER; }
}
