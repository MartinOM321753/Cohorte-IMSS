package imss.gob.mx.cohorte.modules.fase;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Catálogo de fases del estudio Cohorte (F1, F2, F3, F4, ...).
 * Sólo una fase puede estar marcada como activa a la vez: la fase activa es el
 * valor por omisión que se asigna a los registros nuevos (participantes,
 * muestras, estudios, resultados, protocolos) y es la unidad de corte para
 * tableros e informes.
 */
@Entity
@Table(name = "fase",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_fase_codigo", columnNames = {"codigo"}),
        @UniqueConstraint(name = "uk_fase_uuid", columnNames = {"uuid"})
    }
)
@Getter @Setter
@NoArgsConstructor
public class Fase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_fase")
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    /** Código corto de la fase, p. ej. "F1", "F4". */
    @Column(name = "codigo", nullable = false, length = 10)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 500)
    private String descripcion;

    /** Orden de presentación en UI (1..N); no implica jerarquía. */
    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDate fechaFin;

    /**
     * Sólo una fila puede tener activa = true: lo sostiene un índice único
     * parcial creado en la migración (en MySQL mediante columna generada).
     */
    @Column(name = "activa", nullable = false)
    private Boolean activa = false;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;

    @PrePersist
    public void prePersist() {
        if (this.uuid == null || this.uuid.isBlank()) {
            this.uuid = UUID.randomUUID().toString();
        }
        this.fechaRegistro = LocalDateTime.now();
        this.fechaActualizacion = LocalDateTime.now();
        if (this.activa == null) this.activa = false;
    }

    @PreUpdate
    public void preUpdate() {
        this.fechaActualizacion = LocalDateTime.now();
    }
}
