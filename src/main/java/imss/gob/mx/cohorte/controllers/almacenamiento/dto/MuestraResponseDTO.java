package imss.gob.mx.cohorte.controllers.almacenamiento.dto;

import imss.gob.mx.cohorte.controllers.DTO.PacienteResumenDTO;
import imss.gob.mx.cohorte.controllers.DTO.UsuarioResumenDTO;
import imss.gob.mx.cohorte.controllers.fase.dto.FaseResumenDTO;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.EstadoMuestra;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MuestraResponseDTO {
    private Long id;
    private String etiqueta;
    private Double valor;
    private String unidad;
    private LocalDateTime fechaRecoleccion;
    private String observaciones;
    private PacienteResumenDTO paciente;
    private UsuarioResumenDTO usuarioRecolecta;
    private UbicacionMuestraDTO ubicacion;

    // Stream C — TipoMuestra
    private TipoMuestraResumenDTO tipoMuestra;
    private TuboMuestraResumenDTO tuboMuestra;
    /** ID de la muestra padre si es alícuota, null si es primaria. */
    private Long idMuestraPadre;
    private Integer numeroAlicuota;
    private Integer totalAlicuotas;

    // Lote de procesamiento (conjunto de alícuotas de un tipo resultante, 1…N,
    // posiblemente de varios tubos). Null en muestras del flujo anterior.
    private Long idLote;
    private Integer numeroLote;
    private String tipoResultanteLote;
    private Integer numeroEnLote;

    private Long idToma;
    // Protocolo y tubo del flujo nuevo (para agrupar la vista en cards por
    // participante × toma y mostrar T{orden}). Null en lo heredado.
    private Long idProtocolo;
    private String nombreProtocolo;
    private Integer ordenTubo;
    private String accionTubo;
    /**
     * Número de alícuotas generadas automáticamente al crear esta muestra primaria.
     * Solo se popula en la respuesta de creación; null en lecturas normales.
     */
    private Integer alicuotasGeneradas;
    /** Estado actual en el biobanco (SIN_POSICION, EN_BIOBANCO, PRESTADA, BAJA). */
    private EstadoMuestra estadoMuestra;

    /** ID de la institución propietaria original (inmutable). */
    private Long idInstitucion;
    private String nombreInstitucion;
    /** ID de la institución que actualmente tiene la muestra. */
    private Long idInstitucionActual;
    private String nombreInstitucionActual;

    /** Fase de la muestra (pastilla con código y nombre). */
    private FaseResumenDTO fase;

    // ── Contabilidad de volumen ──────────────────────────────────────────────

    /** Volumen reservado para alícuotas creadas y aún sin ubicar (solo padres). */
    private Double valorComprometido;
    /** {@code valor − valorComprometido}: lo que la muestra puede comprometer todavía. */
    private Double valorDisponible;
    /** Cuántas alícuotas de esta padre están creadas pero sin ubicar. */
    private Integer alicuotasPendientes;
    /** Solo alícuotas: si ya ocupó posición y descontó de su padre. */
    private Boolean materializada;
    private LocalDateTime fechaMaterializacion;
    /**
     * Sin volumen por consumo normal. Distinto de {@code estadoMuestra = BAJA},
     * que es una decisión (contaminación, pérdida, retiro de consentimiento).
     */
    private Boolean agotada;
    private LocalDateTime fechaAgotamiento;
    /**
     * Tiene volumen pero todo prometido a alícuotas sin ubicar: no admite
     * estudios ni lotes nuevos aunque {@code valor} sea mayor que cero.
     */
    private Boolean sinDisponible;
}
