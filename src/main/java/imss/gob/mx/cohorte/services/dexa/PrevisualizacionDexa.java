package imss.gob.mx.cohorte.services.dexa;

import java.util.List;
import java.util.Map;

public record PrevisualizacionDexa(
        int totalArchivos,
        int archivosReconocidos,
        int participantesIdentificados,
        int archivosConError,
        List<ArchivoPrevisualizado> archivos
) {
    public boolean puedeConfirmarse() {
        return participantesIdentificados > 0 && archivosConError == 0;
    }

    public record ArchivoPrevisualizado(
            String nombreArchivo,
            String tipoScan,
            String codigoPaciente,
            String nombrePaciente,
            String folioParticipante,
            Long idPaciente,
            int medicionesExtraidas,
            List<String> avisos,
            Map<String, Map<String, Double>> mediciones
    ) {}
}
