package com.latin.dream.erp.application.dto;

/**
 * DTO de salida de autenticación.
 * M-06: el refresh token NO va en el cuerpo; se entrega en una cookie HttpOnly.
 * El access token (corto) se guarda solo en memoria en el frontend.
 */
public class AuthResponse {

    private String token;
    private long expiraEn;
    private String tipo = "Bearer";
    private String correo;
    private String rol;
    private String nombre;

    public AuthResponse() {}

    public AuthResponse(String token, String correo, String rol, String nombre) {
        this.token = token;
        this.correo = correo;
        this.rol = rol;
        this.nombre = nombre;
    }

    public AuthResponse(String token, long expiraEn, String correo, String rol, String nombre) {
        this(token, correo, rol, nombre);
        this.expiraEn = expiraEn;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public long getExpiraEn() { return expiraEn; }
    public void setExpiraEn(long expiraEn) { this.expiraEn = expiraEn; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
}
