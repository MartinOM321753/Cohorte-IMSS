-- Script de REPARACIÓN para instalaciones donde Hibernate arrancó ANTES de
-- correr 2026-12-04_fases.sql: creó las columnas id_fase / id_fase_ingreso
-- con default 0, rellenó las filas con 0 y no pudo crear las FK.
--
-- Pasos manuales:
--   1) Detener el backend.
--   2) Ejecutar este script contra la BD `cohorte`.
--   3) Reiniciar el backend: Hibernate verá los valores correctos y creará
--      las FK sin fallar.
--
-- Es idempotente: se puede correr varias veces sin riesgo.

SET NAMES utf8mb4;

-- ───────────────────────────────── Catálogo ────────────────────────────────
-- La tabla la pudo haber creado Hibernate (@Entity Fase); si no, la creamos
-- aquí con la misma forma que trae la migración oficial.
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
  activa_lock           TINYINT(1) GENERATED ALWAYS AS (CASE WHEN activa = 1 THEN 1 ELSE NULL END) VIRTUAL,
  PRIMARY KEY (id_fase),
  UNIQUE KEY uk_fase_uuid (uuid),
  UNIQUE KEY uk_fase_codigo (codigo),
  UNIQUE KEY uk_fase_activa_unica (activa_lock)
) ENGINE=InnoDB;

-- Carga mínima de F1..F4 (si ya existen, no se duplican).
INSERT INTO fase (uuid, codigo, nombre, descripcion, orden, activa, fecha_registro)
VALUES
  (UUID(), 'F1', 'Fase 1', 'Primera fase de reclutamiento del estudio', 1, 0, NOW(6)),
  (UUID(), 'F2', 'Fase 2', 'Segunda fase',                                2, 0, NOW(6)),
  (UUID(), 'F3', 'Fase 3', 'Tercera fase',                                3, 0, NOW(6)),
  (UUID(), 'F4', 'Fase 4', 'Fase en curso',                               4, 1, NOW(6))
ON DUPLICATE KEY UPDATE nombre = VALUES(nombre), orden = VALUES(orden);

SET @id_f1 := (SELECT id_fase FROM fase WHERE codigo = 'F1');
SET @id_f4 := (SELECT id_fase FROM fase WHERE codigo = 'F4');

-- ──────────── Reparación del backfill (filas con 0 o NULL) ──────────────
-- Hibernate puso 0 en todas las filas existentes al crear la columna NOT NULL.
-- Las sacamos del limbo: participantes → F1, resto → F4.
UPDATE paciente        SET id_fase_ingreso = @id_f1 WHERE id_fase_ingreso IS NULL OR id_fase_ingreso = 0;
UPDATE muestra         SET id_fase         = @id_f4 WHERE id_fase         IS NULL OR id_fase         = 0;
UPDATE estudio_medico  SET id_fase         = @id_f4 WHERE id_fase         IS NULL OR id_fase         = 0;
UPDATE resultado_examen SET id_fase        = @id_f4 WHERE id_fase         IS NULL OR id_fase         = 0;
UPDATE protocolo       SET id_fase         = @id_f4 WHERE id_fase         IS NULL OR id_fase         = 0;

-- No agregamos las FK a mano: Hibernate las crea solo en el siguiente arranque,
-- ahora que todas las filas apuntan a una fase válida.
