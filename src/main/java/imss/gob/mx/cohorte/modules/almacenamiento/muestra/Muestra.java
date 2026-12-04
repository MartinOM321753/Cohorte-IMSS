package imss.gob.mx.cohorte.modules.almacenamiento.muestra;

import com.fasterxml.jackson.annotation.JsonIgnore;
import imss.gob.mx.cohorte.modules.almacenamiento.caja.PosicionCaja;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.tipo.TipoMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.tipo.TuboMuestra;
import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.usuarios.user.BeanUser;
import jakarta.persistence.*;
import lombok.*;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// ─── NOTE ──────────────────────────────────────────────────────────────────────
// institucion       = propietaria original (quién la registró, inmutable)
// institucionActual = tenedor actual       (cambia en cada préstamo/devolución)
// estadoMuestra     = estado físico desde la perspectiva de institucionActual
//
// Semántica asimétrica de `institucionActual` en el ciclo de préstamo:
//   • iniciarPrestamo   → institucionActual se ADELANTA al destino inmediatamente
//                         (se anticipa la transferencia; estado = PRESTADA).
//   • confirmarRecepcion → institucionActual NO cambia (ya está en destino);
//                         el estado transiciona a EN_BIOBANCO/SIN_POSICION.
//   • iniciarDevolucion  → institucionActual NO cambia (queda en el tenedor
//                         actual = destino); estado = PRESTADA.
//   • confirmarDevolucion → institucionActual RETROCEDE al origen (o al atajo
//                         elegido en la cadena de custodia); estado = SIN_POSICION.
// La asimetría es intencional: al iniciar un préstamo el origen ya "soltó" la
// muestra, mientras que al iniciar una devolución el destino aún la tiene
// físicamente. Esto acopla la vista "biobanco actual" (`findAllByInstitucionActual_Id`)
// con la posesión real en cada momento y evita que la muestra aparezca duplicada
// en ambos biobancos durante el tránsito.
// ───────────────────────────────────────────────────────────────────────────────


@Entity
@Table(name = "Muestra",
        uniqueConstraints = @UniqueConstraint(name = "uk_muestra_etiqueta_institucion", columnNames = {"etiqueta", "id_institucion"}),
        // El listado pagina por llave sobre (fecha_registro, id_muestra). Sin este
        // indice, cada pagina obliga a ordenar la tabla entera para devolver veinte
        // filas, que es justo lo que la paginacion venia a evitar.
        indexes = @Index(name = "idx_muestra_orden_listado", columnList = "fecha_registro, id_muestra"))
@Getter
@Setter
@NoArgsConstructor
public class Muestra {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_muestra")
    private Long Id;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "etiqueta", nullable = false, length = 100)
    private String etiqueta;

    @Column(name = "valor")
    private Double valor;

    @Column(name = "unidad", length = 50)
    private String unidad;

    @Column(name = "fecha_recoleccion")
    private LocalDateTime fechaRecoleccion;

    @Column(name = "observaciones", length = 200)
    private String observaciones;

    @Column(name = "fecha_registro", nullable = false)
    private Timestamp fechaRegistro;

    @Column(name = "fecha_actualizacion")
    private Timestamp fechaActualizacion;

    @OneToOne
    @JoinColumn(name = "id_posicion_caja", unique = true)
    @JsonIgnore
    private PosicionCaja posicionCaja;

    @ManyToOne
    @JoinColumn(name = "id_paciente", nullable = false)
    @JsonIgnore
    private Paciente paciente;

    @ManyToOne
    @JoinColumn(name = "id_usuario_recolecta", nullable = false)
    @JsonIgnore
    private BeanUser usuarioRecolecta;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_institucion", nullable = false)
    @JsonIgnore
    private Institucion institucion;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_institucion_actual", nullable = false)
    @JsonIgnore
    private Institucion institucionActual;

    /** Estado físico de la muestra desde la perspectiva de {@code institucionActual}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_muestra", nullable = false, length = 20)
    private EstadoMuestra estadoMuestra = EstadoMuestra.SIN_POSICION;

    /**
     * Fase a la que pertenece la muestra. Se sella al crearla con la fase activa
     * de ese momento; en la carga histórica se fija a la fase indicada por el
     * importador. NOT NULL tras la migración 2026-12-04 (resto → F4).
     */
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "id_fase", nullable = false)
    @JsonIgnore
    private Fase fase;

    // ── Campos Stream C — TipoMuestra (todos nullable para compat con registros previos) ──

    @ManyToOne
    @JoinColumn(name = "id_tipo_muestra")
    @JsonIgnore
    private TipoMuestra tipoMuestra;

    @ManyToOne
    @JoinColumn(name = "id_tubo_muestra")
    @JsonIgnore
    private TuboMuestra tuboMuestra;

    /**
     * Muestra padre: null = muestra primaria / tubo directo;
     * not null = alícuota derivada de muestraPadre.
     */
    @ManyToOne
    @JsonIgnore
    @JoinColumn(name = "id_muestra_padre")
    private Muestra muestraPadre;

    /** Número de esta alícuota dentro del tubo (1-based). Null si es muestra primaria. */
    @Column(name = "numero_alicuota")
    private Integer numeroAlicuota;

    // ── Procesamiento por protocolo (Fase Lotes; todos nullable para compat) ───

    /**
     * Lote al que pertenece esta alícuota: el conjunto por tipo resultante,
     * numerado 1…N, que puede agrupar alícuotas de varios tubos primarios.
     * Null en muestras primarias y en alícuotas del flujo anterior (por padre).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JsonIgnore
    @JoinColumn(name = "id_lote")
    private imss.gob.mx.cohorte.modules.almacenamiento.lote.Lote lote;

    /**
     * Número de esta alícuota dentro de su {@link #lote} (1…N continuo entre los
     * tubos que lo alimentan). Distinto de {@link #numeroAlicuota}, que es el
     * hueco dentro del tubo. Null si la alícuota no pertenece a un lote.
     */
    @Column(name = "numero_en_lote")
    private Integer numeroEnLote;

    /**
     * Toma de la que proviene esta muestra: el registro inmutable de recolección
     * (participante + tipo + fecha + institución origen). Null en registros
     * anteriores al rediseño; NOT NULL en flujo de protocolo.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JsonIgnore
    @JoinColumn(name = "id_toma")
    private imss.gob.mx.cohorte.modules.almacenamiento.toma.Toma toma;

    /**
     * Configuración del tubo primario del protocolo que originó esta muestra.
     * En una padre indica qué tubo del protocolo es; en una alícuota, de qué tubo
     * salió. Null en el flujo anterior (basado en TuboMuestra).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JsonIgnore
    @JoinColumn(name = "id_tubo_protocolo")
    private imss.gob.mx.cohorte.modules.almacenamiento.protocolo.TuboProtocolo tuboProtocolo;

    /** Total de alícuotas del tubo al que pertenece. Null si es muestra primaria. */
    @Column(name = "total_alicuotas")
    private Integer totalAlicuotas;

    @Column(name = "numero_lote")
    private Integer numeroLote;

    /** Alícuotas derivadas de este tubo/muestra primaria. */
    @OneToMany(mappedBy = "muestraPadre", fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Muestra> alicuotas = new ArrayList<>();

    // ─── Contabilidad de volumen ──────────────────────────────────────────────
    //
    // Tres cantidades, no una:
    //
    //   valor             = líquido que queda físicamente en este tubo
    //   valorComprometido = suma de las alícuotas creadas pero aún SIN ubicar
    //   disponible        = valor − valorComprometido   (ver getValorDisponible)
    //
    // Invariante: `disponible` NO cambia al materializar una alícuota —el valor
    // baja y el comprometido baja en la misma cantidad—, así que no existe
    // ningún instante en el que el mismo mililitro se cuente dos veces.
    //
    // Todo lo que consume muestra (estudios, lotes nuevos) valida contra
    // `disponible`, nunca contra `valor`: sin eso, un estudio se comería el
    // volumen ya prometido a una alícuota que todavía no se ha ubicado.
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Volumen reservado para alícuotas creadas que aún no se han ubicado.
     * Solo tiene sentido en una muestra padre; en una alícuota siempre es 0.
     */
    @Column(name = "valor_comprometido")
    private Double valorComprometido = 0.0;

    /**
     * Momento en que esta alícuota ocupó posición física por primera vez, en
     * cualquier institución. Null = todavía es una promesa contra la padre.
     *
     * <p>Es un evento, no un estado: liberar la posición, prestarla o darla de
     * baja no lo borran, porque no se puede despipetear. Esta marca es lo que
     * garantiza que el descuento a la padre ocurra exactamente una vez aunque
     * la posición se asigne por cualquiera de los cuatro caminos que existen
     * (endpoint de posición, edición, recepción de traslado, cancelación).</p>
     */
    @Column(name = "fecha_materializacion")
    private Timestamp fechaMaterializacion;

    /**
     * Cuánto se le descontó realmente a la muestra padre al materializar esta
     * alícuota. Normalmente igual a {@code valor}; menor solo si la padre no
     * alcanzaba a cubrirlo por datos heredados sin contabilidad.
     */
    @Column(name = "cantidad_descontada_padre")
    private Double cantidadDescontadaPadre;

    /**
     * Momento en que la muestra se quedó sin volumen por consumo normal
     * (alícuotas o estudios). Null = todavía tiene líquido.
     *
     * <p>No es lo mismo que {@link EstadoMuestra#BAJA}: la baja es una decisión
     * —contaminación, pérdida, retiro de consentimiento— y el agotamiento es un
     * hecho consumado. Mezclarlos haría imposible responder cuántas muestras se
     * echaron a perder, porque quedarían sepultadas entre decenas de miles de
     * agotamientos normales.</p>
     */
    @Column(name = "fecha_agotamiento")
    private Timestamp fechaAgotamiento;

    /** Volumen que esta muestra puede comprometer: lo que tiene menos lo ya prometido. */
    @Transient
    @JsonIgnore
    public Double getValorDisponible() {
        double v = valor != null ? valor : 0.0;
        double c = valorComprometido != null ? valorComprometido : 0.0;
        return v - c;
    }

    /** Si el tubo ya se vació por consumo normal. */
    @Transient
    @JsonIgnore
    public boolean isAgotada() {
        return fechaAgotamiento != null;
    }

    /** Si esta alícuota ya ocupó posición y por tanto ya descontó de su padre. */
    @Transient
    @JsonIgnore
    public boolean isMaterializada() {
        return fechaMaterializacion != null;
    }
}

