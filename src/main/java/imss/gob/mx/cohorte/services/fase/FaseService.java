package imss.gob.mx.cohorte.services.fase;

import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.modules.fase.FaseRepository;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjConflictException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FaseService {

    private final FaseRepository repository;

    @Transactional(readOnly = true)
    public List<Fase> getAllOrdenadas() {
        return repository.findAllByOrderByOrdenAsc();
    }

    @Transactional(readOnly = true)
    public Fase getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la fase con id: " + id));
    }

    @Transactional(readOnly = true)
    public Fase getByUuid(String uuid) {
        return repository.findByUuid(uuid)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la fase con uuid: " + uuid));
    }

    @Transactional(readOnly = true)
    public Fase getActiva() {
        return repository.findFirstByActivaTrue()
                .orElseThrow(() -> new ObjNotFoundException("No hay una fase activa configurada."));
    }

    @Transactional(readOnly = true)
    public Fase getActivaOrNull() {
        return repository.findFirstByActivaTrue().orElse(null);
    }

    @Transactional
    public Fase create(Fase entrada) {
        String codigo = normalizarCodigo(entrada.getCodigo());
        if (repository.existsByCodigoIgnoreCase(codigo)) {
            throw new ObjConflictException("Ya existe una fase con el código: " + codigo);
        }
        Fase nueva = new Fase();
        nueva.setCodigo(codigo);
        nueva.setNombre(entrada.getNombre().trim());
        nueva.setDescripcion(entrada.getDescripcion());
        nueva.setOrden(entrada.getOrden() != null ? entrada.getOrden() : codigoAOrden(codigo));
        nueva.setFechaInicio(entrada.getFechaInicio());
        nueva.setFechaFin(entrada.getFechaFin());
        nueva.setActiva(false);
        return repository.save(nueva);
    }

    @Transactional
    public Fase update(Long id, Fase entrada) {
        Fase bd = getById(id);
        String codigo = normalizarCodigo(entrada.getCodigo());
        if (repository.existsByCodigoIgnoreCaseAndIdNot(codigo, id)) {
            throw new ObjConflictException("Ya existe otra fase con el código: " + codigo);
        }
        bd.setCodigo(codigo);
        bd.setNombre(entrada.getNombre().trim());
        bd.setDescripcion(entrada.getDescripcion());
        if (entrada.getOrden() != null) bd.setOrden(entrada.getOrden());
        bd.setFechaInicio(entrada.getFechaInicio());
        bd.setFechaFin(entrada.getFechaFin());
        return repository.save(bd);
    }

    /**
     * Activa la fase indicada y desactiva cualquier otra. Es transaccional:
     * el UPDATE masivo y el SET activa=true viajan en la misma transacción,
     * y la restricción de columna generada + índice único en BD impide
     * dejar dos fases activas en caso de carrera.
     */
    @Transactional
    public Fase activar(Long id) {
        Fase objetivo = getById(id);
        if (Boolean.TRUE.equals(objetivo.getActiva())) {
            return objetivo;
        }
        repository.desactivarTodas();
        repository.flush();
        objetivo.setActiva(true);
        return repository.save(objetivo);
    }

    @Transactional(readOnly = true)
    public List<Object[]> conteosPorFase() {
        return repository.conteosPorFase();
    }

    @Transactional(readOnly = true)
    public Fase getByFechaOrNull(LocalDate fecha) {
        if (fecha == null) return null;
        return repository.findByFechaEnRango(fecha).orElse(null);
    }

    @Transactional(readOnly = true)
    public Fase getByIdInterno(Long id) {
        return repository.findById(id).orElse(null);
    }

    private String normalizarCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new ValidationException("El código de la fase es obligatorio.");
        }
        return codigo.trim().toUpperCase();
    }

    /** Si no se envía orden, se infiere del número en el código ("F3" → 3). */
    private int codigoAOrden(String codigo) {
        String soloDigitos = codigo.replaceAll("[^0-9]", "");
        try {
            return soloDigitos.isEmpty() ? 999 : Integer.parseInt(soloDigitos);
        } catch (NumberFormatException e) {
            return 999;
        }
    }
}
