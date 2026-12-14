CREATE TABLE IF NOT EXISTS partien (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    zustand JSON NOT NULL,
    aktiv_am BIGINT NOT NULL,
    INDEX (aktiv_am)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sitzungen (
    token CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    partie CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    seite TINYINT NOT NULL CHECK (seite IN (0, 1)),
    UNIQUE (partie, seite),
    FOREIGN KEY (partie) REFERENCES partien(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS einladungen (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    token CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    name VARCHAR(60) CHARACTER SET utf8mb4 NOT NULL,
    stufe VARCHAR(16) CHARACTER SET ascii NOT NULL,
    erstellt_am BIGINT NOT NULL,
    INDEX (erstellt_am)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bestenliste (
    reihenfolge BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARBINARY(240) NOT NULL UNIQUE,
    stufe VARCHAR(16) CHARACTER SET ascii NOT NULL,
    punkte INT NOT NULL,
    datum DATE NOT NULL
) ENGINE=InnoDB;
