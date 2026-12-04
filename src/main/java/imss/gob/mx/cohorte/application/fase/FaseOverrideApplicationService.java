package imss.gob.mx.cohorte.application.fase;

import imss.gob.mx.cohorte.modules.almacenamiento.muestra.Muestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.MuestraRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.protocolo.Protocolo;
import imss.gob.mx.cohorte.modules.almacenamiento.protocolo.ProtocoloRepository;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedico;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedicoRepository;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamen;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamenRepository;
import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.paciente.PacienteRepository;
import imss.gob.mx.cohorte.services.fase.FaseService;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Override administrativo de la fase sobre un registro ya creado. Los métodos
 * se llaman {@code cambiarFase*}: el aspecto de auditoría los reconoce como
 * ACTUALIZAR y deja la bitácora con quién, cuándo, qué entidad y los valores
 * anteriores y nuevos; no se emite ningún otro efecto lateral.
 *
 * <p>El motivo que viene en el DTO viaja en los argumentos del método, por lo
 * que queda en la columna {@code valores_anteriores} de la bitácora. No hay
 * un cambio de fase sin este endpoint: los flujos ordinarios sellan la fase
 * al crear y no la vuelven a tocar.</p>
 */
@Service
@RequiredArgsConstructor
public class FaseOverrideApplicationService {

    private final FaseService faseService;
    private final PacienteRepository pacienteRepository;
    private final MuestraRepository muestraRepository;
    private final EstudioMedicoRepository estudioMedicoRepository;
    private final ResultadoExamenRepository resultadoExamenRepository;
    private final ProtocoloRepository protocoloRepository;

    @Transactional
    public Paciente cambiarFasePaciente(String uuid, Long idFase, String motivo) {
        Paciente p = pacienteRepository.findByUuid(uuid)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró el participante con uuid: " + uuid));
        Fase destino = faseService.getById(idFase);
        p.setFaseIngreso(destino);
        return pacienteRepository.save(p);
    }

    @Transactional
    public Muestra cambiarFaseMuestra(Long idMuestra, Long idFase, String motivo) {
        Muestra m = muestraRepository.findById(idMuestra)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra con id: " + idMuestra));
        Fase destino = faseService.getById(idFase);
        m.setFase(destino);
        return muestraRepository.save(m);
    }

    @Transactional
    public EstudioMedico cambiarFaseEstudio(Long idEstudio, Long idFase, String motivo) {
        EstudioMedico e = estudioMedicoRepository.findById(idEstudio)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró el estudio con id: " + idEstudio));
        Fase destino = faseService.getById(idFase);
        e.setFase(destino);
        return estudioMedicoRepository.save(e);
    }

    @Transactional
    public ResultadoExamen cambiarFaseResultado(Long idResultado, Long idFase, String motivo) {
        ResultadoExamen r = resultadoExamenRepository.findById(idResultado)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró el resultado con id: " + idResultado));
        Fase destino = faseService.getById(idFase);
        r.setFase(destino);
        return resultadoExamenRepository.save(r);
    }

    @Transactional
    public Protocolo cambiarFaseProtocolo(Long idProtocolo, Long idFase, String motivo) {
        Protocolo p = protocoloRepository.findById(idProtocolo)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró el protocolo con id: " + idProtocolo));
        Fase destino = faseService.getById(idFase);
        p.setFase(destino);
        return protocoloRepository.save(p);
    }
}
