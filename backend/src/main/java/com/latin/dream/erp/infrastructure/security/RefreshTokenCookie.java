package com.latin.dream.erp.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * M-06: el refresh token viaja SOLO en una cookie HttpOnly; Secure; SameSite=Strict,
 * restringida a la ruta de autenticación. JavaScript (y por tanto un XSS) no puede leerla,
 * y el navegador no la envía en peticiones originadas desde otros sitios.
 */
@Component
public class RefreshTokenCookie {

    public static final String NOMBRE = "ld_refresh";

    private final String ruta;
    private final boolean segura;

    public RefreshTokenCookie(@Value("${api.prefix:/api/v1}") String apiPrefix,
                              @Value("${app.auth.cookie-secure:true}") boolean segura) {
        this.ruta = apiPrefix + "/auth";
        this.segura = segura;
    }

    /**
     * @param recordar  true → cookie persistente (Max-Age = vida del refresh token);
     *                  false → cookie de sesión (se borra al cerrar el navegador).
     */
    public ResponseCookie crear(String refreshToken, boolean recordar, long segundosVida) {
        ResponseCookie.ResponseCookieBuilder cookie = base(refreshToken);
        if (recordar) cookie.maxAge(Duration.ofSeconds(segundosVida));
        return cookie.build();
    }

    public ResponseCookie borrar() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(NOMBRE, valor)
            .httpOnly(true)
            .secure(segura)
            .sameSite("Strict")
            .path(ruta);
    }
}
