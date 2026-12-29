package imss.gob.mx.cohorte.modules.fase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface FaseRepository extends JpaRepository<Fase, Long> {

    Optional<Fase> findByUuid(String uuid);

    Optional<Fase> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    Optional<Fase> findFirstByActivaTrue();

    List<Fase> findAllByOrderByOrdenAsc();

    /**
     * Desactiva todas las fases en un solo UPDATE; se usa como paso previo a
     * marcar la nueva fase activa dentro de la misma transacción.
     */
    @Modifying
    @Query("update Fase f set f.activa = false where f.activa = true")
    int desactivarTodas();

    @Query("SELECT f FROM Fase f WHERE f.fechaInicio <= :fecha " +
           "AND (f.fechaFin IS NULL OR f.fechaFin >= :fecha) ORDER BY f.orden DESC")
    Optional<Fase> findByFechaEnRango(@Param("fecha") LocalDate fecha);

    @Query("SELECT f.id, " +
           "(SELECT COUNT(p) FROM Paciente p WHERE p.faseIngreso.id = f.id), " +
           "(SELECT COUNT(m) FROM Muestra m WHERE m.fase.id = f.id), " +
           "(SELECT COUNT(e) FROM EstudioMedico e WHERE e.fase.id = f.id), " +
           "(SELECT COUNT(r) FROM ResultadoExamen r WHERE r.fase.id = f.id), " +
           "(SELECT COUNT(pr) FROM Protocolo pr WHERE pr.fase.id = f.id) " +
           "FROM Fase f ORDER BY f.orden ASC")
    List<Object[]> conteosPorFase();
}
