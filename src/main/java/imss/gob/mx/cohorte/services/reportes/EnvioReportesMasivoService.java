package imss.gob.mx.cohorte.services.reportes;

import imss.gob.mx.cohorte.infrastructure.email.EmailService;
import imss.gob.mx.cohorte.infrastructure.minio.MinioStorageService;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.Muestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.MuestraRepository;
import imss.gob.mx.cohorte.modules.documentos.*;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedico;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedicoRepository;
import imss.gob.mx.cohorte.modules.estudios.adjuntos.EstudioAdjuntoRepository;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamen;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamenRepository;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.paciente.PacienteRepository;
import imss.gob.mx.cohorte.modules.reportes.envio.*;
import imss.gob.mx.cohorte.services.almacenamiento.muestra.MuestraService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.thymeleaf.context.Context;

import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnvioReportesMasivoService {

    private final EnvioReporteMasivoRepository envioRepository;
    private final EnvioReporteDestinatarioRepository destinatarioRepository;
    private final PacienteRepository pacienteRepository;
    private final EstudioMedicoRepository estudioMedicoRepository;
    private final ResultadoExamenRepository resultadoExamenRepository;
    private final DocumentoRepository documentoRepository;
    private final EstudioAdjuntoRepository estudioAdjuntoRepository;
    private final PacienteDocumentoRepository pacienteDocumentoRepository;
    private final EstudioDocumentoRepository estudioDocumentoRepository;
    private final ResultadoExamenDocumentoRepository resultadoExamenDocumentoRepository;
    private final MuestraDocumentoRepository muestraDocumentoRepository;
    private final MuestraRepository muestraRepository;
    private final MaquetadorReporte maquetador;
    private final ReportePdfService pdfService;
    private final EmailService emailService;
    private final MinioStorageService minioService;
    private final MuestraService muestraService;
    private final PlatformTransactionManager txManager;

    private static final long MAX_ADJUNTOS_BYTES = 20L * 1024 * 1024; // 20 MB por email

    private record PlantillaData(String nombre, String diseno) {}
    private record DocInfo(String objectKey, String nombreOriginal, String mimeType, String origen) {}

    @Async("envioReportesExecutor")
    public void procesarEnvio(Long idEnvio, List<String> documentoRefs,
                               List<String> correosCC, List<String> correosBCC,
                               Authentication auth) {
        if (auth != null) {
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        try {
            log.info("Iniciando envío masivo id={}", idEnvio);
            TransactionTemplate tx = new TransactionTemplate(txManager);

            Long idInstitucion;
            String mensaje;
            boolean incluirMensaje;
            List<Long> destinatarioIds;
            List<PlantillaData> plantillas;

            try {
                var envioData = tx.execute(status -> {
                    EnvioReporteMasivo envio = envioRepository.findById(idEnvio).orElseThrow();
                    envio.setEstado(EstadoEnvio.EN_PROCESO);
                    envioRepository.save(envio);

                    List<Long> dIds = envio.getDestinatarios().stream()
                            .map(EnvioReporteDestinatario::getId).toList();
                    List<PlantillaData> pData = envio.getPlantillas().stream()
                            .map(ep -> new PlantillaData(
                                    ep.getPlantilla().getNombre(),
                                    ep.getPlantilla().getDiseno()))
                            .toList();

                    return new Object[]{
                            envio.getInstitucion().getId(),
                            envio.getMensajePersonalizado(),
                            envio.isIncluirMensaje(),
                            dIds, pData
                    };
                });

                idInstitucion = (Long) envioData[0];
                mensaje = (String) envioData[1];
                incluirMensaje = (Boolean) envioData[2];
                @SuppressWarnings("unchecked")
                List<Long> tmpIds = (List<Long>) envioData[3];
                destinatarioIds = tmpIds;
                @SuppressWarnings("unchecked")
                List<PlantillaData> tmpPl = (List<PlantillaData>) envioData[4];
                plantillas = tmpPl;
            } catch (Exception e) {
                log.error("Error cargando envío masivo id={}: {}", idEnvio, e.getMessage());
                marcarError(tx, idEnvio);
                return;
            }

            for (Long destId : destinatarioIds) {
                procesarDestinatarioSeguro(tx, destId, idEnvio, idInstitucion,
                        plantillas, documentoRefs, incluirMensaje, mensaje, correosCC, correosBCC);
            }

            tx.executeWithoutResult(status -> {
                EnvioReporteMasivo envio = envioRepository.findById(idEnvio).orElseThrow();
                envio.setEstado(envio.getFallidos() > 0
                        ? EstadoEnvio.COMPLETADO_CON_ERRORES : EstadoEnvio.COMPLETADO);
                envio.setFechaFinalizacion(Instant.now());
                envioRepository.save(envio);
            });

            enviarResumenAlCreador(tx, idEnvio);
            log.info("Envío masivo id={} finalizado", idEnvio);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void procesarDestinatarioSeguro(TransactionTemplate tx, Long destId, Long idEnvio,
                                             Long idInstitucion, List<PlantillaData> plantillas,
                                             List<String> documentoRefs, boolean incluirMensaje,
                                             String mensaje, List<String> correosCC,
                                             List<String> correosBCC) {
        try {
            String pacienteUuid = tx.execute(status -> {
                EnvioReporteDestinatario dest = destinatarioRepository.findById(destId).orElseThrow();
                return dest.getPaciente().getUuid();
            });

            String email;
            String nombreCompleto;
            List<EmailService.Adjunto> adjuntos = new ArrayList<>();
            List<String> advertencias = new ArrayList<>();
            int adjuntosSolicitados = 0;

            var pacienteInfo = tx.execute(status -> {
                Paciente p = pacienteRepository.findByUuid(pacienteUuid).orElseThrow();
                String e = p.getPersona() != null ? p.getPersona().getEmail() : null;
                String n = nombreDeParticipante(p);
                return new String[]{e, n};
            });

            email = pacienteInfo[0];
            nombreCompleto = pacienteInfo[1];

            if (email == null || email.isBlank()) {
                marcarDestinatario(tx, destId, idEnvio, EstadoDestinatario.SIN_EMAIL,
                        "Sin correo registrado", 0, 0, null);
                return;
            }

            for (PlantillaData plantilla : plantillas) {
                if (plantilla.diseno() == null || plantilla.diseno().isBlank()) {
                    advertencias.add("Plantilla '" + plantilla.nombre() + "' sin diseño configurado");
                    continue;
                }
                adjuntosSolicitados++;
                try {
                    byte[] pdf = generarPdfParticipante(tx, pacienteUuid, idInstitucion, plantilla);
                    String nombrePdf = plantilla.nombre().replaceAll("[^A-Za-z0-9áéíóúñÁÉÍÓÚÑ ._-]", "_") + ".pdf";
                    adjuntos.add(new EmailService.Adjunto(nombrePdf, pdf, "application/pdf"));
                } catch (Exception e) {
                    advertencias.add("Error al generar PDF '" + plantilla.nombre() + "': " + truncar(e.getMessage(), 120));
                    log.warn("Error generando PDF plantilla '{}' para {}: {}",
                            plantilla.nombre(), pacienteUuid, e.getMessage());
                }
            }

            List<String> documentosAdjuntados = new ArrayList<>();
            if (documentoRefs != null && !documentoRefs.isEmpty()) {
                List<DocInfo> docs = cargarDocumentosSeleccionados(tx, pacienteUuid, documentoRefs);
                adjuntosSolicitados += docs.size();
                long totalBytes = adjuntos.stream().mapToLong(a -> a.contenido().length).sum();
                for (DocInfo doc : docs) {
                    String etiqueta = doc.origen() + " (" + doc.nombreOriginal() + ")";
                    if (totalBytes >= MAX_ADJUNTOS_BYTES) {
                        advertencias.add("Documento de " + etiqueta + " omitido: se excedió el límite de 20 MB");
                        continue;
                    }
                    try (InputStream is = minioService.getObjectStream(doc.objectKey())) {
                        byte[] bytes = is.readAllBytes();
                        if (totalBytes + bytes.length > MAX_ADJUNTOS_BYTES) {
                            advertencias.add("Documento de " + etiqueta + " omitido: se excedió el límite de 20 MB");
                            continue;
                        }
                        adjuntos.add(new EmailService.Adjunto(doc.nombreOriginal(), bytes, doc.mimeType()));
                        documentosAdjuntados.add(etiqueta);
                        totalBytes += bytes.length;
                    } catch (Exception e) {
                        advertencias.add("No se encontró el archivo de " + etiqueta);
                        log.warn("Error descargando documento '{}' para {}: {}",
                                doc.nombreOriginal(), pacienteUuid, e.getMessage());
                    }
                }
            }

            Context ctx = new Context();
            ctx.setVariable("nombre", nombreCompleto);
            ctx.setVariable("mensaje", incluirMensaje ? mensaje : null);
            ctx.setVariable("reportes", plantillas.stream().map(PlantillaData::nombre).toList());
            ctx.setVariable("documentos", documentosAdjuntados);
            ctx.setVariable("cantidadAdjuntos", adjuntos.size());

            emailService.enviarConAdjuntos(
                    email,
                    "Reportes — Cohorte de Trabajadores de la Salud",
                    "email/envio-reportes",
                    ctx,
                    adjuntos,
                    correosCC != null ? correosCC : List.of(),
                    correosBCC != null ? correosBCC : List.of());

            String obs = advertencias.isEmpty() ? null : String.join(" | ", advertencias);
            marcarDestinatario(tx, destId, idEnvio, EstadoDestinatario.ENVIADO, null,
                    adjuntosSolicitados, adjuntos.size(), obs);

        } catch (Exception e) {
            log.error("Error procesando destinatario id={}: {}", destId, e.getMessage(), e);
            marcarDestinatario(tx, destId, idEnvio, EstadoDestinatario.ERROR,
                    truncar(e.getMessage(), 490), 0, 0, null);
        }
    }

    private byte[] generarPdfParticipante(TransactionTemplate tx, String uuid,
                                           Long idInstitucion, PlantillaData plantilla) {
        var contextoData = tx.execute(status -> {
            Paciente paciente = pacienteRepository.findByUuid(uuid).orElseThrow();
            List<EstudioMedico> estudios = estudioMedicoRepository
                    .findAllByPaciente_UuidOrderByFechaEstudioDesc(uuid);
            List<ResultadoExamen> examenes = resultadoExamenRepository
                    .findAllByPaciente_UuidAndInstitucion_IdOrderByFechaResultadoDesc(uuid, idInstitucion);
            long muestras = muestraService.countByPacienteUuid(uuid);

            ContextoReporte ctx = new ContextoReporte(paciente, estudios, examenes, null,
                    new ContextoReporte.Totales(estudios.size(), examenes.size(), muestras));
            String html = maquetador.maquetar(plantilla.diseno(), ctx);
            return html;
        });

        return pdfService.aPdf(contextoData);
    }

    private List<DocInfo> cargarDocumentosSeleccionados(TransactionTemplate tx, String uuid,
                                                         List<String> documentoRefs) {
        return tx.execute(status -> {
            List<DocInfo> docs = new ArrayList<>();

            java.util.Set<Long> docIdsSolicitados = new java.util.HashSet<>();
            java.util.Set<Long> adjIdsSolicitados = new java.util.HashSet<>();
            for (String ref : documentoRefs) {
                if (ref.startsWith("DOC:")) {
                    docIdsSolicitados.add(Long.parseLong(ref.substring(4)));
                } else if (ref.startsWith("ADJ:")) {
                    adjIdsSolicitados.add(Long.parseLong(ref.substring(4)));
                }
            }

            if (!docIdsSolicitados.isEmpty()) {
                java.util.Map<Long, String> docIdOrigen = new java.util.HashMap<>();

                pacienteDocumentoRepository.findByPaciente_UuidOrderByDocumento_FechaSubidaDesc(uuid)
                        .forEach(pd -> docIdOrigen.putIfAbsent(pd.getDocumento().getId(), "Participante"));

                List<EstudioMedico> estudios = estudioMedicoRepository
                        .findAllByPaciente_UuidOrderByFechaEstudioDesc(uuid);
                for (EstudioMedico est : estudios) {
                    String nombreEst = est.getTipoEstudio() != null ? est.getTipoEstudio().getNombre() : "Estudio";
                    estudioDocumentoRepository.findByEstudio_IdOrderByOrdenAsc(est.getId())
                            .forEach(ed -> docIdOrigen.putIfAbsent(ed.getDocumento().getId(), "Estudio: " + nombreEst));
                }

                List<ResultadoExamen> examenes = resultadoExamenRepository.findByPaciente_Uuid(uuid);
                for (ResultadoExamen rex : examenes) {
                    String nombreEx = rex.getExamen() != null ? rex.getExamen().getParametro() : "Examen";
                    resultadoExamenDocumentoRepository
                            .findByResultadoExamen_IdOrderByDocumento_FechaSubidaDesc(rex.getId())
                            .forEach(rd -> docIdOrigen.putIfAbsent(rd.getDocumento().getId(), "Examen: " + nombreEx));
                }

                List<Muestra> muestras = muestraRepository.findAllByPaciente_Uuid(uuid);
                for (Muestra m : muestras) {
                    String nombreM = m.getTipoMuestra() != null ? m.getTipoMuestra().getNombre() : "Muestra";
                    muestraDocumentoRepository.findByMuestra_IdOrderByDocumento_FechaSubidaDesc(m.getId())
                            .forEach(md -> docIdOrigen.putIfAbsent(md.getDocumento().getId(), "Muestra: " + nombreM));
                }

                for (Long docId : docIdsSolicitados) {
                    String origen = docIdOrigen.get(docId);
                    if (origen == null) continue;
                    documentoRepository.findById(docId).ifPresent(doc -> {
                        if (doc.isArchivoSubido() && doc.getObjectKey() != null) {
                            docs.add(new DocInfo(
                                    doc.getObjectKey(),
                                    doc.getNombreOriginal(),
                                    doc.getMimeType(),
                                    origen));
                        }
                    });
                }
            }

            if (!adjIdsSolicitados.isEmpty()) {
                java.util.Map<Long, String> estudioNombres = new java.util.HashMap<>();
                estudioMedicoRepository.findAllByPaciente_UuidOrderByFechaEstudioDesc(uuid)
                        .forEach(est -> estudioNombres.put(est.getId(),
                                est.getTipoEstudio() != null ? est.getTipoEstudio().getNombre() : "Estudio"));

                for (Long adjId : adjIdsSolicitados) {
                    estudioAdjuntoRepository.findById(adjId).ifPresent(adj -> {
                        if (adj.getRutaUrl() != null
                                && adj.getEstudio() != null
                                && estudioNombres.containsKey(adj.getEstudio().getId())) {
                            docs.add(new DocInfo(
                                    adj.getRutaUrl(),
                                    adj.getNombreOriginal(),
                                    adj.getMimeType(),
                                    "Estudio: " + estudioNombres.get(adj.getEstudio().getId())));
                        }
                    });
                }
            }

            return docs;
        });
    }

    private void marcarDestinatario(TransactionTemplate tx, Long destId, Long idEnvio,
                                     EstadoDestinatario estado, String error,
                                     int adjuntosSolicitados, int adjuntosCantidad,
                                     String observaciones) {
        tx.executeWithoutResult(status -> {
            EnvioReporteDestinatario dest = destinatarioRepository.findById(destId).orElseThrow();
            dest.setEstado(estado);
            dest.setError(error);
            dest.setAdjuntosSolicitados(adjuntosSolicitados);
            dest.setAdjuntosCantidad(adjuntosCantidad);
            dest.setObservaciones(observaciones);
            if (estado == EstadoDestinatario.ENVIADO) dest.setFechaEnvio(Instant.now());
            destinatarioRepository.save(dest);

            EnvioReporteMasivo envio = envioRepository.findById(idEnvio).orElseThrow();
            if (estado == EstadoDestinatario.ENVIADO) {
                envio.setEnviados(envio.getEnviados() + 1);
            } else {
                envio.setFallidos(envio.getFallidos() + 1);
            }
            envioRepository.save(envio);
        });
    }

    private record ResumenDestinatario(String nombre, String email, String estado,
                                          int adjuntosSolicitados, int adjuntosCantidad,
                                          String observaciones, String error) {}

    private void enviarResumenAlCreador(TransactionTemplate tx, Long idEnvio) {
        try {
            var resumenData = tx.execute(status -> {
                EnvioReporteMasivo envio = envioRepository.findById(idEnvio).orElseThrow();
                String emailCreador = envio.getCreadoPor() != null
                        && envio.getCreadoPor().getPersona() != null
                        ? envio.getCreadoPor().getPersona().getEmail() : null;
                int total = envio.getTotalDestinatarios();
                int enviados = envio.getEnviados();
                int fallidos = envio.getFallidos();

                List<ResumenDestinatario> dests = envio.getDestinatarios().stream()
                        .map(d -> new ResumenDestinatario(
                                nombreDeParticipante(d.getPaciente()),
                                d.getPaciente().getPersona() != null ? d.getPaciente().getPersona().getEmail() : null,
                                d.getEstado().name(),
                                d.getAdjuntosSolicitados(),
                                d.getAdjuntosCantidad(),
                                d.getObservaciones(),
                                d.getError()))
                        .toList();

                return new Object[]{emailCreador, total, enviados, fallidos, dests};
            });

            String emailCreador = (String) resumenData[0];
            if (emailCreador == null || emailCreador.isBlank()) {
                log.warn("No se puede enviar resumen del envío {}: el creador no tiene correo", idEnvio);
                return;
            }

            int total = (int) resumenData[1];
            int enviados = (int) resumenData[2];
            int fallidos = (int) resumenData[3];
            @SuppressWarnings("unchecked")
            List<ResumenDestinatario> dests = (List<ResumenDestinatario>) resumenData[4];

            boolean hayAdvertencias = dests.stream().anyMatch(d ->
                    d.observaciones() != null || (d.adjuntosSolicitados() > 0 && d.adjuntosCantidad() < d.adjuntosSolicitados()));

            Context ctx = new Context();
            ctx.setVariable("totalDestinatarios", total);
            ctx.setVariable("enviados", enviados);
            ctx.setVariable("fallidos", fallidos);
            ctx.setVariable("destinatarios", dests);
            ctx.setVariable("hayAdvertencias", hayAdvertencias);

            emailService.enviarConAdjuntos(
                    emailCreador,
                    "Resumen de envío masivo — Cohorte de Trabajadores de la Salud",
                    "email/resumen-envio",
                    ctx,
                    List.of(),
                    List.of(),
                    List.of());

            log.info("Resumen del envío {} enviado a {}", idEnvio, emailCreador);
        } catch (Exception e) {
            log.error("Error enviando resumen del envío {}: {}", idEnvio, e.getMessage());
        }
    }

    private void marcarError(TransactionTemplate tx, Long idEnvio) {
        try {
            tx.executeWithoutResult(status -> {
                EnvioReporteMasivo envio = envioRepository.findById(idEnvio).orElseThrow();
                envio.setEstado(EstadoEnvio.CANCELADO);
                envio.setFechaFinalizacion(Instant.now());
                envioRepository.save(envio);
            });
        } catch (Exception ignored) {}
    }

    private String nombreDeParticipante(Paciente p) {
        if (p.getPersona() == null) return "Participante";
        var per = p.getPersona();
        StringBuilder sb = new StringBuilder();
        if (per.getNombre() != null) sb.append(per.getNombre());
        if (per.getSegundoNombre() != null) sb.append(" ").append(per.getSegundoNombre());
        if (per.getApellidoPaterno() != null) sb.append(" ").append(per.getApellidoPaterno());
        if (per.getApellidoMaterno() != null) sb.append(" ").append(per.getApellidoMaterno());
        return sb.toString().trim();
    }

    private static String truncar(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}
