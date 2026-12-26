package imss.gob.mx.cohorte.controllers.fase.dto;

import imss.gob.mx.cohorte.modules.fase.Fase;

import java.util.List;

public final class FaseMapper {

    private FaseMapper() {}

    public static Fase toEntity(FaseRequestDTO dto) {
        Fase fase = new Fase();
        fase.setCodigo(dto.getCodigo());
        fase.setNombre(dto.getNombre());
        fase.setDescripcion(dto.getDescripcion());
        fase.setOrden(dto.getOrden());
        fase.setFechaInicio(dto.getFechaInicio());
        fase.setFechaFin(dto.getFechaFin());
        return fase;
    }

    public static FaseResponseDTO toResponseDTO(Fase fase) {
        if (fase == null) return null;
        FaseResponseDTO dto = new FaseResponseDTO();
        dto.setId(fase.getId());
        dto.setUuid(fase.getUuid());
        dto.setCodigo(fase.getCodigo());
        dto.setNombre(fase.getNombre());
        dto.setDescripcion(fase.getDescripcion());
        dto.setOrden(fase.getOrden());
        dto.setActiva(fase.getActiva());
        dto.setFechaInicio(fase.getFechaInicio());
        dto.setFechaFin(fase.getFechaFin());
        dto.setFechaRegistro(fase.getFechaRegistro());
        dto.setFechaActualizacion(fase.getFechaActualizacion());
        return dto;
    }

    public static List<FaseResponseDTO> toResponseDTOList(List<Fase> fases) {
        return fases.stream().map(FaseMapper::toResponseDTO).toList();
    }

    public static FaseResumenDTO toResumenDTO(Fase fase) {
        if (fase == null) return null;
        return new FaseResumenDTO(fase.getId(), fase.getCodigo(), fase.getNombre());
    }

    public static List<FaseResumenDTO> toResumenDTOList(List<Fase> fases) {
        return fases.stream().map(FaseMapper::toResumenDTO).toList();
    }
}
