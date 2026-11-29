package com.latin.dream.erp.infrastructure.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * M-05: limitación de intentos de login en memoria (sin infraestructura extra).
 *
 * <ul>
 *   <li><b>Por correo</b>: tras N fallos dentro de la ventana, ese correo queda bloqueado hasta
 *       que la ventana expire. Cuenta igual para correos existentes o no (no permite enumerar).</li>
 *   <li><b>Por IP</b>: máximo de intentos (exitosos o no) por ventana, para frenar el barrido
 *       de muchos correos desde un mismo origen.</li>
 * </ul>
 *
 * <p>Con varias instancias del backend cada una lleva su propio conteo; para un límite global
 * habría que moverlo a Redis o al API gateway.</p>
 */
@Component
public class LoginRateLimiter {

    /** Tope de entradas por mapa para que un atacante no agote la memoria con claves distintas. */
    static final int MAX_ENTRADAS = 50_000;

    private final int maxFallosPorCorreo;
    private final Duration ventanaCorreo;
    private final int maxIntentosPorIp;
    private final Duration ventanaIp;
    private final Clock reloj;

    private final Map<String, Ventana> fallosPorCorreo = new ConcurrentHashMap<>();
    private final Map<String, Ventana> intentosPorIp = new ConcurrentHashMap<>();

    @Autowired
    public LoginRateLimiter(@Value("${app.login.max-fallos-correo:5}") int maxFallosPorCorreo,
                            @Value("${app.login.ventana-correo-minutos:15}") long ventanaCorreoMin,
                            @Value("${app.login.max-intentos-ip:20}") int maxIntentosPorIp,
                            @Value("${app.login.ventana-ip-minutos:5}") long ventanaIpMin) {
        this(maxFallosPorCorreo, Duration.ofMinutes(ventanaCorreoMin), maxIntentosPorIp, Duration.ofMinutes(ventanaIpMin), Clock.systemUTC());
    }

    LoginRateLimiter(int maxFallosPorCorreo, Duration ventanaCorreo, int maxIntentosPorIp, Duration ventanaIp, Clock reloj) {
        this.maxFallosPorCorreo = maxFallosPorCorreo;
        this.ventanaCorreo = ventanaCorreo;
        this.maxIntentosPorIp = maxIntentosPorIp;
        this.ventanaIp = ventanaIp;
        this.reloj = reloj;
    }

    /** Segundos que faltan para poder reintentar; 0 si el intento está permitido. */
    public long segundosDeBloqueo(String ip, String correo) {
        long ahora = reloj.millis();
        long porCorreo = restante(fallosPorCorreo.get(clave(correo)), maxFallosPorCorreo, ventanaCorreo, ahora);
        long porIp = restante(intentosPorIp.get(clave(ip)), maxIntentosPorIp, ventanaIp, ahora);
        return Math.max(porCorreo, porIp);
    }

    public void registrarIntento(String ip) {
        sumar(intentosPorIp, clave(ip), ventanaIp);
    }

    public void registrarFallo(String correo) {
        sumar(fallosPorCorreo, clave(correo), ventanaCorreo);
    }

    public void registrarExito(String correo) {
        fallosPorCorreo.remove(clave(correo));
    }

    private long restante(Ventana v, int maximo, Duration duracion, long ahora) {
        if (v == null || v.cuenta < maximo) return 0;
        long fin = v.inicio + duracion.toMillis();
        return fin > ahora ? Math.max(1, (fin - ahora + 999) / 1000) : 0;
    }

    private void sumar(Map<String, Ventana> mapa, String clave, Duration duracion) {
        long ahora = reloj.millis();
        if (mapa.size() >= MAX_ENTRADAS) purgar(mapa, duracion, ahora);
        mapa.compute(clave, (k, v) -> (v == null || ahora - v.inicio >= duracion.toMillis())
            ? new Ventana(ahora, 1) : new Ventana(v.inicio, v.cuenta + 1));
    }

    private void purgar(Map<String, Ventana> mapa, Duration duracion, long ahora) {
        mapa.entrySet().removeIf(e -> ahora - e.getValue().inicio >= duracion.toMillis());
        if (mapa.size() >= MAX_ENTRADAS) mapa.clear(); // último recurso ante una inundación de claves
    }

    private static String clave(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
    }

    private record Ventana(long inicio, int cuenta) {}
}
