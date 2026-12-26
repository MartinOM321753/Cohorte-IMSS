package imss.gob.mx.cohorte.services.dexa;

import imss.gob.mx.cohorte.modules.estudios.EstudioMedico;
import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.modules.usuarios.user.BeanUser;
import org.hibernate.Hibernate;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedicoRepository;
import imss.gob.mx.cohorte.modules.estudios.parametros.ParametroEstudio;
import imss.gob.mx.cohorte.modules.estudios.resultados.ResultadoEstudio;
import imss.gob.mx.cohorte.modules.estudios.tipos.TipoEstudio;
import imss.gob.mx.cohorte.modules.estudios.tipos.TipoEstudioRepository;
import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.paciente.PacienteRepository;
import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.services.fase.FaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CargaDexaService {

    private final EncoreFileParser parser;
    private final PacienteRepository pacienteRepository;
    private final TipoEstudioRepository tipoEstudioRepository;
    private final EstudioMedicoRepository estudioMedicoRepository;
    private final InstitucionContextService institucionContextService;
    private final FaseService faseService;
    private final TransactionTemplate transactionTemplate;

    private static final Map<TipoScanDexa, String> NOMBRE_TIPO_ESTUDIO = Map.of(
            TipoScanDexa.COLUMNA, "DEXA Columna",
            TipoScanDexa.FEMUR, "DEXA Fémur",
            TipoScanDexa.CUERPO, "DEXA Cuerpo completo"
    );

    @Transactional(readOnly = true)
    public PrevisualizacionDexa previsualizar(List<MultipartFile> archivos) {
        Institucion institucion = institucionContextService.getInstitucionActual();
        List<PrevisualizacionDexa.ArchivoPrevisualizado> previsualizados = new ArrayList<>();
        int reconocidos = 0;
        int identificados = 0;
        int conError = 0;

        for (MultipartFile archivo : archivos) {
            String nombre = archivo.getOriginalFilename();
            if (nombre == null) nombre = "desconocido";

            TipoScanDexa tipo = TipoScanDexa.desdeExtension(nombre);
            if (tipo == null) {
                continue;
            }

            reconocidos++;
            List<String> avisos = new ArrayList<>();

            try {
                byte[] datos = archivo.getBytes();
                DatosExtraidosDexa extraidos = parser.parsear(datos, nombre);

                Paciente paciente = resolverPaciente(extraidos.demograficos(), institucion.getId());
                Long idPaciente = null;
                String folioParticipante = null;

                if (paciente != null) {
                    idPaciente = paciente.getId();
                    folioParticipante = paciente.getFolio();
                    identificados++;
                } else if (extraidos.demograficos().codigoPaciente() != null) {
                    avisos.add("Código " + extraidos.demograficos().codigoPaciente()
                            + " no corresponde a ningún participante registrado");
                } else {
                    avisos.add("No se pudo extraer el código del participante del archivo");
                }

                int totalMediciones = extraidos.mediciones().values().stream()
                        .mapToInt(Map::size).sum();

                if (totalMediciones == 0) {
                    avisos.add("No se encontraron mediciones en el archivo");
                    conError++;
                }

                previsualizados.add(new PrevisualizacionDexa.ArchivoPrevisualizado(
                        nombre,
                        tipo.name(),
                        extraidos.demograficos().codigoPaciente(),
                        extraidos.demograficos().nombrePaciente(),
                        folioParticipante,
                        idPaciente,
                        totalMediciones,
                        avisos,
                        extraidos.mediciones()
                ));

            } catch (Exception e) {
                log.error("Error procesando archivo DEXA {}: {}", nombre, e.getMessage());
                conError++;
                previsualizados.add(new PrevisualizacionDexa.ArchivoPrevisualizado(
                        nombre, tipo.name(), null, null, null, null, 0,
                        List.of("Error leyendo el archivo: " + e.getMessage()),
                        Map.of()
                ));
            }
        }

        return new PrevisualizacionDexa(archivos.size(), reconocidos, identificados, conError, previsualizados);
    }

    @Transactional(rollbackFor = Exception.class)
    public ResultadoCargaDexa confirmar(List<MultipartFile> archivos) {
        List<ArchivoDexaEnMemoria> enMemoria = new ArrayList<>();
        for (MultipartFile archivo : archivos) {
            try {
                String nombre = archivo.getOriginalFilename();
                if (nombre == null) nombre = "desconocido";
                enMemoria.add(new ArchivoDexaEnMemoria(nombre, archivo.getBytes()));
            } catch (Exception e) {
                log.error("Error leyendo MultipartFile: {}", e.getMessage());
            }
        }
        return confirmarDesdeMemoria(enMemoria);
    }

    public ResultadoCargaDexa confirmarDesdeMemoria(List<ArchivoDexaEnMemoria> archivos) {
        Institucion institucion = institucionContextService.getInstitucionActual();
        var usuario = institucionContextService.getUsuarioActual();
        var faseActiva = faseService.getActivaOrNull();

        Map<TipoScanDexa, TipoEstudio> tiposEstudio = transactionTemplate.execute(status -> {
            status.setRollbackOnly();
            Map<TipoScanDexa, TipoEstudio> mapa = cargarTiposEstudio(institucion);
            for (TipoEstudio t : mapa.values()) {
                Hibernate.initialize(t.getParametros());
                t.getParametros().forEach(p -> Hibernate.initialize(p.getAlias()));
            }
            return mapa;
        });

        int estudiosCreados = 0;
        int resultadosGuardados = 0;
        int omitidos = 0;
        List<String> avisos = new ArrayList<>();

        for (ArchivoDexaEnMemoria archivo : archivos) {
            String nombre = archivo.nombreOriginal();

            TipoScanDexa tipo = TipoScanDexa.desdeExtension(nombre);
            if (tipo == null) continue;

            TipoEstudio tipoEstudio = tiposEstudio.get(tipo);
            if (tipoEstudio == null) {
                avisos.add(nombre + ": no existe el tipo de estudio '" + NOMBRE_TIPO_ESTUDIO.get(tipo) + "'");
                omitidos++;
                continue;
            }

            try {
                DatosExtraidosDexa extraidos = parser.parsear(archivo.datos(), nombre);

                if (extraidos.mediciones().isEmpty()) {
                    avisos.add(nombre + ": sin mediciones");
                    omitidos++;
                    continue;
                }

                Fase faseArchivo = resolverFase(extraidos.fechaScan(), faseActiva);
                if (faseArchivo == null) {
                    avisos.add(nombre + ": sin fase (fecha scan " + extraidos.fechaScan() + " no cae en ninguna fase)");
                    omitidos++;
                    continue;
                }

                int[] conteo = guardarEstudioEnTransaccion(
                        extraidos, tipoEstudio, institucion, faseArchivo, usuario, nombre);
                if (conteo[0] == 0) {
                    avisos.add(nombre + ": participante no identificado");
                    omitidos++;
                } else {
                    estudiosCreados += conteo[0];
                    resultadosGuardados += conteo[1];
                }

            } catch (Exception e) {
                log.error("Error confirmando archivo DEXA {}: {}", nombre, e.getMessage());
                avisos.add(nombre + ": " + e.getMessage());
                omitidos++;
            }
        }

        return new ResultadoCargaDexa(estudiosCreados, resultadosGuardados, omitidos, avisos);
    }

    private Fase resolverFase(LocalDate fechaScan, Fase faseActiva) {
        if (fechaScan != null) {
            Fase porFecha = faseService.getByFechaOrNull(fechaScan);
            if (porFecha != null) return porFecha;
        }
        return faseActiva;
    }

    private int[] guardarEstudioEnTransaccion(DatosExtraidosDexa extraidos,
                                               TipoEstudio tipoEstudio,
                                               Institucion institucion,
                                               Fase fase,
                                               BeanUser usuario,
                                               String nombreArchivo) {
        return transactionTemplate.execute(status -> {
            Paciente paciente = resolverPaciente(extraidos.demograficos(), institucion.getId());
            if (paciente == null) {
                return new int[]{0, 0};
            }

            LocalDateTime fechaEstudio = extraidos.fechaScan() != null
                    ? extraidos.fechaScan().atStartOfDay()
                    : LocalDateTime.now();

            EstudioMedico estudio = new EstudioMedico();
            estudio.setPaciente(paciente);
            estudio.setTipoEstudio(tipoEstudio);
            estudio.setInstitucion(institucion);
            estudio.setFase(fase);
            estudio.setUsuarioRealiza(usuario);
            estudio.setFechaEstudio(fechaEstudio);
            estudio.setFechaRegistro(LocalDateTime.now());
            estudio.setObservaciones("Importado desde archivo DEXA: " + nombreArchivo);

            List<ResultadoEstudio> resultados = crearResultados(extraidos, tipoEstudio, estudio);
            estudio.setResultadoEstudio(resultados);

            estudioMedicoRepository.save(estudio);
            return new int[]{1, resultados.size()};
        });
    }

    private Paciente resolverPaciente(DemograficosDexa demograficos, Long idInstitucion) {
        if (demograficos == null || demograficos.codigoPaciente() == null) return null;

        String codigo = demograficos.codigoPaciente().trim();

        // Intentar primero como noConsecutivo (numérico)
        try {
            long num = Long.parseLong(codigo);
            Optional<Paciente> porConsecutivo = pacienteRepository.findByNoConsecutivoAndInstitucion_Id(num, idInstitucion);
            if (porConsecutivo.isPresent()) return porConsecutivo.get();
        } catch (NumberFormatException ignored) {}

        // Fallback: buscar como folio (texto)
        Optional<Paciente> porFolio = pacienteRepository.findByFolioAndInstitucion_Id(codigo, idInstitucion);
        if (porFolio.isPresent()) return porFolio.get();

        // Intentar con padding de ceros (el folio del sistema usa 6 dígitos)
        if (codigo.matches("\\d+") && codigo.length() < 6) {
            String folioConPadding = String.format("%06d", Long.parseLong(codigo));
            return pacienteRepository.findByFolioAndInstitucion_Id(folioConPadding, idInstitucion).orElse(null);
        }

        return null;
    }

    private Map<TipoScanDexa, TipoEstudio> cargarTiposEstudio(Institucion institucion) {
        Map<TipoScanDexa, TipoEstudio> mapa = new EnumMap<>(TipoScanDexa.class);
        for (var entry : NOMBRE_TIPO_ESTUDIO.entrySet()) {
            tipoEstudioRepository.findByNombreIgnoreCaseAndInstitucion_Id(entry.getValue(), institucion.getId())
                    .ifPresent(tipo -> mapa.put(entry.getKey(), tipo));
        }
        return mapa;
    }

    private List<ResultadoEstudio> crearResultados(DatosExtraidosDexa extraidos,
                                                    TipoEstudio tipoEstudio,
                                                    EstudioMedico estudio) {
        List<ResultadoEstudio> resultados = new ArrayList<>();
        Map<String, ParametroEstudio> parametrosPorNombre = new HashMap<>();
        for (ParametroEstudio p : tipoEstudio.getParametros()) {
            parametrosPorNombre.put(p.getNombre().toUpperCase(), p);
            if (p.getAlias() != null) {
                p.getAlias().forEach(a -> parametrosPorNombre.put(a.getAlias().toUpperCase(), p));
            }
        }

        int ordenGlobal = 0;
        for (var grupoEntry : extraidos.mediciones().entrySet()) {
            String grupoCodigo = grupoEntry.getKey();
            String grupoEtiqueta = etiquetaGrupo(grupoCodigo);
            int ordenEnGrupo = 0;

            for (var medEntry : grupoEntry.getValue().entrySet()) {
                String clave = medEntry.getKey();
                Double valor = medEntry.getValue();

                if (valor == null || valor.isNaN() || valor.isInfinite()) {
                    continue;
                }

                // Buscar el parámetro: primero por GRUPO_CLAVE, luego solo CLAVE
                ParametroEstudio parametro = parametrosPorNombre.get((grupoCodigo + "_" + clave).toUpperCase());
                if (parametro == null) {
                    parametro = parametrosPorNombre.get(clave.toUpperCase());
                }
                if (parametro == null) {
                    // Crear nombre compuesto para el match
                    String nombreCompuesto = grupoEtiqueta + " " + etiquetaMedicion(clave);
                    parametro = parametrosPorNombre.get(nombreCompuesto.toUpperCase());
                }

                if (parametro == null) {
                    log.debug("Sin parámetro para {}:{} en tipo {}", grupoCodigo, clave, tipoEstudio.getNombre());
                    continue;
                }

                ResultadoEstudio r = new ResultadoEstudio();
                r.setEstudio(estudio);
                r.setParametro(parametro);
                r.setValorNumerico(valor);
                r.setGrupoCodigo(grupoCodigo);
                r.setGrupoEtiqueta(grupoEtiqueta);
                r.setOrdenResultado(ordenGlobal++);
                resultados.add(r);
                ordenEnGrupo++;
            }
        }
        return resultados;
    }

    private static String etiquetaGrupo(String codigo) {
        return switch (codigo) {
            case "L1", "L2", "L3", "L4" -> codigo;
            case "L1-L2", "L1-L3", "L1-L4", "L2-L3", "L2-L4", "L3-L4" -> codigo;
            case "CUELLO" -> "Cuello femoral";
            case "WARDS" -> "Triángulo de Ward";
            case "TROCANTER" -> "Trocánter";
            case "DIAFISIS" -> "Diáfisis";
            case "TOTAL_FEMUR" -> "Total fémur";
            case "COMP_CORPORAL" -> "Composición corporal";
            case "BRAZOS" -> "Brazos";
            case "PIERNAS" -> "Piernas";
            case "TRONCO" -> "Tronco";
            case "COSTILLAS" -> "Costillas";
            case "COLUMNA_CUERPO" -> "Columna (cuerpo)";
            case "PELVIS" -> "Pelvis";
            case "TOTAL_CUERPO" -> "Total cuerpo";
            default -> codigo;
        };
    }

    private static String etiquetaMedicion(String clave) {
        return switch (clave) {
            case "AREA_CM2" -> "Área";
            case "CMO_G" -> "CMO";
            case "DMO_G_CM2" -> "DMO";
            case "T_SCORE" -> "T-Score";
            case "Z_SCORE" -> "Z-Score";
            case "PCT_ADULTO_JOVEN" -> "% Adulto joven";
            case "PCT_AJUST_EDAD" -> "% Ajust. edad";
            case "TEJIDO_BLANDO_G" -> "Tejido blando";
            case "CMO_TOTAL_G" -> "CMO total";
            case "PCT_GRASA_TOTAL" -> "% Grasa total";
            case "PCT_GRASA_REGION" -> "% Grasa región";
            case "GRASA_G" -> "Grasa";
            case "MAGRO_G" -> "Magro";
            case "MASA_TOTAL_G" -> "Masa total";
            default -> clave;
        };
    }
}
