package com.grupo6.sismos.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.grupo6.sismos.dto.usgs.SismoUsgs;
import com.grupo6.sismos.entity.TipoAlerta;
import com.grupo6.sismos.repository.SismoRepository;
import com.grupo6.sismos.repository.TipoAlertaRepository;
import com.grupo6.sismos.web.error.ServicioExternoException;
import com.grupo6.sismos.web.form.SismoForm;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * HU-43: consume la API pública del USGS (FDSN Event Web Service, formato GeoJSON) para consultar
 * los sismos reales registrados en la zona del Perú. No necesita clave de acceso.
 * Documentación: https://earthquake.usgs.gov/fdsnws/event/1/
 */
@Service
public class UsgsService {

    /** Rectángulo que contiene al Perú (y su mar). */
    private static final double LATITUD_MIN = -18.4;
    private static final double LATITUD_MAX = 0.0;
    private static final double LONGITUD_MIN = -82.0;
    private static final double LONGITUD_MAX = -68.6;
    private static final int LIMITE = 200;
    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    private final RestClient restClient;
    private final SismoRepository sismoRepository;
    private final TipoAlertaRepository tipoAlertaRepository;

    public UsgsService(RestClient.Builder builder,
                       @Value("${usgs.api.url}") String urlApi,
                       @Value("${usgs.api.timeout-segundos:10}") int timeoutSegundos,
                       SismoRepository sismoRepository, TipoAlertaRepository tipoAlertaRepository) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(timeoutSegundos));
        fabrica.setReadTimeout(Duration.ofSeconds(timeoutSegundos));
        this.restClient = builder.baseUrl(urlApi).requestFactory(fabrica).build();
        this.sismoRepository = sismoRepository;
        this.tipoAlertaRepository = tipoAlertaRepository;
    }

    /**
     * Sismos del USGS entre dos fechas con magnitud mínima, del más reciente al más antiguo.
     * Con soloPeru se quedan solo los que el USGS ubica en el Perú (el rectángulo incluye países vecinos).
     */
    public List<SismoUsgs> consultar(LocalDate desde, LocalDate hasta, double magnitudMinima, boolean soloPeru) {
        JsonNode respuesta = llamar(uri -> uri
                .queryParam("format", "geojson")
                .queryParam("starttime", desde)
                .queryParam("endtime", hasta.plusDays(1))
                .queryParam("minlatitude", LATITUD_MIN)
                .queryParam("maxlatitude", LATITUD_MAX)
                .queryParam("minlongitude", LONGITUD_MIN)
                .queryParam("maxlongitude", LONGITUD_MAX)
                .queryParam("minmagnitude", magnitudMinima)
                .queryParam("orderby", "time")
                .queryParam("limit", LIMITE)
                .build());
        JsonNode features = respuesta == null ? null : respuesta.get("features");
        if (features == null || !features.isArray()) {
            throw new ServicioExternoException("El USGS respondió con un formato que no se pudo leer.", null);
        }
        List<SismoUsgs> sismos = new ArrayList<>();
        for (JsonNode feature : features) {
            SismoUsgs sismo = convertir(feature);
            if (sismo != null && (!soloPeru || esDelPeru(sismo))) {
                sismo.setRegistrado(sismoRepository.existsByCodigoIgnoreCase(sismo.getCodigoSistema()));
                sismos.add(sismo);
            }
        }
        return sismos;
    }

    /** Un sismo del USGS por su identificador (por ejemplo, us7000abcd). */
    public SismoUsgs buscar(String id) {
        if (id == null || !id.matches("^[A-Za-z0-9]{2,20}$")) {
            throw new ServicioExternoException("El identificador del sismo del USGS no es válido.", null);
        }
        SismoUsgs sismo = convertir(llamar(uri -> uri
                .queryParam("format", "geojson")
                .queryParam("eventid", id)
                .build()));
        if (sismo == null) {
            throw new ServicioExternoException("El USGS no devolvió datos para el sismo " + id + ".", null);
        }
        sismo.setRegistrado(sismoRepository.existsByCodigoIgnoreCase(sismo.getCodigoSistema()));
        return sismo;
    }

    /**
     * Formulario de registro precargado con los datos del USGS. La ubicación (ubigeo) la elige el
     * usuario, porque el USGS da coordenadas y no el distrito. La alerta se sugiere según la magnitud.
     */
    public SismoForm formularioDesde(SismoUsgs sismo) {
        SismoForm form = new SismoForm();
        form.setCodigo(sismo.getCodigoSistema());
        form.setFechaHora(sismo.getFechaHora());
        form.setMagnitud(sismo.getMagnitud());
        form.setProfundidad(sismo.getProfundidad() == null ? null : Math.max(0, redondear(sismo.getProfundidad(), 1)));
        form.setLatitud(sismo.getLatitud() == null ? null : redondear(sismo.getLatitud(), 4));
        form.setLongitud(sismo.getLongitud() == null ? null : redondear(sismo.getLongitud(), 4));
        String referencia = "USGS: " + (sismo.getLugar() == null ? sismo.getId() : sismo.getLugar());
        form.setReferencia(referencia.length() <= 150 ? referencia : referencia.substring(0, 150));
        tipoAlertaRepository.findByCodigoIgnoreCase(codigoAlertaSugerido(sismo.getMagnitud()))
                .map(TipoAlerta::getId)
                .ifPresent(form::setTipoAlertaId);
        return form;
    }

    private JsonNode llamar(java.util.function.Function<org.springframework.web.util.UriBuilder, java.net.URI> uri) {
        try {
            return restClient.get().uri(uri).retrieve().body(JsonNode.class);
        } catch (RestClientException error) {
            throw new ServicioExternoException(
                    "No se pudo consultar el servicio del USGS. Revise su conexión a internet e inténtelo más tarde.",
                    error);
        }
    }

    private SismoUsgs convertir(JsonNode feature) {
        if (feature == null || feature.get("properties") == null || feature.get("geometry") == null) {
            return null;
        }
        JsonNode p = feature.get("properties");
        JsonNode c = feature.get("geometry").get("coordinates");
        if (c == null || !c.isArray() || c.size() < 3 || p.get("time") == null || p.get("time").isNull()) {
            return null;
        }
        LocalDateTime fecha = LocalDateTime.ofInstant(Instant.ofEpochMilli(p.get("time").asLong()), ZONA_LIMA);
        return new SismoUsgs(
                feature.path("id").asText(),
                fecha,
                p.path("mag").isNumber() ? redondear(p.get("mag").asDouble(), 1) : null,
                c.get(2).isNumber() ? c.get(2).asDouble() : null,
                p.path("place").isTextual() ? p.get("place").asText() : null,
                c.get(1).asDouble(),
                c.get(0).asDouble(),
                p.path("url").isTextual() ? p.get("url").asText() : null);
    }

    private boolean esDelPeru(SismoUsgs sismo) {
        String lugar = sismo.getLugar();
        return lugar != null && lugar.toLowerCase().contains("peru");
    }

    private String codigoAlertaSugerido(Double magnitud) {
        if (magnitud == null || magnitud < 4) return "INFO";
        if (magnitud < 5) return "PREV";
        if (magnitud < 6) return "ALER";
        return "EMER";
    }

    private double redondear(double valor, int decimales) {
        double factor = Math.pow(10, decimales);
        return Math.round(valor * factor) / factor;
    }
}
