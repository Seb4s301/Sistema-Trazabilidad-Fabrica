package com.latin.dream.erp.application.dto;

/**
 * DTO de salida de autenticación.
 * A-02: incluye un refresh token (de larga duración) y la vida del access token en segundos.
 */
public class AuthResponse {

    private String token;
    private String refreshToken;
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

    public AuthResponse(String token, String refreshToken, long expiraEn, String correo, String rol, String nombre) {
        this(token, correo, rol, nombre);
        this.refreshToken = refreshToken;
        this.expiraEn = expiraEn;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getRefreshToken() { return refreshToken; }
    public void setRefreshToken(String refreshToken) { this.refreshToken = refreshToken; }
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
