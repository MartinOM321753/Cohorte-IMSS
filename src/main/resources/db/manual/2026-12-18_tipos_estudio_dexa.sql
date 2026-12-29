-- =============================================================================
-- Tipos de estudio y parámetros para DEXA (GE Lunar enCORE 2008)
-- Ejecutar después de que la institución ya exista.
-- Reemplazar @ID_INST con el id de la institución correspondiente.
-- =============================================================================

SET @ID_INST = 1;  -- ← ajustar al id de la institución

-- ── Tipos de estudio ────────────────────────────────────────────────────────

INSERT INTO tipo_estudio (nombre, descripcion, tipo_captura_defecto, activo, fecha_creacion, id_institucion)
VALUES
  ('DEXA Columna', 'Densitometría ósea de columna lumbar (L1-L4) — GE Lunar enCORE', 'NORMAL', 1, NOW(), @ID_INST),
  ('DEXA Fémur', 'Densitometría ósea de fémur proximal — GE Lunar enCORE', 'NORMAL', 1, NOW(), @ID_INST),
  ('DEXA Cuerpo completo', 'Composición corporal y DMO regional — GE Lunar enCORE', 'NORMAL', 1, NOW(), @ID_INST);

-- ── IDs recién creados ──────────────────────────────────────────────────────

SET @ID_COLUMNA = (SELECT id_tipo_estudio FROM tipo_estudio WHERE nombre = 'DEXA Columna' AND id_institucion = @ID_INST);
SET @ID_FEMUR   = (SELECT id_tipo_estudio FROM tipo_estudio WHERE nombre = 'DEXA Fémur' AND id_institucion = @ID_INST);
SET @ID_CUERPO  = (SELECT id_tipo_estudio FROM tipo_estudio WHERE nombre = 'DEXA Cuerpo completo' AND id_institucion = @ID_INST);

-- ── Parámetros: DEXA Columna ────────────────────────────────────────────────
-- Regiones: L1, L2, L3, L4, L1-L2, L1-L3, L1-L4, L2-L3, L2-L4, L3-L4
-- Cada región tiene: Área, CMO, DMO, T-Score, Z-Score

INSERT INTO parametro_estudio (id_tipo_estudio, nombre, unidad, tipo, activo, orden) VALUES
-- L1
(@ID_COLUMNA, 'L1 Área',    'cm²',   'NUMERICO', 1,  1),
(@ID_COLUMNA, 'L1 CMO',     'g',     'NUMERICO', 1,  2),
(@ID_COLUMNA, 'L1 DMO',     'g/cm²', 'NUMERICO', 1,  3),
(@ID_COLUMNA, 'L1 T-Score', '',      'NUMERICO', 1,  4),
(@ID_COLUMNA, 'L1 Z-Score', '',      'NUMERICO', 1,  5),
-- L2
(@ID_COLUMNA, 'L2 Área',    'cm²',   'NUMERICO', 1,  6),
(@ID_COLUMNA, 'L2 CMO',     'g',     'NUMERICO', 1,  7),
(@ID_COLUMNA, 'L2 DMO',     'g/cm²', 'NUMERICO', 1,  8),
(@ID_COLUMNA, 'L2 T-Score', '',      'NUMERICO', 1,  9),
(@ID_COLUMNA, 'L2 Z-Score', '',      'NUMERICO', 1, 10),
-- L3
(@ID_COLUMNA, 'L3 Área',    'cm²',   'NUMERICO', 1, 11),
(@ID_COLUMNA, 'L3 CMO',     'g',     'NUMERICO', 1, 12),
(@ID_COLUMNA, 'L3 DMO',     'g/cm²', 'NUMERICO', 1, 13),
(@ID_COLUMNA, 'L3 T-Score', '',      'NUMERICO', 1, 14),
(@ID_COLUMNA, 'L3 Z-Score', '',      'NUMERICO', 1, 15),
-- L4
(@ID_COLUMNA, 'L4 Área',    'cm²',   'NUMERICO', 1, 16),
(@ID_COLUMNA, 'L4 CMO',     'g',     'NUMERICO', 1, 17),
(@ID_COLUMNA, 'L4 DMO',     'g/cm²', 'NUMERICO', 1, 18),
(@ID_COLUMNA, 'L4 T-Score', '',      'NUMERICO', 1, 19),
(@ID_COLUMNA, 'L4 Z-Score', '',      'NUMERICO', 1, 20),
-- L1-L4 (el más importante clínicamente)
(@ID_COLUMNA, 'L1-L4 Área',    'cm²',   'NUMERICO', 1, 21),
(@ID_COLUMNA, 'L1-L4 CMO',     'g',     'NUMERICO', 1, 22),
(@ID_COLUMNA, 'L1-L4 DMO',     'g/cm²', 'NUMERICO', 1, 23),
(@ID_COLUMNA, 'L1-L4 T-Score', '',      'NUMERICO', 1, 24),
(@ID_COLUMNA, 'L1-L4 Z-Score', '',      'NUMERICO', 1, 25);

-- ── Parámetros: DEXA Fémur ─────────────────────────────────────────────────

INSERT INTO parametro_estudio (id_tipo_estudio, nombre, unidad, tipo, activo, orden) VALUES
-- Cuello femoral
(@ID_FEMUR, 'Cuello femoral Área',    'cm²',   'NUMERICO', 1,  1),
(@ID_FEMUR, 'Cuello femoral CMO',     'g',     'NUMERICO', 1,  2),
(@ID_FEMUR, 'Cuello femoral DMO',     'g/cm²', 'NUMERICO', 1,  3),
(@ID_FEMUR, 'Cuello femoral T-Score', '',      'NUMERICO', 1,  4),
(@ID_FEMUR, 'Cuello femoral Z-Score', '',      'NUMERICO', 1,  5),
-- Triángulo de Ward
(@ID_FEMUR, 'Ward Área',    'cm²',   'NUMERICO', 1,  6),
(@ID_FEMUR, 'Ward CMO',     'g',     'NUMERICO', 1,  7),
(@ID_FEMUR, 'Ward DMO',     'g/cm²', 'NUMERICO', 1,  8),
(@ID_FEMUR, 'Ward T-Score', '',      'NUMERICO', 1,  9),
(@ID_FEMUR, 'Ward Z-Score', '',      'NUMERICO', 1, 10),
-- Trocánter
(@ID_FEMUR, 'Trocánter Área',    'cm²',   'NUMERICO', 1, 11),
(@ID_FEMUR, 'Trocánter CMO',     'g',     'NUMERICO', 1, 12),
(@ID_FEMUR, 'Trocánter DMO',     'g/cm²', 'NUMERICO', 1, 13),
(@ID_FEMUR, 'Trocánter T-Score', '',      'NUMERICO', 1, 14),
(@ID_FEMUR, 'Trocánter Z-Score', '',      'NUMERICO', 1, 15),
-- Diáfisis
(@ID_FEMUR, 'Diáfisis Área',    'cm²',   'NUMERICO', 1, 16),
(@ID_FEMUR, 'Diáfisis CMO',     'g',     'NUMERICO', 1, 17),
(@ID_FEMUR, 'Diáfisis DMO',     'g/cm²', 'NUMERICO', 1, 18),
(@ID_FEMUR, 'Diáfisis T-Score', '',      'NUMERICO', 1, 19),
(@ID_FEMUR, 'Diáfisis Z-Score', '',      'NUMERICO', 1, 20),
-- Total fémur
(@ID_FEMUR, 'Total fémur Área',    'cm²',   'NUMERICO', 1, 21),
(@ID_FEMUR, 'Total fémur CMO',     'g',     'NUMERICO', 1, 22),
(@ID_FEMUR, 'Total fémur DMO',     'g/cm²', 'NUMERICO', 1, 23),
(@ID_FEMUR, 'Total fémur T-Score', '',      'NUMERICO', 1, 24),
(@ID_FEMUR, 'Total fémur Z-Score', '',      'NUMERICO', 1, 25);

-- ── Parámetros: DEXA Cuerpo completo ────────────────────────────────────────

INSERT INTO parametro_estudio (id_tipo_estudio, nombre, unidad, tipo, activo, orden) VALUES
-- Composición corporal
(@ID_CUERPO, 'Tejido blando',  'g',  'NUMERICO', 1,  1),
(@ID_CUERPO, 'CMO total',      'g',  'NUMERICO', 1,  2),
(@ID_CUERPO, '% Grasa total',  '%',  'NUMERICO', 1,  3),
(@ID_CUERPO, '% Grasa región', '%',  'NUMERICO', 1,  4),
(@ID_CUERPO, 'Grasa',          'g',  'NUMERICO', 1,  5),
(@ID_CUERPO, 'Magro',          'g',  'NUMERICO', 1,  6),
(@ID_CUERPO, 'Masa total',     'g',  'NUMERICO', 1,  7),
-- DMO regional
(@ID_CUERPO, 'Brazos DMO',          'g/cm²', 'NUMERICO', 1,  8),
(@ID_CUERPO, 'Piernas DMO',         'g/cm²', 'NUMERICO', 1,  9),
(@ID_CUERPO, 'Tronco DMO',          'g/cm²', 'NUMERICO', 1, 10),
(@ID_CUERPO, 'Costillas DMO',       'g/cm²', 'NUMERICO', 1, 11),
(@ID_CUERPO, 'Columna (cuerpo) DMO','g/cm²', 'NUMERICO', 1, 12),
(@ID_CUERPO, 'Pelvis DMO',          'g/cm²', 'NUMERICO', 1, 13),
(@ID_CUERPO, 'Total cuerpo DMO',    'g/cm²', 'NUMERICO', 1, 14);

-- ── Alias para el parser automático ─────────────────────────────────────────
-- Mapea los códigos que el parser extrae (GRUPO_MEDICION) al parámetro correspondiente.

-- Columna: alias por región
INSERT INTO alias_parametro_estudio (id_parametro, id_tipo_estudio, alias, alias_normalizado, orden)
SELECT p.id_parametro, @ID_COLUMNA,
CONCAT(
    CASE
        WHEN p.nombre LIKE 'L1-L4%' THEN 'L1-L4'
        WHEN p.nombre LIKE 'L1-L3%' THEN 'L1-L3'
        WHEN p.nombre LIKE 'L1-L2%' THEN 'L1-L2'
        WHEN p.nombre LIKE 'L2-L4%' THEN 'L2-L4'
        WHEN p.nombre LIKE 'L2-L3%' THEN 'L2-L3'
        WHEN p.nombre LIKE 'L3-L4%' THEN 'L3-L4'
        WHEN p.nombre LIKE 'L1%' THEN 'L1'
        WHEN p.nombre LIKE 'L2%' THEN 'L2'
        WHEN p.nombre LIKE 'L3%' THEN 'L3'
        WHEN p.nombre LIKE 'L4%' THEN 'L4'
    END, '_',
    CASE
        WHEN p.nombre LIKE '%Área' THEN 'AREA_CM2'
        WHEN p.nombre LIKE '%CMO' THEN 'CMO_G'
        WHEN p.nombre LIKE '%DMO' THEN 'DMO_G_CM2'
        WHEN p.nombre LIKE '%T-Score' THEN 'T_SCORE'
        WHEN p.nombre LIKE '%Z-Score' THEN 'Z_SCORE'
    END
),
UPPER(CONCAT(
    CASE
        WHEN p.nombre LIKE 'L1-L4%' THEN 'L1-L4'
        WHEN p.nombre LIKE 'L1-L3%' THEN 'L1-L3'
        WHEN p.nombre LIKE 'L1-L2%' THEN 'L1-L2'
        WHEN p.nombre LIKE 'L2-L4%' THEN 'L2-L4'
        WHEN p.nombre LIKE 'L2-L3%' THEN 'L2-L3'
        WHEN p.nombre LIKE 'L3-L4%' THEN 'L3-L4'
        WHEN p.nombre LIKE 'L1%' THEN 'L1'
        WHEN p.nombre LIKE 'L2%' THEN 'L2'
        WHEN p.nombre LIKE 'L3%' THEN 'L3'
        WHEN p.nombre LIKE 'L4%' THEN 'L4'
    END, '_',
    CASE
        WHEN p.nombre LIKE '%Área' THEN 'AREA_CM2'
        WHEN p.nombre LIKE '%CMO' THEN 'CMO_G'
        WHEN p.nombre LIKE '%DMO' THEN 'DMO_G_CM2'
        WHEN p.nombre LIKE '%T-Score' THEN 'T_SCORE'
        WHEN p.nombre LIKE '%Z-Score' THEN 'Z_SCORE'
    END
)), 1
FROM parametro_estudio p
WHERE p.id_tipo_estudio = @ID_COLUMNA;

-- Fémur: alias por región
INSERT INTO alias_parametro_estudio (id_parametro, id_tipo_estudio, alias, alias_normalizado, orden)
SELECT p.id_parametro, @ID_FEMUR,
CONCAT(
    CASE
        WHEN p.nombre LIKE 'Cuello%' THEN 'CUELLO'
        WHEN p.nombre LIKE 'Ward%' THEN 'WARDS'
        WHEN p.nombre LIKE 'Trocánter%' THEN 'TROCANTER'
        WHEN p.nombre LIKE 'Diáfisis%' THEN 'DIAFISIS'
        WHEN p.nombre LIKE 'Total fémur%' THEN 'TOTAL_FEMUR'
    END, '_',
    CASE
        WHEN p.nombre LIKE '%Área' THEN 'AREA_CM2'
        WHEN p.nombre LIKE '%CMO' THEN 'CMO_G'
        WHEN p.nombre LIKE '%DMO' THEN 'DMO_G_CM2'
        WHEN p.nombre LIKE '%T-Score' THEN 'T_SCORE'
        WHEN p.nombre LIKE '%Z-Score' THEN 'Z_SCORE'
    END
),
UPPER(CONCAT(
    CASE
        WHEN p.nombre LIKE 'Cuello%' THEN 'CUELLO'
        WHEN p.nombre LIKE 'Ward%' THEN 'WARDS'
        WHEN p.nombre LIKE 'Trocánter%' THEN 'TROCANTER'
        WHEN p.nombre LIKE 'Diáfisis%' THEN 'DIAFISIS'
        WHEN p.nombre LIKE 'Total fémur%' THEN 'TOTAL_FEMUR'
    END, '_',
    CASE
        WHEN p.nombre LIKE '%Área' THEN 'AREA_CM2'
        WHEN p.nombre LIKE '%CMO' THEN 'CMO_G'
        WHEN p.nombre LIKE '%DMO' THEN 'DMO_G_CM2'
        WHEN p.nombre LIKE '%T-Score' THEN 'T_SCORE'
        WHEN p.nombre LIKE '%Z-Score' THEN 'Z_SCORE'
    END
)), 1
FROM parametro_estudio p
WHERE p.id_tipo_estudio = @ID_FEMUR;

-- Cuerpo completo: alias directos
INSERT INTO alias_parametro_estudio (id_parametro, id_tipo_estudio, alias, alias_normalizado, orden)
SELECT p.id_parametro, @ID_CUERPO,
    CASE p.nombre
        WHEN 'Tejido blando'   THEN 'COMP_CORPORAL_TEJIDO_BLANDO_G'
        WHEN 'CMO total'       THEN 'COMP_CORPORAL_CMO_TOTAL_G'
        WHEN '% Grasa total'   THEN 'COMP_CORPORAL_PCT_GRASA_TOTAL'
        WHEN '% Grasa región'  THEN 'COMP_CORPORAL_PCT_GRASA_REGION'
        WHEN 'Grasa'           THEN 'COMP_CORPORAL_GRASA_G'
        WHEN 'Magro'           THEN 'COMP_CORPORAL_MAGRO_G'
        WHEN 'Masa total'      THEN 'COMP_CORPORAL_MASA_TOTAL_G'
        WHEN 'Brazos DMO'           THEN 'BRAZOS_DMO_G_CM2'
        WHEN 'Piernas DMO'          THEN 'PIERNAS_DMO_G_CM2'
        WHEN 'Tronco DMO'           THEN 'TRONCO_DMO_G_CM2'
        WHEN 'Costillas DMO'        THEN 'COSTILLAS_DMO_G_CM2'
        WHEN 'Columna (cuerpo) DMO' THEN 'COLUMNA_CUERPO_DMO_G_CM2'
        WHEN 'Pelvis DMO'           THEN 'PELVIS_DMO_G_CM2'
        WHEN 'Total cuerpo DMO'     THEN 'TOTAL_CUERPO_DMO_G_CM2'
    END,
    UPPER(CASE p.nombre
        WHEN 'Tejido blando'   THEN 'COMP_CORPORAL_TEJIDO_BLANDO_G'
        WHEN 'CMO total'       THEN 'COMP_CORPORAL_CMO_TOTAL_G'
        WHEN '% Grasa total'   THEN 'COMP_CORPORAL_PCT_GRASA_TOTAL'
        WHEN '% Grasa región'  THEN 'COMP_CORPORAL_PCT_GRASA_REGION'
        WHEN 'Grasa'           THEN 'COMP_CORPORAL_GRASA_G'
        WHEN 'Magro'           THEN 'COMP_CORPORAL_MAGRO_G'
        WHEN 'Masa total'      THEN 'COMP_CORPORAL_MASA_TOTAL_G'
        WHEN 'Brazos DMO'           THEN 'BRAZOS_DMO_G_CM2'
        WHEN 'Piernas DMO'          THEN 'PIERNAS_DMO_G_CM2'
        WHEN 'Tronco DMO'           THEN 'TRONCO_DMO_G_CM2'
        WHEN 'Costillas DMO'        THEN 'COSTILLAS_DMO_G_CM2'
        WHEN 'Columna (cuerpo) DMO' THEN 'COLUMNA_CUERPO_DMO_G_CM2'
        WHEN 'Pelvis DMO'           THEN 'PELVIS_DMO_G_CM2'
        WHEN 'Total cuerpo DMO'     THEN 'TOTAL_CUERPO_DMO_G_CM2'
    END),
    1
FROM parametro_estudio p
WHERE p.id_tipo_estudio = @ID_CUERPO;
