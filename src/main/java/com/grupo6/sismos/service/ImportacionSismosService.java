/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.grupo6.sismos.service;

import com.grupo6.sismos.dto.importacion.EstadoImportacionSismosDto;
import com.grupo6.sismos.entity.EstacionMonitoreo;
import com.grupo6.sismos.entity.TipoAlerta;
import com.grupo6.sismos.entity.Ubigeo;
import com.grupo6.sismos.importacion.EstadoImportacionSismos;
import com.grupo6.sismos.importacion.LectorCsv;
import com.grupo6.sismos.importacion.SolicitudImportacionSismos;
import com.grupo6.sismos.repository.EstacionMonitoreoRepository;
import com.grupo6.sismos.repository.TipoAlertaRepository;
import com.grupo6.sismos.repository.UbigeoRepository;
import com.grupo6.sismos.web.error.RecursoNoEncontradoException;
import com.grupo6.sismos.web.error.ReglaNegocioException;
import com.grupo6.sismos.web.form.SismoForm;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class ImportacionSismosService {

    public static final List<String> COLUMNAS_OBLIGATORIAS = List.of(
            "codigo", "fecha_hora", "magnitud", "profundidad", "latitud", "longitud", "ubigeo", "tipo_alerta");

    private static final List<DateTimeFormatter> FORMATOS_FECHA = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));

    private final Map<String, SolicitudImportacionSismos> solicitudes = new ConcurrentHashMap<>();

    private final Validator validator;
    private final SismoService sismoService;
    private final UbigeoRepository ubigeoRepository;
    private final TipoAlertaRepository tipoAlertaRepository;
    private final EstacionMonitoreoRepository estacionRepository;

    public ImportacionSismosService(Validator validator, SismoService sismoService,
                                    UbigeoRepository ubigeoRepository, TipoAlertaRepository tipoAlertaRepository,
                                    EstacionMonitoreoRepository estacionRepository) {
        this.validator = validator;
        this.sismoService = sismoService;
        this.ubigeoRepository = ubigeoRepository;
        this.tipoAlertaRepository = tipoAlertaRepository;
        this.estacionRepository = estacionRepository;
    }

    public String registrarSolicitud(String archivo, String usuario, int totalFilas) {
        String id = UUID.randomUUID().toString();
        SolicitudImportacionSismos solicitud = new SolicitudImportacionSismos(id, archivo, usuario, totalFilas);
        solicitudes.put(id, solicitud);
        return id;
    }

    public List<EstadoImportacionSismosDto> listarRecientes() {
        return solicitudes.values().stream()
                .sorted(Comparator.comparing(SolicitudImportacionSismos::getFechaSolicitud).reversed())
                .limit(20)
                .map(EstadoImportacionSismosDto::desde)
                .toList();
    }

    public EstadoImportacionSismosDto consultarEstado(String id) {
        return EstadoImportacionSismosDto.desde(buscar(id));
    }

    public void marcarProcesando(String id, String nombreHilo) {
        SolicitudImportacionSismos solicitud = buscar(id);
        solicitud.setEstado(EstadoImportacionSismos.PROCESANDO);
        solicitud.setHiloEjecutor(nombreHilo);
        solicitud.setFechaInicio(LocalDateTime.now());
    }

    /**
     * Procesa una fila. No abre una transacción propia: cada sismo se guarda en la transacción de
     * SismoService.registrar, así una fila rechazada (por ejemplo, un código ya registrado) se deshace
     * sola y no detiene el resto de la importación.
     */
    public void procesarFila(String importacionId, LectorCsv.Linea linea,
                             Map<String, Integer> indices, int totalColumnasEncabezado,
                             Set<String> codigosEnArchivo) {
        SolicitudImportacionSismos solicitud = buscar(importacionId);
        solicitud.incrementarProcesadas();
        String codigo = valor(linea, indices, "codigo");

        try {
            if (linea.columnas().size() != totalColumnasEncabezado) {
                throw new ReglaNegocioException("fila",
                        "La fila tiene " + linea.columnas().size() + " columnas y el encabezado " + totalColumnasEncabezado + ".");
            }
            if (!codigo.isEmpty() && !codigosEnArchivo.add(codigo.toUpperCase(Locale.ROOT))) {
                throw new ReglaNegocioException("codigo", "El código está repetido dentro del archivo.");
            }

            SismoForm form = construirYValidarForm(linea, indices);
            sismoService.registrar(form);
            solicitud.incrementarExitosas();
        } catch (ReglaNegocioException error) {
            solicitud.registrarRechazo(linea.numero(), codigo, resumir(error.getMessage()));
        } catch (DataAccessException error) {
            solicitud.registrarRechazo(linea.numero(), codigo, "Error de integridad al guardar en base de datos.");
        } catch (RuntimeException error) {
            solicitud.registrarRechazo(linea.numero(), codigo, resumir(error.getMessage()));
        }
    }

    public void finalizar(String id) {
        SolicitudImportacionSismos solicitud = buscar(id);
        solicitud.setFechaFin(LocalDateTime.now());
        solicitud.setEstado(solicitud.getRechazadas() == 0
                ? EstadoImportacionSismos.COMPLETADO
                : EstadoImportacionSismos.COMPLETADO_CON_ERRORES);
    }

    public void marcarError(String id, String mensaje) {
        SolicitudImportacionSismos solicitud = buscar(id);
        solicitud.setEstado(EstadoImportacionSismos.ERROR);
        solicitud.setFechaFin(LocalDateTime.now());
        solicitud.setMensajeError(resumir(mensaje));
    }

    public Map<String, Integer> validarEncabezado(List<String> encabezado) {
        Map<String, Integer> indices = new HashMap<>();
        for (int i = 0; i < encabezado.size(); i++) {
            indices.put(encabezado.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        List<String> faltantes = COLUMNAS_OBLIGATORIAS.stream().filter(c -> !indices.containsKey(c)).toList();
        if (!faltantes.isEmpty()) {
            throw new ReglaNegocioException("archivo",
                    "Faltan columnas obligatorias: " + String.join(", ", faltantes) + ".");
        }
        return indices;
    }

    private SismoForm construirYValidarForm(LectorCsv.Linea linea, Map<String, Integer> indices) {
        SismoForm form = new SismoForm();
        form.setCodigo(valor(linea, indices, "codigo"));
        form.setFechaHora(parsearFechaHora(valor(linea, indices, "fecha_hora")));
        form.setMagnitud(parsearDecimal(valor(linea, indices, "magnitud"), "magnitud"));
        form.setProfundidad(parsearDecimal(valor(linea, indices, "profundidad"), "profundidad"));
        form.setLatitud(parsearDecimal(valor(linea, indices, "latitud"), "latitud"));
        form.setLongitud(parsearDecimal(valor(linea, indices, "longitud"), "longitud"));

        String codUbigeo = valor(linea, indices, "ubigeo");
        if (codUbigeo.isEmpty()) {
            throw new ReglaNegocioException("ubigeo", "El código de ubigeo es obligatorio.");
        }
        Ubigeo ubigeo = ubigeoRepository.findByCodigo(codUbigeo)
                .orElseThrow(() -> new ReglaNegocioException("ubigeo", "No existe el ubigeo con código " + codUbigeo + "."));
        form.setUbigeoId(ubigeo.getId());

        String codAlerta = valor(linea, indices, "tipo_alerta");
        if (codAlerta.isEmpty()) {
            throw new ReglaNegocioException("tipo_alerta", "El código de tipo de alerta es obligatorio.");
        }
        TipoAlerta alerta = tipoAlertaRepository.findByCodigoIgnoreCase(codAlerta)
                .orElseThrow(() -> new ReglaNegocioException("tipo_alerta", "No existe el tipo de alerta " + codAlerta + "."));
        form.setTipoAlertaId(alerta.getId());

        String codEstacion = valor(linea, indices, "estacion");
        if (!codEstacion.isEmpty()) {
            EstacionMonitoreo estacion = estacionRepository.findByCodigoIgnoreCase(codEstacion)
                    .orElseThrow(() -> new ReglaNegocioException("estacion", "No existe la estación " + codEstacion + "."));
            form.setEstacionId(estacion.getId());
        }

        String intensidad = valor(linea, indices, "intensidad");
        form.setIntensidad(intensidad.isEmpty() ? null : intensidad);

        String referencia = valor(linea, indices, "referencia");
        form.setReferencia(referencia.isEmpty() ? null : referencia);

        Set<ConstraintViolation<SismoForm>> errores = validator.validate(form);
        if (!errores.isEmpty()) {
            String mensajes = errores.stream()
                    .sorted(Comparator.comparing(e -> e.getPropertyPath().toString()))
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.joining(" "));
            throw new ReglaNegocioException(null, mensajes);
        }
        return form;
    }

    private LocalDateTime parsearFechaHora(String texto) {
        if (texto.isEmpty()) return null;
        for (DateTimeFormatter fmt : FORMATOS_FECHA) {
            try {
                return LocalDateTime.parse(texto, fmt);
            } catch (DateTimeParseException ignored) {
            }
        }
        throw new ReglaNegocioException("fecha_hora",
                "Formato de fecha inválido (\"" + texto + "\"). Use yyyy-MM-dd HH:mm o yyyy-MM-ddTHH:mm.");
    }

    private Double parsearDecimal(String texto, String campo) {
        if (texto.isEmpty()) return null;
        try {
            return Double.valueOf(texto.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException(campo, "El valor de " + campo + " (\"" + texto + "\") no es numérico.");
        }
    }

    private String valor(LectorCsv.Linea linea, Map<String, Integer> indices, String columna) {
        Integer idx = indices.get(columna);
        if (idx == null || idx >= linea.columnas().size()) return "";
        return linea.columnas().get(idx).trim();
    }

    private SolicitudImportacionSismos buscar(String id) {
        SolicitudImportacionSismos solicitud = solicitudes.get(id);
        if (solicitud == null) {
            throw new RecursoNoEncontradoException("No existe la importación solicitada.");
        }
        return solicitud;
    }

    private String resumir(String mensaje) {
        if (mensaje == null || mensaje.isBlank()) return "Se produjo un error durante el procesamiento.";
        return mensaje.length() <= 500 ? mensaje : mensaje.substring(0, 500);
    }
}