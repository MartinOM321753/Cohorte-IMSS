package imss.gob.mx.cohorte.controllers.pacientes;

import imss.gob.mx.cohorte.application.PacienteApplicationService;
import imss.gob.mx.cohorte.controllers.pacientes.dto.CambioInstitucionDTO;
import imss.gob.mx.cohorte.controllers.pacientes.dto.InstitucionRegistroOpcionDTO;
import imss.gob.mx.cohorte.controllers.pacientes.dto.PacienteMapper;
import imss.gob.mx.cohorte.controllers.pacientes.dto.PacienteRequestDTO;
import imss.gob.mx.cohorte.controllers.pacientes.dto.PacienteResponseDTO;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.usuarios.user.UserRepository;
import imss.gob.mx.cohorte.utils.APIResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/pacientes")
@AllArgsConstructor
@Tag(name = "Pacientes", description = "Gestión de pacientes de la cohorte")
@SecurityRequirement(name = "bearerAuth")
public class PacienteController {

    private final PacienteApplicationService pacienteApplicationService;
    private final imss.gob.mx.cohorte.services.pacientes.RegistrosPropiosService registrosPropiosService;
    private final UserRepository userRepository;

    @GetMapping
    @Operation(summary = "Listar todos los pacientes", description = "Obtiene una lista completa de todos los pacientes registrados en la cohorte")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> getAll(
            @RequestParam(value = "incluirJerarquia", defaultValue = "false") boolean incluirJerarquia) {
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        List<Paciente> pacientes = incluirJerarquia
                ? pacienteApplicationService.getAllConJerarquia()
                : pacienteApplicationService.getAll();
        return ResponseEntity.ok(new APIResponse("Participantes encontrados",
                PacienteMapper.toResponseDTOList(pacientes, idInstActual), false, HttpStatus.OK));
    }

    @GetMapping("/paginado")
    @Operation(summary = "Listar pacientes paginados con búsqueda server-side",
               description = "Obtiene los pacientes en páginas con filtro de texto opcional. " +
                       "El parámetro 'buscar' filtra por nombre, apellidos, CURP, correo o folio; " +
                       "si lo escrito es un número, también por número consecutivo, que se compara exacto. " +
                       "Parámetros de paginación estándar de Spring: page, size, sort.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> getAllPaginado(
            Pageable pageable,
            @RequestParam(value = "buscar", required = false) String buscar,
            @RequestParam(value = "soloActivos", required = false) Boolean soloActivos,
            @RequestParam(value = "seguimiento", defaultValue = "false") boolean seguimiento,
            @RequestParam(value = "incluirJerarquia", defaultValue = "false") boolean incluirJerarquia,
            @RequestParam(value = "idInstitucionFiltro", required = false) Long idInstitucionFiltro) {
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        Page<Paciente> pacientes;
        if (seguimiento) {
            // Seguimiento = inactivos con cita sin confirmar. Ignora soloActivos.
            pacientes = incluirJerarquia
                    ? pacienteApplicationService.buscarSeguimientoConJerarquia(buscar, idInstitucionFiltro, pageable)
                    : pacienteApplicationService.buscarSeguimientoPaginado(buscar, pageable);
        } else {
            pacientes = incluirJerarquia
                    ? pacienteApplicationService.buscarPaginadoConJerarquia(buscar, soloActivos, idInstitucionFiltro, pageable)
                    : pacienteApplicationService.buscarPaginado(buscar, soloActivos, pageable);
        }

        List<Long> personaIds = pacientes.getContent().stream()
                .filter(p -> p.getPersona() != null)
                .map(p -> p.getPersona().getId())
                .toList();
        Set<Long> conAcceso = personaIds.isEmpty()
                ? Collections.emptySet()
                : userRepository.findPersonaIdsWithUserAccount(personaIds);

        Map<String, Object> body = Map.of(
            "content", PacienteMapper.toResponseDTOList(pacientes.getContent(), idInstActual, conAcceso),
            "page", pacientes.getNumber(),
            "size", pacientes.getSize(),
            "totalElements", pacientes.getTotalElements(),
            "totalPages", pacientes.getTotalPages()
        );
        return ResponseEntity.ok(new APIResponse("Participantes encontrados", body, false, HttpStatus.OK));
    }

    @GetMapping("/activos")
    @Operation(summary = "Listar pacientes activos", description = "Obtiene una lista de todos los pacientes que se encuentran activos en la cohorte")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> getActivos() {
        List<Paciente> pacientes = pacienteApplicationService.getActivos();
        return ResponseEntity.ok(new APIResponse("Participantes activos encontrados", PacienteMapper.toResponseDTOList(pacientes), false, HttpStatus.OK));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener paciente por ID", description = "Obtiene los datos de un paciente específico utilizando su identificador numérico")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "404", description = "Recurso no encontrado",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> getById(
            @Parameter(description = "ID numérico del paciente", required = true)
            @PathVariable Long id) {
        Paciente paciente = pacienteApplicationService.findUser(id);
        var reclutamiento = pacienteApplicationService.getReclutamiento(paciente.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        Boolean tieneAcceso = paciente.getPersona() != null && userRepository.existsByPersona_Id(paciente.getPersona().getId());
        return ResponseEntity.ok(new APIResponse("Participante encontrado", PacienteMapper.toResponseDTO(paciente, reclutamiento, idInstActual, tieneAcceso), false, HttpStatus.OK));
    }

    @GetMapping("/uuid/{uuid}")
    @Operation(summary = "Obtener paciente por UUID", description = "Obtiene los datos de un paciente específico utilizando su identificador UUID")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "404", description = "Recurso no encontrado",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> getByUUID(
            @Parameter(description = "UUID del paciente", required = true)
            @PathVariable String uuid) {
        pacienteApplicationService.verificarAccesoPropioSiEsPaciente(uuid);
        Paciente paciente = pacienteApplicationService.findByUUID(uuid);
        var reclutamiento = pacienteApplicationService.getReclutamiento(paciente.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        Boolean tieneAcceso = paciente.getPersona() != null && userRepository.existsByPersona_Id(paciente.getPersona().getId());
        return ResponseEntity.ok(new APIResponse("Participante encontrado", PacienteMapper.toResponseDTO(paciente, reclutamiento, idInstActual, tieneAcceso), false, HttpStatus.OK));
    }

    @GetMapping("/uuid/{uuid}/basico")
    @Operation(summary = "Identidad del participante para pantallas de consulta",
               description = "Devuelve nombre, folio e institución, y marca soloConsulta cuando el " +
                       "participante ya no se gestiona pero esta institución conserva registros suyos. " +
                       "Sirve para rotular un historial y para preseleccionar el desplegable; NO abre " +
                       "el expediente, que sigue exigiendo alcance sobre el participante.")
    public ResponseEntity<APIResponse> getBasicoByUUID(
            @Parameter(description = "UUID del paciente", required = true)
            @PathVariable String uuid) {
        pacienteApplicationService.verificarAccesoPropioSiEsPaciente(uuid);
        var acceso = pacienteApplicationService.resolverParaLectura(uuid);
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        var dto = PacienteMapper.toResponseDTO(acceso.paciente(), null, idInstActual);
        dto.setSoloConsulta(acceso.soloPropio());
        return ResponseEntity.ok(new APIResponse("Participante encontrado", dto, false, HttpStatus.OK));
    }

    @GetMapping("/mi-uuid")
    @Operation(summary = "Obtener mi propio UUID de paciente",
               description = "Para el rol PACIENTE: resuelve el UUID de su propio expediente a partir de la sesión, " +
                       "sin necesidad de conocerlo de antemano. Usado por Expediente 360 cuando el participante " +
                       "llega sin un UUID en el estado de navegación (login directo).")
    public ResponseEntity<APIResponse> getMiUuid() {
        Paciente propio = pacienteApplicationService.obtenerPacientePropio();
        return ResponseEntity.ok(new APIResponse("UUID propio", Map.of("uuid", propio.getUuid()), false, HttpStatus.OK));
    }

    /** Coincidencia por folio, número consecutivo o nombre, como la busqueda normal. */
    private boolean coincide(Paciente p, String filtro) {
        String folio = p.getFolio() != null ? p.getFolio().toLowerCase() : "";
        var per = p.getPersona();
        String nombre = per == null ? "" : (
                (per.getNombre() != null ? per.getNombre() : "") + " " +
                (per.getApellidoPaterno() != null ? per.getApellidoPaterno() : "") + " " +
                (per.getApellidoMaterno() != null ? per.getApellidoMaterno() : "")).toLowerCase();
        // El consecutivo se compara completo, no por partes: es un número, y "12"
        // se parecería a 12, 120 y 512 sin que quien lo escribió buscara ninguno.
        boolean porConsecutivo = p.getNoConsecutivo() != null
                && p.getNoConsecutivo().toString().equals(filtro);
        return folio.contains(filtro) || porConsecutivo || nombre.contains(filtro);
    }

    @GetMapping("/buscar")
    @Operation(summary = "Buscar participantes (lookup para selects cross-modulo)",
               description = "Endpoint lookup ligero. Usado por PacienteSearchCombobox en Estudios, " +
                       "Examenes, Citas y Somatometria cuando el usuario NO tiene acceso a la pantalla " +
                       "propia de Participantes pero necesita elegir uno para un formulario. " +
                       "Requiere PACIENTES_LOOKUP o PACIENTES_ACCEDER. Devuelve maximo 20 resultados " +
                       "de participantes activos con jerarquia institucional aplicada.")
    public ResponseEntity<APIResponse> buscarParaLookup(
            @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "incluirJerarquia", defaultValue = "true") boolean incluirJerarquia,
            @RequestParam(value = "incluirInactivos", defaultValue = "false") boolean incluirInactivos,
            @RequestParam(value = "incluirSoloConsulta", defaultValue = "false") boolean incluirSoloConsulta) {
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        Pageable pageable = PageRequest.of(0, 20);
        // Por defecto solo activos. El formulario de citas pide incluirInactivos=true
        // porque a un inactivo sí se le puede agendar (flujo de seguimiento); el resto
        // de módulos (estudios, exámenes) lo deja en false y siguen viendo solo activos.
        Boolean soloActivos = incluirInactivos ? null : true;
        Page<Paciente> page = incluirJerarquia
                ? pacienteApplicationService.buscarPaginadoConJerarquia(q, soloActivos, null, pageable)
                : pacienteApplicationService.buscarPaginado(q, soloActivos, pageable);

        List<Paciente> resultados = new java.util.ArrayList<>(page.getContent());

        // Los de solo consulta se agregan aparte porque la busqueda normal no los ve:
        // ya no se gestionan. Van al final y marcados, para consultar lo propio.
        long extras = 0;
        if (incluirSoloConsulta) {
            String filtro = q != null ? q.trim().toLowerCase() : "";
            List<Paciente> soloConsulta = pacienteApplicationService.getParticipantesConRegistrosPropios().stream()
                    .filter(p -> filtro.isEmpty() || coincide(p, filtro))
                    .limit(20)
                    .toList();
            resultados.addAll(soloConsulta);
            extras = soloConsulta.size();
        }

        var alcanzables = pacienteApplicationService.getInstitucionesVisibles();

        // El total tiene que contar los agregados: si no, un consumidor que se guie
        // por totalElements concluye "sin resultados" mientras content trae filas.
        Map<String, Object> body = Map.of(
            "content", PacienteMapper.toResponseDTOListMarcandoSoloConsulta(resultados, idInstActual, alcanzables),
            "page", page.getNumber(),
            "size", page.getSize(),
            "totalElements", page.getTotalElements() + extras,
            "totalPages", page.getTotalPages()
        );
        return ResponseEntity.ok(new APIResponse("Resultados de busqueda", body, false, HttpStatus.OK));
    }

    @GetMapping("/folio/{folio}")
    @Operation(summary = "Obtener paciente por folio", description = "Obtiene los datos de un paciente específico utilizando su número de folio")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "404", description = "Recurso no encontrado",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> getByFolio(
            @Parameter(description = "Número de folio del paciente", required = true)
            @PathVariable String folio) {
        Paciente paciente = pacienteApplicationService.findByFolio(folio);
        var reclutamiento = pacienteApplicationService.getReclutamiento(paciente.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        Boolean tieneAcceso = paciente.getPersona() != null && userRepository.existsByPersona_Id(paciente.getPersona().getId());
        return ResponseEntity.ok(new APIResponse("Participante encontrado", PacienteMapper.toResponseDTO(paciente, reclutamiento, idInstActual, tieneAcceso), false, HttpStatus.OK));
    }

    @GetMapping("/no-consecutivo/{noConsecutivo}")
    @Operation(summary = "Obtener participante por número consecutivo",
               description = "Igual que la consulta por folio, pero con el número consecutivo. "
                           + "Es un identificador único en todo el padrón, así que devuelve a lo sumo un participante.")
    public ResponseEntity<APIResponse> getByNoConsecutivo(
            @Parameter(description = "Número consecutivo del participante", required = true)
            @PathVariable Long noConsecutivo) {
        Paciente paciente = pacienteApplicationService.findByNoConsecutivo(noConsecutivo);
        var reclutamiento = pacienteApplicationService.getReclutamiento(paciente.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        Boolean tieneAcceso = paciente.getPersona() != null && userRepository.existsByPersona_Id(paciente.getPersona().getId());
        return ResponseEntity.ok(new APIResponse("Participante encontrado",
                PacienteMapper.toResponseDTO(paciente, reclutamiento, idInstActual, tieneAcceso), false, HttpStatus.OK));
    }

    @PostMapping
    @Operation(summary = "Registrar nuevo paciente", description = "Registra un nuevo paciente en la cohorte con los datos proporcionados en el cuerpo de la solicitud")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Paciente registrado exitosamente",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> create(@Validated @RequestBody PacienteRequestDTO dto,
                                              @AuthenticationPrincipal UserDetails userDetails) {
        Paciente paciente = PacienteMapper.toEntity(dto);
        String uuidUsuarioAutenticado = userDetails != null ? userDetails.getUsername() : null;
        Paciente saved = pacienteApplicationService.saveUserConReclutamiento(
                paciente, dto.getReclutamiento(), uuidUsuarioAutenticado, dto.getIdInstitucion());
        var reclutamiento = pacienteApplicationService.getReclutamiento(saved.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(new APIResponse("Participante registrado exitosamente", PacienteMapper.toResponseDTO(saved, reclutamiento, idInstActual), false, HttpStatus.CREATED));
    }

    @GetMapping("/con-registros-propios")
    @Operation(summary = "Participantes que ya no gestionas pero de los que conservas registros",
               description = "Aparecen cuando a tu institución le revocaron el acceso: dejaste de gestionarlos, "
                       + "pero los estudios, muestras, citas, somatometrías y resultados que registraste siguen "
                       + "siendo tuyos. Solo se puede consultar lo propio.")
    public ResponseEntity<APIResponse> participantesConRegistrosPropios() {
        var participantes = pacienteApplicationService.getParticipantesConRegistrosPropios();
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        return ResponseEntity.ok(new APIResponse("Participantes con registros propios",
                PacienteMapper.toResponseDTOList(participantes, idInstActual), false, HttpStatus.OK));
    }

    @GetMapping("/uuid/{uuid}/mis-registros")
    @Operation(summary = "Lo que mi institución le registró a este participante",
               description = "No es el expediente: solo los registros de esta sede. El historial completo "
                       + "le corresponde a la institución dueña del participante.")
    public ResponseEntity<APIResponse> misRegistrosDeParticipante(@PathVariable String uuid) {
        Paciente paciente = pacienteApplicationService.resolverParaConsultaHistorica(uuid);
        return ResponseEntity.ok(new APIResponse("Registros de tu institución",
                registrosPropiosService.recopilar(paciente), false, HttpStatus.OK));
    }

    @GetMapping("/instituciones-registro")
    @Operation(summary = "Instituciones a las que se puede asignar un participante nuevo",
               description = "Devuelve la institución del usuario y aquellas del grupo para las que su institución "
                       + "está autorizada a registrar. La marcada como propia es la que debe venir preseleccionada.")
    public ResponseEntity<APIResponse> institucionesParaRegistro() {
        Long idActual = pacienteApplicationService.getIdInstitucionActual();
        var visibles = new java.util.HashSet<>(pacienteApplicationService.getInstitucionesVisibles());

        var opciones = pacienteApplicationService.getInstitucionesParaRegistro().stream()
                .map(i -> InstitucionRegistroOpcionDTO.builder()
                        .id(i.getId())
                        .nombre(i.getNombre())
                        .propia(i.getId().equals(idActual))
                        .visible(visibles.contains(i.getId()))
                        .build())
                .toList();

        return ResponseEntity.ok(new APIResponse("Instituciones disponibles para registro", opciones, false, HttpStatus.OK));
    }

    @GetMapping("/uuid/{uuid}/cambio-institucion")
    @Operation(summary = "¿Se puede cambiar la institución de este participante?",
               description = "Un participante solo cambia de institución mientras nada lo ate a la actual. "
                       + "Si ya tiene estudios, muestras, somatometrías, exámenes, citas o documentos, se "
                       + "devuelve el detalle con conteos para saber qué lo impide.")
    public ResponseEntity<APIResponse> puedeCambiarInstitucion(@PathVariable String uuid) {
        var vinculos = pacienteApplicationService.vinculosQueImpidenCambio(uuid);

        var dto = CambioInstitucionDTO.Elegibilidad.builder()
                .puedeCambiar(vinculos.isEmpty())
                .vinculos(vinculos.stream()
                        .map(v -> CambioInstitucionDTO.Vinculo.builder()
                                .tipo(v.tipo()).etiqueta(v.etiqueta()).cantidad(v.cantidad()).build())
                        .toList())
                .motivo(vinculos.isEmpty() ? null
                        : "El participante ya tiene " + pacienteApplicationService.describirVinculos(vinculos)
                          + " registrados en su institución actual.")
                .build();

        return ResponseEntity.ok(new APIResponse("Elegibilidad de cambio de institución", dto, false, HttpStatus.OK));
    }

    @PutMapping("/uuid/{uuid}/institucion")
    @PreAuthorize("hasAuthority('PACIENTES_EDITAR')")
    @Operation(summary = "Cambiar la institución de un participante",
               description = "Solo procede si el participante no tiene registros que lo aten a su institución actual. "
                       + "La comprobación se repite dentro de la transacción.")
    public ResponseEntity<APIResponse> cambiarInstitucion(
            @PathVariable String uuid,
            @Validated @RequestBody CambioInstitucionDTO.CambioRequest body) {
        Paciente actualizado = pacienteApplicationService.cambiarInstitucion(uuid, body.getIdInstitucion());
        var reclutamiento = pacienteApplicationService.getReclutamiento(actualizado.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        return ResponseEntity.ok(new APIResponse("Institución del participante actualizada",
                PacienteMapper.toResponseDTO(actualizado, reclutamiento, idInstActual), false, HttpStatus.OK));
    }

    @PutMapping("/reasignar-institucion")
    @PreAuthorize("hasAuthority('PACIENTES_EDITAR')")
    @Operation(summary = "Reasignar en lote la institución de varios participantes",
               description = "Pensado para redistribuir lo que una importación masiva dejó a nombre de una sola sede. "
                       + "Los que no se puedan mover se reportan con su motivo sin abortar el resto.")
    public ResponseEntity<APIResponse> reasignarInstitucion(
            @Validated @RequestBody CambioInstitucionDTO.ReasignacionRequest body) {
        var resultados = pacienteApplicationService.reasignarInstitucion(body.getUuids(), body.getIdInstitucion());

        var detalle = resultados.stream()
                .map(r -> CambioInstitucionDTO.ResultadoReasignacion.builder()
                        .uuid(r.uuid()).folio(r.folio()).movido(r.movido()).motivo(r.motivo()).build())
                .toList();
        int movidos = (int) detalle.stream().filter(CambioInstitucionDTO.ResultadoReasignacion::isMovido).count();

        var resumen = CambioInstitucionDTO.ResumenReasignacion.builder()
                .solicitados(detalle.size())
                .movidos(movidos)
                .rechazados(detalle.size() - movidos)
                .detalle(detalle)
                .build();

        String msg = movidos == detalle.size()
                ? "Se reasignaron " + movidos + " participante(s)"
                : "Se reasignaron " + movidos + " de " + detalle.size() + " participante(s)";
        return ResponseEntity.ok(new APIResponse(msg, resumen, false, HttpStatus.OK));
    }

    @PostMapping("/reasignar-institucion/rango")
    @PreAuthorize("hasAuthority('PACIENTES_EDITAR')")
    @Operation(summary = "Reasignar la institución de los participantes de un rango de folios (segundo plano)",
               description = "Mueve a la institución destino a todos los participantes al alcance del usuario cuyo folio "
                       + "esté entre folioDesde y folioHasta. Responde de inmediato; al terminar se envía un correo con el "
                       + "resumen: cuántos se movieron y, de los que no, el motivo. Un participante con registros no "
                       + "bloquea a los demás.")
    public ResponseEntity<APIResponse> reasignarInstitucionPorRango(
            @Validated @RequestBody CambioInstitucionDTO.ReasignacionRangoRequest body) {
        pacienteApplicationService.reasignarInstitucionPorRangoAsync(
                body.getFolioDesde(), body.getFolioHasta(), body.getIdInstitucion());
        String msg = "Reasignación iniciada. Se procesa en segundo plano; recibirá un correo con el resumen.";
        return ResponseEntity.accepted().body(new APIResponse(msg, false, HttpStatus.ACCEPTED));
    }

    @PatchMapping("/uuid/{uuid}/toggle-activo")
    @Operation(summary = "Activar / desactivar paciente",
               description = "Alterna el campo activo del paciente (activo → inactivo o viceversa) sin eliminar el registro.")
    public ResponseEntity<APIResponse> toggleActivo(@PathVariable String uuid) {
        Paciente updated = pacienteApplicationService.toggleActivo(uuid);
        var reclutamiento = pacienteApplicationService.getReclutamiento(updated.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        return ResponseEntity.ok(new APIResponse(
                Boolean.TRUE.equals(updated.getActivo()) ? "Participante activado" : "Participante desactivado",
                PacienteMapper.toResponseDTO(updated, reclutamiento, idInstActual), false, HttpStatus.OK));
    }

    @PostMapping(value = "/importar", consumes = "multipart/form-data")
    @Operation(summary = "Importar participantes desde CSV o Excel (procesamiento en segundo plano)",
               description = "Recibe un archivo CSV o XLSX con columnas: folio, nombre, apellidoPaterno, apellidoMaterno, curp, fechaNacimiento, sexo, telefono, email. Solo nombre y apellidoPaterno son obligatorios. El archivo se procesa de forma asíncrona; al terminar se envía un correo de confirmación al usuario que inició la carga.")
    public ResponseEntity<APIResponse> importar(@RequestParam("archivo") MultipartFile archivo) {
        pacienteApplicationService.importarPacientesAsync(archivo);
        String msg = "Archivo recibido. Se está procesando en segundo plano — recibirás un correo cuando termine.";
        return ResponseEntity.accepted().body(new APIResponse(msg, false, HttpStatus.ACCEPTED));
    }

    @PostMapping("/uuid/{uuid}/crear-acceso")
    @Operation(summary = "Crear cuenta de acceso para participante",
               description = "Crea una cuenta de usuario con rol PACIENTE para un participante activo que aún no tiene acceso. " +
                       "El username será el email del participante. Se envía correo de invitación con las credenciales.")
    @PreAuthorize("hasAuthority('PACIENTES_CREAR_ACCESO')")
    public ResponseEntity<APIResponse> crearAcceso(@PathVariable String uuid) {
        Paciente paciente = pacienteApplicationService.crearAccesoPaciente(uuid);
        var reclutamiento = pacienteApplicationService.getReclutamiento(paciente.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(new APIResponse("Cuenta de acceso creada exitosamente. Se envió un correo de invitación al participante.",
                    PacienteMapper.toResponseDTO(paciente, reclutamiento, idInstActual, true), false, HttpStatus.CREATED));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar paciente", description = "Actualiza los datos de un paciente existente identificado por su ID numérico")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Éxito",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "404", description = "Recurso no encontrado",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "400", description = "Solicitud inválida",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class))),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor",
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = APIResponse.class)))
    })
    public ResponseEntity<APIResponse> update(
            @Parameter(description = "ID numérico del paciente a actualizar", required = true)
            @PathVariable Long id,
            @Validated @RequestBody PacienteRequestDTO dto) {
        Paciente paciente = PacienteMapper.toEntity(dto);
        paciente.setId(id);
        Paciente updated = pacienteApplicationService.updateUser(paciente);
        var reclutamiento = pacienteApplicationService.getReclutamiento(updated.getId());
        Long idInstActual = pacienteApplicationService.getIdInstitucionActual();
        return ResponseEntity.ok(new APIResponse("Participante actualizado", PacienteMapper.toResponseDTO(updated, reclutamiento, idInstActual), false, HttpStatus.OK));
    }
}
