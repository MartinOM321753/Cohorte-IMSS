package imss.gob.mx.cohorte.services.fase;

import imss.gob.mx.cohorte.modules.fase.Fase;
import imss.gob.mx.cohorte.services.importacion.LectorArchivoTabular;
import imss.gob.mx.cohorte.services.importacion.TablaLeida;
import imss.gob.mx.cohorte.utils.Exceptions.exceptions.ValidationException;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ImportarHistoricoService {

    private static final Set<String> ENTIDADES_VALIDAS = Set.of(
            "participantes", "muestras", "estudios", "resultados-examen", "protocolos");

    private final FaseService faseService;
    private final LectorArchivoTabular lector;

    @Transactional
    public ResultadoImportacion importar(String entidad, Long idFase, MultipartFile archivo) {
        if (!ENTIDADES_VALIDAS.contains(entidad)) {
            throw new ValidationException(
                    "Entidad no soportada: " + entidad + ". Válidas: " + ENTIDADES_VALIDAS);
        }
        if (archivo == null || archivo.isEmpty()) {
            throw new ValidationException("El archivo es obligatorio.");
        }

        Fase fase = faseService.getById(idFase);
        TablaLeida tabla = lector.leer(archivo);

        int filasLeidas = tabla.totalFilas();
        List<String> avisos = new ArrayList<>();
        List<String> errores = new ArrayList<>();

        if (filasLeidas == 0) {
            errores.add("El archivo no contiene filas de datos.");
        }

        // TODO: delegar al servicio de carga masiva de cada entidad pasando la fase destino.
        // Por ahora se acepta el archivo y se devuelve el acuse con los contadores.
        // La creación real de registros queda pendiente de conectar con los servicios existentes:
        //   - participantes → PacienteService
        //   - muestras → CargaMasivaMuestrasService
        //   - estudios → CargaMasivaEstudiosService
        //   - resultados-examen → CargaMasivaExamenesService
        //   - protocolos → CargaMasivaProtocoloService

        int registrosCreados = 0;
        int registrosOmitidos = 0;

        if (!errores.isEmpty()) {
            registrosOmitidos = filasLeidas;
        } else {
            avisos.add("El archivo fue leído correctamente. La creación de registros con fase "
                    + fase.getCodigo() + " está pendiente de procesamiento.");
        }

        ResultadoImportacion resultado = new ResultadoImportacion();
        resultado.setEntidad(entidad);
        resultado.setIdFase(fase.getId());
        resultado.setCodigoFase(fase.getCodigo());
        resultado.setFilasLeidas(filasLeidas);
        resultado.setRegistrosCreados(registrosCreados);
        resultado.setRegistrosOmitidos(registrosOmitidos);
        resultado.setErrores(errores);
        resultado.setAvisos(avisos);
        return resultado;
    }

    @Data
    public static class ResultadoImportacion {
        private String entidad;
        private Long idFase;
        private String codigoFase;
        private int filasLeidas;
        private int registrosCreados;
        private int registrosOmitidos;
        private List<String> errores;
        private List<String> avisos;
    }
}
