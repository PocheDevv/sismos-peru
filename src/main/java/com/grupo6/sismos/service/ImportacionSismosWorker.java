/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.grupo6.sismos.service;

import com.grupo6.sismos.importacion.LectorCsv;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** HU-20: worker asíncrono que procesa el CSV en un hilo separado (patrón Service + Worker). */
@Service
public class ImportacionSismosWorker {

    private final ImportacionSismosService importacionService;

    public ImportacionSismosWorker(ImportacionSismosService importacionService) {
        this.importacionService = importacionService;
    }

    @Async("sismosTaskExecutor")
    public void procesar(String importacionId, List<LectorCsv.Linea> filas,
                         Map<String, Integer> indices, int totalColumnasEncabezado) {
        try {
            importacionService.marcarProcesando(importacionId, Thread.currentThread().getName());
            Set<String> codigosEnArchivo = new HashSet<>();
            for (LectorCsv.Linea fila : filas) {
                importacionService.procesarFila(importacionId, fila, indices, totalColumnasEncabezado, codigosEnArchivo);
            }
            importacionService.finalizar(importacionId);
        } catch (Exception error) {
            importacionService.marcarError(importacionId, error.getMessage());
        }
    }
}