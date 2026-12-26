package imss.gob.mx.cohorte.services.reportes;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.Media;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Motor de PDF basado en Playwright for Java (Chromium headless, CSS3 completo).
 *
 * <p>Chromium se descarga la primera vez que se arranca la aplicación; después queda
 * en caché local.</p>
 *
 * <p>Una sola instancia de {@link Browser} se reutiliza durante toda la vida de la
 * aplicación. Cada llamada a {@link #aPdf} abre un contexto y una página efímeros,
 * los usa y los cierra: Playwright es thread-safe a nivel de contexto.</p>
 */
@Slf4j
@Component
public class PlaywrightMotorPdf implements MotorPdf {

    private Playwright playwright;
    private Browser browser;

    @PostConstruct
    void iniciar() {
        log.info("Iniciando Playwright (Chromium headless) para generación de PDF…");
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions().setHeadless(true));
        log.info("Playwright listo — Chromium {}", browser.version());
    }

    @PreDestroy
    void cerrar() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
        log.info("Playwright cerrado");
    }

    @Override
    public byte[] aPdf(String html) {
        try (var contexto = browser.newContext()) {
            Page pagina = contexto.newPage();
            pagina.setContent(html, new Page.SetContentOptions()
                    .setWaitUntil(com.microsoft.playwright.options.WaitUntilState.NETWORKIDLE));
            pagina.emulateMedia(new Page.EmulateMediaOptions().setMedia(Media.PRINT));
            byte[] pdf = pagina.pdf(new Page.PdfOptions()
                    .setPreferCSSPageSize(true)
                    .setPrintBackground(true));
            pagina.close();
            return pdf;
        } catch (Exception e) {
            log.error("Playwright — no se pudo generar el PDF: {}", e.getMessage(), e);
            throw new ReportePdfService.ReporteNoGeneradoException(
                    "No se pudo generar el PDF del reporte (Playwright). " + e.getMessage(), e);
        }
    }
}
