package imss.gob.mx.cohorte.application.fase;

import imss.gob.mx.cohorte.controllers.fase.dto.FaseMapper;
import imss.gob.mx.cohorte.controllers.fase.dto.FaseResumenAgregadoDTO;
import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.services.fase.FaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Fachada de aplicación para el catálogo de fases.
 *
 * <p>El aspecto {@code ApplicationServiceAuditAspect} audita automáticamente los
 * métodos de este paquete cuyos nombres comienzan por {@code create*},
 * {@code update*}, {@code activar*}: no es necesario registrar bitácora a mano.</p>
 */
@Service
@RequiredArgsConstructor
public class FaseApplicationService {

    private final FaseService faseService;

    @Transactional(readOnly = true)
    public List<Fase> getAllOrdenadas() {
        return faseService.getAllOrdenadas();
    }

    @Transactional(readOnly = true)
    public Fase getById(Long id) {
        return faseService.getById(id);
    }

    @Transactional(readOnly = true)
    public Fase getByUuid(String uuid) {
        return faseService.getByUuid(uuid);
    }

    @Transactional(readOnly = true)
    public Fase getActiva() {
        return faseService.getActiva();
    }

    @Transactional
    public Fase create(Fase entrada) {
        return faseService.create(entrada);
    }

    @Transactional
    public Fase update(Long id, Fase entrada) {
        return faseService.update(id, entrada);
    }

    @Transactional
    public Fase activar(Long id) {
        return faseService.activar(id);
    }

    @Transactional(readOnly = true)
    public List<FaseResumenAgregadoDTO> getResumenAgregado() {
        List<Object[]> filas = faseService.conteosPorFase();
        List<FaseResumenAgregadoDTO> resultado = new ArrayList<>();
        for (Object[] fila : filas) {
            Long idFase = (Long) fila[0];
            Fase fase = faseService.getByIdInterno(idFase);
            if (fase == null) continue;
            resultado.add(new FaseResumenAgregadoDTO(
                    FaseMapper.toResumenDTO(fase),
                    (Long) fila[1],
                    (Long) fila[2],
                    (Long) fila[3],
                    (Long) fila[4],
                    (Long) fila[5]
            ));
        }
        return resultado;
    }
}
