/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.grupo6.sismos.importacion;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SolicitudImportacionSismos {

    private final String id;
    private final String nombreArchivo;
    private final String usuarioSolicitante;
    private final LocalDateTime fechaSolicitud;
    private final int totalFilas;
    private volatile EstadoImportacionSismos estado;
    private volatile String hiloEjecutor = "En cola...";
    private volatile LocalDateTime fechaInicio;
    private volatile LocalDateTime fechaFin;
    private volatile String mensajeError;
    private int procesadas;
    private int exitosas;
    private int rechazadas;
    private final List<FilaRechazada> detalleRechazadas = Collections.synchronizedList(new ArrayList<>());

    public SolicitudImportacionSismos(String id, String nombreArchivo, String usuarioSolicitante, int totalFilas) {
        this.id = id;
        this.nombreArchivo = nombreArchivo;
        this.usuarioSolicitante = usuarioSolicitante;
        this.fechaSolicitud = LocalDateTime.now();
        this.totalFilas = totalFilas;
        this.estado = EstadoImportacionSismos.PENDIENTE;
    }

    public synchronized void incrementarProcesadas() { this.procesadas++; }
    public synchronized void incrementarExitosas() { this.exitosas++; }
    public synchronized void registrarRechazo(int linea, String codigo, String motivo) {
        this.rechazadas++;
        this.mensajeError = motivo;
        this.detalleRechazadas.add(new FilaRechazada(linea, codigo, motivo));
    }

    public String getId() { return id; }
    public String getNombreArchivo() { return nombreArchivo; }
    public String getUsuarioSolicitante() { return usuarioSolicitante; }
    public LocalDateTime getFechaSolicitud() { return fechaSolicitud; }
    public int getTotalFilas() { return totalFilas; }
    public EstadoImportacionSismos getEstado() { return estado; }
    public void setEstado(EstadoImportacionSismos estado) { this.estado = estado; }
    public String getHiloEjecutor() { return hiloEjecutor; }
    public void setHiloEjecutor(String hiloEjecutor) { this.hiloEjecutor = hiloEjecutor; }
    public LocalDateTime getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDateTime fechaInicio) { this.fechaInicio = fechaInicio; }
    public LocalDateTime getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDateTime fechaFin) { this.fechaFin = fechaFin; }
    public String getMensajeError() { return mensajeError; }
    public void setMensajeError(String mensajeError) { this.mensajeError = mensajeError; }
    public synchronized int getProcesadas() { return procesadas; }
    public synchronized int getExitosas() { return exitosas; }
    public synchronized int getRechazadas() { return rechazadas; }
    public List<FilaRechazada> getDetalleRechazadas() { return detalleRechazadas; }
}