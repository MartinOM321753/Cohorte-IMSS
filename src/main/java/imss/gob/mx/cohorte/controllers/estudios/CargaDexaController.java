package imss.gob.mx.cohorte.controllers.estudios;

import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.services.dexa.ArchivoDexaEnMemoria;
import imss.gob.mx.cohorte.services.dexa.CargaDexaAsyncService;
import imss.gob.mx.cohorte.services.dexa.CargaDexaService;
import imss.gob.mx.cohorte.services.dexa.PrevisualizacionDexa;
import imss.gob.mx.cohorte.services.dexa.ResultadoCargaDexa;
import imss.gob.mx.cohorte.utils.APIResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Carga masiva de archivos binarios DEXA (GE Lunar enCORE).
 *
 * <p>Flujo en dos pasos: previsualizar (sin escribir nada) y confirmar
 * (async, con notificación por correo).</p>
 */
@RestController
@RequestMapping("/api/dexa")
@RequiredArgsConstructor
public class CargaDexaController {

    private final CargaDexaService cargaDexaService;
    private final CargaDexaAsyncService cargaDexaAsyncService;
    private final InstitucionContextService institucionContextService;

    @PostMapping("/previsualizar")
    public ResponseEntity<APIResponse> previsualizar(
            @RequestParam("archivos") List<MultipartFile> archivos) {

        PrevisualizacionDexa prev = cargaDexaService.previsualizar(archivos);

        String mensaje = prev.puedeConfirmarse()
                ? prev.participantesIdentificados() + " participante(s) identificados, listo para confirmar"
                : "Se leyeron los archivos pero hay situaciones por revisar";

        return ResponseEntity.ok(new APIResponse(prev, mensaje, HttpStatus.OK, false));
    }

    @PostMapping("/confirmar")
    public ResponseEntity<APIResponse> confirmar(
            @RequestParam("archivos") List<MultipartFile> archivos) {

        var usuario = institucionContextService.getUsuarioActual();
        String email = usuario.getPersona() != null ? usuario.getPersona().getEmail() : null;
        String nombre = usuario.getPersona() != null
                ? usuario.getPersona().getNombre() + " " + usuario.getPersona().getApellidoPaterno()
                : usuario.getUsername();

        if (archivos.size() <= 10) {
            ResultadoCargaDexa resultado = cargaDexaService.confirmar(archivos);
            return ResponseEntity.ok(new APIResponse(resultado, resumen(resultado), HttpStatus.OK, false));
        }

        List<ArchivoDexaEnMemoria> enMemoria = new ArrayList<>();
        for (MultipartFile archivo : archivos) {
            try {
                String nombreArchivo = archivo.getOriginalFilename();
                if (nombreArchivo == null) nombreArchivo = "desconocido";
                enMemoria.add(new ArchivoDexaEnMemoria(nombreArchivo, archivo.getBytes()));
            } catch (IOException e) {
                // archivo corrupto o ilegible, se omitirá
            }
        }

        cargaDexaAsyncService.confirmarYNotificar(
                enMemoria,
                SecurityContextHolder.getContext(),
                email,
                nombre
        );

        return ResponseEntity.accepted().body(new APIResponse(
                null,
                "La carga se está procesando en segundo plano. Se le notificará por correo al terminar.",
                HttpStatus.ACCEPTED, false));
    }

    private static String resumen(ResultadoCargaDexa r) {
        StringBuilder sb = new StringBuilder();
        if (r.estudiosCreados() > 0) {
            sb.append(r.estudiosCreados()).append(" estudio(s) creados con ")
              .append(r.resultadosGuardados()).append(" mediciones");
        }
        if (r.archivosOmitidos() > 0) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(r.archivosOmitidos()).append(" archivo(s) omitidos");
        }
        return sb.isEmpty() ? "No había nada que registrar" : sb.toString();
    }
}
