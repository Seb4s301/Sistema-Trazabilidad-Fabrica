package com.latin.dream.erp.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** M-05: ventanas por correo y por IP, desbloqueo al expirar y reinicio tras un login exitoso. */
class LoginRateLimiterTest {

    final AtomicLong ahora = new AtomicLong(1_000_000);
    final Clock reloj = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(ahora.get()); }
    };
    final LoginRateLimiter limitador = new LoginRateLimiter(3, Duration.ofMinutes(15), 5, Duration.ofMinutes(5), reloj);

    @Test void bloqueaElCorreoTrasNFallosYLoLiberaAlExpirarLaVentana() {
        for (int i = 0; i < 3; i++) limitador.registrarFallo("Gerente@Ejemplo.test ");
        long espera = limitador.segundosDeBloqueo("10.0.0.1", "gerente@ejemplo.test");
        assertTrue(espera > 0 && espera <= 900, "bloqueado hasta 15 min (normaliza mayúsculas y espacios)");
        assertEquals(0, limitador.segundosDeBloqueo("10.0.0.1", "otro@ejemplo.test"));
        ahora.addAndGet(Duration.ofMinutes(15).toMillis());
        assertEquals(0, limitador.segundosDeBloqueo("10.0.0.1", "gerente@ejemplo.test"));
    }

    @Test void unLoginExitosoReiniciaLosFallosDelCorreo() {
        limitador.registrarFallo("a@b.c"); limitador.registrarFallo("a@b.c");
        limitador.registrarExito("a@b.c");
        limitador.registrarFallo("a@b.c"); limitador.registrarFallo("a@b.c");
        assertEquals(0, limitador.segundosDeBloqueo("ip", "a@b.c"));
    }

    @Test void limitaIntentosPorIpAunqueCadaUnoSeaDeOtroCorreo() {
        for (int i = 0; i < 5; i++) limitador.registrarIntento("203.0.113.7");
        assertTrue(limitador.segundosDeBloqueo("203.0.113.7", "cualquiera@x.y") > 0);
        assertEquals(0, limitador.segundosDeBloqueo("203.0.113.8", "cualquiera@x.y"));
    }
}
