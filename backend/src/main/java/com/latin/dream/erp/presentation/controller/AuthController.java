package com.latin.dream.erp.presentation.controller;

import com.latin.dream.erp.application.dto.AuthRequest;
import com.latin.dream.erp.application.dto.AuthResponse;
import com.latin.dream.erp.application.dto.RefreshRequest;
import com.latin.dream.erp.application.service.AuthService;
import com.latin.dream.erp.crosscutting.annotation.UsuarioActual;
import com.latin.dream.erp.domain.entity.Usuario;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controller de presentación: autenticación.
 * POST /api/v1/auth/login    → público: credenciales → access + refresh token
 * POST /api/v1/auth/refresh  → público: refresh token vigente → par nuevo (rotación)
 * POST /api/v1/auth/logout   → autenticado: revoca todas las sesiones del usuario
 */
@RestController
@RequestMapping("${api.prefix}/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    // Si las credenciales son inválidas, el GlobalExceptionHandler responde
    // { "codigo": "...", "mensaje": "..." } con HTTP 401.
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        AuthResponse response = authService.autenticar(request.getCorreo(), request.getPassword());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refrescar(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@UsuarioActual Usuario usuario) {
        authService.cerrarSesion(usuario);
        return ResponseEntity.noContent().build();
    }
}
