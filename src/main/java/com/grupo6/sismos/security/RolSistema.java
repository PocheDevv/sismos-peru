package com.grupo6.sismos.security;

public enum RolSistema {
    ADMIN("Administrador"),
    ANALISTA_SISMICO("Analista sísmico"),
    EVALUADOR_DANOS("Evaluador de daños"),
    CONSULTA("Consulta");

    private final String etiqueta;

    RolSistema(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public static boolean esValido(String rol) {
        for (RolSistema valor : values()) {
            if (valor.name().equals(rol)) {
                return true;
            }
        }
        return false;
    }
}
