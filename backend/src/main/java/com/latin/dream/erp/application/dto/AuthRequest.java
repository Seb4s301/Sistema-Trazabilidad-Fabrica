package com.latin.dream.erp.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * DTO de entrada para autenticación (login).
 */
public class AuthRequest {

    @Email(message = "Ingresa un correo corporativo válido")
    @NotBlank(message = "El correo es obligatorio")
    private String correo;

    @NotBlank(message = "La contraseña es obligatoria")
    private String password;

    /** M-06: "Recordarme" → la cookie del refresh token persiste; si no, dura lo que la sesión del navegador. */
    private boolean recordar;

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public boolean isRecordar() { return recordar; }
    public void setRecordar(boolean recordar) { this.recordar = recordar; }
}
