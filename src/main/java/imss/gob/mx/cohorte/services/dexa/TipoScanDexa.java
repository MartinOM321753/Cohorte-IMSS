package imss.gob.mx.cohorte.services.dexa;

public enum TipoScanDexa {
    COLUMNA(".nts"),
    FEMUR(".ntf"),
    CUERPO(".ntb");

    private final String extension;

    TipoScanDexa(String extension) {
        this.extension = extension;
    }

    public String getExtension() {
        return extension;
    }

    public static TipoScanDexa desdeExtension(String nombreArchivo) {
        String lower = nombreArchivo.toLowerCase();
        if (lower.endsWith(".nts")) return COLUMNA;
        if (lower.endsWith(".ntf")) return FEMUR;
        if (lower.endsWith(".ntb")) return CUERPO;
        return null;
    }
}
