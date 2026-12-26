package imss.gob.mx.cohorte.modules.cita;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface CitaRepository extends JpaRepository<Cita, Long> {

    /** Sin filtro de institucion: se usa para saber si un participante ya quedo vinculado a alguna. */
    long countByPaciente_Uuid(String uuid);

    Optional<Cita> findByUuid(String uuid);

    Optional<Cita> findByUuidAndInstitucion_Id(String uuid, Long idInstitucion);

    Optional<Cita> findByPaciente_Folio(String pacienteFolio);

    Optional<Cita> findByPaciente_Uuid(String pacienteUUID);

    List<Cita> findAllByInstitucion_Id(Long idInstitucion);

    List<Cita> findByStartAtUtcBetweenAndInstitucion_Id(Instant start, Instant end, Long idInstitucion);

    /**
     * Citas del rango con paciente+persona y usuario+persona en fetch eager, para
     * que pintar el calendario no dispare N+1 (una consulta por cita para cada
     * nombre). Es la que usa la lista del calendario.
     */
    @Query("SELECT c FROM Cita c " +
           "LEFT JOIN FETCH c.paciente pac LEFT JOIN FETCH pac.persona " +
           "LEFT JOIN FETCH c.usuarioAgenda ua LEFT JOIN FETCH ua.persona " +
           "WHERE c.startAtUtc >= :start AND c.startAtUtc <= :end " +
           "AND c.institucion.id = :idInstitucion " +
           "ORDER BY c.startAtUtc ASC")
    List<Cita> findByRangeConParticipanteYUsuario(@Param("start") Instant start,
                                                  @Param("end") Instant end,
                                                  @Param("idInstitucion") Long idInstitucion);

    @Query("SELECT c FROM Cita c " +
           "LEFT JOIN FETCH c.fase " +
           "WHERE c.paciente.uuid = :uuid AND c.institucion.id = :idInst " +
           "ORDER BY c.startAtUtc DESC")
    List<Cita> findAllByPaciente_UuidAndInstitucion_IdOrderByStartAtUtcDesc(
            @Param("uuid") String pacienteUuid,
            @Param("idInst") Long idInstitucion);

    /** Variante por conjunto de instituciones (atencion entre sedes del grupo). */
    List<Cita> findAllByPaciente_UuidAndInstitucion_IdInOrderByStartAtUtcDesc(String pacienteUuid, java.util.List<Long> idsInstituciones);

    @Query("SELECT c FROM Cita c WHERE c.usuarioAgenda.UUID = :usuarioUuid " +
           "AND c.estadoCita <> 'Cancelada' " +
           "AND (:citaUuid IS NULL OR c.uuid <> :citaUuid) " +
           "AND c.startAtUtc < :endAt " +
           "AND (c.endAtUtc IS NULL OR c.endAtUtc > :startAt)")
    List<Cita> findOverlappingCitas(@Param("usuarioUuid") String usuarioUuid,
                                    @Param("startAt") Instant startAt,
                                    @Param("endAt") Instant endAt,
                                    @Param("citaUuid") String citaUuid);

    List<Cita> findByStartAtUtcBetween(Instant start, Instant end);

    @Query("SELECT c FROM Cita c " +
           "LEFT JOIN FETCH c.fase " +
           "WHERE c.paciente.uuid = :uuid " +
           "ORDER BY c.startAtUtc DESC")
    List<Cita> findAllByPaciente_UuidOrderByStartAtUtcDesc(@Param("uuid") String pacienteUuid);

    // ── Dashboard ────────────────────────────────────────────────────────────

    /** Cuenta citas en estado Programada o Confirmada dentro del rango de fechas indicado. */
    @Query("SELECT COUNT(c) FROM Cita c " +
           "WHERE c.estadoCita IN ('Programada', 'Confirmada') " +
           "AND c.startAtUtc >= :start AND c.startAtUtc <= :end")
    long countCitasProgramadasEnMes(@Param("start") Instant start,
                                    @Param("end")   Instant end);

    /** Cuenta todas las citas no canceladas en el mes (para la tarjeta "Citas del mes"). */
    @Query("SELECT COUNT(c) FROM Cita c " +
           "WHERE c.estadoCita <> 'Cancelada' " +
           "AND c.startAtUtc >= :start AND c.startAtUtc <= :end")
    long countCitasMes(@Param("start") Instant start,
                       @Param("end")   Instant end);

    /** Variante de countCitasMes acotada a la institución dada (aislamiento de datos). */
    @Query("SELECT COUNT(c) FROM Cita c " +
           "WHERE c.estadoCita <> 'Cancelada' " +
           "AND c.startAtUtc >= :start AND c.startAtUtc <= :end " +
           "AND c.institucion.id = :idInstitucion")
    long countCitasMes(@Param("start") Instant start,
                       @Param("end")   Instant end,
                       @Param("idInstitucion") Long idInstitucion);

    /**
     * Cuenta citas cuya hora de fin ya pasó pero aún están en estado Programada o Confirmada.
     * Estas son citas que el usuario olvidó actualizar ("sin actualizar").
     */
    @Query("SELECT COUNT(c) FROM Cita c " +
           "WHERE c.estadoCita IN ('Programada', 'Confirmada') " +
           "AND c.endAtUtc < :now")
    long countCitasSinActualizar(@Param("now") Instant now);

    /** Variante de countCitasSinActualizar acotada a la institución dada (aislamiento de datos). */
    @Query("SELECT COUNT(c) FROM Cita c " +
           "WHERE c.estadoCita IN ('Programada', 'Confirmada') " +
           "AND c.endAtUtc < :now AND c.institucion.id = :idInstitucion")
    long countCitasSinActualizar(@Param("now") Instant now, @Param("idInstitucion") Long idInstitucion);

    /**
     * Devuelve todas las citas no canceladas cuyo inicio esté en el rango [start, end),
     * con paciente y persona en fetch eager para evitar N+1.
     * Ordenadas por hora de inicio ascendente.
     */
    @Query("SELECT c FROM Cita c " +
           "LEFT JOIN FETCH c.paciente pac " +
           "LEFT JOIN FETCH pac.persona " +
           "WHERE c.startAtUtc >= :start AND c.startAtUtc < :end " +
           "ORDER BY c.startAtUtc ASC")
    List<Cita> findCitasHoy(@Param("start") Instant start,
                             @Param("end")   Instant end);

    /** Variante de findCitasHoy acotada a la institución dada (aislamiento de datos). */
    @Query("SELECT c FROM Cita c " +
           "LEFT JOIN FETCH c.paciente pac " +
           "LEFT JOIN FETCH pac.persona " +
           "WHERE c.startAtUtc >= :start AND c.startAtUtc < :end " +
           "AND c.institucion.id = :idInstitucion " +
           "ORDER BY c.startAtUtc ASC")
    List<Cita> findCitasHoy(@Param("start") Instant start,
                             @Param("end")   Instant end,
                             @Param("idInstitucion") Long idInstitucion);
}
