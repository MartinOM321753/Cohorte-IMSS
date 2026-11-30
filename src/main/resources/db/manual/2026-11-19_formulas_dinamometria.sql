-- ============================================================================
--  Las cuatro fórmulas de dinamometría del reporte
-- ============================================================================
--
--  Se ejecuta UNA VEZ por institución. No hace falta parar la aplicación.
--  Es idempotente: si una fórmula con ese nombre ya existe en la institución, la
--  deja como está.
--
--  QUÉ DA DE ALTA (catálogo de fórmulas del módulo de reportes)
--  ------------------------------------------------------------
--    1. «Fuerza de prensión»                    el resultado, con su rango P5–P95
--    2. «Percentil de fuerza de prensión»       el percentil interpolado (5 a 95)
--    3. «Banda de percentil de fuerza de prensión»  el tramo: «P40–P50», «< P5»
--    4. «Rango ideal de fuerza de prensión»     el rango esperado por sí solo según
--                                               edad y sexo (valor = mediana P50;
--                                               referencia = P5–P95)
--
--  Los cortes salen de resources/referencias/dinamometria.json, que viaja con la
--  aplicación: este guion NO carga percentiles en la base. Hace falta que el servidor
--  corra una versión que ya traiga ese archivo y las funciones percentil() y
--  bandaPercentil(); si no, las fórmulas se guardan pero salen vacías.
--
--  ANTES DE CORRERLO
--  -----------------
--  1. Poner en @institucion el id de la institución dueña del catálogo:
--         SELECT id_institucion, nombre FROM institucion;
--  2. El guion busca solo el tipo de estudio «Dinamometría» de esa institución y su
--     parámetro «Fuerza máxima registrada». Si no los encuentra se detiene sin
--     escribir nada y avisa con una fila que dice qué falta.
--
--  DESPUÉS
--  -------
--  El guion termina mostrando el id de cada fórmula. En el diseñador del reporte se
--  usan como marcadores:
--      {{formula.<id>}}            {{formula.<id>.referencia}}   {{formula.<id>.estado}}
--      {{formula.<id>.minimo}}     {{formula.<id>.maximo}}

SET @institucion = 1;      -- <-- cambiar

SET @tipo = (SELECT id_tipo_estudio FROM tipo_estudio
              WHERE nombre = 'Dinamometría' AND id_institucion = @institucion
              ORDER BY id_tipo_estudio LIMIT 1);

SET @param = (SELECT id_parametro FROM parametro_estudio
               WHERE id_tipo_estudio = @tipo AND nombre = 'Fuerza máxima registrada'
               ORDER BY id_parametro LIMIT 1);

-- Si falta alguno, esta consulta lo dice y las inserciones de abajo no escriben nada.
SELECT IF(@tipo IS NULL,
          'FALTA el tipo de estudio «Dinamometría» en esa institución: no se creará nada',
          IF(@param IS NULL,
             'FALTA el parámetro «Fuerza máxima registrada»: no se creará nada',
             CONCAT('OK: tipo ', @tipo, ', parámetro ', @param))) AS verificacion;

SET @variables = CONCAT('[',
    '{"nombre":"fuerza","clave":"estudio.', @tipo, '.param.', @param, '","unidad":"kg"},',
    '{"nombre":"p5","clave":"referencia.dinamometria.p5","unidad":"kg"},',
    '{"nombre":"p10","clave":"referencia.dinamometria.p10","unidad":"kg"},',
    '{"nombre":"p20","clave":"referencia.dinamometria.p20","unidad":"kg"},',
    '{"nombre":"p30","clave":"referencia.dinamometria.p30","unidad":"kg"},',
    '{"nombre":"p40","clave":"referencia.dinamometria.p40","unidad":"kg"},',
    '{"nombre":"p50","clave":"referencia.dinamometria.p50","unidad":"kg"},',
    '{"nombre":"p60","clave":"referencia.dinamometria.p60","unidad":"kg"},',
    '{"nombre":"p70","clave":"referencia.dinamometria.p70","unidad":"kg"},',
    '{"nombre":"p80","clave":"referencia.dinamometria.p80","unidad":"kg"},',
    '{"nombre":"p90","clave":"referencia.dinamometria.p90","unidad":"kg"},',
    '{"nombre":"p95","clave":"referencia.dinamometria.p95","unidad":"kg"}',
    ']');

INSERT INTO formula_reporte
    (nombre, descripcion, expresion, variables, expresion_minimo, expresion_maximo,
     unidad_salida, decimales, version, activo, id_institucion, fecha_creacion)
SELECT 'Fuerza de prensión',
       'Fuerza máxima de la prueba con su rango esperado P5–P95 según edad y sexo.',
       'fuerza', @variables, 'p5', 'p95', 'kg', 1, 1, TRUE, @institucion, NOW()
FROM DUAL
WHERE @param IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM formula_reporte
                   WHERE nombre = 'Fuerza de prensión' AND id_institucion = @institucion);

INSERT INTO formula_reporte
    (nombre, descripcion, expresion, variables, expresion_minimo, expresion_maximo,
     unidad_salida, decimales, version, activo, id_institucion, fecha_creacion)
SELECT 'Percentil de fuerza de prensión',
       'Percentil (5 a 95) en que cae la fuerza, interpolado entre los cortes de la tabla. Vacío fuera del P5–P95.',
       'percentil(fuerza, p5, p10, p20, p30, p40, p50, p60, p70, p80, p90, p95)',
       @variables, NULL, NULL, NULL, 0, 1, TRUE, @institucion, NOW()
FROM DUAL
WHERE @param IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM formula_reporte
                   WHERE nombre = 'Percentil de fuerza de prensión' AND id_institucion = @institucion);

INSERT INTO formula_reporte
    (nombre, descripcion, expresion, variables, expresion_minimo, expresion_maximo,
     unidad_salida, decimales, version, activo, id_institucion, fecha_creacion)
SELECT 'Banda de percentil de fuerza de prensión',
       'Tramo de la tabla en que cae la fuerza: «P40–P50», «< P5» o «> P95».',
       'bandaPercentil(fuerza, p5, p10, p20, p30, p40, p50, p60, p70, p80, p90, p95)',
       @variables, NULL, NULL, NULL, NULL, 1, TRUE, @institucion, NOW()
FROM DUAL
WHERE @param IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM formula_reporte
                   WHERE nombre = 'Banda de percentil de fuerza de prensión' AND id_institucion = @institucion);

INSERT INTO formula_reporte
    (nombre, descripcion, expresion, variables, expresion_minimo, expresion_maximo,
     unidad_salida, decimales, version, activo, id_institucion, fecha_creacion)
SELECT 'Rango ideal de fuerza de prensión',
       'Rango esperado de fuerza (P5–P95) según edad y sexo; su valor es la mediana (P50).',
       'p50', @variables, 'p5', 'p95', 'kg', 1, 1, TRUE, @institucion, NOW()
FROM DUAL
WHERE @param IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM formula_reporte
                   WHERE nombre = 'Rango ideal de fuerza de prensión' AND id_institucion = @institucion);

-- Comprobación: debe devolver las cuatro, con el id que se usa en los marcadores.
SELECT id_formula, nombre, version, activo FROM formula_reporte
 WHERE id_institucion = @institucion
   AND nombre IN ('Fuerza de prensión', 'Percentil de fuerza de prensión',
                  'Banda de percentil de fuerza de prensión',
                  'Rango ideal de fuerza de prensión')
 ORDER BY id_formula;
