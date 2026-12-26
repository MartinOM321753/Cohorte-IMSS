package imss.gob.mx.cohorte.services.analisis;

import imss.gob.mx.cohorte.controllers.analisis.dto.CategoriaConteoDTO;
import imss.gob.mx.cohorte.controllers.analisis.dto.CeldaAgregadaDTO;
import imss.gob.mx.cohorte.controllers.analisis.dto.SerieAgregadaDTO;
import imss.gob.mx.cohorte.services.reportes.GraficaReporte;
import imss.gob.mx.cohorte.services.reportes.MotorPdf;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Genera un PDF con el resumen estadístico poblacional a partir de las series
 * ya agregadas por {@link AgregacionService}. Reutiliza {@link MotorPdf}
 * (Playwright/Chromium) y {@link GraficaReporte} (SVG inline).
 */
@Service
@RequiredArgsConstructor
public class ReporteEstadisticoPdfService {

    private final MotorPdf motorPdf;

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", new Locale("es", "MX"));

    public record FiltrosResumen(
            List<String> sexos,
            Integer edadMin,
            Integer edadMax,
            List<List<Integer>> rangosEdad,
            String fechaDesde,
            String fechaHasta,
            List<String> instituciones
    ) {}

    public byte[] generar(List<SerieAgregadaDTO> series, FiltrosResumen filtros, String titulo) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html lang=\"es\"><head><meta charset=\"UTF-8\">");
        html.append("<style>");
        html.append(estilos());
        html.append("</style></head><body>");

        html.append("<div class=\"encabezado\">");
        html.append("<h1>").append(esc(titulo != null ? titulo : "Reporte estadístico poblacional")).append("</h1>");
        html.append("<p class=\"fecha\">Generado el ").append(LocalDate.now().format(FMT_FECHA)).append("</p>");
        html.append("</div>");

        if (filtros != null) {
            html.append(seccionFiltros(filtros));
        }

        for (SerieAgregadaDTO serie : series) {
            html.append(renderSerie(serie));
        }

        html.append("<div class=\"pie\">");
        html.append("<p>Este reporte presenta datos agregados con supresión k-anónima (k=")
            .append(series.isEmpty() ? 5 : series.get(0).kAnonimo())
            .append("). Los grupos con menos de k registros no se muestran.</p>");
        html.append("</div>");

        html.append("</body></html>");
        return motorPdf.aPdf(html.toString());
    }

    private String seccionFiltros(FiltrosResumen f) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"filtros\">");
        sb.append("<h3>Filtros aplicados</h3><div class=\"chips\">");

        if (f.sexos() != null && !f.sexos().isEmpty()) {
            String sexo = f.sexos().stream()
                    .map(s -> "M".equals(s) ? "Hombres" : "F".equals(s) ? "Mujeres" : s)
                    .collect(Collectors.joining(", "));
            sb.append("<span class=\"chip\">Sexo: ").append(esc(sexo)).append("</span>");
        }
        if (f.edadMin() != null || f.edadMax() != null) {
            String edad = (f.edadMin() != null ? f.edadMin() : "?") + " – " + (f.edadMax() != null ? f.edadMax() : "?") + " años";
            sb.append("<span class=\"chip\">Edad: ").append(esc(edad)).append("</span>");
        }
        if (f.rangosEdad() != null && !f.rangosEdad().isEmpty()) {
            String rangos = f.rangosEdad().stream()
                    .map(r -> r.get(0) + "–" + r.get(1))
                    .collect(Collectors.joining(", "));
            sb.append("<span class=\"chip\">Rangos: ").append(esc(rangos)).append("</span>");
        }
        if (f.fechaDesde() != null || f.fechaHasta() != null) {
            sb.append("<span class=\"chip\">Periodo: ")
              .append(esc(f.fechaDesde() != null ? f.fechaDesde() : "inicio"))
              .append(" a ")
              .append(esc(f.fechaHasta() != null ? f.fechaHasta() : "hoy"))
              .append("</span>");
        }
        if (f.instituciones() != null && !f.instituciones().isEmpty()) {
            sb.append("<span class=\"chip\">Instituciones: ").append(esc(String.join(", ", f.instituciones()))).append("</span>");
        }
        sb.append("</div></div>");
        return sb.toString();
    }

    private String renderSerie(SerieAgregadaDTO serie) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"serie\">");
        sb.append("<h2>").append(esc(serie.metricaEtiqueta()));
        if (serie.unidad() != null) {
            sb.append(" <span class=\"unidad\">(").append(esc(serie.unidad())).append(")</span>");
        }
        sb.append("</h2>");
        sb.append("<p class=\"meta\">Grupo: ").append(esc(serie.grupo()))
          .append(" · n=").append(serie.nTotal());
        if (serie.nSuprimido() > 0) {
            sb.append(" · ").append(serie.nSuprimido()).append(" suprimidos");
        }
        sb.append("</p>");

        if ("NUMERICO".equals(serie.tipo())) {
            sb.append(tablaNumericaResumen(serie));
            sb.append(graficaDeBarrasAgregada(serie));
            sb.append(graficaFueraDeRango(serie));
        } else {
            sb.append(tablaFrecuencias(serie));
            sb.append(graficaPastelCategorica(serie));
        }

        sb.append("</div>");
        return sb.toString();
    }

    private String tablaNumericaResumen(SerieAgregadaDTO serie) {
        if (serie.celdas().isEmpty()) return "<p class=\"vacio\">Sin datos suficientes.</p>";

        StringBuilder sb = new StringBuilder();
        sb.append("<table class=\"resumen\"><thead><tr>");

        List<String> dimNames = serie.dimensiones();
        for (String d : dimNames) {
            sb.append("<th>").append(esc(rotuloDimension(d))).append("</th>");
        }
        sb.append("<th>n</th><th>Media</th><th>Mediana</th><th>DE</th><th>P25</th><th>P75</th><th>Mín</th><th>Máx</th>");
        sb.append("<th>En rango</th><th>Fuera</th>");
        sb.append("</tr></thead><tbody>");

        for (CeldaAgregadaDTO c : serie.celdas()) {
            sb.append("<tr>");
            for (String d : dimNames) {
                sb.append("<td class=\"dim\">").append(esc(c.dimensiones().getOrDefault(d, "—"))).append("</td>");
            }
            sb.append("<td class=\"num\">").append(c.n()).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.media())).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.mediana())).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.desv())).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.p25())).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.p75())).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.min())).append("</td>");
            sb.append("<td class=\"num\">").append(fmt(c.max())).append("</td>");
            sb.append("<td class=\"num rango-ok\">").append(c.enRango() != null ? c.enRango() : "—").append("</td>");
            sb.append("<td class=\"num rango-mal\">").append(c.fueraDeRango() != null ? c.fueraDeRango() : "—").append("</td>");
            sb.append("</tr>");
        }
        sb.append("</tbody></table>");
        return sb.toString();
    }

    private String tablaFrecuencias(SerieAgregadaDTO serie) {
        if (serie.celdas().isEmpty()) return "<p class=\"vacio\">Sin datos suficientes.</p>";

        StringBuilder sb = new StringBuilder();
        for (CeldaAgregadaDTO c : serie.celdas()) {
            if (c.categorias() == null || c.categorias().isEmpty()) continue;

            String dims = c.dimensiones().values().stream().collect(Collectors.joining(" · "));
            if (!dims.isBlank()) {
                sb.append("<p class=\"grupo-label\">").append(esc(dims)).append(" (n=").append(c.n()).append(")</p>");
            }

            sb.append("<table class=\"frecuencias\"><thead><tr><th>Categoría</th><th>Conteo</th><th>Proporción</th></tr></thead><tbody>");
            for (CategoriaConteoDTO cat : c.categorias()) {
                sb.append("<tr><td>").append(esc(cat.categoria())).append("</td>");
                sb.append("<td class=\"num\">").append(cat.conteo()).append("</td>");
                sb.append("<td class=\"num\">").append(String.format(Locale.US, "%.1f%%", cat.proporcion() * 100)).append("</td>");
                sb.append("</tr>");
            }
            sb.append("</tbody></table>");
        }
        return sb.toString();
    }

    private String graficaDeBarrasAgregada(SerieAgregadaDTO serie) {
        if (serie.celdas().isEmpty()) return "";

        List<GraficaReporte.Dato> datos = new ArrayList<>();
        for (CeldaAgregadaDTO c : serie.celdas()) {
            if (c.media() == null) continue;
            String label = c.dimensiones().isEmpty() ? "Total"
                    : c.dimensiones().values().stream().collect(Collectors.joining("/"));
            datos.add(new GraficaReporte.Dato(label, c.media()));
        }

        if (datos.size() < 2) return "";

        String svg = GraficaReporte.svg("barras", datos, 160, 60, "#3b7dd8", "#5a9be5", true, true);
        return "<div class=\"grafica\"><p class=\"grafica-titulo\">Media por grupo</p>" + svg + "</div>";
    }

    private String graficaFueraDeRango(SerieAgregadaDTO serie) {
        long totalEnRango = 0, totalFuera = 0;
        for (CeldaAgregadaDTO c : serie.celdas()) {
            if (c.enRango() != null) totalEnRango += c.enRango();
            if (c.fueraDeRango() != null) totalFuera += c.fueraDeRango();
        }
        if (totalEnRango == 0 && totalFuera == 0) return "";

        List<GraficaReporte.Dato> datos = List.of(
                new GraficaReporte.Dato("En rango", totalEnRango),
                new GraficaReporte.Dato("Fuera de rango", totalFuera)
        );
        String svg = GraficaReporte.svg("pastel", datos, 50, 50, "#2a9d6f", "#d85a30", false, false);
        return "<div class=\"grafica\"><p class=\"grafica-titulo\">Distribución respecto al rango de referencia</p>" + svg + "</div>";
    }

    private String graficaPastelCategorica(SerieAgregadaDTO serie) {
        if (serie.celdas().isEmpty()) return "";
        CeldaAgregadaDTO primera = serie.celdas().get(0);
        if (primera.categorias() == null || primera.categorias().isEmpty()) return "";

        List<GraficaReporte.Dato> datos = new ArrayList<>();
        for (CategoriaConteoDTO cat : primera.categorias()) {
            datos.add(new GraficaReporte.Dato(cat.categoria(), cat.conteo()));
        }
        if (datos.isEmpty()) return "";

        String svg = GraficaReporte.svg("pastel", datos, 60, 60, "#3b7dd8", "#5a9be5", false, false);
        return "<div class=\"grafica\"><p class=\"grafica-titulo\">Distribución de categorías</p>" + svg + "</div>";
    }

    private String rotuloDimension(String dim) {
        return switch (dim) {
            case "sexo" -> "Sexo";
            case "rango_edad" -> "Rango de edad";
            case "institucion" -> "Institución";
            case "corte" -> "Periodo";
            case "fase" -> "Fase";
            default -> dim;
        };
    }

    private String fmt(Double v) {
        if (v == null) return "—";
        if (v == Math.floor(v) && !Double.isInfinite(v)) return String.valueOf(v.longValue());
        return String.format(Locale.US, "%.2f", v);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String estilos() {
        return """
            @page { size: letter; margin: 18mm 15mm 15mm 15mm; }
            * { margin: 0; padding: 0; box-sizing: border-box; }
            body { font-family: 'DejaVu Sans', sans-serif; font-size: 9pt; color: #1a2b3f; line-height: 1.5; }
            .encabezado { border-bottom: 2px solid #1a2b3f; padding-bottom: 8px; margin-bottom: 12px; }
            h1 { font-size: 16pt; font-weight: 600; color: #1a2b3f; }
            .fecha { font-size: 8pt; color: #5a6b78; margin-top: 2px; }
            .filtros { background: #f5f7fa; border-radius: 4px; padding: 8px 10px; margin-bottom: 14px; }
            .filtros h3 { font-size: 8pt; color: #5a6b78; text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 4px; }
            .chips { display: flex; flex-wrap: wrap; gap: 4px; }
            .chip { background: #e8ecf1; border-radius: 3px; padding: 2px 7px; font-size: 7.5pt; color: #374553; }
            .serie { margin-bottom: 18px; page-break-inside: avoid; }
            h2 { font-size: 12pt; font-weight: 600; color: #1a2b3f; border-bottom: 1px solid #d0d7df; padding-bottom: 3px; margin-bottom: 6px; }
            .unidad { font-weight: 400; color: #5a6b78; font-size: 10pt; }
            .meta { font-size: 7.5pt; color: #8a9baa; margin-bottom: 6px; }
            table { width: 100%; border-collapse: collapse; margin-bottom: 8px; font-size: 8pt; }
            th { background: #eef2f7; color: #374553; font-weight: 600; padding: 4px 6px; text-align: left; border-bottom: 1px solid #d0d7df; }
            td { padding: 3px 6px; border-bottom: 0.5px solid #e8ecf1; }
            .num { text-align: right; font-variant-numeric: tabular-nums; }
            .dim { font-weight: 500; color: #374553; }
            .rango-ok { color: #2a9d6f; }
            .rango-mal { color: #d85a30; }
            .grupo-label { font-size: 8pt; font-weight: 600; color: #374553; margin: 6px 0 2px; }
            .grafica { margin: 8px 0; text-align: center; }
            .grafica-titulo { font-size: 7.5pt; color: #5a6b78; margin-bottom: 3px; }
            .vacio { font-size: 8pt; color: #8a9baa; font-style: italic; }
            .pie { margin-top: 16px; border-top: 0.5px solid #d0d7df; padding-top: 6px; }
            .pie p { font-size: 7pt; color: #8a9baa; }
            """;
    }
}
