package com.latin.dream.erp;

import com.latin.dream.erp.application.dto.OrdenRequest;
import com.latin.dream.erp.application.dto.OrdenResponse;
import com.latin.dream.erp.application.service.OrdenService;
import com.latin.dream.erp.crosscutting.exception.BusinessException;
import com.latin.dream.erp.domain.entity.Modelo;
import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.domain.repository.ModeloRepository;
import com.latin.dream.erp.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Prueba de aceptación — Historia: "Como vendedora quiero filtrar las órdenes por estado y prioridad
 * y buscar una orden por su número, para responder rápido al cliente".
 * Criterios: (1) el filtro por estado separa borradores de órdenes confirmadas; (2) la prioridad no distingue
 * mayúsculas; (3) la búsqueda por número devuelve la orden; (4) un número inexistente responde ORDEN_NO_ENCONTRADA.
 */
@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:aceptacion;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.show-sql=false", "spring.sql.init.mode=never", "spring.flyway.enabled=false", "app.seed.enabled=false",
    "jwt.secret=clave-de-prueba-aislada-de-mas-de-32-bytes", "api.prefix=/api/v1"
})
@Transactional
class ConsultaOrdenesAceptacionTest {
    @Autowired OrdenService ordenes;
    @Autowired ModeloRepository modelos;
    @Autowired UsuarioRepository usuarios;
    // Solo se sustituye el bloqueo asesor específico de PostgreSQL; repositorios y transacciones son reales.
    @MockitoBean JdbcTemplate jdbc;

    @Test void vendedoraFiltraPorEstadoYPrioridadYBuscaPorNumero() {
        // Dado: una orden confirmada de prioridad Alta y un borrador de prioridad Baja
        Usuario vendedora = usuarios.saveAndFlush(Usuario.builder().nombre("Vendedora").correo(UUID.randomUUID() + "@test.local")
            .password("hash-de-prueba").rol("vendedora").turno("Turno A").build());
        Modelo modelo = modelos.saveAndFlush(Modelo.builder().codigo("M-" + UUID.randomUUID().toString().substring(0, 8))
            .nombre("Colchón prueba").categoria("Queen").dimensiones("160x200").relleno("Espuma").build());
        OrdenResponse confirmada = ordenes.crear(pedido(modelo, "Alta"), vendedora);
        OrdenResponse borrador = ordenes.guardarBorrador(pedido(modelo, "Baja"), vendedora);
        Set<String> mias = Set.of(confirmada.getNumero(), borrador.getNumero());

        // Cuando / Entonces: filtrar por estado separa borradores de confirmadas
        assertEquals(Set.of(borrador.getNumero()), numeros(ordenes.listar("borrador", null), mias));
        assertEquals(Set.of(confirmada.getNumero()), numeros(ordenes.listar(confirmada.getEstado(), ""), mias));
        // la prioridad no distingue mayúsculas y sin filtros aparecen ambas
        assertEquals(Set.of(confirmada.getNumero()), numeros(ordenes.listar(null, "alta"), mias));
        assertEquals(mias, numeros(ordenes.listar(null, null), mias));

        // la búsqueda por número devuelve la orden con sus datos
        OrdenResponse encontrada = ordenes.buscarPorNumero(confirmada.getNumero());
        assertEquals("Alta", encontrada.getPrioridad());
        assertEquals(confirmada.getEstado(), encontrada.getEstado());

        // un número inexistente se informa con un código claro
        var error = assertThrows(BusinessException.class, () -> ordenes.buscarPorNumero("OP-1999-9999"));
        assertEquals("ORDEN_NO_ENCONTRADA", error.getCodigo());
    }

    static OrdenRequest pedido(Modelo modelo, String prioridad) {
        OrdenRequest r = new OrdenRequest();
        r.setModeloId(modelo.getId()); r.setCantidad(3); r.setPrioridad(prioridad);
        r.setFechaEntrega(LocalDate.now().plusDays(7)); r.setObservaciones("Cliente mostrador");
        r.setSolicitudId(UUID.randomUUID().toString());
        return r;
    }

    static Set<String> numeros(java.util.List<OrdenResponse> lista, Set<String> mias) {
        return lista.stream().map(OrdenResponse::getNumero).filter(mias::contains).collect(Collectors.toSet());
    }
}
