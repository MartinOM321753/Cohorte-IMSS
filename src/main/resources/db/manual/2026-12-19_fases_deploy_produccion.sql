-- ==========================================================================
-- MIGRACIÓN DE FASES — Script para deploy a producción
-- MySQL 8  ·  Idempotente: se puede ejecutar varias veces sin riesgo.
-- ==========================================================================
--
-- Qué hace:
--   1. Crea la tabla `fase` si no existe.
--   2. Inserta F1..F4 (F4 activa) sin duplicar.
--   3. Agrega columnas id_fase / id_fase_ingreso en las tablas que no las
--      tengan (Hibernate con ddl-auto=update puede haberlas creado).
--   4. Backfill: paciente → F1, resto → F4, filas con 0 o NULL.
--   5. Agrega FK e índices solo si no existen.
--
-- Las columnas quedan NULLABLE: el código Java tolera fase = null y la
-- asignación automática es best-effort (si no hay fase activa, queda null).
--
-- IMPORTANTE: ejecutar con el backend DETENIDO para evitar conflictos.
-- ==========================================================================

SET NAMES utf8mb4;

-- ═══════════════════════════════════════════════════════════════════════════
-- 1. TABLA fase
-- ═══════════════════════════════════════════════════════════════════════════
CREATE TABLE IF NOT EXISTS fase (
  id_fase               BIGINT NOT NULL AUTO_INCREMENT,
  uuid                  VARCHAR(36)  NOT NULL,
  codigo                VARCHAR(10)  NOT NULL,
  nombre                VARCHAR(100) NOT NULL,
  descripcion           VARCHAR(500) NULL,
  orden                 INT          NOT NULL,
  fecha_inicio          DATE         NULL,
  fecha_fin             DATE         NULL,
  activa                TINYINT(1)   NOT NULL DEFAULT 0,
  fecha_registro        DATETIME(6)  NOT NULL,
  fecha_actualizacion   DATETIME(6)  NULL,
  activa_lock           TINYINT(1) GENERATED ALWAYS AS (CASE WHEN activa = 1 THEN 1 ELSE NULL END) VIRTUAL,
  PRIMARY KEY (id_fase),
  UNIQUE KEY uk_fase_uuid (uuid),
  UNIQUE KEY uk_fase_codigo (codigo),
  UNIQUE KEY uk_fase_activa_unica (activa_lock)
) ENGINE=InnoDB;

-- Columnas fecha_inicio / fecha_fin: Hibernate las agrega, pero si la tabla
-- se creó con el script viejo no las tiene.
SET @col_fi := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fase' AND COLUMN_NAME = 'fecha_inicio');
SET @ddl_fi = IF(@col_fi = 0, 'ALTER TABLE fase ADD COLUMN fecha_inicio DATE NULL', 'SELECT 1');
PREPARE s FROM @ddl_fi; EXECUTE s; DEALLOCATE PREPARE s;

SET @col_ff := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fase' AND COLUMN_NAME = 'fecha_fin');
SET @ddl_ff = IF(@col_ff = 0, 'ALTER TABLE fase ADD COLUMN fecha_fin DATE NULL', 'SELECT 1');
PREPARE s FROM @ddl_ff; EXECUTE s; DEALLOCATE PREPARE s;

-- ═══════════════════════════════════════════════════════════════════════════
-- 2. CATÁLOGO F1..F4
-- ═══════════════════════════════════════════════════════════════════════════
INSERT INTO fase (uuid, codigo, nombre, descripcion, orden, activa, fecha_registro)
VALUES
  (UUID(), 'F1', 'Fase 1', 'Primera fase de reclutamiento del estudio', 1, 0, NOW(6)),
  (UUID(), 'F2', 'Fase 2', 'Segunda fase',                                2, 0, NOW(6)),
  (UUID(), 'F3', 'Fase 3', 'Tercera fase',                                3, 0, NOW(6)),
  (UUID(), 'F4', 'Fase 4', 'Fase en curso',                               4, 1, NOW(6))
ON DUPLICATE KEY UPDATE nombre = VALUES(nombre), orden = VALUES(orden);

SET @id_f1 := (SELECT id_fase FROM fase WHERE codigo = 'F1');
SET @id_f4 := (SELECT id_fase FROM fase WHERE codigo = 'F4');

-- ═══════════════════════════════════════════════════════════════════════════
-- 3. COLUMNAS (solo si no existen)
-- ═══════════════════════════════════════════════════════════════════════════

-- ── paciente.id_fase_ingreso ──
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'paciente' AND COLUMN_NAME = 'id_fase_ingreso');
SET @d = IF(@c = 0, 'ALTER TABLE paciente ADD COLUMN id_fase_ingreso BIGINT NULL', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── muestra.id_fase ──
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'muestra' AND COLUMN_NAME = 'id_fase');
SET @d = IF(@c = 0, 'ALTER TABLE muestra ADD COLUMN id_fase BIGINT NULL', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── estudio_medico.id_fase ──
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'estudio_medico' AND COLUMN_NAME = 'id_fase');
SET @d = IF(@c = 0, 'ALTER TABLE estudio_medico ADD COLUMN id_fase BIGINT NULL', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── resultado_examen.id_fase ──
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resultado_examen' AND COLUMN_NAME = 'id_fase');
SET @d = IF(@c = 0, 'ALTER TABLE resultado_examen ADD COLUMN id_fase BIGINT NULL', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── protocolo.id_fase ──
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'protocolo' AND COLUMN_NAME = 'id_fase');
SET @d = IF(@c = 0, 'ALTER TABLE protocolo ADD COLUMN id_fase BIGINT NULL', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── Cita.id_fase ──
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Cita' AND COLUMN_NAME = 'id_fase');
SET @d = IF(@c = 0, 'ALTER TABLE Cita ADD COLUMN id_fase BIGINT NULL', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ═══════════════════════════════════════════════════════════════════════════
-- 4. BACKFILL  (0 y NULL → fase correcta)
--    Participantes → F1 (todos los existentes son de la primera fase)
--    Todo lo demás → F4 (fase en curso)
-- ═══════════════════════════════════════════════════════════════════════════
UPDATE paciente         SET id_fase_ingreso = @id_f1 WHERE id_fase_ingreso IS NULL OR id_fase_ingreso = 0;
UPDATE muestra          SET id_fase         = @id_f4 WHERE id_fase IS NULL OR id_fase = 0;
UPDATE estudio_medico   SET id_fase         = @id_f4 WHERE id_fase IS NULL OR id_fase = 0;
UPDATE resultado_examen SET id_fase         = @id_f4 WHERE id_fase IS NULL OR id_fase = 0;
UPDATE protocolo        SET id_fase         = @id_f4 WHERE id_fase IS NULL OR id_fase = 0;
UPDATE Cita             SET id_fase         = @id_f4 WHERE id_fase IS NULL OR id_fase = 0;

-- ═══════════════════════════════════════════════════════════════════════════
-- 5. FK E ÍNDICES (solo si no existen)
-- ═══════════════════════════════════════════════════════════════════════════

-- ── paciente ──
SET @fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'paciente' AND CONSTRAINT_NAME = 'fk_paciente_fase');
SET @d = IF(@fk = 0, 'ALTER TABLE paciente ADD CONSTRAINT fk_paciente_fase FOREIGN KEY (id_fase_ingreso) REFERENCES fase(id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

SET @ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'paciente' AND INDEX_NAME = 'ix_paciente_fase');
SET @d = IF(@ix = 0, 'ALTER TABLE paciente ADD INDEX ix_paciente_fase (id_fase_ingreso)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── muestra ──
SET @fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'muestra' AND CONSTRAINT_NAME = 'fk_muestra_fase');
SET @d = IF(@fk = 0, 'ALTER TABLE muestra ADD CONSTRAINT fk_muestra_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

SET @ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'muestra' AND INDEX_NAME = 'ix_muestra_fase');
SET @d = IF(@ix = 0, 'ALTER TABLE muestra ADD INDEX ix_muestra_fase (id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── estudio_medico ──
SET @fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'estudio_medico' AND CONSTRAINT_NAME = 'fk_estudio_medico_fase');
SET @d = IF(@fk = 0, 'ALTER TABLE estudio_medico ADD CONSTRAINT fk_estudio_medico_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

SET @ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'estudio_medico' AND INDEX_NAME = 'ix_estudio_medico_fase');
SET @d = IF(@ix = 0, 'ALTER TABLE estudio_medico ADD INDEX ix_estudio_medico_fase (id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── resultado_examen ──
SET @fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resultado_examen' AND CONSTRAINT_NAME = 'fk_resultado_examen_fase');
SET @d = IF(@fk = 0, 'ALTER TABLE resultado_examen ADD CONSTRAINT fk_resultado_examen_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

SET @ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resultado_examen' AND INDEX_NAME = 'ix_resultado_examen_fase');
SET @d = IF(@ix = 0, 'ALTER TABLE resultado_examen ADD INDEX ix_resultado_examen_fase (id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── protocolo ──
SET @fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'protocolo' AND CONSTRAINT_NAME = 'fk_protocolo_fase');
SET @d = IF(@fk = 0, 'ALTER TABLE protocolo ADD CONSTRAINT fk_protocolo_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

SET @ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'protocolo' AND INDEX_NAME = 'ix_protocolo_fase');
SET @d = IF(@ix = 0, 'ALTER TABLE protocolo ADD INDEX ix_protocolo_fase (id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ── Cita ──
SET @fk := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Cita' AND CONSTRAINT_NAME = 'fk_cita_fase');
SET @d = IF(@fk = 0, 'ALTER TABLE Cita ADD CONSTRAINT fk_cita_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

SET @ix := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Cita' AND INDEX_NAME = 'ix_cita_fase');
SET @d = IF(@ix = 0, 'ALTER TABLE Cita ADD INDEX ix_cita_fase (id_fase)', 'SELECT 1');
PREPARE s FROM @d; EXECUTE s; DEALLOCATE PREPARE s;

-- ═══════════════════════════════════════════════════════════════════════════
-- FIN — reiniciar el backend después de ejecutar este script.
-- ═══════════════════════════════════════════════════════════════════════════
