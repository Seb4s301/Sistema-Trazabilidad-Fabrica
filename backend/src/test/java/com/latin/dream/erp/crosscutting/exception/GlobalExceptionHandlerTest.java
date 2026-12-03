package com.latin.dream.erp.crosscutting.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Prueba unitaria: cada error de negocio se traduce al estado HTTP correcto sin filtrar detalles internos. */
class GlobalExceptionHandlerTest {

    final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test void codigosDeNegocioSeTraducenAlEstadoHttpCorrecto() {
        Map<String, HttpStatus> esperado = Map.of(
            "CREDENCIALES_INVALIDAS", HttpStatus.UNAUTHORIZED,
            "USUARIO_INACTIVO", HttpStatus.UNAUTHORIZED,
            "SESION_INVALIDA", HttpStatus.UNAUTHORIZED,
            "ORDEN_NO_ENCONTRADA", HttpStatus.NOT_FOUND,
            "LOTE_NO_ENCONTRADO", HttpStatus.NOT_FOUND,
            "SALDO_INSUFICIENTE", HttpStatus.BAD_REQUEST);
        esperado.forEach((codigo, estado) -> {
            var r = handler.manejarBusinessException(new BusinessException(codigo, "mensaje " + codigo));
            assertEquals(estado, r.getStatusCode(), codigo);
            assertEquals(codigo, r.getBody().codigo());
            assertEquals("mensaje " + codigo, r.getBody().mensaje());
        });

        var limite = handler.manejarDemasiadosIntentos(new DemasiadosIntentosException(42));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, limite.getStatusCode());
        assertEquals("42", limite.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));

        var interno = handler.manejarErrorGeneral(new IllegalStateException("password=secreto en SQL"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, interno.getStatusCode());
        assertFalse(interno.getBody().mensaje().contains("secreto"), "no expone el detalle de la excepción");
    }
}
