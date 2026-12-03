package com.latin.dream.erp.application.service;

import com.latin.dream.erp.crosscutting.exception.BusinessException;
import com.latin.dream.erp.domain.entity.*;
import com.latin.dream.erp.domain.repository.DespachoLoteRepository;
import com.latin.dream.erp.domain.repository.HistorialOrdenRepository;
import com.latin.dream.erp.domain.repository.OrdenRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Pruebas unitarias de servicios de aplicación, aisladas con Mockito (sin Spring ni base de datos). */
class ServiciosUnitTest {

    static DespachoLote asignacion(Lote lote, String estadoDespacho, int cantidad) {
        DespachoLote a = new DespachoLote();
        a.setLote(lote); a.setCantidad(cantidad);
        a.setDespacho(Despacho.builder().estado(estadoDespacho).build());
        return a;
    }

    @Test void saldosDescuentanEntregasYReservasPeroIgnoranCancelados() {
        Lote lote = Lote.builder().id("L1").unidades(10).build();
        Lote sinMovimientos = Lote.builder().id("L2").unidades(4).build();
        var repo = mock(DespachoLoteRepository.class);
        when(repo.findAll()).thenReturn(List.of(
            asignacion(lote, "entregado", 3),
            asignacion(lote, "programado", 2),
            asignacion(lote, "transito", 1),
            asignacion(lote, "cancelado", 4)));

        var saldos = new SaldosLoteService(repo).calcular(List.of(lote, sinMovimientos));

        assertEquals(new SaldosLoteService.Saldo(4, 3, 3, 7), saldos.get("L1"));
        assertEquals(new SaldosLoteService.Saldo(4, 0, 0, 4), saldos.get("L2"));
    }

    @Test void primeraOrdenDelAnioEmpiezaEnUnoYUnNumeroRepetidoSeRechaza() {
        var repo = mock(OrdenRepository.class);
        var jdbc = mock(org.springframework.jdbc.core.JdbcTemplate.class);
        String anio = String.valueOf(Year.now().getValue());
        when(repo.findMaxSecuenciaPorAnio(anio)).thenReturn(null);
        var servicio = new NumeroOrdenService(repo, jdbc);

        assertEquals("OP-" + anio + "-0001", servicio.generarSiguiente());

        when(repo.existsByNumero(anyString())).thenReturn(true);
        var error = assertThrows(BusinessException.class, servicio::generarSiguiente);
        assertEquals("NUMERO_DUPLICADO", error.getCodigo());
    }

    @Test void historialMuestraElResponsableOSinUsuarioCuandoNoHay() {
        var repo = mock(HistorialOrdenRepository.class);
        HistorialOrden conUsuario = new HistorialOrden();
        conUsuario.setFecha(LocalDateTime.of(2026, 11, 2, 10, 0)); conUsuario.setEstadoAnterior("borrador");
        conUsuario.setEstadoNuevo("pendiente"); conUsuario.setNotas("Confirmada");
        conUsuario.setUsuario(Usuario.builder().nombre("Ana").build());
        HistorialOrden sistema = new HistorialOrden();
        sistema.setFecha(LocalDateTime.of(2026, 11, 1, 9, 0)); sistema.setEstadoNuevo("borrador");
        when(repo.findByOrdenIdOrderByFechaDesc("O1")).thenReturn(List.of(conUsuario, sistema));

        var eventos = new HistorialService(repo).consultar("O1");

        assertEquals(2, eventos.size());
        assertEquals(List.of("fecha", "anterior", "estado", "notas", "usuario"), List.copyOf(eventos.get(0).keySet()));
        assertEquals("Ana", eventos.get(0).get("usuario"));
        assertEquals("pendiente", eventos.get(0).get("estado"));
        assertEquals("Sin usuario", eventos.get(1).get("usuario"));
    }
}
