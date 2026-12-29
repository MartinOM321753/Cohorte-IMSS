package imss.gob.mx.cohorte.services.dexa;

import imss.gob.mx.cohorte.infrastructure.email.EmailService;
import imss.gob.mx.cohorte.modules.usuarios.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CargaDexaAsyncService {

    private final CargaDexaService cargaDexaService;
    private final EmailService emailService;
    private final UserRepository userRepository;

    @Async("cargasExecutor")
    public void confirmarYNotificar(List<ArchivoDexaEnMemoria> archivos,
                                     SecurityContext securityContext,
                                     String emailSolicitante,
                                     String nombreSolicitante) {
        SecurityContextHolder.setContext(securityContext);
        try {
            ejecutar(archivos, emailSolicitante, nombreSolicitante);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void ejecutar(List<ArchivoDexaEnMemoria> archivos,
                           String emailSolicitante, String nombreSolicitante) {
        List<String> emailsRoot = userRepository.findAllByRol_RoleAndActivoTrue("ROOT").stream()
                .filter(u -> u.getPersona() != null && u.getPersona().getEmail() != null
                        && !u.getPersona().getEmail().isBlank())
                .map(u -> u.getPersona().getEmail())
                .distinct()
                .toList();

        ResultadoCargaDexa resultado;
        try {
            resultado = cargaDexaService.confirmarDesdeMemoria(archivos);
        } catch (Exception e) {
            log.error("Fallo la carga masiva DEXA: {}", e.getMessage(), e);
            enviarCorreoError(emailSolicitante, nombreSolicitante, e.getMessage());
            for (String rootEmail : emailsRoot) {
                if (!rootEmail.equalsIgnoreCase(emailSolicitante)) {
                    enviarCorreoError(rootEmail, nombreSolicitante, e.getMessage());
                }
            }
            return;
        }

        log.info("Carga masiva DEXA finalizada: {} estudios, {} resultados",
                resultado.estudiosCreados(), resultado.resultadosGuardados());

        enviarCorreoCompletado(emailSolicitante, nombreSolicitante, resultado);
        for (String rootEmail : emailsRoot) {
            if (!rootEmail.equalsIgnoreCase(emailSolicitante)) {
                enviarCorreoCompletado(rootEmail, nombreSolicitante, resultado);
            }
        }
    }

    private void enviarCorreoCompletado(String email, String nombreSolicitante,
                                         ResultadoCargaDexa resultado) {
        if (email == null || email.isBlank()) return;
        Context ctx = new Context();
        ctx.setVariable("nombre", nombreSolicitante);
        ctx.setVariable("estudios", resultado.estudiosCreados());
        ctx.setVariable("resultados", resultado.resultadosGuardados());
        ctx.setVariable("omitidos", resultado.archivosOmitidos());
        ctx.setVariable("avisos", resultado.avisos());
        ctx.setVariable("tieneAvisos", resultado.avisos() != null && !resultado.avisos().isEmpty());
        emailService.enviar(email, "Carga masiva DEXA completada",
                "email/carga-dexa-completada", ctx);
    }

    private void enviarCorreoError(String email, String nombreSolicitante, String motivo) {
        if (email == null || email.isBlank()) return;
        Context ctx = new Context();
        ctx.setVariable("nombre", nombreSolicitante);
        ctx.setVariable("motivo", motivo);
        emailService.enviar(email, "Error en la carga masiva DEXA",
                "email/carga-dexa-error", ctx);
    }
}
