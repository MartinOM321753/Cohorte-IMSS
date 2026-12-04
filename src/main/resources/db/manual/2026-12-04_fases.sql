-- MySQL 8. Revisar y aplicar una sola vez con respaldo, antes de desplegar.
-- Introduce el catálogo de fases (F1..F4) y lo referencia desde las entidades
-- participantes, muestras, estudios, resultados y protocolos.
-- Backfill: participantes → F1 (los ya cargados vienen de la fase 1);
--           muestras/estudios/resultados/protocolos → F4 (fase en curso).
-- Idempotente razonable: los INSERT ... ON DUPLICATE KEY UPDATE no duplican
-- fases, pero los ALTER TABLE deben correr una sola vez.

SET NAMES utf8mb4;

-- ───────────────────────────────── Catálogo ────────────────────────────────
CREATE TABLE IF NOT EXISTS fase (
  id_fase               BIGINT NOT NULL AUTO_INCREMENT,
  uuid                  VARCHAR(36)  NOT NULL,
  codigo                VARCHAR(10)  NOT NULL,
  nombre                VARCHAR(100) NOT NULL,
  descripcion           VARCHAR(500) NULL,
  orden                 INT          NOT NULL,
  activa                TINYINT(1)   NOT NULL DEFAULT 0,
  fecha_registro        DATETIME(6)  NOT NULL,
  fecha_actualizacion   DATETIME(6)  NULL,
  -- Columna generada: NULL cuando activa = 0, 1 cuando activa = 1. Un índice
  -- único sobre ella garantiza que a lo sumo una fila esté activa a la vez
  -- (MySQL no indexa los NULL en un índice único).
  activa_lock           TINYINT(1) GENERATED ALWAYS AS (CASE WHEN activa = 1 THEN 1 ELSE NULL END) VIRTUAL,
  PRIMARY KEY (id_fase),
  UNIQUE KEY uk_fase_uuid (uuid),
  UNIQUE KEY uk_fase_codigo (codigo),
  UNIQUE KEY uk_fase_activa_unica (activa_lock)
) ENGINE=InnoDB;

-- Carga inicial. Se usa INSERT ... ON DUPLICATE KEY UPDATE sobre codigo
-- para mantener la operación idempotente ante reaplicaciones.
INSERT INTO fase (uuid, codigo, nombre, descripcion, orden, activa, fecha_registro)
VALUES
  (UUID(), 'F1', 'Fase 1', 'Primera fase de reclutamiento del estudio', 1, 0, NOW(6)),
  (UUID(), 'F2', 'Fase 2', 'Segunda fase',                                2, 0, NOW(6)),
  (UUID(), 'F3', 'Fase 3', 'Tercera fase',                                3, 0, NOW(6)),
  (UUID(), 'F4', 'Fase 4', 'Fase en curso',                               4, 1, NOW(6))
ON DUPLICATE KEY UPDATE nombre = VALUES(nombre), orden = VALUES(orden);

-- Ids de referencia para el backfill — usamos el código (estable) en lugar
-- de ids numéricos para que la migración se pueda reusar en otros entornos.
SET @id_f1 := (SELECT id_fase FROM fase WHERE codigo = 'F1');
SET @id_f4 := (SELECT id_fase FROM fase WHERE codigo = 'F4');

-- ───────────────────────────── Paciente (participante) ─────────────────────
-- Participantes: TODOS los existentes pertenecen a la fase 1 (F1). La
-- columna id_fase_ingreso queda NOT NULL tras el backfill, pero la agregamos
-- como NULL y la rellenamos antes de añadir la FK/constraint.
ALTER TABLE paciente
  ADD COLUMN id_fase_ingreso BIGINT NULL AFTER id_institucion;

UPDATE paciente SET id_fase_ingreso = @id_f1 WHERE id_fase_ingreso IS NULL;

ALTER TABLE paciente
  MODIFY COLUMN id_fase_ingreso BIGINT NOT NULL,
  ADD CONSTRAINT fk_paciente_fase FOREIGN KEY (id_fase_ingreso) REFERENCES fase(id_fase),
  ADD INDEX ix_paciente_fase (id_fase_ingreso);

-- ───────────────────────────────── Muestra ─────────────────────────────────
ALTER TABLE muestra
  ADD COLUMN id_fase BIGINT NULL;

UPDATE muestra SET id_fase = @id_f4 WHERE id_fase IS NULL;

ALTER TABLE muestra
  MODIFY COLUMN id_fase BIGINT NOT NULL,
  ADD CONSTRAINT fk_muestra_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase),
  ADD INDEX ix_muestra_fase (id_fase);

-- ──────────────────────────── Estudio médico ──────────────────────────────
ALTER TABLE estudio_medico
  ADD COLUMN id_fase BIGINT NULL;

UPDATE estudio_medico SET id_fase = @id_f4 WHERE id_fase IS NULL;

ALTER TABLE estudio_medico
  MODIFY COLUMN id_fase BIGINT NOT NULL,
  ADD CONSTRAINT fk_estudio_medico_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase),
  ADD INDEX ix_estudio_medico_fase (id_fase);

-- ────────────────────────── Resultado de examen ────────────────────────────
ALTER TABLE resultado_examen
  ADD COLUMN id_fase BIGINT NULL;

UPDATE resultado_examen SET id_fase = @id_f4 WHERE id_fase IS NULL;

ALTER TABLE resultado_examen
  MODIFY COLUMN id_fase BIGINT NOT NULL,
  ADD CONSTRAINT fk_resultado_examen_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase),
  ADD INDEX ix_resultado_examen_fase (id_fase);

-- ───────────────────────────────── Protocolo ───────────────────────────────
ALTER TABLE protocolo
  ADD COLUMN id_fase BIGINT NULL;

UPDATE protocolo SET id_fase = @id_f4 WHERE id_fase IS NULL;

ALTER TABLE protocolo
  MODIFY COLUMN id_fase BIGINT NOT NULL,
  ADD CONSTRAINT fk_protocolo_fase FOREIGN KEY (id_fase) REFERENCES fase(id_fase),
  ADD INDEX ix_protocolo_fase (id_fase);
