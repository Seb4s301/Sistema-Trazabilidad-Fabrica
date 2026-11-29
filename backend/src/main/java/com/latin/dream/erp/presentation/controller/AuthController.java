package com.latin.dream.erp.presentation.controller;

import com.latin.dream.erp.application.dto.AuthRequest;
import com.latin.dream.erp.application.dto.AuthResponse;
import com.latin.dream.erp.application.service.AuthService;
import com.latin.dream.erp.crosscutting.annotation.UsuarioActual;
import com.latin.dream.erp.crosscutting.exception.BusinessException;
import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.infrastructure.security.RefreshTokenCookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.latin.dream.erp.crosscutting.exception.GlobalExceptionHandler.ErrorRespuesta;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controller de presentación: autenticación.
 * POST /api/v1/auth/login    → público: credenciales → access token (JSON) + refresh token (cookie HttpOnly)
 * POST /api/v1/auth/refresh  → público: cookie de refresh vigente → par nuevo (rotación)
 * POST /api/v1/auth/logout   → revoca todas las sesiones del usuario y borra la cookie
 *
 * <p>M-06: refresh y logout usan la cookie, así que exigen la cabecera
 * {@code X-Requested-With: XMLHttpRequest}. Un formulario de otro sitio no puede enviarla
 * sin pasar por un preflight CORS (que se rechaza), lo que se suma a SameSite=Strict contra CSRF.</p>
 */
@RestController
@RequestMapping("${api.prefix}/auth")
public class AuthController {

    private static final String CABECERA_AJAX = "XMLHttpRequest";

    private final AuthService authService;
    private final RefreshTokenCookie cookie;

    public AuthController(AuthService authService, RefreshTokenCookie cookie) {
        this.authService = authService;
        this.cookie = cookie;
    }

    // Credenciales inválidas → 401; demasiados intentos (M-05) → 429 con Retry-After.
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request, HttpServletRequest http) {
        return conCookie(authService.autenticar(request.getCorreo(), request.getPassword(), request.isRecordar(), http.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@CookieValue(name = RefreshTokenCookie.NOMBRE, required = false) String refreshToken,
                                     @RequestHeader(name = "X-Requested-With", required = false) String ajax) {
        exigirAjax(ajax);
        try {
            return conCookie(authService.refrescar(refreshToken));
        } catch (BusinessException e) {
            // Cookie inválida o revocada: 401 y se borra para que el navegador deje de enviarla.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, cookie.borrar().toString())
                .body(new ErrorRespuesta(e.getCodigo(), e.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@UsuarioActual Usuario usuario,
                                       @CookieValue(name = RefreshTokenCookie.NOMBRE, required = false) String refreshToken,
                                       @RequestHeader(name = "X-Requested-With", required = false) String ajax) {
        exigirAjax(ajax);
        authService.cerrarSesion(usuario, refreshToken);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.borrar().toString()).build();
    }

    private ResponseEntity<AuthResponse> conCookie(AuthService.Sesion sesion) {
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, cookie.crear(sesion.refreshToken(), sesion.recordar(), sesion.segundosRefresh()).toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(sesion.respuesta());
    }

    private static void exigirAjax(String ajax) {
        if (!CABECERA_AJAX.equals(ajax)) {
            throw new BusinessException("SOLICITUD_INVALIDA", "Solicitud no permitida");
        }
    }
}
