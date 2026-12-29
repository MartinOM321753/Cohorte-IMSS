package imss.gob.mx.cohorte.services.dexa;

import java.util.List;

public record ResultadoCargaDexa(
        int estudiosCreados,
        int resultadosGuardados,
        int archivosOmitidos,
        List<String> avisos
) {}
