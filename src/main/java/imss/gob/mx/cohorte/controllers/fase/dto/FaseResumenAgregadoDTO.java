package imss.gob.mx.cohorte.controllers.fase.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FaseResumenAgregadoDTO {
    private FaseResumenDTO fase;
    private long participantesIngresados;
    private long muestras;
    private long estudios;
    private long resultados;
    private long protocolos;
}
