package com.grupo6.sismos.controller;

import com.grupo6.sismos.entity.Usuario;
import com.grupo6.sismos.security.RolSistema;
import com.grupo6.sismos.service.UsuarioService;
import com.grupo6.sismos.web.error.ReglaNegocioException;
import com.grupo6.sismos.web.form.UsuarioForm;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("usuarios", usuarioService.listar());
        return "usuarios/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        cargarFormulario(model, new UsuarioForm(), null);
        return "usuarios/formulario";
    }

    @PostMapping
    public String registrar(@Valid @ModelAttribute("usuarioForm") UsuarioForm form, BindingResult errores,
                            Model model, RedirectAttributes redirect) {
        validarPassword(form, errores);
        if (!errores.hasErrors()) {
            try {
                Usuario usuario = usuarioService.registrar(form);
                redirect.addFlashAttribute("exito", "Usuario " + usuario.getUsername() + " registrado correctamente.");
                return "redirect:/usuarios";
            } catch (ReglaNegocioException error) {
                Errores.registrar(errores, error);
            }
        }
        cargarFormulario(model, form, null);
        return "usuarios/formulario";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        Usuario usuario = usuarioService.buscarPorId(id);
        cargarFormulario(model, usuarioService.formDe(usuario), usuario);
        return "usuarios/formulario";
    }

    @PostMapping("/{id}")
    public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("usuarioForm") UsuarioForm form,
                             BindingResult errores, Authentication sesion, Model model,
                             RedirectAttributes redirect) {
        Usuario usuario = usuarioService.buscarPorId(id);
        form.setUsername(usuario.getUsername());
        if (form.getPassword() != null && !form.getPassword().isEmpty()) {
            validarPassword(form, errores);
        }
        if (!errores.hasErrors()) {
            try {
                usuarioService.actualizar(id, form, sesion.getName());
                redirect.addFlashAttribute("exito", "Usuario " + usuario.getUsername() + " actualizado correctamente.");
                return "redirect:/usuarios";
            } catch (ReglaNegocioException error) {
                Errores.registrar(errores, error);
            }
        }
        cargarFormulario(model, form, usuario);
        return "usuarios/formulario";
    }

    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, Authentication sesion, RedirectAttributes redirect) {
        try {
            Usuario usuario = usuarioService.cambiarEstado(id, sesion.getName());
            redirect.addFlashAttribute("exito", "Usuario " + usuario.getUsername()
                    + (usuario.isActivo() ? " activado." : " desactivado."));
        } catch (ReglaNegocioException error) {
            redirect.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/usuarios";
    }

    private void validarPassword(UsuarioForm form, BindingResult errores) {
        String error = usuarioService.errorPassword(form.getPassword());
        if (error != null && !errores.hasFieldErrors("password")) {
            errores.rejectValue("password", "regla", error);
        }
    }

    private void cargarFormulario(Model model, UsuarioForm form, Usuario usuario) {
        model.addAttribute("usuarioForm", form);
        model.addAttribute("usuario", usuario);
        model.addAttribute("roles", RolSistema.values());
    }
}
