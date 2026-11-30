package imss.gob.mx.cohorte.modules.reportes.envio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnvioReporteMasivoRepository extends JpaRepository<EnvioReporteMasivo, Long> {

    Optional<EnvioReporteMasivo> findByUuid(String uuid);

    List<EnvioReporteMasivo> findByInstitucion_IdOrderByFechaCreacionDesc(Long idInstitucion);
}
