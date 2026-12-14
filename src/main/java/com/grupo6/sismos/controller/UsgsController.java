package com.grupo6.sismos.controller;

import com.grupo6.sismos.dto.usgs.SismoUsgs;
import com.grupo6.sismos.service.UsgsService;
import com.grupo6.sismos.web.error.ServicioExternoException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** HU-43: sismos reales recientes del Perú consultados en vivo a la API del USGS. */
@Controller
@RequestMapping("/usgs")
public class UsgsController {

    private static final int DIAS_POR_DEFECTO = 30;
    private static final int DIAS_MAXIMOS = 366;

    private final UsgsService usgsService;

    public UsgsController(UsgsService usgsService) {
        this.usgsService = usgsService;
    }

    @GetMapping
    public String consultar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                            @RequestParam(required = false) Double magnitudMinima,
                            @RequestParam(required = false) Boolean soloPeru,
                            Model model) {
        List<String> avisos = new ArrayList<>();
        LocalDate hoy = LocalDate.now();
        if (hasta == null || hasta.isAfter(hoy)) hasta = hoy;
        if (desde == null) desde = hasta.minusDays(DIAS_POR_DEFECTO);
        if (desde.isAfter(hasta)) {
            avisos.add("La fecha Desde era posterior a Hasta; se usaron los últimos " + DIAS_POR_DEFECTO + " días.");
            desde = hasta.minusDays(DIAS_POR_DEFECTO);
        }
        if (ChronoUnit.DAYS.between(desde, hasta) > DIAS_MAXIMOS) {
            avisos.add("El periodo máximo es de un año; se consultó el último año hasta la fecha Hasta.");
            desde = hasta.minusDays(DIAS_MAXIMOS);
        }
        if (magnitudMinima == null) magnitudMinima = 4.0;
        if (magnitudMinima < 2.5 || magnitudMinima > 9) {
            avisos.add("La magnitud mínima debe estar entre 2.5 y 9; se usó 4.0.");
            magnitudMinima = 4.0;
        }
        boolean filtrarPeru = soloPeru == null || soloPeru;

        List<SismoUsgs> sismos = List.of();
        String errorServicio = null;
        try {
            sismos = usgsService.consultar(desde, hasta, magnitudMinima, filtrarPeru);
        } catch (ServicioExternoException error) {
            errorServicio = error.getMessage();
        }
        model.addAttribute("sismos", sismos);
        model.addAttribute("errorServicio", errorServicio);
        model.addAttribute("avisos", avisos);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("magnitudMinima", magnitudMinima);
        model.addAttribute("soloPeru", filtrarPeru);
        model.addAttribute("consultadoEn", LocalDateTime.now());
        model.addAttribute("registrados", sismos.stream().filter(SismoUsgs::isRegistrado).count());
        return "usgs/lista";
    }
}
