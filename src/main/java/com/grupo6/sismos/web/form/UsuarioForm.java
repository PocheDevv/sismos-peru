package com.grupo6.sismos.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UsuarioForm {

    @NotBlank(message = "El usuario es obligatorio.")
    @Size(max = 40, message = "El usuario no puede superar los 40 caracteres.")
    @Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "El usuario solo admite letras, números, punto, guion y guion bajo.")
    private String username;

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.")
    private String nombre;

    @Size(max = 72, message = "La contraseña no puede superar los 72 caracteres.")
    private String password;

    @NotBlank(message = "Seleccione un rol.")
    private String rol;

    @NotBlank(message = "Seleccione un estado.")
    private String estado = "ACTIVO";

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }
}
