package com.latin.dream.erp.infrastructure.security;

import com.latin.dream.erp.domain.entity.Usuario;
import io.jsonwebtoken.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.Date;
import java.util.UUID;
import java.util.function.Function;

/**
 * Servicio de infraestructura: generación y validación de JWT.
 *
 * <ul>
 *   <li>A-01: todo token lleva {@code iss} y {@code aud}, y el parser los exige.</li>
 *   <li>A-02: todo token lleva {@code ver} (= {@code usuarios.token_version}). Al hacer logout
 *       la versión sube y cualquier token anterior (access o refresh) deja de ser válido.</li>
 *   <li>{@code typ} distingue el access token (corto) del refresh token (largo): un refresh
 *       token nunca sirve para llamar a la API y un access token nunca sirve para refrescar.</li>
 * </ul>
 */
@Service
public class JwtService {

    public static final String CLAIM_VERSION = "ver";
    public static final String CLAIM_TIPO = "typ";
    public static final String TIPO_ACCESS = "access";
    public static final String TIPO_REFRESH = "refresh";
    /** M-06: el refresh token recuerda si la sesión es persistente ("Recordarme") para conservarlo al rotar. */
    public static final String CLAIM_RECORDAR = "rem";

    @Autowired
    private JwtConfig jwtConfig;

    public String extraerUsername(String token) {
        return extraerClaim(token, Claims::getSubject);
    }

    public Date extraerExpiracion(String token) {
        return extraerClaim(token, Claims::getExpiration);
    }

    public <T> T extraerClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extraerTodosLosClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Verifica firma, expiración, emisor y audiencia. Lanza JwtException si algo no coincide.
     */
    private Claims extraerTodosLosClaims(String token) {
        // jjwt 0.12.x: Jwts.parser() devuelve JwtParserBuilder (parserBuilder() fue eliminado)
        return Jwts.parser()
            .verifyWith(jwtConfig.secretKey())
            .requireIssuer(jwtConfig.getIssuer())
            .requireAudience(jwtConfig.getAudience())
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    public String generarToken(Usuario usuario) {
        return construir(usuario, TIPO_ACCESS, jwtConfig.getExpiration())
            .claim("rol", usuario.getRol())
            .claim("nombre", usuario.getNombre())
            .claim("turno", usuario.getTurno())
            .compact();
    }

    public String generarRefreshToken(Usuario usuario, boolean recordar) {
        return construir(usuario, TIPO_REFRESH, jwtConfig.getRefreshExpiration())
            .claim(CLAIM_RECORDAR, recordar)
            .compact();
    }

    /** Indica si un refresh token (ya validado) pertenece a una sesión "Recordarme". */
    public boolean esSesionRecordada(String refreshToken) {
        try {
            return Boolean.TRUE.equals(extraerClaim(refreshToken, c -> c.get(CLAIM_RECORDAR, Boolean.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public long getExpiracionRefreshSegundos() {
        return jwtConfig.getRefreshExpiration() / 1000;
    }

    private JwtBuilder construir(Usuario usuario, String tipo, long duracionMs) {
        long ahora = System.currentTimeMillis();
        return Jwts.builder()
            .id(UUID.randomUUID().toString())
            .issuer(jwtConfig.getIssuer())
            .audience().add(jwtConfig.getAudience()).and()
            .subject(usuario.getCorreo())
            .claim(CLAIM_TIPO, tipo)
            .claim(CLAIM_VERSION, versionDe(usuario))
            .issuedAt(new Date(ahora))
            .expiration(new Date(ahora + duracionMs))
            .signWith(jwtConfig.secretKey());
    }

    /** Access token válido para este usuario: mismo correo, tipo access y versión vigente. */
    public boolean esValido(String token, Usuario usuarioDetails) {
        return esValidoParaTipo(token, usuarioDetails, TIPO_ACCESS);
    }

    /** Refresh token válido para este usuario: mismo correo, tipo refresh y versión vigente. */
    public boolean esRefreshValido(String token, Usuario usuario) {
        return esValidoParaTipo(token, usuario, TIPO_REFRESH);
    }

    private boolean esValidoParaTipo(String token, Usuario usuario, String tipoEsperado) {
        try {
            Claims claims = extraerTodosLosClaims(token);
            Object version = claims.get(CLAIM_VERSION);
            return usuario.getCorreo().equals(claims.getSubject())
                && tipoEsperado.equals(claims.get(CLAIM_TIPO, String.class))
                && version instanceof Number n && n.intValue() == versionDe(usuario)
                && claims.getExpiration().after(new Date());
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public long getExpiracionAccessSegundos() {
        return jwtConfig.getExpiration() / 1000;
    }

    private static int versionDe(Usuario usuario) {
        return usuario.getTokenVersion() == null ? 0 : usuario.getTokenVersion();
    }
}
