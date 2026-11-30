package imss.gob.mx.cohorte.controllers.reportes.dto;

import java.time.Instant;
import java.util.List;

public record EnvioReporteProgresoDTO(
        String uuid,
        String estado,
        int total,
        int enviados,
        int fallidos,
        Instant fechaCreacion,
        Instant fechaFinalizacion,
        List<DestinatarioDTO> destinatarios
) {
    public record DestinatarioDTO(
            String participanteUuid,
            String nombreParticipante,
            String email,
            String estado,
            String error,
            int adjuntosSolicitados,
            int adjuntosCantidad,
            String observaciones,
            Instant fechaEnvio
    ) {}
}
