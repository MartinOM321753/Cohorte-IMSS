package imss.gob.mx.cohorte.application.reportes;

import imss.gob.mx.cohorte.controllers.reportes.dto.*;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.Muestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.MuestraRepository;
import imss.gob.mx.cohorte.modules.documentos.*;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedico;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedicoRepository;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamen;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamenRepository;
import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.modules.institucion.ModuloSistema;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.paciente.PacienteRepository;
import imss.gob.mx.cohorte.modules.reportes.PlantillaReporte;
import imss.gob.mx.cohorte.modules.reportes.envio.*;
import imss.gob.mx.cohorte.modules.usuarios.user.BeanUser;
import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.security.institucion.RequireModulo;
import imss.gob.mx.cohorte.services.reportes.EnvioReportesMasivoService;
import imss.gob.mx.cohorte.services.reportes.PlantillaReporteService;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@RequireModulo(ModuloSistema.REPORTES)
public class EnvioReportesMasivoApplicationService {

    private final EnvioReporteMasivoRepository envioRepository;
    private final PacienteRepository pacienteRepository;
    private final PlantillaReporteService plantillaService;
    private final InstitucionContextService institucionCtx;
    private final EnvioReportesMasivoService envioService;
    private final EstudioMedicoRepository estudioMedicoRepository;
    private final PacienteDocumentoRepository pacienteDocumentoRepository;
    private final EstudioDocumentoRepository estudioDocumentoRepository;
    private final ResultadoExamenDocumentoRepository resultadoExamenDocumentoRepository;
    private final ResultadoExamenRepository resultadoExamenRepository;
    private final MuestraDocumentoRepository muestraDocumentoRepository;
    private final MuestraRepository muestraRepository;

    @Transactional
    public EnvioReporteMasivoResponseDTO iniciarEnvio(EnvioReporteMasivoRequestDTO request) {
        if (request.participanteUuids() == null || request.participanteUuids().isEmpty()) {
            throw new ValidationException("Debe seleccionar al menos un participante");
        }
        if (request.plantillaIds() == null || request.plantillaIds().isEmpty()) {
            throw new ValidationException("Debe seleccionar al menos una plantilla de reporte");
        }

        BeanUser usuario = institucionCtx.getUsuarioActual();
        Institucion institucion = institucionCtx.getInstitucionActual();
        Long idInstitucion = institucion.getId();

        List<Paciente> participantes = new ArrayList<>();
        for (String uuid : request.participanteUuids()) {
            Paciente p = pacienteRepository.findByUuid(uuid)
                    .orElseThrow(() -> new ObjNotFoundException("Participante no encontrado: " + uuid));
            participantes.add(p);
        }

        List<PlantillaReporte> plantillas = new ArrayList<>();
        for (Long idPlantilla : request.plantillaIds()) {
            plantillas.add(plantillaService.getById(idPlantilla));
        }

        EnvioReporteMasivo envio = new EnvioReporteMasivo();
        envio.setEstado(EstadoEnvio.PENDIENTE);
        envio.setTotalDestinatarios(participantes.size());
        envio.setEnviados(0);
        envio.setFallidos(0);
        envio.setMensajePersonalizado(request.mensajePersonalizado());
        envio.setIncluirMensaje(request.incluirMensaje());
        boolean tieneDocumentos = request.documentoRefs() != null && !request.documentoRefs().isEmpty();
        envio.setIncluirDocumentos(tieneDocumentos);

        List<String> cc = request.correosCC() != null ? request.correosCC().stream()
                .filter(e -> e != null && !e.isBlank()).distinct().toList() : List.of();
        List<String> bcc = request.correosBCC() != null ? request.correosBCC().stream()
                .filter(e -> e != null && !e.isBlank()).distinct().toList() : List.of();
        if (!cc.isEmpty()) envio.setCorreosCC(String.join(",", cc));
        if (!bcc.isEmpty()) envio.setCorreosBCC(String.join(",", bcc));

        envio.setCreadoPor(usuario);
        envio.setInstitucion(institucion);
        envio = envioRepository.save(envio);

        for (Paciente p : participantes) {
            EnvioReporteDestinatario dest = new EnvioReporteDestinatario();
            dest.setEnvioMasivo(envio);
            dest.setPaciente(p);
            dest.setEstado(EstadoDestinatario.PENDIENTE);
            envio.getDestinatarios().add(dest);
        }

        for (PlantillaReporte pl : plantillas) {
            EnvioReportePlantilla ep = new EnvioReportePlantilla();
            ep.setEnvioMasivo(envio);
            ep.setPlantilla(pl);
            envio.getPlantillas().add(ep);
        }

        envio = envioRepository.save(envio);

        List<String> docRefs = tieneDocumentos ? request.documentoRefs() : List.of();

        Long envioId = envio.getId();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                envioService.procesarEnvio(envioId, docRefs, cc, bcc, auth);
            }
        });

        return toResponseDTO(envio);
    }

    @Transactional(readOnly = true)
    public EnvioReporteProgresoDTO consultarProgreso(String uuid) {
        EnvioReporteMasivo envio = envioRepository.findByUuid(uuid)
                .orElseThrow(() -> new ObjNotFoundException("Envío no encontrado: " + uuid));

        List<EnvioReporteProgresoDTO.DestinatarioDTO> destDtos = envio.getDestinatarios().stream()
                .map(d -> new EnvioReporteProgresoDTO.DestinatarioDTO(
                        d.getPaciente().getUuid(),
                        nombreParticipante(d.getPaciente()),
                        d.getPaciente().getPersona() != null ? d.getPaciente().getPersona().getEmail() : null,
                        d.getEstado().name(),
                        d.getError(),
                        d.getAdjuntosSolicitados(),
                        d.getAdjuntosCantidad(),
                        d.getObservaciones(),
                        d.getFechaEnvio()))
                .toList();

        return new EnvioReporteProgresoDTO(
                envio.getUuid(),
                envio.getEstado().name(),
                envio.getTotalDestinatarios(),
                envio.getEnviados(),
                envio.getFallidos(),
                envio.getFechaCreacion(),
                envio.getFechaFinalizacion(),
                destDtos);
    }

    @Transactional(readOnly = true)
    public List<EnvioReporteMasivoResponseDTO> listarHistorial() {
        Long idInstitucion = institucionCtx.getIdInstitucionActual();
        return envioRepository.findByInstitucion_IdOrderByFechaCreacionDesc(idInstitucion)
                .stream()
                .map(this::toResponseDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentosParticipanteDTO> listarDocumentosDisponibles(DocumentosDisponiblesRequestDTO request) {
        if (request.participanteUuids() == null || request.participanteUuids().isEmpty()) {
            return List.of();
        }

        List<DocumentosParticipanteDTO> resultado = new ArrayList<>();

        for (String uuid : request.participanteUuids()) {
            Paciente paciente = pacienteRepository.findByUuid(uuid).orElse(null);
            if (paciente == null) continue;

            List<DocumentoItemDTO> docs = new ArrayList<>();
            Set<Long> docIdsSeen = new HashSet<>();

            // 1. Documentos del participante (PacienteDocumento → Documento)
            pacienteDocumentoRepository
                    .findByPaciente_UuidOrderByDocumento_FechaSubidaDesc(uuid)
                    .stream()
                    .filter(pd -> pd.getDocumento().isArchivoSubido() && pd.getDocumento().getObjectKey() != null)
                    .filter(pd -> docIdsSeen.add(pd.getDocumento().getId()))
                    .forEach(pd -> docs.add(new DocumentoItemDTO(
                            "DOC:" + pd.getDocumento().getId(),
                            pd.getDocumento().getNombreOriginal(),
                            pd.getDocumento().getMimeType(),
                            pd.getDocumento().getTamanioBytes(),
                            "Participante — " + etiquetaTipoDoc(pd.getTipoDoc()))));

            // 2. Documentos de estudios médicos (EstudioDocumento → Documento)
            List<EstudioMedico> estudios = estudioMedicoRepository
                    .findAllByPaciente_UuidOrderByFechaEstudioDesc(uuid);
            for (EstudioMedico est : estudios) {
                String nombreEstudio = est.getTipoEstudio() != null ? est.getTipoEstudio().getNombre() : "Estudio";
                estudioDocumentoRepository.findByEstudio_IdOrderByOrdenAsc(est.getId())
                        .stream()
                        .filter(ed -> ed.getDocumento().isArchivoSubido() && ed.getDocumento().getObjectKey() != null)
                        .filter(ed -> docIdsSeen.add(ed.getDocumento().getId()))
                        .forEach(ed -> docs.add(new DocumentoItemDTO(
                                "DOC:" + ed.getDocumento().getId(),
                                ed.getDocumento().getNombreOriginal(),
                                ed.getDocumento().getMimeType(),
                                ed.getDocumento().getTamanioBytes(),
                                "Estudio: " + nombreEstudio)));

                // 2b. Adjuntos directos (EstudioAdjunto — otra entidad, ID aparte)
                if (est.getAdjuntos() != null) {
                    est.getAdjuntos().stream()
                            .filter(adj -> adj.getRutaUrl() != null)
                            .forEach(adj -> docs.add(new DocumentoItemDTO(
                                    "ADJ:" + adj.getId(),
                                    adj.getNombreOriginal(),
                                    adj.getMimeType(),
                                    0,
                                    "Estudio: " + nombreEstudio)));
                }
            }

            // 3. Documentos de resultados de exámenes (ResultadoExamenDocumento → Documento)
            List<ResultadoExamen> examenes = resultadoExamenRepository
                    .findByPaciente_Uuid(uuid);
            for (ResultadoExamen rex : examenes) {
                String nombreExamen = rex.getExamen() != null ? rex.getExamen().getParametro() : "Examen";
                resultadoExamenDocumentoRepository
                        .findByResultadoExamen_IdOrderByDocumento_FechaSubidaDesc(rex.getId())
                        .stream()
                        .filter(rd -> rd.getDocumento().isArchivoSubido() && rd.getDocumento().getObjectKey() != null)
                        .filter(rd -> docIdsSeen.add(rd.getDocumento().getId()))
                        .forEach(rd -> docs.add(new DocumentoItemDTO(
                                "DOC:" + rd.getDocumento().getId(),
                                rd.getDocumento().getNombreOriginal(),
                                rd.getDocumento().getMimeType(),
                                rd.getDocumento().getTamanioBytes(),
                                "Examen: " + nombreExamen)));
            }

            // 4. Documentos de muestras (MuestraDocumento → Documento)
            List<Muestra> muestras = muestraRepository.findAllByPaciente_Uuid(uuid);
            for (Muestra m : muestras) {
                String nombreMuestra = m.getTipoMuestra() != null ? m.getTipoMuestra().getNombre() : "Muestra";
                muestraDocumentoRepository
                        .findByMuestra_IdOrderByDocumento_FechaSubidaDesc(m.getId())
                        .stream()
                        .filter(md -> md.getDocumento().isArchivoSubido() && md.getDocumento().getObjectKey() != null)
                        .filter(md -> docIdsSeen.add(md.getDocumento().getId()))
                        .forEach(md -> docs.add(new DocumentoItemDTO(
                                "DOC:" + md.getDocumento().getId(),
                                md.getDocumento().getNombreOriginal(),
                                md.getDocumento().getMimeType(),
                                md.getDocumento().getTamanioBytes(),
                                "Muestra: " + nombreMuestra)));
            }

            if (!docs.isEmpty()) {
                resultado.add(new DocumentosParticipanteDTO(
                        uuid,
                        nombreParticipante(paciente),
                        paciente.getFolio(),
                        docs));
            }
        }

        return resultado;
    }

    private String etiquetaTipoDoc(TipoDocumentoPaciente tipo) {
        return switch (tipo) {
            case CONSENTIMIENTO -> "Consentimiento";
            case GENERAL -> "General";
            case CUESTIONARIO -> "Cuestionario";
            case CUESTIONARIO_GENERAL -> "Cuestionario general";
            case CUESTIONARIO_MINIMENTAL -> "Minimental";
            case CUESTIONARIO_AFLUENCIA_VERBAL -> "Afluencia verbal";
            case CUESTIONARIO_AGES -> "AGES";
        };
    }

    private EnvioReporteMasivoResponseDTO toResponseDTO(EnvioReporteMasivo e) {
        return new EnvioReporteMasivoResponseDTO(
                e.getId(), e.getUuid(), e.getEstado().name(),
                e.getTotalDestinatarios(), e.getEnviados(), e.getFallidos(),
                e.isIncluirMensaje(), e.isIncluirDocumentos(),
                e.getFechaCreacion(), e.getFechaFinalizacion());
    }

    private String nombreParticipante(Paciente p) {
        if (p.getPersona() == null) return "—";
        var per = p.getPersona();
        StringBuilder sb = new StringBuilder();
        if (per.getNombre() != null) sb.append(per.getNombre());
        if (per.getApellidoPaterno() != null) sb.append(" ").append(per.getApellidoPaterno());
        return sb.toString().trim();
    }
}
