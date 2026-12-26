package imss.gob.mx.cohorte.services.dexa;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Resultado de parsear un archivo binario DEXA enCORE.
 * Las mediciones se agrupan por código de grupo (p. ej. "L1", "L1-L4", "CUELLO", "COMP_CORPORAL").
 */
public record DatosExtraidosDexa(
        String nombreArchivo,
        TipoScanDexa tipoScan,
        DemograficosDexa demograficos,
        LocalDate fechaScan,
        Map<String, Map<String, Double>> mediciones
) {
    public DatosExtraidosDexa(String nombreArchivo, TipoScanDexa tipoScan,
                              DemograficosDexa demograficos, LocalDate fechaScan) {
        this(nombreArchivo, tipoScan, demograficos, fechaScan, new LinkedHashMap<>());
    }

    public void agregarMedicion(String grupo, String parametro, Double valor) {
        mediciones.computeIfAbsent(grupo, k -> new LinkedHashMap<>()).put(parametro, valor);
    }
}
