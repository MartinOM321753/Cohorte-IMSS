-- MySQL 8. Idempotente: se puede reaplicar sin error.
-- Agrega la columna id_fase a la tabla Cita (si no existe) y hace backfill
-- con la fase activa actual (F4).
-- Prerequisito: el script 2026-12-04_fases.sql ya fue aplicado.

SET NAMES utf8mb4;

-- Id de la fase activa (F4 al momento de esta migración).
SET @id_fase_activa := (SELECT id_fase FROM fase WHERE activa = 1 LIMIT 1);

-- ───────────────────────────────── Cita ───────────────────────────────────
-- Columna: solo si no existe (Hibernate ddl-auto=update puede haberla creado).
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME   = 'Cita'
    AND COLUMN_NAME  = 'id_fase'
);
SET @ddl = IF(@col_exists = 0,
  'ALTER TABLE Cita ADD COLUMN id_fase BIGINT NULL',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;  EXECUTE stmt;  DEALLOCATE PREPARE stmt;

-- Backfill: todas las citas existentes sin fase reciben la fase activa.
UPDATE Cita SET id_fase = @id_fase_activa WHERE id_fase IS NULL;

-- FK + índice: solo si no existen.
SET @fk_exists := (
  SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA    = DATABASE()
    AND TABLE_NAME      = 'Cita'
    AND CONSTRAINT_NAME = 'fk_cita_fase'
);
SET @ddl_fk = IF(@fk_exists = 0,
  'ALTER TABLE Cita ADD CONSTRAINT fk_cita_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase)',
  'SELECT 1'
);
PREPARE stmt FROM @ddl_fk;  EXECUTE stmt;  DEALLOCATE PREPARE stmt;

SET @ix_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME   = 'Cita'
    AND INDEX_NAME   = 'ix_cita_fase'
);
SET @ddl_ix = IF(@ix_exists = 0,
  'ALTER TABLE Cita ADD INDEX ix_cita_fase (id_fase)',
  'SELECT 1'
);
PREPARE stmt FROM @ddl_ix;  EXECUTE stmt;  DEALLOCATE PREPARE stmt;
