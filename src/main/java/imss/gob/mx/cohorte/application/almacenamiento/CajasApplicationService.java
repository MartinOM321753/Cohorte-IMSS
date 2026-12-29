package imss.gob.mx.cohorte.application.almacenamiento;

import imss.gob.mx.cohorte.modules.almacenamiento.caja.CajaCriogenica;
import imss.gob.mx.cohorte.modules.almacenamiento.caja.EtiquetaPosicionCaja;
import imss.gob.mx.cohorte.modules.almacenamiento.caja.PosicionCaja;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.tipo.TipoMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.tipo.TipoMuestraRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.refrigerador.PosicionPiso;
import imss.gob.mx.cohorte.controllers.almacenamiento.dto.ubicacion3d.Ubicacion3DCajaDTO;
import imss.gob.mx.cohorte.services.almacenamiento.caja.CajaCriojenicaService;
import imss.gob.mx.cohorte.services.almacenamiento.ubicacion3d.Ubicacion3DService;
import imss.gob.mx.cohorte.services.almacenamiento.caja.PosicionCajaService;
import imss.gob.mx.cohorte.services.almacenamiento.refrigerador.PosicionPisoService;
import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjConflictException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import imss.gob.mx.cohorte.security.institucion.RequireModulo;
import imss.gob.mx.cohorte.modules.institucion.ModuloSistema;

@Service
@RequireModulo(ModuloSistema.BIOBANCO)
public class CajasApplicationService {

    private final CajaCriojenicaService cajaCriojenicaService;
    private final PosicionCajaService posicionCajaService;
    private final PosicionPisoService posicionPisoService;
    private final Ubicacion3DService ubicacion3DService;
    private final InstitucionContextService institucionContextService;
    private final TipoMuestraRepository tipoMuestraRepository;

    @Autowired
    public CajasApplicationService(CajaCriojenicaService cajaCriojenicaService,
                                 PosicionCajaService posicionCajaService,
                                 PosicionPisoService posicionPisoService,
                                 Ubicacion3DService ubicacion3DService,
                                 InstitucionContextService institucionContextService,
                                 TipoMuestraRepository tipoMuestraRepository) {
        this.cajaCriojenicaService = cajaCriojenicaService;
        this.posicionCajaService = posicionCajaService;
        this.posicionPisoService = posicionPisoService;
        this.ubicacion3DService = ubicacion3DService;
        this.institucionContextService = institucionContextService;
        this.tipoMuestraRepository = tipoMuestraRepository;
    }

    /**
     * Un hueco de piso no guarda institución: la hereda del refrigerador. Sin esta
     * comprobación basta mandar el id de un hueco ajeno para meter una caja propia
     * dentro del refrigerador de otra institución —y dejar ese hueco ocupado sin
     * que su dueño pueda liberarlo—.
     */
    private PosicionPiso getPosicionPisoPropia(Long idPosicionPiso) {
        PosicionPiso posicion = posicionPisoService.getPosicion(idPosicionPiso);
        institucionContextService.verificarPertenece(
                posicion.getPiso().getRefrigerador().getInstitucion());
        return posicion;
    }

    /** Escena 3D de una caja completa, sin muestra objetivo. */
    @Transactional(readOnly = true)
    public Ubicacion3DCajaDTO getVista3D(Long idCaja) {
        return ubicacion3DService.explorarCaja(cajaCriojenicaService.getById(idCaja));
    }

    @Transactional(readOnly = true)
    public List<CajaCriogenica> getAllCajas() {
        return cajaCriojenicaService.getAll();
    }

    @Transactional(readOnly = true)
    public List<CajaCriogenica> getCajasByTemperatura(Double temperatura) {
        return cajaCriojenicaService.getByTemperaturaRefrigerador(temperatura);
    }

    @Transactional(readOnly = true)
    public java.util.Map<Long, long[]> getPosicionCounts(java.util.Collection<Long> cajaIds) {
        return posicionCajaService.countPosicionesByCajaIds(cajaIds);
    }

    @Transactional(readOnly = true)
    public CajaCriogenica getCaja(Long id) {
        return cajaCriojenicaService.getById(id);
    }

    @Transactional
    public CajaCriogenica createCaja(CajaCriogenica caja, Long idPosicionPiso, Long idTipoMuestraRecomendado) {
        if (idPosicionPiso != null) {
            PosicionPiso posicion = getPosicionPisoPropia(idPosicionPiso);
            if (Boolean.TRUE.equals(posicion.getOcupada())) {
                throw new ObjConflictException("La posición de piso ya está ocupada");
            }
            caja.setPosicionPiso(posicion);
        }
        resolverTipoMuestra(caja, idTipoMuestraRecomendado);
        CajaCriogenica saved = cajaCriojenicaService.create(caja);
        
        // Generar posiciones automáticamente
        posicionCajaService.generarPosicionesParaCaja(saved.getId());

        if (idPosicionPiso != null) {
            marcarPosicionPisoOcupada(idPosicionPiso, true);
        }
        return saved;
    }

    @Transactional
    public CajaCriogenica updateCaja(Long id, CajaCriogenica caja, Long idPosicionNueva, Long idTipoMuestraRecomendado) {
        CajaCriogenica cajaBD = cajaCriojenicaService.getById(id);

        Long idPosicionActual = cajaBD.getPosicionPiso() != null ? cajaBD.getPosicionPiso().getId() : null;

        // ── Gestión de posición de piso ──────────────────────────────────
        if (idPosicionNueva != null) {
            if (!idPosicionNueva.equals(idPosicionActual)) {
                // Mover a una posición diferente
                PosicionPiso nuevaPos = getPosicionPisoPropia(idPosicionNueva);
                if (Boolean.TRUE.equals(nuevaPos.getOcupada())) {
                    throw new ObjConflictException("La posición de piso destino ya está ocupada");
                }
                if (idPosicionActual != null) {
                    marcarPosicionPisoOcupada(idPosicionActual, false); // liberar anterior
                }
                marcarPosicionPisoOcupada(idPosicionNueva, true);
                caja.setPosicionPiso(nuevaPos);
            } else {
                // Misma posición — mantener referencia para que el service la persista
                caja.setPosicionPiso(cajaBD.getPosicionPiso());
            }
        } else {
            // null → quitar la posición asignada
            if (idPosicionActual != null) {
                marcarPosicionPisoOcupada(idPosicionActual, false);
            }
            caja.setPosicionPiso(null);
        }

        resolverTipoMuestra(caja, idTipoMuestraRecomendado);

        int nuevasFilas = caja.getFilas() != null ? caja.getFilas() : cajaBD.getFilas();
        int nuevasColumnas = caja.getColumnas() != null ? caja.getColumnas() : cajaBD.getColumnas();
        boolean cambiaronDimensiones = (nuevasFilas != cajaBD.getFilas() || nuevasColumnas != cajaBD.getColumnas());

        if (cambiaronDimensiones) {
            List<PosicionCaja> todasPosiciones = posicionCajaService.getPositionsByCaja(id);

            List<PosicionCaja> afectadas = todasPosiciones.stream()
                .filter(p -> p.getOcupada() && (p.getFila() > nuevasFilas || p.getColumna() > nuevasColumnas))
                .toList();

            if (!afectadas.isEmpty()) {
                String detalles = afectadas.stream()
                    .map(p -> EtiquetaPosicionCaja.etiqueta(p.getFila(), p.getColumna()))
                    .collect(Collectors.joining(", "));
                throw new ObjConflictException(
                    "No se puede actualizar la caja: posiciones ocupadas fuera del nuevo rango " +
                    nuevasFilas + "x" + nuevasColumnas + " → " + detalles);
            }

            List<PosicionCaja> aEliminar = todasPosiciones.stream()
                .filter(p -> p.getFila() > nuevasFilas || p.getColumna() > nuevasColumnas)
                .toList();
            posicionCajaService.deletePositions(aEliminar);

            caja.setId(id);
            CajaCriogenica cajaActualizada = cajaCriojenicaService.update(caja);

            Set<String> existentes = todasPosiciones.stream()
                .filter(p -> p.getFila() <= nuevasFilas && p.getColumna() <= nuevasColumnas)
                .map(p -> p.getFila() + "-" + p.getColumna())
                .collect(Collectors.toSet());

            for (int f = 1; f <= nuevasFilas; f++) {
                for (int c = 1; c <= nuevasColumnas; c++) {
                    if (!existentes.contains(f + "-" + c)) {
                        posicionCajaService.crearPosicionSiNoExiste(cajaActualizada, f, c);
                    }
                }
            }

            return cajaActualizada;
        }

        caja.setId(id);
        return cajaCriojenicaService.update(caja);
    }

    @Transactional
    public void deleteCaja(Long id) {
        CajaCriogenica caja = cajaCriojenicaService.getById(id);

        long ocupadas = posicionCajaService.countOcupadasByCajaId(id);
        if (ocupadas > 0) {
            throw new ObjConflictException(
                    "No se puede eliminar la caja: tiene posiciones ocupadas con muestras almacenadas");
        }

        Long idPosicionPiso = caja.getPosicionPiso() != null
                ? caja.getPosicionPiso().getId() : null;

        caja.setPosicionPiso(null);

        posicionCajaService.deleteAllByCajaId(id);

        cajaCriojenicaService.delete(id);

        if (idPosicionPiso != null) {
            marcarPosicionPisoOcupada(idPosicionPiso, false);
        }
    }

    @Transactional(readOnly = true)
    public List<PosicionCaja> getPosicionesByCaja(Long idCaja) {
        cajaCriojenicaService.getById(idCaja);
        return posicionCajaService.getPositionsByCaja(idCaja);
    }

    @Transactional(readOnly = true)
    public List<PosicionCaja> getPosicionesLibresByCaja(Long idCaja) {
        return getPosicionesByCaja(idCaja).stream()
            .filter(p -> !p.getOcupada())
            .toList();
    }

    private void resolverTipoMuestra(CajaCriogenica caja, Long idTipoMuestraRecomendado) {
        if (idTipoMuestraRecomendado != null) {
            TipoMuestra tipo = tipoMuestraRepository.findById(idTipoMuestraRecomendado)
                    .orElseThrow(() -> new ObjNotFoundException("No se encontró el tipo de muestra con id: " + idTipoMuestraRecomendado));
            caja.setTipoMuestraRecomendado(tipo);
        } else {
            caja.setTipoMuestraRecomendado(null);
        }
    }

    private void marcarPosicionPisoOcupada(Long idPosicion, Boolean ocupada) {
        PosicionPiso pos = posicionPisoService.getPosicion(idPosicion);
        pos.setOcupada(ocupada);
        posicionPisoService.updatePosicion(pos);
    }
}
