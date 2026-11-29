package com.latin.dream.erp.infrastructure.security;

import com.latin.dream.erp.domain.entity.Usuario;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A-01 / A-02: validación de la clave al arrancar y de los claims iss, aud, typ y ver.
 */
class JwtSeguridadTest {

    static final String CLAVE = "Pr0eba-Aislada_JWT/clave+segura=2026#xyz";

    static JwtConfig config(String secreto) {
        return new JwtConfig(secreto, 3_600_000L, 604_800_000L, "latin-dream-erp", "latin-dream-erp-web");
    }

    static JwtService servicio(JwtConfig config) {
        JwtService s = new JwtService();
        ReflectionTestUtils.setField(s, "jwtConfig", config);
        return s;
    }

    static Usuario usuario(int version) {
        return Usuario.builder().id("u1").correo("gerente@ejemplo.test").nombre("G").rol("gerente")
            .activo(true).tokenVersion(version).build();
    }

    @Test void arranqueFallaSinClaveOConClaveCortaDeEjemploODeBajaEntropia() {
        assertThrows(IllegalStateException.class, () -> config(null));
        assertThrows(IllegalStateException.class, () -> config(""));
        assertThrows(IllegalStateException.class, () -> config("123456"));
        assertThrows(IllegalStateException.class, () -> config("cambia_esta_clave_por_una_segura_en_produccion"));
        assertThrows(IllegalStateException.class, () -> config("abababababababababababababababababab"));
        var error = assertThrows(IllegalStateException.class, () -> config("corta"));
        assertTrue(error.getMessage().contains("openssl rand -base64 48"));
        assertFalse(error.getMessage().contains("corta"), "El mensaje nunca debe revelar la clave");
        assertDoesNotThrow(() -> config(CLAVE));
    }

    @Test void accessTokenValidoLlevaIssAudTypYVersion() {
        JwtService jwt = servicio(config(CLAVE));
        String token = jwt.generarToken(usuario(3));
        assertTrue(jwt.esValido(token, usuario(3)));
        assertEquals("latin-dream-erp", jwt.extraerClaim(token, c -> c.getIssuer()));
        assertTrue(jwt.extraerClaim(token, c -> c.getAudience()).contains("latin-dream-erp-web"));
    }

    @Test void tokenRevocadoPorCambioDeVersionYaNoEsValido() {
        JwtService jwt = servicio(config(CLAVE));
        String access = jwt.generarToken(usuario(0));
        String refresh = jwt.generarRefreshToken(usuario(0), false);
        assertFalse(jwt.esValido(access, usuario(1)));
        assertFalse(jwt.esRefreshValido(refresh, usuario(1)));
    }

    @Test void refreshTokenNoSirveComoAccessNiAlReves() {
        JwtService jwt = servicio(config(CLAVE));
        assertFalse(jwt.esValido(jwt.generarRefreshToken(usuario(0), false), usuario(0)));
        assertFalse(jwt.esRefreshValido(jwt.generarToken(usuario(0)), usuario(0)));
    }

    @Test void tokenFirmadoConLaMismaClavePeroOtroEmisorOAudienciaSeRechaza() {
        JwtConfig cfg = config(CLAVE);
        JwtService jwt = servicio(cfg);
        String otroEmisor = Jwts.builder().issuer("atacante").audience().add("latin-dream-erp-web").and()
            .subject("gerente@ejemplo.test").claim("typ", "access").claim("ver", 0)
            .expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(cfg.secretKey()).compact();
        String otraAudiencia = Jwts.builder().issuer("latin-dream-erp").audience().add("otra-app").and()
            .subject("gerente@ejemplo.test").claim("typ", "access").claim("ver", 0)
            .expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(cfg.secretKey()).compact();
        assertFalse(jwt.esValido(otroEmisor, usuario(0)));
        assertFalse(jwt.esValido(otraAudiencia, usuario(0)));
        assertThrows(Exception.class, () -> jwt.extraerUsername(otroEmisor));
    }

    @Test void tokenFirmadoConOtraClaveSeRechaza() {
        JwtService legitimo = servicio(config(CLAVE));
        JwtService atacante = servicio(config("Otra-clave-de-atacante_123456789#XYZ"));
        assertFalse(legitimo.esValido(atacante.generarToken(usuario(0)), usuario(0)));
    }
}
