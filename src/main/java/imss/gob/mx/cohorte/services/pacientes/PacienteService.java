package imss.gob.mx.cohorte.services.pacientes;

import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.paciente.PacienteRepository;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjConflictException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import jakarta.validation.ValidationException;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
@AllArgsConstructor
public class PacienteService {
    private final PacienteRepository pacienteRepository;
    private final FolioGeneratorService folioGeneratorService;

    public List<Paciente> findAllByInstitucion(Long idInstitucion) {
        return pacienteRepository.findAllByActivoAndInstitucion_IdOrderByFolioAsc(true, idInstitucion);
    }

    public Page<Paciente> findAllPaginadoByInstitucion(Long idInstitucion, Pageable pageable) {
        return pacienteRepository.findAllByInstitucion_Id(idInstitucion, pageable);
    }

    public List<Paciente> findAllStatusByInstitucion(Boolean activo, Long idInstitucion) {
        return pacienteRepository.findAllByActivoAndInstitucion_IdOrderByFolioAsc(activo, idInstitucion);
    }

    public Paciente getPatient(Long idPaciente, Long idInstitucion) {
        Paciente findPatient = pacienteRepository.findByIdAndInstitucion_Id(idPaciente, idInstitucion)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    /**
     * Variante sin filtro de institución — solo para uso interno controlado donde
     * el llamador YA validó/asignará la institución por otro medio. Preferir
     * siempre {@link #getByUUID(String, Long)} para resolver referencias entre
     * módulos y mantener el aislamiento de datos.
     */
    public Paciente getByUUID(String uuid) {
        Paciente findPatient = pacienteRepository.findByUuid(uuid)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    public Paciente getByUUID(String uuid, Long idInstitucion) {
        Paciente findPatient = pacienteRepository.findByUuidAndInstitucion_Id(uuid, idInstitucion)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    /** Resuelve el expediente propio de un usuario PACIENTE a partir de su Persona vinculada. */
    public Paciente getByPersonaId(Long personaId) {
        return pacienteRepository.findByPersona_Id(personaId)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró un expediente de participante vinculado a esta cuenta"));
    }

    public Paciente getByFolio(String folio, Long idInstitucion) {
        Paciente findPatient = pacienteRepository.findByFolioAndInstitucion_Id(folio, idInstitucion)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    /**
     * Busca por número consecutivo, igual que {@link #getByFolio}: dentro de la
     * institución y solo si el participante sigue activo.
     */
    public Paciente getByNoConsecutivo(Long noConsecutivo, Long idInstitucion) {
        Paciente findPatient = pacienteRepository.findByNoConsecutivoAndInstitucion_Id(noConsecutivo, idInstitucion)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    public Paciente cretePatient(Paciente paciente) {
        String folioCapturado = paciente.getFolio();
        String folio;

        if (folioCapturado == null || folioCapturado.isBlank()) {
            folio = folioGeneratorService.generarFolio(paciente.getInstitucion());
        } else {
            folio = folioGeneratorService.normalizar(folioCapturado);
            if (pacienteRepository.existsByFolio(folio)) {
                throw new ObjConflictException("El folio ya existe");
            }
        }
        paciente.setFolio(folio);

        Long noConsecutivo = paciente.getNoConsecutivo();
        if (noConsecutivo != null && pacienteRepository.existsByNoConsecutivo(noConsecutivo)) {
            throw new ObjConflictException("El número consecutivo " + noConsecutivo + " ya está asignado a otro participante");
        }

        paciente.setFechaRegistro(LocalDateTime.now());
        paciente.setFechaActualizacion(LocalDateTime.now());
        paciente.setUuid(java.util.UUID.randomUUID().toString());
        return pacienteRepository.save(paciente);
    }

    /**
     * Variante para editar un participante que puede pertenecer a otra institucion
     * del grupo (registro cruzado entre sedes). La institucion del participante NO
     * cambia aqui: se conserva la que ya tenia, porque mover a alguien de sede
     * dejaria su historial —estudios, muestras, citas— en la sede anterior.
     */
    public Paciente updatePatient(Paciente paciente, List<Long> idsInstituciones) {
        Paciente pacienteBD = pacienteRepository.findByIdAndInstitucion_IdIn(paciente.getId(), idsInstituciones)
                .orElseThrow(() -> new ObjNotFoundException("El participante no existe"));
        return updatePatient(paciente, pacienteBD.getInstitucion().getId());
    }

    public Paciente updatePatient(Paciente paciente, Long idInstitucion) {
        Paciente pacienteBD = pacienteRepository.findByIdAndInstitucion_Id(paciente.getId(), idInstitucion)
                .orElseThrow(() -> new ObjNotFoundException("El participante no existe"));

        if (paciente.getPersona() != null) {
            String curp = paciente.getPersona().getCurp();
            if (curp == null || curp.isBlank()) {
                throw new ValidationException("El CURP es obligatorio para completar el expediente");
            }
            if (paciente.getPersona().getFechaNacimiento() == null) {
                throw new ValidationException("La fecha de nacimiento es obligatoria para completar el expediente");
            }
            if (paciente.getPersona().getSexo() == null) {
                throw new ValidationException("El sexo es obligatorio para completar el expediente");
            }
        }

        String folioCapturado = paciente.getFolio();
        String folio = (folioCapturado == null || folioCapturado.isBlank())
                ? pacienteBD.getFolio()
                : folioGeneratorService.normalizar(folioCapturado);

        if (!folio.equals(pacienteBD.getFolio()) && pacienteRepository.existsByFolio(folio)) {
            throw new ObjConflictException("El folio ya existe");
        }

        // El consecutivo solo se comprueba cuando cambia. Revisarlo siempre haría que
        // guardar un participante sin tocarle el número chocara contra su propio
        // registro, que es el que ya lo tiene.
        //
        // Venir vacío significa quitarlo, no dejarlo como estaba —al revés que el
        // folio, que no se puede borrar porque es obligatorio—. La edición manda el
        // formulario completo, así que un campo vacío es alguien que lo vació, y un
        // número mal tecleado tiene que poder deshacerse.
        Long noConsecutivo = paciente.getNoConsecutivo();
        if (!java.util.Objects.equals(noConsecutivo, pacienteBD.getNoConsecutivo())) {
            if (noConsecutivo != null && pacienteRepository.existsByNoConsecutivo(noConsecutivo)) {
                throw new ObjConflictException("El número consecutivo " + noConsecutivo + " ya está asignado a otro participante");
            }
            pacienteBD.setNoConsecutivo(noConsecutivo);
        }

        pacienteBD.setFolio(folio);
        pacienteBD.setPersona(paciente.getPersona());
        pacienteBD.setFechaActualizacion(LocalDateTime.now());
        return pacienteRepository.save(pacienteBD);
    }

    // ── Variantes multi-institución (jerarquía) ──

    public List<Paciente> findAllByInstituciones(List<Long> ids) {
        return pacienteRepository.findAllByActivoAndInstitucion_IdInOrderByFolioAsc(true, ids);
    }

    public Page<Paciente> findAllPaginadoByInstituciones(List<Long> ids, Pageable pageable) {
        return pacienteRepository.findAllByInstitucion_IdIn(ids, pageable);
    }

    public Page<Paciente> buscarPaginado(Long idInstitucion, String buscar, Boolean soloActivos, Pageable pageable) {
        return pacienteRepository.buscarPaginado(
                idInstitucion, buscar, numeroDeBusqueda(buscar), soloActivos, pageable);
    }

    /** Participantes en seguimiento (inactivos con cita sin confirmar) de una institución. */
    public Page<Paciente> buscarSeguimientoPaginado(Long idInstitucion, String buscar, Pageable pageable) {
        return pacienteRepository.buscarSeguimientoPaginado(
                idInstitucion, buscar, numeroDeBusqueda(buscar), pageable);
    }

    /** Igual, sobre el conjunto de instituciones visibles (jerarquía). */
    public Page<Paciente> buscarSeguimientoPaginadoEnInstituciones(List<Long> ids, String buscar, Pageable pageable) {
        return pacienteRepository.buscarSeguimientoPaginadoEnInstituciones(
                ids, buscar, numeroDeBusqueda(buscar), pageable);
    }

    /**
     * El número consecutivo que se está buscando, o null si lo que se escribió no
     * es uno.
     *
     * <p>La caja de búsqueda es una sola y sirve para nombre, CURP, correo, folio y
     * ahora el consecutivo. Interpretar aquí lo que se escribió —en vez de
     * convertir la columna a texto dentro de la consulta— deja la comparación en
     * números, que es la que puede usar el índice.</p>
     *
     * <p>Un número que no cabe en un {@code long} no es un consecutivo de nadie:
     * se descarta como criterio y la búsqueda sigue con el resto de los campos, en
     * lugar de fallar.</p>
     */
    private Long numeroDeBusqueda(String buscar) {
        if (buscar == null || buscar.isBlank()) return null;
        try {
            return Long.valueOf(buscar.trim());
        } catch (NumberFormatException noEsUnNumero) {
            return null;
        }
    }

    public Page<Paciente> buscarPaginadoEnInstituciones(List<Long> ids, String buscar, Boolean soloActivos, Pageable pageable) {
        return pacienteRepository.buscarPaginadoEnInstituciones(
                ids, buscar, numeroDeBusqueda(buscar), soloActivos, pageable);
    }

    public Paciente getByUUID(String uuid, List<Long> idsInstituciones) {
        Paciente findPatient = pacienteRepository.findByUuidAndInstitucion_IdIn(uuid, idsInstituciones)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    public Paciente getByFolio(String folio, List<Long> idsInstituciones) {
        Paciente findPatient = pacienteRepository.findByFolioAndInstitucion_IdIn(folio, idsInstituciones)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    /** Igual que getByUUID por conjunto pero sin lanzar: para procesos por lote. */
    public java.util.Optional<Paciente> buscarPorUUID(String uuid, List<Long> idsInstituciones) {
        return pacienteRepository.findByUuidAndInstitucion_IdIn(uuid, idsInstituciones);
    }

    public Paciente guardar(Paciente paciente) {
        return pacienteRepository.save(paciente);
    }

    /** Participantes fuera de alcance de los que la institucion conserva registros. */
    public List<Paciente> buscarConRegistrosDeInstitucion(Long idInstitucion, List<Long> alcanzables) {
        return pacienteRepository.findConRegistrosDeInstitucion(idInstitucion, alcanzables);
    }

    public Paciente getPatient(Long idPaciente, List<Long> idsInstituciones) {
        Paciente findPatient = pacienteRepository.findByIdAndInstitucion_IdIn(idPaciente, idsInstituciones)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
        if (!Boolean.TRUE.equals(findPatient.getActivo())) {
            throw new ObjNotFoundException("El participante no se encuentra activo");
        }
        return findPatient;
    }

    /**
     * Como {@link #getPatient(Long, List)} pero SIN exigir que esté activo. Solo
     * para editar la información de un participante inactivo (flujo de seguimiento).
     * El aislamiento por institución se conserva.
     */
    public Paciente getPatientIncluyendoInactivo(Long idPaciente, List<Long> idsInstituciones) {
        return pacienteRepository.findByIdAndInstitucion_IdIn(idPaciente, idsInstituciones)
                .orElseThrow(() -> new ObjNotFoundException("No se encontro el paciente"));
    }

    /**
     * Alterna el campo activo del paciente (activo ↔ inactivo). Desactivar pone al
     * participante en cuarentena: sus muestras siguen visibles pero se bloquean las
     * mutaciones (prestar, alicuotar, aplicar estudios). Reactivarlo re-habilita todo.
     */
    public Paciente toggleActivo(String uuid, Long idInstitucion) {
        Paciente paciente = pacienteRepository.findByUuidAndInstitucion_Id(uuid, idInstitucion)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró el participante"));
        boolean nuevoEstado = !Boolean.TRUE.equals(paciente.getActivo());
        paciente.setActivo(nuevoEstado);
        paciente.setFechaActualizacion(LocalDateTime.now());
        Paciente saved = pacienteRepository.save(paciente);
        log.info("Participante {} {} en institución {}", uuid,
                nuevoEstado ? "REACTIVADO" : "DESACTIVADO (cuarentena de muestras)",
                idInstitucion);
        return saved;
    }
}
