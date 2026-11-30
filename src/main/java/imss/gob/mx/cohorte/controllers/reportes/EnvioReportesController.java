package imss.gob.mx.cohorte.controllers.reportes;

import imss.gob.mx.cohorte.application.reportes.EnvioReportesMasivoApplicationService;
import imss.gob.mx.cohorte.controllers.reportes.dto.*;
import imss.gob.mx.cohorte.utils.APIResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reportes/envio")
@RequiredArgsConstructor
public class EnvioReportesController {

    private final EnvioReportesMasivoApplicationService applicationService;

    @PostMapping
    @PreAuthorize("hasAuthority('REPORTES_ENVIAR')")
    public ResponseEntity<APIResponse> iniciarEnvio(
            @RequestBody EnvioReporteMasivoRequestDTO request) {
        return ResponseEntity.ok(new APIResponse(
                applicationService.iniciarEnvio(request), HttpStatus.OK, false));
    }

    @GetMapping("/{uuid}/progreso")
    @PreAuthorize("hasAuthority('REPORTES_ENVIAR')")
    public ResponseEntity<APIResponse> consultarProgreso(@PathVariable String uuid) {
        return ResponseEntity.ok(new APIResponse(
                applicationService.consultarProgreso(uuid), HttpStatus.OK, false));
    }

    @GetMapping("/historial")
    @PreAuthorize("hasAuthority('REPORTES_ENVIAR')")
    public ResponseEntity<APIResponse> listarHistorial() {
        return ResponseEntity.ok(new APIResponse(
                applicationService.listarHistorial(), HttpStatus.OK, false));
    }

    @PostMapping("/documentos-disponibles")
    @PreAuthorize("hasAuthority('REPORTES_ENVIAR')")
    public ResponseEntity<APIResponse> listarDocumentosDisponibles(
            @RequestBody DocumentosDisponiblesRequestDTO request) {
        return ResponseEntity.ok(new APIResponse(
                applicationService.listarDocumentosDisponibles(request), HttpStatus.OK, false));
    }
}
