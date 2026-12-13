package com.grupo6.sismos.service;

import com.grupo6.sismos.entity.EstadoRegistro;
import com.grupo6.sismos.entity.Usuario;
import com.grupo6.sismos.repository.UsuarioRepository;
import com.grupo6.sismos.security.RolSistema;
import com.grupo6.sismos.web.error.RecursoNoEncontradoException;
import com.grupo6.sismos.web.error.ReglaNegocioException;
import com.grupo6.sismos.web.form.UsuarioForm;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

    private static final int LONGITUD_MINIMA_PASSWORD = 8;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarioRepository.findAllByOrderByNombreAsc();
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el usuario solicitado."));
    }

    @Transactional
    public Usuario registrar(UsuarioForm form) {
        validarRolYEstado(form);
        validarPassword(form.getPassword());
        String username = form.getUsername().trim();
        if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
            throw new ReglaNegocioException("username", "El usuario " + username + " ya existe.");
        }
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setNombre(form.getNombre().trim());
        usuario.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        usuario.setRol(form.getRol());
        usuario.setEstado(form.getEstado());
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Usuario actualizar(Long id, UsuarioForm form, String usernameEnSesion) {
        validarRolYEstado(form);
        Usuario usuario = buscarPorId(id);
        boolean esUnoMismo = usuario.getUsername().equals(usernameEnSesion);
        if (esUnoMismo && !usuario.getRol().equals(form.getRol())) {
            throw new ReglaNegocioException("rol", "No puede cambiar su propio rol.");
        }
        if (esUnoMismo && !usuario.getEstado().equals(form.getEstado())) {
            throw new ReglaNegocioException("estado", "No puede desactivar su propia cuenta.");
        }
        validarUltimoAdministrador(usuario, form.getRol(), form.getEstado());
        if (form.getPassword() != null && !form.getPassword().isEmpty()) {
            validarPassword(form.getPassword());
            usuario.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        }
        usuario.setNombre(form.getNombre().trim());
        usuario.setRol(form.getRol());
        usuario.setEstado(form.getEstado());
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Usuario cambiarEstado(Long id, String usernameEnSesion) {
        Usuario usuario = buscarPorId(id);
        if (usuario.getUsername().equals(usernameEnSesion)) {
            throw new ReglaNegocioException(null, "No puede desactivar su propia cuenta.");
        }
        String nuevoEstado = usuario.isActivo() ? EstadoRegistro.INACTIVO : EstadoRegistro.ACTIVO;
        validarUltimoAdministrador(usuario, usuario.getRol(), nuevoEstado);
        usuario.setEstado(nuevoEstado);
        return usuarioRepository.save(usuario);
    }

    public UsuarioForm formDe(Usuario usuario) {
        UsuarioForm form = new UsuarioForm();
        form.setUsername(usuario.getUsername());
        form.setNombre(usuario.getNombre());
        form.setRol(usuario.getRol());
        form.setEstado(usuario.getEstado());
        return form;
    }

    private void validarRolYEstado(UsuarioForm form) {
        if (!RolSistema.esValido(form.getRol())) {
            throw new ReglaNegocioException("rol", "Seleccione un rol válido.");
        }
        if (!EstadoRegistro.esValido(form.getEstado())) {
            throw new ReglaNegocioException("estado", "El estado debe ser ACTIVO o INACTIVO.");
        }
    }

    public String errorPassword(String password) {
        if (password == null || password.length() < LONGITUD_MINIMA_PASSWORD) {
            return "La contraseña debe tener como mínimo " + LONGITUD_MINIMA_PASSWORD + " caracteres.";
        }
        return null;
    }

    private void validarPassword(String password) {
        String error = errorPassword(password);
        if (error != null) {
            throw new ReglaNegocioException("password", error);
        }
    }

    private void validarUltimoAdministrador(Usuario usuario, String rolNuevo, String estadoNuevo) {
        boolean eraAdminActivo = RolSistema.ADMIN.name().equals(usuario.getRol()) && usuario.isActivo();
        boolean sigueAdminActivo = RolSistema.ADMIN.name().equals(rolNuevo) && EstadoRegistro.ACTIVO.equals(estadoNuevo);
        if (eraAdminActivo && !sigueAdminActivo
                && usuarioRepository.countByRolAndEstado(RolSistema.ADMIN.name(), EstadoRegistro.ACTIVO) <= 1) {
            throw new ReglaNegocioException(null, "Debe quedar al menos un administrador activo.");
        }
    }
}
