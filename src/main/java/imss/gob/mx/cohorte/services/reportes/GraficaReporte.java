package imss.gob.mx.cohorte.services.reportes;

import java.util.List;
import java.util.Locale;

/**
 * Genera SVG para gráficas embebidas en reportes.
 *
 * <p>Cada gráfica recibe una lista de pares nombre–valor y produce un SVG inline
 * que Chromium (Playwright) renderiza nativamente en el PDF. Con openhtmltopdf
 * el elemento se omite porque ese motor no renderiza SVG.</p>
 */
public final class GraficaReporte {

    private GraficaReporte() {}

    public record Dato(String nombre, double valor) {}

    public static String svg(String tipo, List<Dato> datos, double anchoMm, double altoMm,
                             String color1, String color2,
                             boolean leyenda, boolean ejes) {
        if (datos == null || datos.isEmpty()) return "";

        return switch (tipo) {
            case "barras"  -> barras(datos, anchoMm, altoMm, color1, color2, ejes);
            case "lineas"  -> lineas(datos, anchoMm, altoMm, color1, ejes);
            case "pastel"  -> pastel(datos, anchoMm, altoMm, color1, color2);
            case "radar"   -> radar(datos, anchoMm, altoMm, color1);
            default        -> barras(datos, anchoMm, altoMm, color1, color2, ejes);
        };
    }

    private static String barras(List<Dato> datos, double w, double h,
                                  String c1, String c2, boolean ejes) {
        double max = datos.stream().mapToDouble(Dato::valor).max().orElse(1);
        double margenIzq = ejes ? 12 : 2;
        double margenInf = ejes ? 8 : 2;
        double areaW = w - margenIzq - 2;
        double areaH = h - 4 - margenInf;
        double barW = areaW / datos.size() * 0.7;
        double gap = areaW / datos.size() * 0.3;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%smm\" height=\"%smm\" viewBox=\"0 0 %s %s\">",
                w, h, w, h));

        if (ejes) {
            sb.append(String.format(Locale.US,
                    "<line x1=\"%s\" y1=\"2\" x2=\"%s\" y2=\"%s\" stroke=\"#ccc\" stroke-width=\"0.15\"/>",
                    margenIzq, margenIzq, 2 + areaH));
            sb.append(String.format(Locale.US,
                    "<line x1=\"%s\" y1=\"%s\" x2=\"%s\" y2=\"%s\" stroke=\"#ccc\" stroke-width=\"0.15\"/>",
                    margenIzq, 2 + areaH, margenIzq + areaW, 2 + areaH));
        }

        for (int i = 0; i < datos.size(); i++) {
            Dato d = datos.get(i);
            double barH = (d.valor / max) * areaH;
            double x = margenIzq + i * (barW + gap) + gap / 2;
            double y = 2 + areaH - barH;
            String color = i % 2 == 0 ? c1 : c2;
            sb.append(String.format(Locale.US,
                    "<rect x=\"%s\" y=\"%s\" width=\"%s\" height=\"%s\" fill=\"%s\" rx=\"0.5\" opacity=\"0.85\"/>",
                    x, y, barW, barH, color));
            if (ejes) {
                sb.append(String.format(Locale.US,
                        "<text x=\"%s\" y=\"%s\" text-anchor=\"middle\" font-size=\"2\" fill=\"#666\">%s</text>",
                        x + barW / 2, 2 + areaH + 3.5, Html.escapar(d.nombre)));
            }
        }

        sb.append("</svg>");
        return sb.toString();
    }

    private static String lineas(List<Dato> datos, double w, double h,
                                  String color, boolean ejes) {
        double max = datos.stream().mapToDouble(Dato::valor).max().orElse(1);
        double margenIzq = ejes ? 12 : 2;
        double margenInf = ejes ? 8 : 2;
        double areaW = w - margenIzq - 2;
        double areaH = h - 4 - margenInf;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%smm\" height=\"%smm\" viewBox=\"0 0 %s %s\">",
                w, h, w, h));

        StringBuilder path = new StringBuilder();
        for (int i = 0; i < datos.size(); i++) {
            double x = margenIzq + (datos.size() == 1 ? areaW / 2 : (double) i / (datos.size() - 1) * areaW);
            double y = 2 + areaH - (datos.get(i).valor / max) * areaH;
            path.append(i == 0 ? "M" : "L").append(String.format(Locale.US, "%s,%s ", x, y));
            sb.append(String.format(Locale.US,
                    "<circle cx=\"%s\" cy=\"%s\" r=\"0.8\" fill=\"%s\"/>", x, y, color));
            if (ejes) {
                sb.append(String.format(Locale.US,
                        "<text x=\"%s\" y=\"%s\" text-anchor=\"middle\" font-size=\"2\" fill=\"#666\">%s</text>",
                        x, 2 + areaH + 3.5, Html.escapar(datos.get(i).nombre)));
            }
        }
        sb.append(String.format(Locale.US,
                "<path d=\"%s\" fill=\"none\" stroke=\"%s\" stroke-width=\"0.4\" stroke-linejoin=\"round\"/>",
                path, color));

        sb.append("</svg>");
        return sb.toString();
    }

    private static String pastel(List<Dato> datos, double w, double h,
                                  String c1, String c2) {
        double total = datos.stream().mapToDouble(Dato::valor).sum();
        if (total <= 0) return "";

        double cx = w / 2, cy = h / 2;
        double r = Math.min(w, h) / 2 * 0.85;
        String[] colores = {c1, c2, "#EF9F27", "#7F77DD", "#D85A30", "#97C459", "#ED93B1", "#85B7EB"};

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%smm\" height=\"%smm\" viewBox=\"0 0 %s %s\">",
                w, h, w, h));

        double acumulado = 0;
        for (int i = 0; i < datos.size(); i++) {
            double startAngle = (acumulado / total) * 2 * Math.PI - Math.PI / 2;
            acumulado += datos.get(i).valor;
            double endAngle = (acumulado / total) * 2 * Math.PI - Math.PI / 2;
            double x1 = cx + r * Math.cos(startAngle);
            double y1 = cy + r * Math.sin(startAngle);
            double x2 = cx + r * Math.cos(endAngle);
            double y2 = cy + r * Math.sin(endAngle);
            int largeArc = datos.get(i).valor / total > 0.5 ? 1 : 0;

            sb.append(String.format(Locale.US,
                    "<path d=\"M%s,%s L%s,%s A%s,%s 0 %d,1 %s,%s Z\" fill=\"%s\" opacity=\"0.85\"/>",
                    cx, cy, x1, y1, r, r, largeArc, x2, y2, colores[i % colores.length]));
        }

        sb.append("</svg>");
        return sb.toString();
    }

    private static String radar(List<Dato> datos, double w, double h, String color) {
        double max = datos.stream().mapToDouble(Dato::valor).max().orElse(1);
        double cx = w / 2, cy = h / 2;
        double r = Math.min(w, h) / 2 * 0.8;
        int n = datos.size();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%smm\" height=\"%smm\" viewBox=\"0 0 %s %s\">",
                w, h, w, h));

        // Rejilla
        for (int ring = 1; ring <= 3; ring++) {
            double rr = r * ring / 3;
            StringBuilder poly = new StringBuilder();
            for (int i = 0; i < n; i++) {
                double angle = (2 * Math.PI * i / n) - Math.PI / 2;
                poly.append(String.format(Locale.US, "%s,%s ",
                        cx + rr * Math.cos(angle), cy + rr * Math.sin(angle)));
            }
            sb.append(String.format(Locale.US,
                    "<polygon points=\"%s\" fill=\"none\" stroke=\"#ddd\" stroke-width=\"0.1\"/>",
                    poly.toString().trim()));
        }

        // Datos
        StringBuilder poly = new StringBuilder();
        for (int i = 0; i < n; i++) {
            double angle = (2 * Math.PI * i / n) - Math.PI / 2;
            double val = datos.get(i).valor / max;
            poly.append(String.format(Locale.US, "%s,%s ",
                    cx + r * val * Math.cos(angle), cy + r * val * Math.sin(angle)));
        }
        sb.append(String.format(Locale.US,
                "<polygon points=\"%s\" fill=\"%s\" fill-opacity=\"0.25\" stroke=\"%s\" stroke-width=\"0.3\"/>",
                poly.toString().trim(), color, color));

        // Etiquetas
        for (int i = 0; i < n; i++) {
            double angle = (2 * Math.PI * i / n) - Math.PI / 2;
            double lx = cx + (r + 3) * Math.cos(angle);
            double ly = cy + (r + 3) * Math.sin(angle);
            sb.append(String.format(Locale.US,
                    "<text x=\"%s\" y=\"%s\" text-anchor=\"middle\" dominant-baseline=\"central\" font-size=\"2\" fill=\"#666\">%s</text>",
                    lx, ly, Html.escapar(datos.get(i).nombre)));
        }

        sb.append("</svg>");
        return sb.toString();
    }
}
