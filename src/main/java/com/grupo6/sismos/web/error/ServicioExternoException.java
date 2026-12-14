package com.grupo6.sismos.web.error;

/** HU-43: el servicio externo (API del USGS) no respondió o respondió con datos que no se pueden leer. */
public class ServicioExternoException extends RuntimeException {

    public ServicioExternoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
