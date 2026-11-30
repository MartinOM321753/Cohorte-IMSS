package imss.gob.mx.cohorte.controllers.reportes.dto;

import java.util.List;

public record DocumentosDisponiblesRequestDTO(
        List<String> participanteUuids
) {}
