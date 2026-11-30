package imss.gob.mx.cohorte.modules.reportes.envio;

import imss.gob.mx.cohorte.modules.reportes.PlantillaReporte;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "envio_reporte_plantilla")
@Getter
@Setter
@NoArgsConstructor
public class EnvioReportePlantilla {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_envio_plantilla")
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_envio", nullable = false)
    private EnvioReporteMasivo envioMasivo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_plantilla", nullable = false)
    private PlantillaReporte plantilla;
}
