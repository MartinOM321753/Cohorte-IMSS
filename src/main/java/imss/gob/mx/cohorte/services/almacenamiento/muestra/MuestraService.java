package imss.gob.mx.cohorte.services.almacenamiento.muestra;

import imss.gob.mx.cohorte.services.pacientes.ParticipanteAccesoService;

import imss.gob.mx.cohorte.modules.almacenamiento.caja.PosicionCaja;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.CriteriosMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.CursorMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.EstadoMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.Muestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.MuestraRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.estudios.EstudioMuestraRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.historial.HistorialCambioMuestraRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.historial.TipoEventoMuestra;
import imss.gob.mx.cohorte.modules.almacenamiento.muestra.tipo.MuestraTipoInstitucionRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.traslado.TrasladoMuestraRepository;
import imss.gob.mx.cohorte.modules.documentos.MuestraDocumentoRepository;
import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.modules.paciente.Paciente;
import imss.gob.mx.cohorte.modules.paciente.PacienteRepository;
import imss.gob.mx.cohorte.modules.usuarios.user.BeanUser;
import imss.gob.mx.cohorte.modules.usuarios.user.UserRepository;
import imss.gob.mx.cohorte.modules.almacenamiento.caja.PosicionCajaRepository;
import imss.gob.mx.cohorte.services.fase.FaseService;
import imss.gob.mx.cohorte.security.institucion.InstitucionContextService;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjConflictException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ObjNotFoundException;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MuestraService {

    private final MuestraRepository muestraRepository;
    private final ParticipanteAccesoService participanteAccesoService;
    private final PacienteRepository pacienteRepository;
    private final UserRepository userRepository;
    private final PosicionCajaRepository posicionCajaRepository;
    private final InstitucionContextService institucionContextService;
    private final HistorialCambioMuestraRepository historialCambioMuestraRepository;
    private final EstudioMuestraRepository estudioMuestraRepository;
    private final MuestraDocumentoRepository muestraDocumentoRepository;
    private final MuestraTipoInstitucionRepository muestraTipoInstitucionRepository;
    private final TrasladoMuestraRepository trasladoMuestraRepository;
    private final HistorialCambioMuestraService historialCambioMuestraService;
    private final MaterializacionAlicuotaService materializacionService;
    private final FaseService faseService;

    // ── Consultas ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<Muestra> getAll() {
        return muestraRepository.findAllByInstitucion_Id(institucionContextService.getIdInstitucionActual());
    }

    @Transactional(readOnly = true)
    public Page<Muestra> getAllPaginado(Pageable pageable) {
        return muestraRepository.findAllByInstitucion_Id(institucionContextService.getIdInstitucionActual(), pageable);
    }

    /** Muestras cuyo tenedor actual es la institución del usuario logueado (biobanco propio). */
    @Transactional(readOnly = true)
    public List<Muestra> getAllEnBiobanco() {
        return muestraRepository.findAllByInstitucionActual_Id(institucionContextService.getIdInstitucionActual());
    }

    @Transactional(readOnly = true)
    public Page<Muestra> getAllEnBiobancoPage(Pageable pageable) {
        return getAllEnBiobancoPage(pageable, false);
    }

    /**
     * Biobanco propio, ocultando por omisión lo ya consumido.
     *
     * <p>Una muestra padre agotada es un tubo que se desechó: sigue siendo la
     * cabeza de la procedencia de sus alícuotas y su registro es justamente el
     * producto —cuántos tubos salieron y de qué cantidad—, pero no está en
     * ningún congelador. Este listado responde «qué hay en mis congeladores»,
     * así que se sale de él, salvo que conserve posición asignada: en ese caso
     * el tubo vacío sigue ocupando un hueco real y hay que poder verlo para ir
     * a retirarlo.</p>
     *
     * @param incluirAgotadas lo que enciende el interruptor «mostrar agotadas»
     */
    @Transactional(readOnly = true)
    public Page<Muestra> getAllEnBiobancoPage(Pageable pageable, boolean incluirAgotadas) {
        Long idInst = institucionContextService.getIdInstitucionActual();
        return incluirAgotadas
                ? muestraRepository.findAllByInstitucionActual_Id(idInst, pageable)
                : muestraRepository.findEnBiobancoNoAgotadas(idInst, pageable);
    }

    @Transactional(readOnly = true)
    public long countByPacienteUuid(String uuid) {
        return muestraRepository.countByPaciente_Uuid(uuid);
    }

    @Transactional(readOnly = true)
    public List<Muestra> getAllVisibles() {
        return getAllVisibles(false);
    }

    /**
     * @param incluirHistorico si true, incluye también las muestras donde la institución
     *                        fue destino de un traslado en el pasado (aunque ya devuelto).
     *                        Si false (default), solo devuelve las muestras propias o en posesión actual.
     */
    @Transactional(readOnly = true)
    public List<Muestra> getAllVisibles(boolean incluirHistorico) {
        Long idInst = institucionContextService.getIdInstitucionActual();
        return incluirHistorico
                ? muestraRepository.findAllVisiblesConHistoricoPorInstitucion(idInst)
                : muestraRepository.findAllVisiblesPorInstitucion(idInst);
    }

    // ── Listado paginado por llave ───────────────────────────────────────────

    /** Cuántas tarjetas trae una página cuando la pantalla no pide otra cosa. */
    public static final int TAMANO_PAGINA = 20;

    /**
     * Tope duro del tamaño de página.
     *
     * <p>El parámetro llega de la URL, así que sin un techo cualquiera podría
     * pedir la tabla entera de una sentada y anular el motivo de paginar.</p>
     */
    public static final int TAMANO_MAXIMO = 100;

    /**
     * Una ventana del listado, situada por el cursor en vez de por un número de
     * página.
     *
     * @param cursorCodificado posición de la que se parte; nulo = desde el extremo
     * @param haciaAtras       false avanza a lo más antiguo, true vuelve a lo más reciente.
     *                         Con cursor nulo, true significa «el final de la lista».
     */
    @Transactional(readOnly = true)
    public PaginaMuestras buscarPagina(CriteriosMuestra criterios, String cursorCodificado,
                                       boolean haciaAtras, int tamano) {
        int size = Math.max(1, Math.min(tamano, TAMANO_MAXIMO));
        CursorMuestra cursor = CursorMuestra.decodificar(cursorCodificado);

        /*
         * Se pide una fila de más de las que se van a entregar. Si llega, es que
         * del otro lado queda página; si no, se llegó al extremo. Es la forma de
         * saberlo sin contar el conjunto completo en cada desplazamiento, que es
         * justo el trabajo que la paginación por llave viene a evitar.
         */
        List<Muestra> filas = muestraRepository.buscarPagina(criterios, cursor, haciaAtras, size + 1);
        boolean hayMas = filas.size() > size;
        if (hayMas) {
            // Yendo hacia atrás la lista ya viene volteada, así que la fila
            // sobrante quedó al principio y no al final.
            filas = haciaAtras
                    ? filas.subList(filas.size() - size, filas.size())
                    : filas.subList(0, size);
        }

        List<Long> ids = filas.stream().map(Muestra::getId).toList();
        List<Muestra> alicuotas = muestraRepository.buscarAlicuotasDe(ids, criterios);

        String cursorInicio = filas.isEmpty() ? null : CursorMuestra.de(filas.get(0)).codificar();
        String cursorFin = filas.isEmpty() ? null : CursorMuestra.de(filas.get(filas.size() - 1)).codificar();

        // Venir de un cursor prueba por sí solo que hay página del lado contrario:
        // esas filas se acaban de entregar.
        boolean hayAnteriores = haciaAtras ? hayMas : cursor != null;
        boolean haySiguientes = haciaAtras ? cursor != null : hayMas;

        return new PaginaMuestras(filas, alicuotas, cursorInicio, cursorFin,
                hayAnteriores, haySiguientes,
                muestraRepository.contarPagina(criterios),
                muestraRepository.contarHuerfanasDevueltas(criterios));
    }

    @Transactional(readOnly = true)
    public List<Object[]> buscarResumen(CriteriosMuestra criterios) {
        return muestraRepository.buscarResumen(criterios);
    }

    /**
     * Resuelve la etiqueta que viene de un lector de códigos.
     *
     * <p>El código impreso en la etiqueta de una muestra contiene su texto de
     * etiqueta y nada más —ver {@code ZplLabelService.extraerDatosMuestra}—, así
     * que la búsqueda por escaneo es una búsqueda por etiqueta exacta.</p>
     *
     * <p>Se normaliza antes de comparar: los lectores de teclado suelen añadir
     * espacios o un salto de línea al final, y algunos configurados en mayúsculas
     * fijas cambian la caja. Comparar en crudo haría fallar lecturas correctas.</p>
     */
    @Transactional(readOnly = true)
    public Muestra buscarPorEtiquetaEscaneada(String etiqueta) {
        String limpia = etiqueta == null ? "" : etiqueta.trim();
        if (limpia.isEmpty()) {
            throw new ObjNotFoundException("No se recibió ninguna etiqueta que buscar");
        }

        Long idInst = institucionContextService.getIdInstitucionActual();
        List<Muestra> encontradas = muestraRepository.buscarVisiblesPorEtiqueta(limpia, idInst);
        if (encontradas.isEmpty()) {
            throw new ObjNotFoundException(
                    "No se encontró ninguna muestra con la etiqueta " + limpia
                            + " entre las de tu institución");
        }
        // La consulta ordena poniendo primero la propia: si dos sedes comparten el
        // texto de etiqueta y ambas están a la vista, gana la de casa.
        return encontradas.get(0);
    }

    @Transactional(readOnly = true)
    public Muestra getById(Long id) {
        Muestra muestra = muestraRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));
        institucionContextService.verificarPertenece(muestra.getInstitucion());
        return muestra;
    }

    /**
     * Obtiene una muestra validando que el tenedor actual (institucionActual) sea
     * la institución del usuario. Usar para operaciones donde la institución receptora
     * necesita manipular muestras que no le pertenecen originalmente (asignar posición,
     * generar alícuotas, etc.).
     */
    @Transactional(readOnly = true)
    public Muestra getByIdComoTenedor(Long id) {
        Muestra muestra = muestraRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));
        institucionContextService.verificarPertenece(muestra.getInstitucionActual());
        return muestra;
    }

    /**
     * Obtiene una muestra si la institución del usuario es propietaria O tenedora actual.
     * Usar para lectura de datos compartidos (historial, estudios) en contexto de préstamos.
     */
    @Transactional(readOnly = true)
    public Muestra getByIdConAcceso(Long id) {
        Muestra muestra = muestraRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));
        Long idInst = institucionContextService.getIdInstitucionActual();
        boolean esPropietaria = muestra.getInstitucion().getId().equals(idInst);
        boolean esTenedora = muestra.getInstitucionActual().getId().equals(idInst);
        if (!esPropietaria && !esTenedora) {
            throw new ObjConflictException("No tiene acceso a esta muestra.");
        }
        return muestra;
    }

    /**
     * Acceso ampliado: propietaria, tenedora actual, o cualquier institución
     * que haya participado en un traslado de esta muestra (préstamo/devolución).
     */
    @Transactional(readOnly = true)
    public Muestra getByIdConAccesoHistorico(Long id) {
        Muestra muestra = muestraRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));
        Long idInst = institucionContextService.getIdInstitucionActual();
        boolean esPropietaria = muestra.getInstitucion().getId().equals(idInst);
        boolean esTenedora = muestra.getInstitucionActual().getId().equals(idInst);
        if (!esPropietaria && !esTenedora) {
            boolean tuvoAcceso = trasladoMuestraRepository.existsByMuestraAndInstitucion(id, idInst);
            if (!tuvoAcceso) {
                throw new ObjConflictException("No tiene acceso a esta muestra.");
            }
        }
        return muestra;
    }

    /** Obtiene las alícuotas de una muestra padre. */
    @Transactional(readOnly = true)
    public List<Muestra> getAlicuotas(Long idMuestraPadre) {
        Muestra padre = getById(idMuestraPadre);
        return padre.getAlicuotas();
    }

    // ── Mutaciones ───────────────────────────────────────────────────────────

    @Transactional
    public Muestra create(Muestra muestra) {
        Long idInst = institucionContextService.getIdInstitucionActual();
        if (muestraRepository.findByEtiquetaIgnoreCaseAndInstitucion_Id(muestra.getEtiqueta(), idInst).isPresent()) {
            throw new ObjConflictException("La etiqueta de la muestra ya existe");
        }

        Paciente paciente = pacienteRepository.findById(muestra.getPaciente().getId())
                .orElseThrow(() -> new ObjNotFoundException("El participante no existe"));
        muestra.setPaciente(paciente);

        BeanUser usuarioRecolecta = userRepository.findById(muestra.getUsuarioRecolecta().getId())
                .orElseThrow(() -> new ObjNotFoundException("El usuario que recolecta no existe"));
        muestra.setUsuarioRecolecta(usuarioRecolecta);

        if (muestra.getPosicionCaja() != null && muestra.getPosicionCaja().getId() != null) {
            PosicionCaja posicionCaja = posicionCajaRepository.findById(muestra.getPosicionCaja().getId())
                    .orElseThrow(() -> new ObjNotFoundException("La posición de caja especificada no existe"));
            muestra.setPosicionCaja(posicionCaja);
        } else {
            muestra.setPosicionCaja(null);
        }

        // estadoMuestra inicial según tenga o no posición asignada
        if (muestra.getPosicionCaja() != null) {
            muestra.setEstadoMuestra(EstadoMuestra.EN_BIOBANCO);
        } else {
            muestra.setEstadoMuestra(EstadoMuestra.SIN_POSICION);
        }

        // institucionActual = la propietaria al registrar (puede cambiar con préstamos)
        if (muestra.getInstitucionActual() == null) {
            muestra.setInstitucionActual(muestra.getInstitucion());
        }

        muestra.setFechaRegistro(Timestamp.valueOf(LocalDateTime.now()));
        muestra.setFechaActualizacion(null);

        // La fase se sella al crear: si el flujo no mandó una específica (p. ej.
        // importador histórico), se toma la fase activa del sistema.
        if (muestra.getFase() == null) {
            muestra.setFase(faseService.getActivaOrNull());
        }

        return muestraRepository.save(muestra);
    }

    /**
     * Persiste una alícuota hija sin validar posición de caja
     * (posición es null → asignación diferida por el usuario).
     */
    @Transactional
    public Muestra createAlicuota(Muestra alicuota) {
        Long idInst = institucionContextService.getIdInstitucionActual();
        if (muestraRepository.findByEtiquetaIgnoreCaseAndInstitucion_Id(alicuota.getEtiqueta(), idInst).isPresent()) {
            throw new ObjConflictException(
                    "Ya existe una muestra con la etiqueta '" + alicuota.getEtiqueta()
                    + "'. Verifique que no se haya generado previamente.");
        }
        alicuota.setPosicionCaja(null);
        alicuota.setEstadoMuestra(EstadoMuestra.SIN_POSICION);

        // institucionActual = misma que la padre
        if (alicuota.getInstitucionActual() == null) {
            alicuota.setInstitucionActual(alicuota.getInstitucion());
        }

        // La alícuota hereda la fase de la muestra padre; si no viene seteada
        // (flujos antiguos), cae a la fase activa.
        if (alicuota.getFase() == null) {
            Fase heredada = alicuota.getMuestraPadre() != null ? alicuota.getMuestraPadre().getFase() : null;
            alicuota.setFase(heredada != null ? heredada : faseService.getActivaOrNull());
        }

        return muestraRepository.save(alicuota);
    }

    @Transactional
    public Muestra update(Long id, Double valor, String unidad,
                          LocalDateTime fechaRecoleccion, String observaciones,
                          Long idPosicionCaja) {
        Muestra muestraBD = muestraRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));
        institucionContextService.verificarPertenece(muestraBD.getInstitucion());

        if (muestraBD.getEstadoMuestra() == EstadoMuestra.PRESTADA) {
            throw new ObjConflictException(
                    "La muestra está en tránsito hacia otra institución. No se puede editar mientras esté prestada.");
        }

        // Gestión de posición en caja
        Long idPosActual = muestraBD.getPosicionCaja() != null ? muestraBD.getPosicionCaja().getId() : null;

        if (idPosicionCaja != null && !idPosicionCaja.equals(idPosActual)) {
            PosicionCaja nuevaPos = posicionCajaRepository.findById(idPosicionCaja)
                    .orElseThrow(() -> new ObjNotFoundException("La posición de caja especificada no existe"));
            // La misma validación que hace asignarPosicion. Sin ella se podía
            // ocupar un hueco del biobanco de otra institución pasando su id: el
            // hueco quedaba tomado para siempre —su dueño no puede liberarlo ni
            // borrar la caja— y el visor 3D le mostraba una etiqueta ajena.
            Institucion instPos = nuevaPos.getCaja().getInstitucion();
            if (muestraBD.getInstitucionActual() == null
                    || !instPos.getId().equals(muestraBD.getInstitucionActual().getId())) {
                throw new ValidationException(
                        "La posición seleccionada pertenece a una institución diferente "
                        + "a la que tiene la muestra actualmente.");
            }
            if (Boolean.TRUE.equals(nuevaPos.getOcupada())) {
                throw new ObjConflictException("La posición de caja destino ya está ocupada");
            }
            if (idPosActual != null) {
                PosicionCaja posAnterior = posicionCajaRepository.findById(idPosActual).orElse(null);
                if (posAnterior != null) { posAnterior.setOcupada(false); posicionCajaRepository.save(posAnterior); }
            }
            nuevaPos.setOcupada(true);
            posicionCajaRepository.save(nuevaPos);
            muestraBD.setPosicionCaja(nuevaPos);
            muestraBD.setEstadoMuestra(EstadoMuestra.EN_BIOBANCO);
        } else if (idPosicionCaja == null && idPosActual != null) {
            PosicionCaja posAnterior = posicionCajaRepository.findById(idPosActual).orElse(null);
            if (posAnterior != null) { posAnterior.setOcupada(false); posicionCajaRepository.save(posAnterior); }
            muestraBD.setPosicionCaja(null);
            if (muestraBD.getEstadoMuestra() == EstadoMuestra.EN_BIOBANCO) {
                muestraBD.setEstadoMuestra(EstadoMuestra.SIN_POSICION);
            }
        }

        // ── Validación de volumen (Punto 5) ──────────────────────────────────
        if (valor != null && valor < 0) {
            throw new ValidationException("El volumen no puede ser negativo.");
        }

        double valorAnterior = muestraBD.getValor() != null ? muestraBD.getValor() : 0.0;
        double valorNuevo = valor != null ? valor : 0.0;
        Muestra padre = muestraBD.getMuestraPadre();

        if (padre != null && muestraBD.isMaterializada()) {
            if (unidad != null && padre.getUnidad() != null
                    && !unidad.equalsIgnoreCase(padre.getUnidad())) {
                throw new ValidationException(
                        "La unidad de la alícuota debe coincidir con la de su padre ("
                        + padre.getUnidad() + ").");
            }

            double delta = PlanificadorAlicuotas.restar(valorNuevo, valorAnterior);
            if (delta > 0) {
                double disponiblePadre = padre.getValorDisponible() != null
                        ? padre.getValorDisponible() : 0.0;
                if (PlanificadorAlicuotas.mayorQue(delta, disponiblePadre)) {
                    throw new ValidationException(
                            "No hay volumen suficiente en la muestra padre ("
                            + PlanificadorAlicuotas.fmt(disponiblePadre) + " "
                            + (padre.getUnidad() != null ? padre.getUnidad() : "")
                            + " disponible). Se requieren "
                            + PlanificadorAlicuotas.fmt(delta) + " adicionales.");
                }
                padre.setValor(PlanificadorAlicuotas.restar(
                        padre.getValor() != null ? padre.getValor() : 0.0, delta));
                padre.setFechaActualizacion(Timestamp.valueOf(LocalDateTime.now()));
                muestraRepository.save(padre);
            } else if (delta < 0) {
                boolean padreRetirada = padre.getEstadoMuestra() == EstadoMuestra.BAJA
                        || padre.isAgotada();
                if (!padreRetirada) {
                    double devolver = Math.abs(delta);
                    padre.setValor(PlanificadorAlicuotas.sumar(
                            padre.getValor() != null ? padre.getValor() : 0.0, devolver));
                    padre.setFechaActualizacion(Timestamp.valueOf(LocalDateTime.now()));
                    muestraRepository.save(padre);
                }
            }
        }

        muestraBD.setValor(valor);
        muestraBD.setUnidad(unidad);
        muestraBD.setFechaRecoleccion(fechaRecoleccion);
        muestraBD.setObservaciones(observaciones);
        muestraBD.setFechaActualizacion(Timestamp.valueOf(LocalDateTime.now()));

        Muestra saved = muestraRepository.save(muestraBD);

        BeanUser usuario = institucionContextService.getUsuarioActual();
        materializacionService.sellarAgotamientoSiProcede(saved, usuario);
        if (padre != null) {
            materializacionService.sellarAgotamientoSiProcede(padre, usuario);
        }

        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Muestra muestra = muestraRepository.findById(id)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));
        institucionContextService.verificarPertenece(muestra.getInstitucion());

        if (muestra.getEstadoMuestra() == EstadoMuestra.PRESTADA) {
            throw new ObjConflictException("No se puede eliminar una muestra en tránsito hacia otra institución.");
        }

        // Bloquear eliminación si la muestra tiene historial de traslados (cadena de custodia)
        if (trasladoMuestraRepository.existsByMuestra_Id(id)) {
            throw new ObjConflictException(
                    "No se puede eliminar la muestra porque tiene historial de préstamos. "
                    + "La cadena de custodia debe preservarse.");
        }

        // Una alícuota ya ubicada descontó volumen de su padre, y ese descuento
        // no se revierte —no se puede despipetear—. Borrar su registro dejaría a
        // la padre con menos volumen del que puede justificar. Es la misma regla
        // que se aplica al borrar la padre en cascada, aquí para la alícuota
        // suelta.
        if (muestra.getMuestraPadre() != null && muestra.isMaterializada()) {
            throw new ObjConflictException(
                    "No se puede eliminar la alícuota '" + muestra.getEtiqueta()
                    + "' porque ya fue ubicada y descontó "
                    + (muestra.getCantidadDescontadaPadre() != null
                        ? PlanificadorAlicuotas.fmt(muestra.getCantidadDescontadaPadre()) + " "
                          + (muestra.getUnidad() != null ? muestra.getUnidad() : "")
                        : "volumen")
                    + " de la muestra padre. Dé de baja la alícuota en lugar de eliminarla.");
        }

        Long idInst = institucionContextService.getIdInstitucionActual();
        List<Muestra> alicuotas = muestra.getAlicuotas();
        if (alicuotas != null) {
            for (Muestra alicuota : alicuotas) {
                // No permitir eliminar si alguna alícuota está prestada
                if (alicuota.getEstadoMuestra() == EstadoMuestra.PRESTADA) {
                    throw new ObjConflictException(
                            "No se puede eliminar la muestra porque la alícuota '"
                                    + alicuota.getEtiqueta() + "' está en préstamo activo.");
                }
                if (trasladoMuestraRepository.existsByMuestra_Id(alicuota.getId())) {
                    throw new ObjConflictException(
                            "No se puede eliminar la muestra porque la alícuota '"
                                    + alicuota.getEtiqueta() + "' tiene historial de préstamos.");
                }
                // No permitir eliminar si alguna alícuota pertenece a otra institución
                if (!alicuota.getInstitucion().getId().equals(idInst)) {
                    throw new ObjConflictException(
                            "No se puede eliminar la muestra porque la alícuota '"
                                    + alicuota.getEtiqueta() + "' pertenece a la institución '"
                                    + alicuota.getInstitucion().getNombre() + "'.");
                }
                if (alicuota.getPosicionCaja() != null) {
                    throw new ObjConflictException(
                            "No se puede eliminar la muestra porque la alícuota '"
                                    + alicuota.getEtiqueta() + "' tiene posición asignada. "
                                    + "Libere todas las posiciones de las alícuotas antes de eliminar.");
                }
                // Una alícuota ya materializada representa líquido que salió del
                // tubo padre. Borrar el registro no lo devuelve: la contabilidad
                // quedaría descuadrada sin rastro de por qué.
                if (alicuota.isMaterializada()) {
                    throw new ObjConflictException(
                            "No se puede eliminar la muestra porque la alícuota '"
                                    + alicuota.getEtiqueta() + "' ya fue ubicada y descontó volumen "
                                    + "de la muestra padre. Dé de baja la muestra en lugar de eliminarla.");
                }
            }
        }

        // Eliminar dependencias de cada alícuota y luego las alícuotas mismas
        if (alicuotas != null && !alicuotas.isEmpty()) {
            for (Muestra alicuota : alicuotas) {
                eliminarDependencias(alicuota.getId());
            }
            muestraRepository.deleteAll(alicuotas);
        }

        // Eliminar dependencias de la muestra padre
        eliminarDependencias(muestra.getId());

        // Liberar posición de la muestra padre si la tiene
        if (muestra.getPosicionCaja() != null) {
            PosicionCaja pos = posicionCajaRepository.findById(muestra.getPosicionCaja().getId()).orElse(null);
            if (pos != null) {
                pos.setOcupada(false);
                posicionCajaRepository.save(pos);
            }
        }

        muestraRepository.delete(muestra);
    }

    private void eliminarDependencias(Long idMuestra) {
        historialCambioMuestraRepository.deleteAllByMuestra_Id(idMuestra);
        estudioMuestraRepository.deleteAllByMuestra_Id(idMuestra);
        muestraDocumentoRepository.deleteAllByMuestra_Id(idMuestra);
        muestraTipoInstitucionRepository.deleteAllByMuestra_Id(idMuestra);
    }

    /**
     * Asigna o mueve una muestra a una nueva posición dentro del biobanco.
     * Valida que la posición pertenezca a la misma institución que la muestra.
     */
    @Transactional
    public Muestra asignarPosicion(Long idMuestra, Long idPosicionCaja, String motivo) {
        Muestra muestra = muestraRepository.findById(idMuestra)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));

        if (muestra.getEstadoMuestra() == EstadoMuestra.PRESTADA) {
            throw new ObjConflictException("No se puede asignar posición a una muestra prestada a otra institución.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.ENTREGADA) {
            throw new ObjConflictException("No se puede ubicar una muestra entregada a un colaborador; registra antes su devolución.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.CONSUMIDA) {
            throw new ObjConflictException("La muestra está consumida y ya no existe físicamente para ubicarse.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.BAJA) {
            throw new ObjConflictException("La muestra está dada de baja.");
        }
        if (PlanificadorAlicuotas.agotado(muestra.getValor())) {
            throw new ValidationException(
                    "No se puede ubicar una muestra sin volumen (volumen actual: "
                    + PlanificadorAlicuotas.fmt(muestra.getValor()) + ").");
        }

        PosicionCaja nuevaPos = posicionCajaRepository.findById(idPosicionCaja)
                .orElseThrow(() -> new ObjNotFoundException("Posición de caja no encontrada: " + idPosicionCaja));

        // Una caja desactivada está fuera de uso: meter algo dentro la reabre por
        // la puerta de atrás. confirmarRecepcion ya lo comprobaba; aquí faltaba.
        if (!Boolean.TRUE.equals(nuevaPos.getCaja().getActivo())) {
            throw new ObjConflictException(
                    "La caja '" + nuevaPos.getCaja().getCodigoCaja() + "' está desactivada; "
                    + "no se pueden colocar muestras en ella.");
        }

        // Validar que la posición pertenece al biobanco de la institucionActual
        Institucion instPos = nuevaPos.getCaja().getInstitucion();
        if (!instPos.getId().equals(muestra.getInstitucionActual().getId())) {
            throw new ValidationException(
                    "La posición seleccionada pertenece a una institución diferente a la que tiene la muestra actualmente.");
        }

        if (Boolean.TRUE.equals(nuevaPos.getOcupada())) {
            throw new ObjConflictException("La posición de caja seleccionada ya está ocupada.");
        }

        // Liberar posición anterior
        if (muestra.getPosicionCaja() != null) {
            PosicionCaja posAnterior = posicionCajaRepository.findById(muestra.getPosicionCaja().getId())
                    .orElse(null);
            if (posAnterior != null) {
                posAnterior.setOcupada(false);
                posicionCajaRepository.save(posAnterior);
            }
        }

        // Asignar nueva
        nuevaPos.setOcupada(true);
        posicionCajaRepository.save(nuevaPos);

        muestra.setPosicionCaja(nuevaPos);
        muestra.setEstadoMuestra(EstadoMuestra.EN_BIOBANCO);
        muestra.setFechaActualizacion(Timestamp.valueOf(LocalDateTime.now()));

        return muestraRepository.save(muestra);
    }

    /**
     * Libera la posición física de la muestra (sin moverla a otra).
     */
    @Transactional
    public Muestra liberarPosicion(Long idMuestra, String motivo) {
        // El hueco es de quien tiene la muestra en la mano, así que el permiso para
        // vaciarlo también. Sin esta comprobación se podía sacar de su caja una
        // muestra de otra institución con solo pasar su id.
        Muestra muestra = getByIdComoTenedor(idMuestra);

        if (muestra.getEstadoMuestra() == EstadoMuestra.PRESTADA) {
            throw new ObjConflictException("No se puede liberar la posición de una muestra en préstamo.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.BAJA) {
            throw new ObjConflictException("No se puede liberar la posición de una muestra dada de baja.");
        }
        if (muestra.getPosicionCaja() == null) {
            throw new ObjConflictException("La muestra no tiene posición asignada.");
        }

        PosicionCaja pos = posicionCajaRepository.findById(muestra.getPosicionCaja().getId())
                .orElse(null);
        if (pos != null) {
            pos.setOcupada(false);
            posicionCajaRepository.save(pos);
        }

        muestra.setPosicionCaja(null);
        muestra.setEstadoMuestra(EstadoMuestra.SIN_POSICION);
        muestra.setFechaActualizacion(Timestamp.valueOf(LocalDateTime.now()));

        return muestraRepository.save(muestra);
    }

    /**
     * Marca la muestra como {@link EstadoMuestra#BAJA} de manera irreversible.
     * Solo la institución propietaria puede darla de baja. Libera la posición
     * si tenía una asignada y registra el evento en el historial. No se puede
     * dar de baja una muestra en tránsito (PRESTADA) — hay que devolverla o
     * cancelar el préstamo primero.
     */
    @Transactional
    public Muestra darDeBaja(Long idMuestra, String motivo, String uuidUsuario) {
        if (motivo == null || motivo.isBlank()) {
            throw new ValidationException("El motivo de la baja es obligatorio.");
        }
        Muestra muestra = muestraRepository.findById(idMuestra)
                .orElseThrow(() -> new ObjNotFoundException("No se encontró la muestra"));

        Long idInst = institucionContextService.getIdInstitucionActual();
        if (muestra.getInstitucion() == null || !idInst.equals(muestra.getInstitucion().getId())) {
            throw new ObjConflictException(
                    "Solo la institución propietaria puede dar de baja esta muestra.");
        }

        if (muestra.getEstadoMuestra() == EstadoMuestra.BAJA) {
            throw new ObjConflictException("La muestra ya está dada de baja.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.PRESTADA) {
            throw new ObjConflictException(
                    "No se puede dar de baja una muestra en tránsito. "
                    + "Cancela o completa el préstamo primero.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.ENTREGADA) {
            throw new ObjConflictException(
                    "No se puede dar de baja una muestra entregada a un colaborador. "
                    + "Registra antes su devolución o márcala como consumida.");
        }
        if (muestra.getEstadoMuestra() == EstadoMuestra.CONSUMIDA) {
            throw new ObjConflictException(
                    "La muestra está consumida (entregada y no regresó): es un estado terminal y no se da de baja. "
                    + "Sus estudios pendientes aún pueden capturarse.");
        }

        // Las alícuotas sin ubicar son una promesa contra esta muestra: darla de
        // baja las dejaría creadas y sin respaldo, y su materialización posterior
        // intentaría descontar de un tubo descartado.
        long pendientes = muestraRepository.countByMuestraPadre_IdAndFechaMaterializacionIsNull(idMuestra);
        if (pendientes > 0) {
            throw new ObjConflictException(
                    "No se puede dar de baja: hay " + pendientes + " alícuota(s) de esta muestra "
                    + "pendientes de ubicar. Ubíquelas o elimínelas antes de dar de baja la muestra padre.");
        }

        // Ser la dueña no basta: hay que tenerla. Una muestra ya recibida por
        // otra institución no está en PRESTADA sino en su biobanco, así que la
        // comprobación de arriba no la alcanzaba y la propietaria podía darla de
        // baja a distancia. Eso liberaba el hueco en el biobanco ajeno sin
        // avisar —dejándolo reutilizable con el tubo aún dentro— y la devolución
        // posterior borraba la baja al reescribir el estado.
        if (muestra.getInstitucionActual() == null
                || !idInst.equals(muestra.getInstitucionActual().getId())) {
            String donde = muestra.getInstitucionActual() != null
                    ? muestra.getInstitucionActual().getNombre() : "otra institución";
            throw new ObjConflictException(
                    "La muestra está en " + donde + ". Solo se puede dar de baja "
                    + "cuando está en tu biobanco: recupérala primero.");
        }

        BeanUser usuario = userRepository.findByUUID(uuidUsuario)
                .orElseThrow(() -> new ObjNotFoundException("Usuario no encontrado: " + uuidUsuario));

        // Liberar la posición física si tenía una asignada
        if (muestra.getPosicionCaja() != null) {
            PosicionCaja pos = posicionCajaRepository.findById(muestra.getPosicionCaja().getId())
                    .orElse(null);
            if (pos != null) {
                pos.setOcupada(false);
                posicionCajaRepository.save(pos);
            }
            muestra.setPosicionCaja(null);
        }

        EstadoMuestra estadoAnterior = muestra.getEstadoMuestra();
        muestra.setEstadoMuestra(EstadoMuestra.BAJA);
        muestra.setFechaActualizacion(Timestamp.valueOf(LocalDateTime.now()));
        Muestra saved = muestraRepository.save(muestra);

        historialCambioMuestraService.registrarEvento(saved, usuario,
                TipoEventoMuestra.MUESTRA_DADA_BAJA,
                estadoAnterior != null ? estadoAnterior.name() : null,
                EstadoMuestra.BAJA.name(),
                motivo, null);

        return saved;
    }
}
