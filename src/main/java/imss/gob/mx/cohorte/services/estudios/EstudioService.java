package imss.gob.mx.cohorte.services.estudios;

import imss.gob.mx.cohorte.services.pacientes.ParticipanteAccesoService;

import imss.gob.mx.cohorte.modules.estudios.EstudioMedico;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedicoRepository;
import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.services.fase.FaseService;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@AllArgsConstructor
public class EstudioService {
    private final EstudioMedicoRepository estudioMedicoRepository;
    private final ParticipanteAccesoService participanteAccesoService;
    private final InstitucionContextService institucionContextService;
    private final FaseService faseService;

    @Transactional(readOnly = true)
    public EstudioMedico getOne(Long id) {
        // Sin puerta aqui a proposito: quien llama decide. getEstudio aplica la regla
        // de lectura (union) y updateEstudio/deleteEstudio siguen exigiendo que el
        // estudio sea de la institucion propia. Tenerla aqui bloqueaba la consulta
        // de un estudio ajeno antes de que la regla de lectura pudiera evaluarse.
        return estudioMedicoRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el estudio medico"));
    }

    @Transactional(readOnly = true)
    public List<EstudioMedico> getAll() {
        return estudioMedicoRepository.findAllByInstitucion_IdOrderByFechaEstudioDesc(
                institucionContextService.getIdInstitucionActual());
    }

    @Transactional(readOnly = true)
    public List<EstudioMedico> getAllByPacienteUUID(String uuid) {
        return estudioMedicoRepository.findAllByPaciente_UuidOrderByFechaEstudioDesc(uuid);
    }

    /** Solo lo que registro mi institucion a este participante (modo consulta historica). */
    @Transactional(readOnly = true)
    public List<EstudioMedico> getAllByPacienteUUIDDeMiInstitucion(String uuid) {
        return estudioMedicoRepository.findAllByPaciente_UuidAndInstitucion_IdOrderByFechaEstudioDesc(
                uuid, institucionContextService.getIdInstitucionActual());
    }

    @Transactional(readOnly = true)
    public Page<EstudioMedico> getAllByPacienteUUIDDeMiInstitucionPaginado(String uuid, Pageable pageable) {
        return estudioMedicoRepository.findAllByPaciente_UuidAndInstitucion_IdOrderByFechaEstudioDesc(
                uuid, institucionContextService.getIdInstitucionActual(), pageable);
    }

    @Transactional(readOnly = true)
    public Page<EstudioMedico> getAllPaginado(Pageable pageable) {
        return estudioMedicoRepository.findAllByInstitucion_IdOrderByFechaEstudioDesc(
                institucionContextService.getIdInstitucionActual(), pageable);
    }

    @Transactional(readOnly = true)
    public Page<EstudioMedico> getAllByPacienteUUIDPaginado(String uuid, Pageable pageable) {
        return estudioMedicoRepository.findAllByPaciente_UuidOrderByFechaEstudioDesc(uuid, pageable);
    }

    @Transactional(rollbackFor = Exception.class)
    public EstudioMedico create(EstudioMedico estudioMedico) {
        if (estudioMedico.getFechaRegistro() == null) {
            estudioMedico.setFechaRegistro(LocalDateTime.now());
        }
        estudioMedico.setInstitucion(institucionContextService.getInstitucionActual());
        if (estudioMedico.getFase() == null) {
            estudioMedico.setFase(faseService.getActivaOrNull());
        }
        return estudioMedicoRepository.save(estudioMedico);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        EstudioMedico estudio = estudioMedicoRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el estudio medico"));
        institucionContextService.verificarPertenece(estudio.getInstitucion());
        estudioMedicoRepository.delete(estudio);
    }

    @Transactional(rollbackFor = Exception.class)
    public EstudioMedico update(EstudioMedico estudioMedico) {
        EstudioMedico estudioBD = estudioMedicoRepository.findById(estudioMedico.getId())
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el estudio medico"));
        institucionContextService.verificarPertenece(estudioBD.getInstitucion());
        return estudioMedicoRepository.save(estudioMedico);
    }
}
