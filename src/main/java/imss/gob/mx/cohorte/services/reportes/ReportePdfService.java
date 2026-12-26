package imss.gob.mx.cohorte.services.reportes;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Fachada del módulo de PDF: delega al {@link MotorPdf} activo (Playwright/Chromium).
 *
 * <p>Los callers ({@code EmisionReporteApplicationService},
 * {@code EnvioReportesMasivoService}) inyectan esta clase y llaman
 * {@code aPdf(html)}.</p>
 *
 * <p><b>Nada de esto toca el módulo de etiquetas.</b></p>
 */
@Slf4j
@Service
@AllArgsConstructor
public class ReportePdfService {

    private final MotorPdf motor;

    public static final String FUENTE_ICONOS = "/fonts/MaterialSymbolsOutlined.ttf";
    public static final String FAMILIA = "Reporte";
    public static final String FAMILIA_ICONOS = "Iconos";

    public byte[] aPdf(String html) {
        return motor.aPdf(html);
    }

    public static class ReporteNoGeneradoException extends RuntimeException {
        public ReporteNoGeneradoException(String mensaje, Throwable causa) {
            super(mensaje, causa);
        }
    }
}
