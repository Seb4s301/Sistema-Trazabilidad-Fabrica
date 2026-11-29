package com.latin.dream.erp.application.service;

import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.domain.repository.UsuarioRepository;
import com.latin.dream.erp.application.dto.AuthResponse;
import com.latin.dream.erp.infrastructure.security.JwtService;
import com.latin.dream.erp.crosscutting.exception.BusinessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio de aplicación: autenticación de usuarios y ciclo de vida de la sesión.
 */
@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UsuarioRepository usuarioRepository,
                       JwtService jwtService,
                       PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    public AuthResponse autenticar(String correo, String password) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
            .orElseThrow(() -> new BusinessException("CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos"));

        if (!passwordEncoder.matches(password, usuario.getPassword())) {
            throw new BusinessException("CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos");
        }

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new BusinessException("USUARIO_INACTIVO", "El usuario está inactivo. Contacta a soporte TI");
        }

        return emitirSesion(usuario);
    }

    /**
     * A-02: canjea un refresh token vigente por un par nuevo (rotación).
     * Rechaza el token si está vencido, mal firmado, con iss/aud ajenos, si no es de tipo
     * refresh, si el usuario está inactivo o si su versión de sesión ya fue revocada.
     */
    public AuthResponse refrescar(String refreshToken) {
        Usuario usuario = correoDe(refreshToken)
            .flatMap(usuarioRepository::findByCorreo)
            .filter(u -> Boolean.TRUE.equals(u.getActivo()))
            .filter(u -> jwtService.esRefreshValido(refreshToken, u))
            .orElseThrow(() -> new BusinessException("SESION_INVALIDA", "Tu sesión expiró. Inicia sesión nuevamente"));
        return emitirSesion(usuario);
    }

    /**
     * A-02: logout real. Incrementa token_version y con ello invalida de inmediato
     * TODOS los access y refresh tokens emitidos antes para este usuario (todas sus sesiones).
     */
    @Transactional
    public void cerrarSesion(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            throw new BusinessException("SESION_INVALIDA", "No hay una sesión activa");
        }
        usuarioRepository.incrementarTokenVersion(usuario.getId());
    }

    private AuthResponse emitirSesion(Usuario usuario) {
        return new AuthResponse(
            jwtService.generarToken(usuario),
            jwtService.generarRefreshToken(usuario),
            jwtService.getExpiracionAccessSegundos(),
            usuario.getCorreo(), usuario.getRol(), usuario.getNombre());
    }

    private java.util.Optional<String> correoDe(String token) {
        try {
            return java.util.Optional.ofNullable(jwtService.extraerUsername(token));
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }
}
