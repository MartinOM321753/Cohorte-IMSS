package imss.gob.mx.cohorte.controllers.fase;

import imss.gob.mx.cohorte.services.fase.ImportarHistoricoService;
import imss.gob.mx.cohorte.utils.APIResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/importar-historico")
@RequiredArgsConstructor
@Tag(name = "Importar histórico",
        description = "Carga de datos retroactivos asignándolos a una fase pasada en lugar de la fase activa.")
@SecurityRequirement(name = "bearerAuth")
public class ImportarHistoricoController {

    private final ImportarHistoricoService importarService;

    @PostMapping(value = "/{entidad}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Importar datos históricos",
            description = "Sube un archivo (xlsx/csv) con registros que se asignarán a la fase indicada. " +
                    "Entidades soportadas: participantes, muestras, estudios, resultados-examen, protocolos.")
    public ResponseEntity<APIResponse> importar(
            @PathVariable String entidad,
            @RequestParam Long idFase,
            @RequestPart("archivo") MultipartFile archivo) {

        var resultado = importarService.importar(entidad, idFase, archivo);
        return ResponseEntity.ok(new APIResponse("Carga aceptada", resultado, false, HttpStatus.OK));
    }
}
