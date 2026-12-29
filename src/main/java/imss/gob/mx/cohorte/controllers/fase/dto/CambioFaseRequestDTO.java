package imss.gob.mx.cohorte.controllers.fase.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Cambio manual de fase (override administrativo) sobre un participante,
 * muestra, estudio, resultado o protocolo. El cambio queda registrado por el
 * aspect de auditoría del paquete {@code application} — por eso los métodos
 * de override se llaman {@code cambiarFase*}, un nombre que el aspect reconoce
 * como ACTUALIZAR.
 */
@Data
public class CambioFaseRequestDTO {

    @NotNull(message = "La fase destino es obligatoria")
    private Long idFase;

    /** Motivo del cambio (se registra como observación en la bitácora). */
    @Size(max = 300, message = "El motivo no puede exceder 300 caracteres")
    private String motivo;
}
