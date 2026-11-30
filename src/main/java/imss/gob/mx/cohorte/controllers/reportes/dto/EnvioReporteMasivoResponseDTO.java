package imss.gob.mx.cohorte.controllers.reportes.dto;

import java.time.Instant;

public record EnvioReporteMasivoResponseDTO(
        Long id,
        String uuid,
        String estado,
        int totalDestinatarios,
        int enviados,
        int fallidos,
        boolean incluirMensaje,
        boolean incluirDocumentos,
        Instant fechaCreacion,
        Instant fechaFinalizacion
) {}
