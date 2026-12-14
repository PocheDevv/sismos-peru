/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.grupo6.sismos.dto.importacion;

import com.grupo6.sismos.importacion.EstadoImportacionSismos;
import com.grupo6.sismos.importacion.FilaRechazada;
import com.grupo6.sismos.importacion.SolicitudImportacionSismos;
import java.time.LocalDateTime;
import java.util.List;

public record EstadoImportacionSismosDto(
        String id,
        String nombreArchivo,
        String usuarioSolicitante,
        EstadoImportacionSismos estado,
        String hiloEjecutor,
        int totalFilas,
        int procesadas,
        int exitosas,
        int rechazadas,
        int porcentaje,
        LocalDateTime fechaSolicitud,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        String mensajeError,
        List<FilaRechazada> detalleRechazadas
) {
    public static EstadoImportacionSismosDto desde(SolicitudImportacionSismos s) {
        int pct = s.getTotalFilas() <= 0
                ? (s.getEstado() == EstadoImportacionSismos.COMPLETADO
                        || s.getEstado() == EstadoImportacionSismos.COMPLETADO_CON_ERRORES ? 100 : 0)
                : Math.min(100, (int) ((s.getProcesadas() * 100.0) / s.getTotalFilas()));
        return new EstadoImportacionSismosDto(
                s.getId(),
                s.getNombreArchivo(),
                s.getUsuarioSolicitante(),
                s.getEstado(),
                s.getHiloEjecutor(),
                s.getTotalFilas(),
                s.getProcesadas(),
                s.getExitosas(),
                s.getRechazadas(),
                pct,
                s.getFechaSolicitud(),
                s.getFechaInicio(),
                s.getFechaFin(),
                s.getMensajeError(),
                List.copyOf(s.getDetalleRechazadas())
        );
    }
}