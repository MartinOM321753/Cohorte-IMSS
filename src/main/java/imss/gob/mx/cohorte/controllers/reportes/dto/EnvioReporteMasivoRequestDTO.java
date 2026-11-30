package imss.gob.mx.cohorte.controllers.reportes.dto;

import java.util.List;

public record EnvioReporteMasivoRequestDTO(
        List<String> participanteUuids,
        List<Long> plantillaIds,
        List<String> documentoRefs,
        String mensajePersonalizado,
        boolean incluirMensaje,
        List<String> correosCC,
        List<String> correosBCC
) {}
