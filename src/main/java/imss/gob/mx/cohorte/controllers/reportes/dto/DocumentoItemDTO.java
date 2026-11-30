package imss.gob.mx.cohorte.controllers.reportes.dto;

public record DocumentoItemDTO(
        String ref,
        String nombre,
        String mimeType,
        long tamanioBytes,
        String origen
) {}
