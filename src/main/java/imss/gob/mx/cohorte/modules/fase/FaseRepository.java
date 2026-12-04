package imss.gob.mx.cohorte.modules.fase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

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
}
