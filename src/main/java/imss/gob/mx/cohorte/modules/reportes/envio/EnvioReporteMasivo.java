package imss.gob.mx.cohorte.modules.reportes.envio;

import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.modules.usuarios.user.BeanUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "envio_reporte_masivo")
@Getter
@Setter
@NoArgsConstructor
public class EnvioReporteMasivo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_envio")
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 30)
    private EstadoEnvio estado = EstadoEnvio.PENDIENTE;

    @Column(name = "total_destinatarios", nullable = false)
    private int totalDestinatarios;

    @Column(name = "enviados", nullable = false)
    private int enviados;

    @Column(name = "fallidos", nullable = false)
    private int fallidos;

    @Column(name = "mensaje_personalizado", columnDefinition = "TEXT")
    private String mensajePersonalizado;

    @Column(name = "incluir_mensaje", nullable = false)
    private boolean incluirMensaje;

    @Column(name = "incluir_documentos", nullable = false)
    private boolean incluirDocumentos;

    @Column(name = "correos_cc", columnDefinition = "TEXT")
    private String correosCC;

    @Column(name = "correos_bcc", columnDefinition = "TEXT")
    private String correosBCC;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private BeanUser creadoPor;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_institucion", nullable = false)
    private Institucion institucion;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion;

    @Column(name = "fecha_finalizacion")
    private Instant fechaFinalizacion;

    @OneToMany(mappedBy = "envioMasivo", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EnvioReporteDestinatario> destinatarios = new ArrayList<>();

    @OneToMany(mappedBy = "envioMasivo", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EnvioReportePlantilla> plantillas = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (this.uuid == null) this.uuid = UUID.randomUUID().toString();
        if (this.fechaCreacion == null) this.fechaCreacion = Instant.now();
    }
}
