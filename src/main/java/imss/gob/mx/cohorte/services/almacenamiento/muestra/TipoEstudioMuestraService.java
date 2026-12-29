package imss.gob.mx.cohorte.services.almacenamiento.muestra;

import imss.gob.mx.cohorte.modules.almacenamiento.muestra.estudios.TipoEstudioMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.estudios.TipoEstudioMuestraRepository;
import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjConflictException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@AllArgsConstructor
public class TipoEstudioMuestraService {

    private final TipoEstudioMuestraRepository repository;
    private final InstitucionContextService institucionContextService;

    private Long myInstId() {
        return institucionContextService.getIdInstitucionActual();
    }

    @Transactional(readOnly = true)
    public List<TipoEstudioMuestra> getAllActivos() {
        return repository.findAllByInstitucion_IdAndActivoTrue(myInstId());
    }

    @Transactional(readOnly = true)
    public List<TipoEstudioMuestra> getAll() {
        return repository.findAllByInstitucion_IdOrderByNombreAsc(myInstId());
    }

    @Transactional(readOnly = true)
    public TipoEstudioMuestra getById(Long id) {
        TipoEstudioMuestra tipo = repository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró el tipo de estudio de muestra"));
        // Mismo criterio que los listados de arriba, que ya filtran por institución.
        institucionContextService.verificarPertenece(tipo.getInstitucion());
        return tipo;
    }

    @Transactional(readOnly = true)
    public TipoEstudioMuestra getByIdActivo(Long id) {
        TipoEstudioMuestra tipo = getById(id);
        if (!Boolean.TRUE.equals(tipo.getActivo())) {
            throw new ObjNotFoundException("El tipo de estudio de muestra no está activo");
        }
        return tipo;
    }

    @Transactional(rollbackFor = Exception.class)
    public TipoEstudioMuestra create(TipoEstudioMuestra tipo) {
        Long idInst = myInstId();
        repository.findByNombreIgnoreCaseAndInstitucion_Id(tipo.getNombre(), idInst).ifPresent(t -> {
            throw new ObjConflictException("Ya existe un tipo de estudio de muestra con ese nombre");
        });
        Institucion inst = institucionContextService.getInstitucionActual();
        tipo.setInstitucion(inst);
        tipo.setFechaCreacion(LocalDateTime.now());
        tipo.setActivo(true);
        return repository.save(tipo);
    }

    @Transactional(rollbackFor = Exception.class)
    public TipoEstudioMuestra update(Long id, TipoEstudioMuestra datos) {
        TipoEstudioMuestra tipoBD = getById(id);
        Long idInst = myInstId();
        if (!datos.getNombre().equalsIgnoreCase(tipoBD.getNombre())) {
            repository.findByNombreIgnoreCaseAndInstitucion_Id(datos.getNombre(), idInst).ifPresent(t -> {
                throw new ObjConflictException("Ya existe un tipo de estudio de muestra con ese nombre");
            });
            tipoBD.setNombre(datos.getNombre());
        }
        tipoBD.setDescripcion(datos.getDescripcion());
        if (datos.getTipoCapturaDefecto() != null) {
            tipoBD.setTipoCapturaDefecto(datos.getTipoCapturaDefecto());
        }
        return repository.save(tipoBD);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        TipoEstudioMuestra tipo = getById(id);
        repository.delete(tipo);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean toggleActivo(Long id) {
        TipoEstudioMuestra tipo = getById(id);
        tipo.setActivo(!tipo.getActivo());
        repository.save(tipo);
        return tipo.getActivo();
    }
}
