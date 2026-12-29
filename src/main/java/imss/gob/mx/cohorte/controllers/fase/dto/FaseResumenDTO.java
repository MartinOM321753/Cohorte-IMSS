package imss.gob.mx.cohorte.controllers.fase.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Proyección ligera de fase: la pastilla / chip que se incrusta en los DTOs
 * de otras entidades (paciente, muestra, estudio, resultado, protocolo).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FaseResumenDTO {
    private Long id;
    private String codigo;
    private String nombre;
}
