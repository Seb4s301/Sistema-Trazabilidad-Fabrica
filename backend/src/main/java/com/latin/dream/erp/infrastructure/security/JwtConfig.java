package com.latin.dream.erp.infrastructure.security;

import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Configuración de infraestructura: firma y validación de JWT.
 *
 * <p>A-01: la clave se valida al arrancar. Si falta, es corta (&lt; 32 bytes = 256 bits,
 * mínimo para HS256), es un valor de ejemplo conocido o tiene muy poca variedad de
 * caracteres, la aplicación NO arranca. Genera una clave segura con:
 * {@code openssl rand -base64 48}</p>
 */
@Configuration
public class JwtConfig {

    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

    /** Vida máxima recomendada del access token (A-02): 2 horas. */
    static final long EXPIRACION_MAXIMA_RECOMENDADA_MS = 7_200_000L;

    /** 256 bits: tamaño mínimo de clave para HMAC-SHA256 (RFC 7518 §3.2). */
    static final int LONGITUD_MINIMA_BYTES = 32;

    /** Mínimo de caracteres distintos: descarta claves como "aaaa…" o "12121212…". */
    static final int CARACTERES_DISTINTOS_MINIMOS = 10;

    /** Valores de ejemplo/débiles que nunca deben usarse aunque cumplan la longitud. */
    private static final Set<String> SECRETOS_PROHIBIDOS = Set.of(
        "cambia_esta_clave_por_una_segura_en_produccion",
        "genera_una_clave_con_openssl_rand_base64_48",
        "secret", "changeme", "change_me", "123456", "1234", "password", "jwt_secret"
    );

    private final SecretKey secretKey;
    private final long expiration;
    private final long refreshExpiration;
    private final String issuer;
    private final String audience;

    public JwtConfig(@Value("${jwt.secret:}") String secret,
                     @Value("${jwt.expiration:3600000}") long expiration,
                     @Value("${jwt.refresh-expiration:604800000}") long refreshExpiration,
                     @Value("${jwt.issuer:latin-dream-erp}") String issuer,
                     @Value("${jwt.audience:latin-dream-erp-web}") String audience) {
        validarSecreto(secret);
        if (expiration <= 0 || refreshExpiration <= expiration) {
            throw new IllegalStateException("Configuración JWT inválida: JWT_EXPIRATION debe ser > 0 y "
                + "JWT_REFRESH_EXPIRATION mayor que JWT_EXPIRATION.");
        }
        if (expiration > EXPIRACION_MAXIMA_RECOMENDADA_MS) {
            log.warn("JWT_EXPIRATION={} ms supera las 2 h recomendadas; un token robado sería válido demasiado tiempo. "
                + "Usa 3600000 (1 h) y deja que el refresh token mantenga la sesión.", expiration);
        }
        if (issuer == null || issuer.isBlank() || audience == null || audience.isBlank()) {
            throw new IllegalStateException("Configuración JWT inválida: JWT_ISSUER y JWT_AUDIENCE no pueden estar vacíos.");
        }
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
        this.refreshExpiration = refreshExpiration;
        this.issuer = issuer;
        this.audience = audience;
    }

    /**
     * Aborta el arranque con un mensaje claro si la clave no es apta. Nunca imprime la clave.
     */
    static void validarSecreto(String secret) {
        String ayuda = " Genera una con: openssl rand -base64 48 y defínela en la variable de entorno JWT_SECRET.";
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET no está definido." + ayuda);
        }
        int bytes = secret.getBytes(StandardCharsets.UTF_8).length;
        if (bytes < LONGITUD_MINIMA_BYTES) {
            throw new IllegalStateException("JWT_SECRET es demasiado corto (" + bytes + " bytes); se requieren al menos "
                + LONGITUD_MINIMA_BYTES + " bytes (256 bits) para HS256." + ayuda);
        }
        String normalizado = secret.trim().toLowerCase(Locale.ROOT);
        if (SECRETOS_PROHIBIDOS.contains(normalizado) || normalizado.startsWith("cambia_esta_clave")
            || normalizado.contains("tu_clave") || normalizado.contains("your_secret")) {
            throw new IllegalStateException("JWT_SECRET usa un valor de ejemplo conocido; no es seguro." + ayuda);
        }
        if (secret.chars().distinct().count() < CARACTERES_DISTINTOS_MINIMOS) {
            throw new IllegalStateException("JWT_SECRET tiene muy poca variedad de caracteres (baja entropía)." + ayuda);
        }
    }

    @Bean
    public SecretKey secretKey() {
        return secretKey;
    }

    public long getExpiration() { return expiration; }
    public long getRefreshExpiration() { return refreshExpiration; }
    public String getIssuer() { return issuer; }
    public String getAudience() { return audience; }
}
