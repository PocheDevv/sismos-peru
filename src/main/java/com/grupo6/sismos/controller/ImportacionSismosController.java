/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.grupo6.sismos.controller;

import com.grupo6.sismos.dto.importacion.EstadoImportacionSismosDto;
import com.grupo6.sismos.importacion.LectorCsv;
import com.grupo6.sismos.service.ImportacionSismosService;
import com.grupo6.sismos.service.ImportacionSismosWorker;
import com.grupo6.sismos.web.error.ReglaNegocioException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** HU-20: controlador para la importación concurrente del histórico de sismos. */
@Controller
@RequestMapping("/importacion-sismos")
public class ImportacionSismosController {

    private final ImportacionSismosService importacionService;
    private final ImportacionSismosWorker worker;

    public ImportacionSismosController(ImportacionSismosService importacionService,
                                       ImportacionSismosWorker worker) {
        this.importacionService = importacionService;
        this.worker = worker;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("importaciones", importacionService.listarRecientes());
        return "importacion/sismos";
    }

    @PostMapping
    public String importar(@RequestParam(value = "archivo", required = false) MultipartFile archivo,
                           Authentication authentication,
                           RedirectAttributes redirect) {
        if (archivo == null || archivo.isEmpty()) {
            redirect.addFlashAttribute("error", "Seleccione un archivo CSV no vacío.");
            return "redirect:/importacion-sismos";
        }
        String nombreArchivo = archivo.getOriginalFilename() == null ? "" : archivo.getOriginalFilename();
        if (!nombreArchivo.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            redirect.addFlashAttribute("error", "El archivo debe tener la extensión .csv.");
            return "redirect:/importacion-sismos";
        }
        try {
            byte[] contenido = archivo.getBytes();
            List<LectorCsv.Linea> lineas = LectorCsv.leer(new ByteArrayInputStream(contenido));
            if (lineas.isEmpty()) {
                redirect.addFlashAttribute("error", "El archivo CSV está vacío.");
                return "redirect:/importacion-sismos";
            }
            Map<String, Integer> indices = importacionService.validarEncabezado(lineas.get(0).columnas());
            List<LectorCsv.Linea> filas = lineas.subList(1, lineas.size());
            if (filas.isEmpty()) {
                redirect.addFlashAttribute("error", "El archivo no contiene filas de sismos.");
                return "redirect:/importacion-sismos";
            }

            String usuario = authentication != null ? authentication.getName() : "sistema";
            String id = importacionService.registrarSolicitud(nombreArchivo, usuario, filas.size());
            worker.procesar(id, filas, indices, lineas.get(0).columnas().size());

            redirect.addFlashAttribute("exito",
                    "La importación de \"" + nombreArchivo + "\" fue enviada a la cola en segundo plano. Puede continuar trabajando.");
        } catch (IOException error) {
            redirect.addFlashAttribute("error", "No se pudo leer el archivo cargado.");
        } catch (ReglaNegocioException error) {
            redirect.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/importacion-sismos";
    }

    @GetMapping("/{id}/estado")
    @ResponseBody
    public ResponseEntity<EstadoImportacionSismosDto> estado(@PathVariable String id) {
        return ResponseEntity.ok(importacionService.consultarEstado(id));
    }

    @GetMapping("/plantilla")
    public ResponseEntity<byte[]> descargarPlantilla() {
        String csv = """
                codigo,fecha_hora,magnitud,profundidad,latitud,longitud,ubigeo,tipo_alerta,estacion,intensidad,referencia
                SIS-HIST-001,2025-11-10 08:15,4.8,42.5,-12.0464,-77.0428,150101,PREV,,III (MM),30 km al oeste de Lima
                SIS-HIST-002,2025-11-12 14:20,5.6,35.0,-16.4090,-71.5375,040101,ALER,,V (MM),45 km al sur de Arequipa
                """;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sismos_historico_plantilla.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}