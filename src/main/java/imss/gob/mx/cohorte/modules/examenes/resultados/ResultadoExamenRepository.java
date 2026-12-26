package imss.gob.mx.cohorte.modules.examenes.resultados;

import imss.gob.mx.cohorte.modules.analisis.CrudoNumProy;
import imss.gob.mx.cohorte.modules.analisis.NumericoProy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ResultadoExamenRepository extends JpaRepository<ResultadoExamen, Long> {

    /** Proyección numérica de un examen para el motor de análisis. */
    @Query("SELECT new imss.gob.mx.cohorte.modules.analisis.NumericoProy("
         + "r.valorObtenido, p.sexo, p.fechaNacimiento, r.fechaResultado, r.institucion.id) "
         + "FROM ResultadoExamen r JOIN r.paciente pac JOIN pac.persona p "
         + "WHERE r.examen.Id = :examenId AND r.institucion.id IN :instituciones "
         + "AND (:desde IS NULL OR r.fechaResultado >= :desde) "
         + "AND (:hasta IS NULL OR r.fechaResultado <= :hasta) "
         + "AND (:idsFase IS NULL OR r.fase.id IN :idsFase)")
    List<NumericoProy> proyeccionPorExamen(
            @Param("examenId")      Long examenId,
            @Param("instituciones") Collection<Long> instituciones,
            @Param("desde")         LocalDateTime desde,
            @Param("hasta")         LocalDateTime hasta,
            @Param("idsFase")       Collection<Long> idsFase);

    /** Filas crudas (con folio) de un examen, para la exportación a nivel participante. */
    @Query("SELECT new imss.gob.mx.cohorte.modules.analisis.CrudoNumProy("
         + "pac.folio, r.institucion.id, p.sexo, p.fechaNacimiento, r.fechaResultado, r.valorObtenido) "
         + "FROM ResultadoExamen r JOIN r.paciente pac JOIN pac.persona p "
         + "WHERE r.examen.Id = :examenId AND r.institucion.id IN :instituciones "
         + "AND (:desde IS NULL OR r.fechaResultado >= :desde) "
         + "AND (:hasta IS NULL OR r.fechaResultado <= :hasta) "
         + "AND (:idsFase IS NULL OR r.fase.id IN :idsFase)")
    List<CrudoNumProy> crudoPorExamen(
            @Param("examenId")      Long examenId,
            @Param("instituciones") Collection<Long> instituciones,
            @Param("desde")         LocalDateTime desde,
            @Param("hasta")         LocalDateTime hasta,
            @Param("idsFase")       Collection<Long> idsFase);

    /**
     * Lo ya registrado para un grupo de participantes y examenes.
     *
     * <p>La usa la carga masiva para avisar de los duplicados antes de escribir.
     * Va en bloque porque un archivo de laboratorio cruza decenas de participantes
     * con decenas de examenes, y preguntarlo celda por celda serian cientos de
     * viajes a la base.</p>
     *
     * @return tuplas (idPaciente, idExamen, fechaResultado, idResultado)
     */
    @Query("SELECT r.paciente.id, r.examen.id, r.fechaResultado, r.Id FROM ResultadoExamen r "
         + "WHERE r.paciente.id IN :idsPacientes AND r.examen.id IN :idsExamenes")
    List<Object[]> buscarPorPacientesYExamenes(@Param("idsPacientes") List<Long> idsPacientes,
                                               @Param("idsExamenes") List<Long> idsExamenes);

    List<ResultadoExamen> findByPaciente_Uuid(String uuid);
    Page<ResultadoExamen> findByPaciente_Uuid(String uuid, Pageable pageable);
    List<ResultadoExamen> findByPaciente_Folio(String uuid);
    long countByPaciente_Uuid(String uuid);

    /** Lo que mi sede le capturo a un participante concreto. */
    List<ResultadoExamen> findAllByPaciente_UuidAndInstitucion_IdOrderByFechaResultadoDesc(
            String uuid, Long idInstitucion);

    Page<ResultadoExamen> findAllByPaciente_UuidAndInstitucion_IdOrderByFechaResultadoDesc(
            String uuid, Long idInstitucion, Pageable pageable);

    /** Lo que capturo mi sede, independientemente de a quien se lo hizo. */
    List<ResultadoExamen> findAllByInstitucion_IdOrderByFechaResultadoDesc(Long idInstitucion);

    Page<ResultadoExamen> findAllByInstitucion_IdOrderByFechaResultadoDesc(Long idInstitucion, Pageable pageable);

    List<ResultadoExamen> findByPaciente_UuidAndPaciente_Institucion_Id(String uuid, Long idInstitucion);

    /**
     * Variantes por conjunto de instituciones. El resultado de examen no lleva
     * institucion propia: hereda la del paciente, asi que filtrar por el conjunto
     * alcanzable equivale a "el participante esta a mi alcance".
     */
    List<ResultadoExamen> findByPaciente_UuidAndPaciente_Institucion_IdIn(String uuid, java.util.List<Long> ids);

    Page<ResultadoExamen> findByPaciente_UuidAndPaciente_Institucion_IdIn(String uuid, java.util.List<Long> ids, Pageable pageable);

    List<ResultadoExamen> findByPaciente_FolioAndPaciente_Institucion_IdIn(String folio, java.util.List<Long> ids);

    long countByPaciente_UuidAndPaciente_Institucion_IdIn(String uuid, java.util.List<Long> ids);
    Page<ResultadoExamen> findByPaciente_UuidAndPaciente_Institucion_Id(String uuid, Long idInstitucion, Pageable pageable);
    List<ResultadoExamen> findByPaciente_FolioAndPaciente_Institucion_Id(String folio, Long idInstitucion);
    long countByPaciente_UuidAndPaciente_Institucion_Id(String uuid, Long idInstitucion);

    /** Cuenta resultados registrados en el rango de fechas indicado. */
    @Query("SELECT COUNT(r) FROM ResultadoExamen r " +
           "WHERE r.fechaResultado >= :inicio AND r.fechaResultado <= :fin")
    long countByFechaResultadoBetween(@Param("inicio") LocalDateTime inicio,
                                      @Param("fin")    LocalDateTime fin);

    /** Variante de countByFechaResultadoBetween acotada a la institución dada (aislamiento de datos). */
    @Query("SELECT COUNT(r) FROM ResultadoExamen r " +
           "WHERE r.fechaResultado >= :inicio AND r.fechaResultado <= :fin " +
           "AND r.paciente.institucion.id = :idInstitucion")
    long countByFechaResultadoBetween(@Param("inicio") LocalDateTime inicio,
                                      @Param("fin")    LocalDateTime fin,
                                      @Param("idInstitucion") Long idInstitucion);

    /** Carga todos los resultados con examen y paciente (y persona) para el cálculo de calidad. */
    @Query("SELECT r FROM ResultadoExamen r " +
           "LEFT JOIN FETCH r.examen " +
           "LEFT JOIN FETCH r.paciente pac " +
           "LEFT JOIN FETCH pac.persona")
    List<ResultadoExamen> findAllWithExamenAndPaciente();

    /** Variante de findAllWithExamenAndPaciente acotada a la institución dada (aislamiento de datos). */
    @Query("SELECT r FROM ResultadoExamen r " +
           "LEFT JOIN FETCH r.examen " +
           "LEFT JOIN FETCH r.paciente pac " +
           "LEFT JOIN FETCH pac.persona " +
           "WHERE pac.institucion.id = :idInstitucion")
    List<ResultadoExamen> findAllWithExamenAndPaciente(@Param("idInstitucion") Long idInstitucion);

    // ── Cobertura ────────────────────────────────────────────────────────────

    /** Cuenta pacientes distintos (de la institución dada) que tienen ≥ 1 resultado para el examen dado. */
    @Query("SELECT COUNT(DISTINCT r.paciente.Id) FROM ResultadoExamen r " +
           "WHERE r.examen.Id = :examenId AND r.paciente.institucion.id = :idInstitucion")
    long countDistinctPacienteByExamenId(@Param("examenId") Long examenId, @Param("idInstitucion") Long idInstitucion);

    /**
     * Por cada paciente activo (de la institución dada) con al menos un resultado, devuelve
     * cuántos exámenes distintos tiene. Devuelve pares [pacienteId, count].
     */
    @Query("SELECT r.paciente.Id, COUNT(DISTINCT r.examen.Id) " +
           "FROM ResultadoExamen r " +
           "WHERE r.paciente.activo = true AND r.paciente.institucion.id = :idInstitucion " +
           "AND r.examen.activo = true " +
           "AND r.examen.institucion.id = :idInstitucion " +
           "GROUP BY r.paciente.Id")
    List<Object[]> countDistinctExamenByPacienteActivo(@Param("idInstitucion") Long idInstitucion);

    /**
     * Pacientes activos de la institución dada que NO tienen ResultadoExamen con examen.id = tipoId.
     * Devuelve IDs de paciente.
     */
    @Query("SELECT p.Id FROM Paciente p WHERE p.activo = true AND p.institucion.id = :idInstitucion " +
           "AND p.Id NOT IN (" +
           "  SELECT DISTINCT r.paciente.Id FROM ResultadoExamen r WHERE r.examen.Id = :examenId)")
    List<Long> findPacientesActivosSinExamen(@Param("examenId") Long examenId, @Param("idInstitucion") Long idInstitucion);

    /**
     * Pacientes activos de la institución dada cuyo conteo de exámenes distintos = k.
     * Devuelve IDs de paciente.
     */
    @Query("SELECT r.paciente.Id FROM ResultadoExamen r " +
           "WHERE r.paciente.activo = true AND r.paciente.institucion.id = :idInstitucion " +
           "AND r.examen.activo = true " +
           "AND r.examen.institucion.id = :idInstitucion " +
           "GROUP BY r.paciente.Id " +
           "HAVING COUNT(DISTINCT r.examen.Id) = :k")
    List<Long> findPacientesConExactamenteKExamenes(@Param("k") long k, @Param("idInstitucion") Long idInstitucion);

    /**
     * Para un paciente, cuenta exámenes distintos cubiertos.
     */
    @Query("SELECT COUNT(DISTINCT r.examen.Id) FROM ResultadoExamen r " +
           "WHERE r.paciente.Id = :pacienteId AND r.examen.activo = true " +
           "AND r.examen.institucion.id = :idInstitucion")
    long countDistinctExamenByPacienteId(@Param("pacienteId") Long pacienteId,
                                         @Param("idInstitucion") Long idInstitucion);

    /**
     * Exámenes cubiertos (ids) para un paciente.
     */
    @Query("SELECT DISTINCT r.examen.Id FROM ResultadoExamen r " +
           "WHERE r.paciente.Id = :pacienteId AND r.examen.activo = true")
    List<Long> findExamenesCubiertosIdsForPaciente(@Param("pacienteId") Long pacienteId);

    /**
     * Por cada examen activo cubierto por el paciente, el id del resultado más
     * reciente (MAX del id). Lo usa la matriz de cobertura para abrir ese resultado
     * con una sola petición. Devuelve pares [examenId, resultadoId].
     */
    @Query("SELECT r.examen.Id, MAX(r.Id) FROM ResultadoExamen r " +
           "WHERE r.paciente.Id = :pacienteId AND r.examen.activo = true " +
           "GROUP BY r.examen.Id")
    List<Object[]> findExamenConResultadoMasRecientePorPaciente(@Param("pacienteId") Long pacienteId);

    boolean existsByExamen_Id(Long id);

    /**
     * Resultados de un paciente para un examen concreto, ordenados por fecha DESC.
     * Lo usa el modal de la matriz de cobertura. Devuelve ternas [resultadoId, fechaResultado, valorObtenido].
     */
    @Query("SELECT r.Id, r.fechaResultado, r.valorObtenido FROM ResultadoExamen r " +
           "WHERE r.paciente.uuid = :uuid AND r.examen.Id = :examenId " +
           "ORDER BY r.fechaResultado DESC")
    List<Object[]> findResultadosPorPacienteYExamen(
            @Param("uuid") String uuid, @Param("examenId") Long examenId);
}
