package com.grupo6.sismos.dto.usgs;

import java.time.LocalDateTime;

/**
 * HU-43: un sismo tal como lo publica la API del USGS (Servicio Geológico de los Estados Unidos).
 * La fecha ya viene convertida a la hora de Lima.
 */
public class SismoUsgs {

    /** Prefijo del código con el que el sismo se registra en nuestro sistema. */
    public static final String PREFIJO_CODIGO = "USGS-";

    private final String id;
    private final LocalDateTime fechaHora;
    private final Double magnitud;
    private final Double profundidad;
    private final String lugar;
    private final Double latitud;
    private final Double longitud;
    private final String url;
    private boolean registrado;

    public SismoUsgs(String id, LocalDateTime fechaHora, Double magnitud, Double profundidad,
                     String lugar, Double latitud, Double longitud, String url) {
        this.id = id;
        this.fechaHora = fechaHora;
        this.magnitud = magnitud;
        this.profundidad = profundidad;
        this.lugar = lugar;
        this.latitud = latitud;
        this.longitud = longitud;
        this.url = url;
    }

    /** Código que tendría el sismo en nuestro sistema (máximo 20 caracteres). */
    public String getCodigoSistema() {
        String codigo = (PREFIJO_CODIGO + id).toUpperCase(java.util.Locale.ROOT);
        return codigo.length() <= 20 ? codigo : codigo.substring(0, 20);
    }

    /** Lo usa el fragmento del mapa para decidir si dibuja el marcador. */
    public boolean isTieneCoordenadasValidas() {
        return latitud != null && longitud != null
                && latitud >= -90 && latitud <= 90 && longitud >= -180 && longitud <= 180;
    }

    public String getReferencia() {
        return lugar;
    }

    public String getId() { return id; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public Double getMagnitud() { return magnitud; }
    public Double getProfundidad() { return profundidad; }
    public String getLugar() { return lugar; }
    public Double getLatitud() { return latitud; }
    public Double getLongitud() { return longitud; }
    public String getUrl() { return url; }
    public boolean isRegistrado() { return registrado; }
    public void setRegistrado(boolean registrado) { this.registrado = registrado; }
}
