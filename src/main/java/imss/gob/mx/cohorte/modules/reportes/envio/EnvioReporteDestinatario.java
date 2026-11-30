package imss.gob.mx.cohorte.modules.reportes.envio;

import imss.gob.mx.cohorte.modules.paciente.Paciente;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "envio_reporte_destinatario")
@Getter
@Setter
@NoArgsConstructor
public class EnvioReporteDestinatario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_destinatario")
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_envio", nullable = false)
    private EnvioReporteMasivo envioMasivo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_paciente", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoDestinatario estado = EstadoDestinatario.PENDIENTE;

    @Column(name = "error", length = 500)
    private String error;

    @Column(name = "adjuntos_solicitados")
    private int adjuntosSolicitados;

    @Column(name = "adjuntos_cantidad")
    private int adjuntosCantidad;

    @Column(name = "observaciones", columnDefinition = "TEXT")
    private String observaciones;

    @Column(name = "fecha_envio")
    private Instant fechaEnvio;
}
