CREATE TABLE IF NOT EXISTS partien (
    id TEXT PRIMARY KEY,
    zustand TEXT NOT NULL CHECK (json_valid(zustand)),
    aktiv_am INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS partien_aktiv ON partien (aktiv_am);

CREATE TABLE IF NOT EXISTS sitzungen (
    token TEXT PRIMARY KEY,
    partie TEXT NOT NULL REFERENCES partien(id) ON DELETE CASCADE,
    seite INTEGER NOT NULL CHECK (seite IN (0, 1)),
    UNIQUE (partie, seite)
);

CREATE TABLE IF NOT EXISTS einladungen (
    id TEXT PRIMARY KEY,
    token TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    stufe TEXT NOT NULL,
    erstellt_am INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS einladungen_erstellt ON einladungen (erstellt_am);

CREATE TABLE IF NOT EXISTS kontobestwerte (
    reihenfolge INTEGER PRIMARY KEY AUTOINCREMENT,
    kennung TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    stufe TEXT NOT NULL,
    punkte INTEGER NOT NULL,
    datum TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS bestenliste (
    reihenfolge INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT COLLATE BINARY NOT NULL UNIQUE,
    stufe TEXT NOT NULL,
    punkte INTEGER NOT NULL,
    datum TEXT NOT NULL
);
