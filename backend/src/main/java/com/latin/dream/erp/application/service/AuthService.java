package com.latin.dream.erp.application.service;

import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.domain.repository.UsuarioRepository;
import com.latin.dream.erp.application.dto.AuthResponse;
import com.latin.dream.erp.infrastructure.security.JwtService;
import com.latin.dream.erp.infrastructure.security.LoginRateLimiter;
import com.latin.dream.erp.crosscutting.exception.BusinessException;
import com.latin.dream.erp.crosscutting.exception.DemasiadosIntentosException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Servicio de aplicación: autenticación de usuarios y ciclo de vida de la sesión.
 */
@Service
@Transactional(readOnly = true)
public class AuthService {

    /** Resultado interno: la respuesta JSON y el refresh token que el controller pone en la cookie. */
    public record Sesion(AuthResponse respuesta, String refreshToken, boolean recordar, long segundosRefresh) {}

    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final LoginRateLimiter limitador;

    /**
     * M-05: hash señuelo. Si el correo no existe se compara igualmente contra él, para que la
     * respuesta tarde lo mismo que con un correo válido y no se pueda enumerar usuarios por tiempo.
     */
    private final String hashSenuelo;

    public AuthService(UsuarioRepository usuarioRepository,
                       JwtService jwtService,
                       PasswordEncoder passwordEncoder,
                       LoginRateLimiter limitador) {
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.limitador = limitador;
        this.hashSenuelo = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public Sesion autenticar(String correo, String password, boolean recordar, String ip) {
        long espera = limitador.segundosDeBloqueo(ip, correo);
        if (espera > 0) throw new DemasiadosIntentosException(espera);
        limitador.registrarIntento(ip);

        Optional<Usuario> encontrado = usuarioRepository.findByCorreo(correo);
        // Siempre se ejecuta BCrypt (tiempo constante), exista o no el correo.
        boolean coincide = passwordEncoder.matches(password, encontrado.map(Usuario::getPassword).orElse(hashSenuelo));
        if (encontrado.isEmpty() || !coincide) {
            limitador.registrarFallo(correo);
            throw new BusinessException("CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos");
        }

        Usuario usuario = encontrado.get();
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new BusinessException("USUARIO_INACTIVO", "El usuario está inactivo. Contacta a soporte TI");
        }

        limitador.registrarExito(correo);
        return emitirSesion(usuario, recordar);
    }

    /**
     * A-02 / M-06: canjea el refresh token de la cookie por un par nuevo (rotación),
     * conservando si la sesión era "Recordarme". Rechaza tokens vencidos, mal firmados,
     * con iss/aud ajenos, que no sean de tipo refresh, de usuarios inactivos o ya revocados.
     */
    public Sesion refrescar(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) throw sesionInvalida();
        Usuario usuario = correoDe(refreshToken)
            .flatMap(usuarioRepository::findByCorreo)
            .filter(u -> Boolean.TRUE.equals(u.getActivo()))
            .filter(u -> jwtService.esRefreshValido(refreshToken, u))
            .orElseThrow(AuthService::sesionInvalida);
        return emitirSesion(usuario, jwtService.esSesionRecordada(refreshToken));
    }

    /**
     * A-02: logout real. Incrementa token_version e invalida de inmediato TODOS los access y
     * refresh tokens del usuario. Acepta el usuario autenticado por el access token o, si este
     * ya venció, el dueño de un refresh token válido (cookie). Sin ninguno de los dos no hace nada.
     */
    @Transactional
    public void cerrarSesion(Usuario autenticado, String refreshToken) {
        Optional<Usuario> usuario = Optional.ofNullable(autenticado).filter(u -> u.getId() != null)
            .or(() -> Optional.ofNullable(refreshToken).filter(t -> !t.isBlank())
                .flatMap(this::correoDe)
                .flatMap(usuarioRepository::findByCorreo)
                .filter(u -> jwtService.esRefreshValido(refreshToken, u)));
        usuario.ifPresent(u -> usuarioRepository.incrementarTokenVersion(u.getId()));
    }

    private Sesion emitirSesion(Usuario usuario, boolean recordar) {
        AuthResponse respuesta = new AuthResponse(
            jwtService.generarToken(usuario),
            jwtService.getExpiracionAccessSegundos(),
            usuario.getCorreo(), usuario.getRol(), usuario.getNombre());
        return new Sesion(respuesta, jwtService.generarRefreshToken(usuario, recordar), recordar,
            jwtService.getExpiracionRefreshSegundos());
    }

    private Optional<String> correoDe(String token) {
        try {
            return Optional.ofNullable(jwtService.extraerUsername(token));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static BusinessException sesionInvalida() {
        return new BusinessException("SESION_INVALIDA", "Tu sesión expiró. Inicia sesión nuevamente");
    }
}
