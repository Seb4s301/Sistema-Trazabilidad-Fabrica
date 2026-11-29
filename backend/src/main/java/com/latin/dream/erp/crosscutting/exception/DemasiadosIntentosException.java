package com.latin.dream.erp.crosscutting.exception;

/**
 * M-05: se lanza cuando se supera el límite de intentos de login. Se responde con HTTP 429
 * y la cabecera Retry-After.
 */
public class DemasiadosIntentosException extends BusinessException {

    private final long segundosEspera;

    public DemasiadosIntentosException(long segundosEspera) {
        super("DEMASIADOS_INTENTOS", "Demasiados intentos de inicio de sesión. Espera "
            + Math.max(1, (segundosEspera + 59) / 60) + " minuto(s) e inténtalo de nuevo");
        this.segundosEspera = segundosEspera;
    }

    public long getSegundosEspera() {
        return segundosEspera;
    }
}
