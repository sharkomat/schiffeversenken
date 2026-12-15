-- Einmal vor dem Portal-Update in der MariaDB des Spiels ausführen.
-- Bestehende Spielstände ohne nachgewiesenen Besitzer bleiben unzugeordnet.
ALTER TABLE sitzungen ADD COLUMN IF NOT EXISTS kennung VARBINARY(128) NOT NULL DEFAULT '';
ALTER TABLE einladungen ADD COLUMN IF NOT EXISTS kennung VARBINARY(128) NOT NULL DEFAULT '';
ALTER TABLE einladungen MODIFY COLUMN name TEXT CHARACTER SET utf8mb4 NOT NULL;
CREATE TABLE IF NOT EXISTS kontobestwerte (
    reihenfolge BIGINT AUTO_INCREMENT PRIMARY KEY,
    kennung VARBINARY(128) NOT NULL UNIQUE,
    name TEXT CHARACTER SET utf8mb4 NOT NULL,
    stufe VARCHAR(16) CHARACTER SET ascii NOT NULL,
    punkte INT NOT NULL,
    datum DATE NOT NULL
) ENGINE=InnoDB;
