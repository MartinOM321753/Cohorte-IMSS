package imss.gob.mx.cohorte.controllers.fase;

import imss.gob.mx.cohorte.application.fase.FaseApplicationService;
import imss.gob.mx.cohorte.controllers.fase.dto.FaseMapper;
import imss.gob.mx.cohorte.controllers.fase.dto.FaseRequestDTO;
import imss.gob.mx.cohorte.controllers.fase.dto.FaseResumenAgregadoDTO;
import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.utils.APIResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fases")
@RequiredArgsConstructor
@Tag(name = "Fases", description = "Catálogo de fases del estudio Cohorte y control de la fase activa — define la fase por omisión de los registros nuevos y las particiones de los tableros.")
@SecurityRequirement(name = "bearerAuth")
public class FaseController {

    private final FaseApplicationService faseApplicationService;

    @GetMapping
    @Operation(summary = "Listar fases",
            description = "Devuelve todas las fases del catálogo ordenadas por su campo 'orden'. Incluye la fase activa.")
    public ResponseEntity<APIResponse> getAll() {
        List<Fase> fases = faseApplicationService.getAllOrdenadas();
        return ResponseEntity.ok(new APIResponse("Fases encontradas",
                FaseMapper.toResponseDTOList(fases), false, HttpStatus.OK));
    }

    @GetMapping("/activa")
    @Operation(summary = "Obtener fase activa",
            description = "Fase que se asigna por omisión a los registros nuevos (participantes, muestras, estudios, resultados, protocolos). La fija el endpoint /{id}/activar.")
    public ResponseEntity<APIResponse> getActiva() {
        Fase activa = faseApplicationService.getActiva();
        return ResponseEntity.ok(new APIResponse("Fase activa",
                FaseMapper.toResponseDTO(activa), false, HttpStatus.OK));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener fase por ID")
    public ResponseEntity<APIResponse> getById(@PathVariable Long id) {
        Fase fase = faseApplicationService.getById(id);
        return ResponseEntity.ok(new APIResponse("Fase encontrada",
                FaseMapper.toResponseDTO(fase), false, HttpStatus.OK));
    }

    @GetMapping("/uuid/{uuid}")
    @Operation(summary = "Obtener fase por UUID")
    public ResponseEntity<APIResponse> getByUuid(@PathVariable String uuid) {
        Fase fase = faseApplicationService.getByUuid(uuid);
        return ResponseEntity.ok(new APIResponse("Fase encontrada",
                FaseMapper.toResponseDTO(fase), false, HttpStatus.OK));
    }

    @PostMapping
    @Operation(summary = "Crear fase",
            description = "Crea una fase nueva en estado no-activa. Para que empiece a recibir registros nuevos, llamar a /{id}/activar.")
    public ResponseEntity<APIResponse> create(@Validated @RequestBody FaseRequestDTO dto) {
        Fase saved = faseApplicationService.create(FaseMapper.toEntity(dto));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new APIResponse("Fase creada exitosamente",
                        FaseMapper.toResponseDTO(saved), false, HttpStatus.CREATED));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar fase",
            description = "Edita código, nombre, descripción y orden. Para cambiar cuál es la fase activa, usar /{id}/activar.")
    public ResponseEntity<APIResponse> update(@PathVariable Long id,
                                               @Validated @RequestBody FaseRequestDTO dto) {
        Fase updated = faseApplicationService.update(id, FaseMapper.toEntity(dto));
        return ResponseEntity.ok(new APIResponse("Fase actualizada exitosamente",
                FaseMapper.toResponseDTO(updated), false, HttpStatus.OK));
    }

    @PatchMapping("/{id}/activar")
    @Operation(summary = "Activar fase",
            description = "Marca la fase indicada como activa y desactiva automáticamente cualquier otra en una sola transacción. A partir de ese momento los registros nuevos se crean con esa fase.")
    public ResponseEntity<APIResponse> activar(@PathVariable Long id) {
        Fase activada = faseApplicationService.activar(id);
        return ResponseEntity.ok(new APIResponse("Fase activada exitosamente",
                FaseMapper.toResponseDTO(activada), false, HttpStatus.OK));
    }

    @GetMapping("/resumen")
    @Operation(summary = "Resumen agregado por fase",
            description = "Conteos de participantes, muestras, estudios, resultados y protocolos por cada fase. Listo para pintar en el dashboard sin más agregaciones del lado frontend.")
    public ResponseEntity<APIResponse> getResumen() {
        List<FaseResumenAgregadoDTO> resumen = faseApplicationService.getResumenAgregado();
        return ResponseEntity.ok(new APIResponse("Resumen por fase",
                resumen, false, HttpStatus.OK));
    }
}
