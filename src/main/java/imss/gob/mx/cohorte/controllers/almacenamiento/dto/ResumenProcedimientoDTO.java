package imss.gob.mx.cohorte.controllers.almacenamiento.dto;

import imss.gob.mx.cohorte.controllers.fase.dto.FaseResumenDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumenProcedimientoDTO {
    private String uuidPaciente;
    private String folioPaciente;
    private String nombrePaciente;
    private Boolean pacienteActivo;
    private Long idToma;
    private String nombreTipo;
    private Long idProtocolo;
    private int tubos;
    private int alicuotas;
    private int almacenadas;
    private int pendientes;
    /**
     * Fase a la que pertenece el procedimiento. Todas las muestras de una misma
     * toma se recolectan a la vez, así que comparten fase; ante una divergencia
     * administrativa quedaria la mayor por {@code MAX(idFase)}.
     */
    private FaseResumenDTO fase;
}
