package imss.gob.mx.cohorte.infrastructure.email;

import jakarta.activation.DataSource;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.util.List;

/**
 * Servicio de envío de correo usando Brevo SMTP relay + plantillas Thymeleaf.
 * Cuando notificaciones.mail.enabled=false solo loguea — el app arranca sin credenciales.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;

    @Value("${notificaciones.mail.from:noreply@cohorte.imss.gob.mx}")
    private String mailFrom;

    @Value("${notificaciones.mail.enabled:false}")
    private boolean enabled;

    public record Adjunto(String nombre, byte[] contenido, String contentType) {}

    /**
     * @param destinatario email del destinatario
     * @param asunto       asunto del correo
     * @param template     ruta relativa a /templates (p.ej. "email/confirmacion-cita")
     * @param context      variables para la plantilla Thymeleaf
     */
    public void enviar(String destinatario, String asunto, String template, Context context) {
        enviarConAdjuntos(destinatario, asunto, template, context, List.of());
    }

    public void enviarConAdjuntos(String destinatario, String asunto, String template,
                                   Context context, List<Adjunto> adjuntos) {
        enviarConAdjuntos(destinatario, asunto, template, context, adjuntos, List.of(), List.of());
    }

    public void enviarConAdjuntos(String destinatario, String asunto, String template,
                                   Context context, List<Adjunto> adjuntos,
                                   List<String> cc, List<String> bcc) {
        if (!enabled) {
            log.info("[EMAIL DESACTIVADO] Para: {} | CC: {} | BCC: {} | Asunto: {} | Adjuntos: {}",
                    destinatario, cc.size(), bcc.size(), asunto, adjuntos.size());
            return;
        }
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("Email omitido: destinatario vacío");
            return;
        }
        try {
            String html = templateEngine.process(template, context);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(destinatario);
            helper.setSubject(asunto);
            helper.setText(html, true);

            if (cc != null && !cc.isEmpty()) {
                helper.setCc(cc.toArray(String[]::new));
            }
            if (bcc != null && !bcc.isEmpty()) {
                helper.setBcc(bcc.toArray(String[]::new));
            }

            for (Adjunto adj : adjuntos) {
                DataSource ds = new ByteArrayDataSource(adj.contenido(), adj.contentType());
                helper.addAttachment(adj.nombre(), ds);
            }

            mailSender.send(message);
            log.info("Email enviado a {} | CC: {} | BCC: {} | {} | {} adjuntos",
                    destinatario, cc.size(), bcc.size(), asunto, adjuntos.size());
        } catch (Exception e) {
            log.error("Error enviando email a {}: {}", destinatario, e.getMessage());
            throw new RuntimeException("Error enviando email: " + e.getMessage(), e);
        }
    }
}
