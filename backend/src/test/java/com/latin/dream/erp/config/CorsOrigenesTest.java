package com.latin.dream.erp.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** M-02: con credenciales solo se aceptan orígenes exactos; cualquier comodín aborta el arranque. */
class CorsOrigenesTest {

    @Test void aceptaOrigenesExactos() {
        assertEquals(List.of("http://localhost:4200", "https://erp.latindream.pe"),
            SecurityConfig.validarOrigenes(new String[]{" http://localhost:4200 ", "https://erp.latindream.pe/"}));
    }

    @Test void rechazaComodinesNullRutasYListaVacia() {
        for (String malo : List.of("*", "https://*.latindream.pe", "null", "https://erp.latindream.pe/app",
                "erp.latindream.pe", "javascript://x", "https://erp.latindream.pe:99999999")) {
            assertThrows(IllegalStateException.class, () -> SecurityConfig.validarOrigenes(new String[]{malo}), malo);
        }
        assertThrows(IllegalStateException.class, () -> SecurityConfig.validarOrigenes(new String[]{" "}));
    }
}
