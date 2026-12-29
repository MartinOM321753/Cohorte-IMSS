package imss.gob.mx.cohorte.services.dexa;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser de archivos binarios del GE Lunar enCORE 2008.
 *
 * Los archivos .nts (columna), .ntf (fémur) y .ntb (cuerpo) contienen mediciones
 * como IEEE 754 doubles (little-endian) a offsets variables. El parser los encuentra
 * dinámicamente usando relaciones matemáticas conocidas:
 * <ul>
 *   <li>DMO = CMO / Area (para bloques óseos)</li>
 *   <li>Grasa + Magro = Tejido blando (para composición corporal)</li>
 * </ul>
 */
@Component
@Slf4j
public class EncoreFileParser {

    private static final double TOLERANCIA_DMO = 0.0001;
    private static final double TOLERANCIA_COMPOSICION = 1.0;

    private static final String[] REGIONES_COLUMNA = {
            "L4", "L3", "L2", "L1", "L1-L2", "L1-L3", "L1-L4", "L2-L3", "L2-L4", "L3-L4"
    };
    private static final String[] REGIONES_FEMUR = {
            "CUELLO", "WARDS", "TROCANTER", "DIAFISIS", "TOTAL_FEMUR"
    };

    public DatosExtraidosDexa parsear(byte[] datos, String nombreArchivo) {
        TipoScanDexa tipo = TipoScanDexa.desdeExtension(nombreArchivo);
        if (tipo == null) {
            throw new IllegalArgumentException("Extensión no reconocida: " + nombreArchivo);
        }

        DemograficosDexa demograficos = extraerDemograficos(datos);
        LocalDate fechaScan = extraerFechaScan(datos);

        DatosExtraidosDexa resultado = new DatosExtraidosDexa(nombreArchivo, tipo, demograficos, fechaScan);

        switch (tipo) {
            case COLUMNA -> parsearColumna(datos, resultado);
            case FEMUR -> parsearFemur(datos, resultado);
            case CUERPO -> parsearCuerpo(datos, resultado);
        }

        return resultado;
    }

    // ── Fecha del scan ────────────────────────────────────────────────────────

    private static final LocalDate OLE_EPOCH = LocalDate.of(1899, 12, 30);

    LocalDate extraerFechaScan(byte[] datos) {
        ByteBuffer buf = ByteBuffer.wrap(datos).order(ByteOrder.LITTLE_ENDIAN);
        int limite = Math.min(datos.length - 8, 1500);

        for (int i = 0; i <= limite; i++) {
            try {
                double val = buf.getDouble(i);
                if (val > 38_000 && val < 55_000) {
                    LocalDate fecha = OLE_EPOCH.plusDays((long) val);
                    if (fecha.getYear() >= 2005 && fecha.getYear() <= 2035) {
                        return fecha;
                    }
                }
            } catch (Exception e) {
                // fuera de límites
            }
        }
        log.warn("No se encontró fecha de scan en el archivo");
        return null;
    }

    // ── Demográficos ──────────────────────────────────────────────────────────

    DemograficosDexa extraerDemograficos(byte[] datos) {
        String texto = extraerTextoAscii(datos);

        String codigoPaciente = buscarPatron(texto, "(?:^|\\s)(\\d{4,6})(?:\\s|$)");
        String nombre = buscarNombre(texto);
        String sexo = buscarSexo(texto);
        String etnia = buscarEtnia(texto);
        String scanId = buscarPatron(texto, "([A-Za-z0-9]{10,15})");

        return new DemograficosDexa(codigoPaciente, nombre, sexo, etnia, scanId);
    }

    private String extraerTextoAscii(byte[] datos) {
        StringBuilder sb = new StringBuilder();
        StringBuilder palabra = new StringBuilder();
        for (byte b : datos) {
            int c = b & 0xFF;
            if (c >= 0x20 && c < 0x7F) {
                palabra.append((char) c);
            } else {
                if (palabra.length() >= 3) {
                    sb.append(palabra).append(' ');
                }
                palabra.setLength(0);
            }
        }
        if (palabra.length() >= 3) {
            sb.append(palabra);
        }
        return sb.toString();
    }

    private String buscarPatron(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        return m.find() ? m.group(1) : null;
    }

    private String buscarNombre(String texto) {
        // El enCORE almacena nombres como "APELLIDO, NOMBRE" o "APELLIDO NOMBRE"
        // precedidos o seguidos del código del paciente.
        // Busca secuencias de palabras en mayúsculas con coma (formato APELLIDO, NOMBRE).
        Matcher m = Pattern.compile("([A-Z]{2,}(?:\\s+[A-Z]{2,})*),\\s*([A-Z][a-zA-Z]+(?:\\s+[A-Z][a-zA-Z]*)*)").matcher(texto);
        if (m.find()) {
            return m.group(1).trim() + ", " + m.group(2).trim();
        }
        return null;
    }

    private String buscarSexo(String texto) {
        if (texto.contains("Female") || texto.contains("Mujer")) return "F";
        if (texto.contains("Male") || texto.contains("Hombre")) return "M";
        return null;
    }

    private String buscarEtnia(String texto) {
        if (texto.contains("Hispanic") || texto.contains("Hispano")) return "HISPANO";
        if (texto.contains("White") || texto.contains("Blanco")) return "BLANCO";
        if (texto.contains("Black") || texto.contains("Afroamericano")) return "AFROAMERICANO";
        if (texto.contains("Asian") || texto.contains("Asiatico")) return "ASIATICO";
        return null;
    }

    // ── Columna (.nts) ────────────────────────────────────────────────────────

    private void parsearColumna(byte[] datos, DatosExtraidosDexa resultado) {
        List<Integer> offsets = buscarTripletesDmo(datos, 1.0, 100.0, 0.1, 3.0);

        if (offsets.size() < 10) {
            log.warn("Columna {}: se esperaban 10 bloques DMO, se encontraron {}",
                    resultado.nombreArchivo(), offsets.size());
        }

        List<Integer> bloques = filtrarBloquesPorEspaciado(offsets, 340, 30);

        int limite = Math.min(bloques.size(), REGIONES_COLUMNA.length);
        for (int i = 0; i < limite; i++) {
            extraerBloqueOseo(datos, bloques.get(i), REGIONES_COLUMNA[i], resultado);
        }
    }

    // ── Fémur (.ntf) ─────────────────────────────────────────────────────────

    private void parsearFemur(byte[] datos, DatosExtraidosDexa resultado) {
        List<Integer> offsets = buscarTripletesDmo(datos, 0.5, 50.0, 0.1, 3.0);

        if (offsets.size() < 5) {
            log.warn("Fémur {}: se esperaban 5 bloques DMO, se encontraron {}",
                    resultado.nombreArchivo(), offsets.size());
        }

        List<Integer> bloques = filtrarBloquesPorEspaciado(offsets, 340, 40);

        int limite = Math.min(bloques.size(), REGIONES_FEMUR.length);
        for (int i = 0; i < limite; i++) {
            extraerBloqueOseo(datos, bloques.get(i), REGIONES_FEMUR[i], resultado);
        }
    }

    // ── Cuerpo (.ntb) ─────────────────────────────────────────────────────────

    private void parsearCuerpo(byte[] datos, DatosExtraidosDexa resultado) {
        buscarComposicionCorporal(datos, resultado);
        buscarDmoRegional(datos, resultado);
    }

    private void buscarComposicionCorporal(byte[] datos, DatosExtraidosDexa resultado) {
        ByteBuffer buf = ByteBuffer.wrap(datos).order(ByteOrder.LITTLE_ENDIAN);

        for (int offset = 0; offset <= datos.length - 72; offset++) {
            try {
                double tejido = buf.getDouble(offset);       // [0]
                double cmo = buf.getDouble(offset + 8);      // [1]
                buf.getDouble(offset + 16);                   // [2] desconocido
                buf.getDouble(offset + 24);                   // [3] desconocido
                double pctGrasa = buf.getDouble(offset + 32); // [4]
                buf.getDouble(offset + 40);                   // [5] %grasa región
                double grasa = buf.getDouble(offset + 48);    // [6]
                double magro = buf.getDouble(offset + 56);    // [7]
                double total = buf.getDouble(offset + 64);    // [8]

                if (tejido < 10000 || tejido > 200000) continue;
                if (cmo < 500 || cmo > 10000) continue;
                if (pctGrasa < 5 || pctGrasa > 80) continue;
                if (grasa < 2000 || grasa > 150000) continue;
                if (magro < 5000 || magro > 150000) continue;

                // Verificar: grasa + magro ≈ tejido
                if (Math.abs((grasa + magro) - tejido) > TOLERANCIA_COMPOSICION) continue;
                // Verificar: tejido + CMO ≈ total
                if (Math.abs((tejido + cmo) - total) > total * 0.01) continue;
                // Verificar: (grasa/tejido)*100 ≈ %grasa
                double pctCalculado = (grasa / tejido) * 100.0;
                if (Math.abs(pctCalculado - pctGrasa) > 0.1) continue;

                String grupo = "COMP_CORPORAL";
                resultado.agregarMedicion(grupo, "TEJIDO_BLANDO_G", tejido);
                resultado.agregarMedicion(grupo, "CMO_TOTAL_G", cmo);
                resultado.agregarMedicion(grupo, "PCT_GRASA_TOTAL", pctGrasa);
                resultado.agregarMedicion(grupo, "PCT_GRASA_REGION", buf.getDouble(offset + 40));
                resultado.agregarMedicion(grupo, "GRASA_G", grasa);
                resultado.agregarMedicion(grupo, "MAGRO_G", magro);
                resultado.agregarMedicion(grupo, "MASA_TOTAL_G", total);

                log.debug("Composición corporal encontrada en offset 0x{}", Integer.toHexString(offset));
                return;
            } catch (Exception e) {
                // offset inválido, seguir buscando
            }
        }
        log.warn("No se encontró bloque de composición corporal en {}", resultado.nombreArchivo());
    }

    private void buscarDmoRegional(byte[] datos, DatosExtraidosDexa resultado) {
        // Los bloques regionales tienen áreas grandes (>50 cm²) y están separados por ~1038 bytes
        List<Integer> offsets = buscarTripletesDmo(datos, 50.0, 2000.0, 0.1, 3.0);

        if (offsets.isEmpty()) {
            log.debug("No se encontraron bloques DMO regionales en {}", resultado.nombreArchivo());
            return;
        }

        // Filtrar por espaciado ~1038
        List<Integer> bloques = filtrarBloquesPorEspaciado(offsets, 1038, 50);

        String[] regionesCuerpo = {
                "BRAZOS", "PIERNAS", "TRONCO", "COSTILLAS", "COLUMNA_CUERPO",
                "PELVIS", "TOTAL_CUERPO"
        };

        // Tomar los que tengan DMO razonable para cuerpo completo (0.4 - 1.5)
        int idx = 0;
        ByteBuffer buf = ByteBuffer.wrap(datos).order(ByteOrder.LITTLE_ENDIAN);
        for (int off : bloques) {
            if (idx >= regionesCuerpo.length) break;
            double dmo = buf.getDouble(off + 16);
            if (dmo >= 0.3 && dmo <= 1.5) {
                String grupo = regionesCuerpo[idx];
                resultado.agregarMedicion(grupo, "AREA_CM2", buf.getDouble(off));
                resultado.agregarMedicion(grupo, "CMO_G", buf.getDouble(off + 8));
                resultado.agregarMedicion(grupo, "DMO_G_CM2", dmo);
                idx++;
            }
        }
    }

    // ── Utilidades compartidas ────────────────────────────────────────────────

    /**
     * Busca tripletes (Area, CMO, DMO) donde DMO = CMO / Area dentro de la tolerancia.
     * Recorre CADA byte (no solo alineados a 8) porque el enCORE tiene headers de longitud variable.
     */
    private List<Integer> buscarTripletesDmo(byte[] datos, double areaMin, double areaMax,
                                              double dmoMin, double dmoMax) {
        List<Integer> offsets = new ArrayList<>();
        ByteBuffer buf = ByteBuffer.wrap(datos).order(ByteOrder.LITTLE_ENDIAN);

        for (int i = 0; i <= datos.length - 24; i++) {
            try {
                double area = buf.getDouble(i);
                double cmo = buf.getDouble(i + 8);
                double dmo = buf.getDouble(i + 16);

                if (area < areaMin || area > areaMax) continue;
                if (dmo < dmoMin || dmo > dmoMax) continue;
                if (cmo <= 0) continue;

                double calculado = cmo / area;
                if (Math.abs(calculado - dmo) < TOLERANCIA_DMO) {
                    offsets.add(i);
                }
            } catch (Exception e) {
                // fuera de límites
            }
        }
        return offsets;
    }

    /**
     * De una lista de offsets candidatos, selecciona los que forman una secuencia
     * con espaciado cercano al esperado.
     */
    private List<Integer> filtrarBloquesPorEspaciado(List<Integer> offsets, int espaciadoEsperado, int margen) {
        if (offsets.isEmpty()) return List.of();

        // Intentar encontrar la cadena más larga con espaciado consistente
        List<Integer> mejorCadena = new ArrayList<>();

        for (int inicio = 0; inicio < offsets.size(); inicio++) {
            List<Integer> cadena = new ArrayList<>();
            cadena.add(offsets.get(inicio));

            int ultimo = offsets.get(inicio);
            for (int j = inicio + 1; j < offsets.size(); j++) {
                int distancia = offsets.get(j) - ultimo;
                if (distancia >= espaciadoEsperado - margen && distancia <= espaciadoEsperado + margen) {
                    cadena.add(offsets.get(j));
                    ultimo = offsets.get(j);
                }
            }

            if (cadena.size() > mejorCadena.size()) {
                mejorCadena = cadena;
            }
        }

        return mejorCadena;
    }

    /**
     * Extrae las mediciones de un bloque óseo (columna o fémur) a los offsets relativos conocidos.
     */
    private void extraerBloqueOseo(byte[] datos, int offset, String region, DatosExtraidosDexa resultado) {
        ByteBuffer buf = ByteBuffer.wrap(datos).order(ByteOrder.LITTLE_ENDIAN);

        try {
            double area = buf.getDouble(offset);          // +0x00
            double cmo = buf.getDouble(offset + 8);       // +0x08
            double dmo = buf.getDouble(offset + 16);      // +0x10

            resultado.agregarMedicion(region, "AREA_CM2", area);
            resultado.agregarMedicion(region, "CMO_G", cmo);
            resultado.agregarMedicion(region, "DMO_G_CM2", dmo);

            // T-Score y Z-Score a +0x68 y +0x70 relativos al inicio del bloque
            if (offset + 0x78 <= datos.length) {
                double tScore = buf.getDouble(offset + 0x68);
                double zScore = buf.getDouble(offset + 0x70);

                if (tScore > -10 && tScore < 10) {
                    resultado.agregarMedicion(region, "T_SCORE", tScore);
                }
                if (zScore > -10 && zScore < 10) {
                    resultado.agregarMedicion(region, "Z_SCORE", zScore);
                }
            }

            // %Adulto-Joven y %Ajustado a edad a +0x58 y +0x60
            if (offset + 0x68 <= datos.length) {
                double pctAJ = buf.getDouble(offset + 0x58);
                double pctAE = buf.getDouble(offset + 0x60);

                if (pctAJ > 0 && pctAJ < 200) {
                    resultado.agregarMedicion(region, "PCT_ADULTO_JOVEN", pctAJ);
                }
                if (pctAE > 0 && pctAE < 200) {
                    resultado.agregarMedicion(region, "PCT_AJUST_EDAD", pctAE);
                }
            }
        } catch (Exception e) {
            log.warn("Error extrayendo bloque {} en offset 0x{}: {}",
                    region, Integer.toHexString(offset), e.getMessage());
        }
    }
}
