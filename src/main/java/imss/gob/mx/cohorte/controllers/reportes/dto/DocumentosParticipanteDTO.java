package imss.gob.mx.cohorte.controllers.reportes.dto;

import java.util.List;

public record DocumentosParticipanteDTO(
        String participanteUuid,
        String participanteNombre,
        String participanteFolio,
        List<DocumentoItemDTO> documentos
) {}
