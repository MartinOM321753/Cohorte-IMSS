package imss.gob.mx.cohorte.services.reportes;

/**
 * Contrato del motor de PDF: recibe el HTML completo del reporte y devuelve los
 * bytes del documento.
 *
 * <p>Hay dos implementaciones: {@link OpenhtmlMotorPdf} (CSS 2.1, sin binarios
 * externos) y {@link PlaywrightMotorPdf} (Chromium headless, CSS3 completo).
 * La propiedad {@code reporte.motor} decide cuál se activa.</p>
 */
public interface MotorPdf {
    byte[] aPdf(String html);
}
