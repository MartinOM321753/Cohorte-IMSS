package imss.gob.mx.cohorte.modules.reportes.envio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EnvioReporteDestinatarioRepository extends JpaRepository<EnvioReporteDestinatario, Long> {

    List<EnvioReporteDestinatario> findByEnvioMasivo_Id(Long idEnvio);
}
