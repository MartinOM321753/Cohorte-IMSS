package imss.gob.mx.cohorte.controllers.fase;

import imss.gob.mx.cohorte.application.fase.FaseOverrideApplicationService;
import imss.gob.mx.cohorte.controllers.almacenamiento.dto.MuestraMapper;
import imss.gob.mx.cohorte.controllers.almacenamiento.dto.ProtocoloMapper;
import imss.gob.mx.cohorte.controllers.estudios.dto.EstudioMapper;
import imss.gob.mx.cohorte.controllers.examenes.dto.ExamenMapper;
import imss.gob.mx.cohorte.controllers.examenes.dto.ResultadoExamenMapper;
import imss.gob.mx.cohorte.controllers.fase.dto.CambioFaseRequestDTO;
import imss.gob.mx.cohorte.controllers.pacientes.dto.PacienteMapper;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.Muestra;
import imss.gob.mx.cohorte.modules.almacenamiento.protocolo.Protocolo;
import imss.gob.mx.cohorte.modules.estudios.EstudioMedico;
import imss.gob.mx.cohorte.modules.examenes.resultados.ResultadoExamen;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.utils.APIResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Overrides administrativos de la fase sobre registros ya creados. Cada endpoint
 * queda registrado en la bitácora de acciones por el aspect de auditoría.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Fases - Overrides",
        description = "Cambio manual de la fase sobre un participante, muestra, estudio, resultado o protocolo ya registrados. Operación de administrador; queda bitácora.")
@SecurityRequirement(name = "bearerAuth")
public class FaseOverrideController {

    private final FaseOverrideApplicationService service;

    @PutMapping("/api/pacientes/{uuid}/fase")
    @Operation(summary = "Cambiar fase de ingreso del participante")
    public ResponseEntity<APIResponse> cambiarFasePaciente(
            @PathVariable String uuid,
            @Validated @RequestBody CambioFaseRequestDTO dto) {
        Paciente p = service.cambiarFasePaciente(uuid, dto.getIdFase(), dto.getMotivo());
        return ResponseEntity.ok(new APIResponse("Fase del participante actualizada",
                PacienteMapper.toResponseDTO(p), false, HttpStatus.OK));
    }

    @PutMapping("/api/muestras/{id}/fase")
    @Operation(summary = "Cambiar fase de una muestra")
    public ResponseEntity<APIResponse> cambiarFaseMuestra(
            @PathVariable Long id,
            @Validated @RequestBody CambioFaseRequestDTO dto) {
        Muestra m = service.cambiarFaseMuestra(id, dto.getIdFase(), dto.getMotivo());
        return ResponseEntity.ok(new APIResponse("Fase de la muestra actualizada",
                MuestraMapper.toResponseDTO(m), false, HttpStatus.OK));
    }

    @PutMapping("/api/estudios/{id}/fase")
    @Operation(summary = "Cambiar fase de un estudio médico")
    public ResponseEntity<APIResponse> cambiarFaseEstudio(
            @PathVariable Long id,
            @Validated @RequestBody CambioFaseRequestDTO dto) {
        EstudioMedico e = service.cambiarFaseEstudio(id, dto.getIdFase(), dto.getMotivo());
        return ResponseEntity.ok(new APIResponse("Fase del estudio actualizada",
                EstudioMapper.toResponseDTO(e), false, HttpStatus.OK));
    }

    @PutMapping("/api/resultados-examen/{id}/fase")
    @Operation(summary = "Cambiar fase de un resultado de examen")
    public ResponseEntity<APIResponse> cambiarFaseResultado(
            @PathVariable Long id,
            @Validated @RequestBody CambioFaseRequestDTO dto) {
        ResultadoExamen r = service.cambiarFaseResultado(id, dto.getIdFase(), dto.getMotivo());
        return ResponseEntity.ok(new APIResponse("Fase del resultado actualizada",
                ResultadoExamenMapper.toResponseDTO(r, ExamenMapper.toResponseDTO(r.getExamen()), null),
                false, HttpStatus.OK));
    }

    @PutMapping("/api/protocolos/{id}/fase")
    @Operation(summary = "Cambiar fase de un protocolo")
    public ResponseEntity<APIResponse> cambiarFaseProtocolo(
            @PathVariable Long id,
            @Validated @RequestBody CambioFaseRequestDTO dto) {
        Protocolo p = service.cambiarFaseProtocolo(id, dto.getIdFase(), dto.getMotivo());
        return ResponseEntity.ok(new APIResponse("Fase del protocolo actualizada",
                ProtocoloMapper.toResponseDTO(p), false, HttpStatus.OK));
    }
}
