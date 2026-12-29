package imss.gob.mx.cohorte.controllers.citas.dto;

import imss.gob.mx.cohorte.controllers.fase.dto.FaseResumenDTO;
import imss.gob.mx.cohorte.modules.cita.Cita;
import imss.gob.mx.cohorte.modules.fase.Fase;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

public final class CitaResumenMapper {

    private CitaResumenMapper() {}

    public static CitaResumenDTO toResumenDTO(Cita cita) {
        LocalDateTime fecha = null;
        if (cita.getStartAtUtc() != null) {
            String tz = (cita.getTimezone() != null && !cita.getTimezone().isBlank())
                    ? cita.getTimezone()
                    : "UTC";
            try {
                fecha = LocalDateTime.ofInstant(cita.getStartAtUtc(), ZoneId.of(tz));
            } catch (Exception e) {
                fecha = LocalDateTime.ofInstant(cita.getStartAtUtc(), ZoneId.of("UTC"));
            }
        }

        String profesional = null;
        if (cita.getUsuarioAgenda() != null && cita.getUsuarioAgenda().getPersona() != null) {
            var p = cita.getUsuarioAgenda().getPersona();
            profesional = (p.getNombre() + " " + p.getApellidoPaterno()
                    + (p.getApellidoMaterno() != null ? " " + p.getApellidoMaterno() : "")).trim();
        }

        FaseResumenDTO faseDto = null;
        Fase fase = cita.getFase();
        if (fase != null) {
            faseDto = new FaseResumenDTO(fase.getId(), fase.getCodigo(), fase.getNombre());
        }

        return CitaResumenDTO.builder()
                .citaUuid(cita.getUuid())
                .pacienteUuid(cita.getPaciente() != null ? cita.getPaciente().getUuid() : null)
                .fecha(fecha)
                .tipo(cita.getMotivo())
                .estado(cita.getEstadoCita() != null ? cita.getEstadoCita().name() : null)
                .profesional(profesional)
                .institucionUuid(cita.getInstitucion() != null ? cita.getInstitucion().getUuid() : null)
                .institucionNombre(cita.getInstitucion() != null ? cita.getInstitucion().getNombre() : null)
                .fase(faseDto)
                .build();
    }

    public static List<CitaResumenDTO> toResumenDTOList(List<Cita> citas) {
        return citas.stream().map(CitaResumenMapper::toResumenDTO).toList();
    }
}
