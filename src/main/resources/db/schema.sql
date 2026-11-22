-- Схема БД «Калькулятор металлурга: МНЛЗ». Третья нормальная форма.
-- Справочники методички хранятся в БД, а не в коде, чтобы администратор мог их уточнять.

-- ---------- Безопасность ----------
CREATE TABLE roles (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE                       -- admin / user
);

CREATE TABLE users (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    login           TEXT NOT NULL UNIQUE COLLATE NOCASE,
    full_name       TEXT,
    password_hash   TEXT NOT NULL,                  -- PBKDF2-HMAC-SHA256, Base64
    salt            TEXT NOT NULL,                  -- случайная соль, Base64
    role_id         INTEGER NOT NULL REFERENCES roles(id),
    created_at      TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until    TEXT                            -- блокировка после 5 неверных попыток
);

CREATE TABLE audit_log (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
    action  TEXT NOT NULL,                          -- LOGIN, LOGIN_FAILED, REGISTER, DELETE, IMPORT…
    details TEXT,
    at      TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

-- ---------- Сталь ----------
CREATE TABLE steel_groups (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE                       -- группа марок для табл. 8.2
);

CREATE TABLE steel_grades (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        TEXT NOT NULL UNIQUE,
    standard    TEXT,
    group_id    INTEGER NOT NULL REFERENCES steel_groups(id),
    description TEXT
);

CREATE TABLE elements (
    id     INTEGER PRIMARY KEY,
    symbol TEXT NOT NULL UNIQUE,
    name   TEXT NOT NULL
);

CREATE TABLE grade_composition (                    -- связь «многие ко многим» марок и элементов
    grade_id    INTEGER NOT NULL REFERENCES steel_grades(id) ON DELETE CASCADE,
    element_id  INTEGER NOT NULL REFERENCES elements(id),
    content_pct REAL NOT NULL CHECK (content_pct >= 0),
    PRIMARY KEY (grade_id, element_id)
);

-- ---------- Справочные таблицы методички ----------
CREATE TABLE billet_speeds (                        -- табл. 8.1
    size_mm REAL PRIMARY KEY,
    v_min   REAL NOT NULL,
    v_max   REAL NOT NULL
);

CREATE TABLE slab_speeds (                          -- табл. 8.2
    group_id     INTEGER NOT NULL REFERENCES steel_groups(id),
    thickness_mm REAL NOT NULL,
    v_min        REAL NOT NULL,
    v_max        REAL NOT NULL,
    PRIMARY KEY (group_id, thickness_mm)
);

CREATE TABLE ladle_limits (                         -- табл. 8.3
    capacity_t   REAL PRIMARY KEY,
    max_cast_min REAL NOT NULL
);

CREATE TABLE caster_types (                         -- разд. 8.1.1 и 10.1
    id               INTEGER PRIMARY KEY,
    code             TEXT NOT NULL UNIQUE,          -- имя константы CasterType
    name             TEXT NOT NULL,
    max_liquid_len_m REAL NOT NULL,
    b_coef_min       REAL NOT NULL,
    b_coef_max       REAL NOT NULL
);

CREATE TABLE mould_coefficients (                   -- табл. 9.1
    id             INTEGER PRIMARY KEY,
    code           TEXT NOT NULL UNIQUE,            -- имя константы MouldType
    caster_type_id INTEGER NOT NULL REFERENCES caster_types(id),
    mould_kind     TEXT NOT NULL,
    a              REAL NOT NULL,
    m              REAL NOT NULL
);

-- ---------- Витрина оборудования ----------
CREATE TABLE equipment_categories (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE equipment (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    category_id INTEGER NOT NULL REFERENCES equipment_categories(id),
    name        TEXT NOT NULL,
    subtitle    TEXT,
    description TEXT,
    picture     TEXT NOT NULL,                      -- вид пиктограммы
    capacity_t  REAL,                               -- для агрегатов и ковшей
    cycle_min   REAL                                -- цикл плавки агрегата
);

CREATE TABLE equipment_params (
    equipment_id INTEGER NOT NULL REFERENCES equipment(id) ON DELETE CASCADE,
    ord          INTEGER NOT NULL,
    name         TEXT NOT NULL,
    value        TEXT NOT NULL,
    PRIMARY KEY (equipment_id, ord)
);

-- ---------- Расчёты ----------
CREATE TABLE calculations (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id             INTEGER REFERENCES users(id) ON DELETE SET NULL,
    created_at          TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    title               TEXT NOT NULL,
    input_mode          TEXT NOT NULL,
    steel_grade_id      INTEGER REFERENCES steel_grades(id),
    caster_type_id      INTEGER REFERENCES caster_types(id),     -- заданный вручную тип (NULL — авто)
    mould_coef_id       INTEGER NOT NULL REFERENCES mould_coefficients(id),
    carbon_pct          REAL NOT NULL,          -- [C] конкретной плавки (может отличаться от марочного)
    heat_mass           REAL NOT NULL,
    heat_cycle          REAL NOT NULL,
    cycle_ratio         REAL NOT NULL,
    billet_type         TEXT NOT NULL,
    width               REAL NOT NULL,
    thickness           REAL NOT NULL,
    casting_speed       REAL NOT NULL,
    density             REAL NOT NULL,
    strands_override    INTEGER,
    estimate_mould_exit INTEGER NOT NULL,
    mould_length        REAL NOT NULL,
    underfill           REAL NOT NULL,
    steel_conductivity  REAL NOT NULL,
    kz_temperature      REAL NOT NULL,
    kz_shell            REAL NOT NULL,
    surface_temp_manual REAL NOT NULL,
    shell_manual        REAL NOT NULL,
    exit_surface_temp   REAL NOT NULL,
    water_temp          REAL NOT NULL,
    alpha0              REAL NOT NULL,
    coef_b              REAL NOT NULL,
    heat_capacity       REAL NOT NULL,
    latent_heat         REAL NOT NULL,
    zone_length_method  TEXT NOT NULL,
    nozzle_type         TEXT NOT NULL,
    nozzles_per_row     INTEGER NOT NULL,
    roll_step1          REAL NOT NULL,
    roll_step2          REAL NOT NULL,
    roll_step3          REAL NOT NULL,
    plume_margin        REAL NOT NULL
);

CREATE TABLE calc_results (                         -- снимок результата на момент расчёта
    calc_id           INTEGER PRIMARY KEY REFERENCES calculations(id) ON DELETE CASCADE,
    result_type_id    INTEGER NOT NULL REFERENCES caster_types(id),
    strands           INTEGER NOT NULL,
    strands_raw       REAL NOT NULL,
    liquid_depth      REAL NOT NULL,
    liquid_depth_stat REAL NOT NULL,
    radius            REAL NOT NULL,
    surface_temp      REAL NOT NULL,
    shell_mm          REAL NOT NULL,
    enthalpy_in       REAL NOT NULL,
    alpha_sum         REAL NOT NULL,
    specific_water    REAL NOT NULL,
    water_flow        REAL NOT NULL,
    roll_gaps_total   INTEGER NOT NULL,
    nozzles           INTEGER NOT NULL,
    status            TEXT NOT NULL             -- OK / WARNING / ERROR
);

CREATE TABLE calc_warnings (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    calc_id INTEGER NOT NULL REFERENCES calculations(id) ON DELETE CASCADE,
    code    TEXT NOT NULL,
    level   TEXT NOT NULL,
    message TEXT NOT NULL
);

CREATE INDEX idx_calc_created ON calculations(created_at);
CREATE INDEX idx_calc_grade ON calculations(steel_grade_id);
CREATE INDEX idx_warn_calc ON calc_warnings(calc_id);

-- Представление для журнала расчётов: всё нужное одной строкой
CREATE VIEW v_journal AS
SELECT c.id, c.created_at, c.title, u.login AS author, c.input_mode,
       g.name AS grade, c.width, c.thickness, c.casting_speed,
       r.strands, r.liquid_depth, r.radius, r.water_flow, r.nozzles, r.status,
       t.name AS caster_type
FROM calculations c
JOIN calc_results r ON r.calc_id = c.id
JOIN caster_types t ON t.id = r.result_type_id
LEFT JOIN users u ON u.id = c.user_id
LEFT JOIN steel_grades g ON g.id = c.steel_grade_id;
