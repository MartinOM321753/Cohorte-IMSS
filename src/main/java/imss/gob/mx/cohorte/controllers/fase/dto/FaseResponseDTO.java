package imss.gob.mx.cohorte.controllers.fase.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Representación completa de una fase (vista de catálogo). */
@Data
public class FaseResponseDTO {
    private Long id;
    private String uuid;
    private String codigo;
    private String nombre;
    private String descripcion;
    private Integer orden;
    private Boolean activa;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private LocalDateTime fechaRegistro;
    private LocalDateTime fechaActualizacion;
}
