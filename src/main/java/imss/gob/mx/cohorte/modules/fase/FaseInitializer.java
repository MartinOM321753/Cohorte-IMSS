package imss.gob.mx.cohorte.modules.fase;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
@RequiredArgsConstructor
@Slf4j
public class FaseInitializer implements CommandLineRunner {

    private static final String[][] CATALOGO_FASES = {
        // codigo, nombre, descripcion, orden, activa
        {"F1", "Fase 1", "Primera fase de reclutamiento del estudio", "1", "false"},
        {"F2", "Fase 2", "Segunda fase", "2", "false"},
        {"F3", "Fase 3", "Tercera fase", "3", "false"},
        {"F4", "Fase 4", "Fase en curso", "4", "true"},
    };

    private final FaseRepository repository;
    private final EntityManager em;

    @Override
    @Transactional
    public void run(String... args) {
        for (String[] fila : CATALOGO_FASES) {
            repository.findByCodigoIgnoreCase(fila[0]).orElseGet(() -> {
                Fase fase = new Fase();
                fase.setCodigo(fila[0]);
                fase.setNombre(fila[1]);
                fase.setDescripcion(fila[2]);
                fase.setOrden(Integer.parseInt(fila[3]));
                fase.setActiva(Boolean.parseBoolean(fila[4]));
                return repository.saveAndFlush(fase);
            });
        }

        repararFasesHuerfanas();
    }

    /**
     * Corrige filas que quedaron con id_fase = 0 o NULL (Hibernate ddl-auto
     * las creó antes de que existieran las fases). Pacientes → F1, resto → F4.
     * Al siguiente arranque Hibernate creará las FK sin error.
     */
    private void repararFasesHuerfanas() {
        Long idF1 = repository.findByCodigoIgnoreCase("F1").map(Fase::getId).orElse(null);
        Long idF4 = repository.findByCodigoIgnoreCase("F4").map(Fase::getId).orElse(null);
        if (idF1 == null || idF4 == null) return;

        int pacientes = em.createNativeQuery(
            "UPDATE paciente SET id_fase_ingreso = :id WHERE id_fase_ingreso IS NULL OR id_fase_ingreso = 0")
            .setParameter("id", idF1).executeUpdate();

        int muestras = em.createNativeQuery(
            "UPDATE muestra SET id_fase = :id WHERE id_fase IS NULL OR id_fase = 0")
            .setParameter("id", idF4).executeUpdate();

        int estudios = em.createNativeQuery(
            "UPDATE estudio_medico SET id_fase = :id WHERE id_fase IS NULL OR id_fase = 0")
            .setParameter("id", idF4).executeUpdate();

        int resultados = em.createNativeQuery(
            "UPDATE resultado_examen SET id_fase = :id WHERE id_fase IS NULL OR id_fase = 0")
            .setParameter("id", idF4).executeUpdate();

        int protocolos = em.createNativeQuery(
            "UPDATE protocolo SET id_fase = :id WHERE id_fase IS NULL OR id_fase = 0")
            .setParameter("id", idF4).executeUpdate();

        int citas = em.createNativeQuery(
            "UPDATE Cita SET id_fase = :id WHERE id_fase IS NULL OR id_fase = 0")
            .setParameter("id", idF4).executeUpdate();

        int total = pacientes + muestras + estudios + resultados + protocolos + citas;
        if (total > 0) {
            log.info("FaseInitializer: {} filas reparadas (pac={}, mue={}, est={}, res={}, pro={}, cit={}). "
                   + "Reiniciar para que Hibernate cree las FK.",
                     total, pacientes, muestras, estudios, resultados, protocolos, citas);
        }
    }
}
