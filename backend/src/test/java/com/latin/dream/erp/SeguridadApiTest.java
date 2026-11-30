package com.latin.dream.erp;

import com.latin.dream.erp.application.service.*;
import com.latin.dream.erp.config.SecurityConfig;
import com.latin.dream.erp.domain.repository.UsuarioRepository;
import com.latin.dream.erp.infrastructure.security.*;
import com.latin.dream.erp.presentation.controller.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@WebMvcTest(controllers = {DashboardController.class, OrdenController.class, ComisionesController.class, ProduccionController.class, DespachoController.class, AdministracionController.class, CabeceraController.class}, properties = {"api.prefix=/api/prueba"})
@Import({SecurityConfig.class, JwtAuthFilter.class})
class SeguridadApiTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwtService;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean OrdenService ordenes;
    @MockitoBean HistorialService historial;
    @MockitoBean CatalogoGestionService catalogos;
    @MockitoBean ComisionesService comisiones;
    @MockitoBean ReporteExcelService reportes;
    @MockitoBean ProduccionService produccion;
    @MockitoBean DespachoService despachos;
    @MockitoBean CabeceraService cabeceras;
    @MockitoBean DashboardService dashboard;

    @Test void cadaRolSoloLeeLosModulosQueLeCorresponden() throws Exception {
        String[][] permitidos = {
            {"/resumen", "gerente,supervisora"},
            {"/ordenes", "gerente,supervisora,vendedora,encargado_area,contabilidad,caja_chica"},
            {"/ordenes/OP-1/historial", "gerente,supervisora,vendedora,encargado_area,contabilidad,caja_chica"},
            {"/produccion", "gerente,supervisora,encargado_area,vendedora,contabilidad,caja_chica"},
            {"/produccion/lotes/L1/historial", "gerente,supervisora,encargado_area,vendedora,contabilidad,caja_chica"},
            {"/despachos", "gerente,supervisora,conductor,vendedora,contabilidad,caja_chica"},
            {"/despachos/lotes-disponibles", "gerente,supervisora,conductor"},
            {"/cabeceras", "gerente,supervisora,encargado_area,contabilidad,caja_chica"},
            {"/comisiones", "gerente,supervisora,contabilidad,caja_chica"},
            {"/administracion", "gerente,supervisora"}
        };
        String[] roles = {"gerente","supervisora","vendedora","encargado_area","contabilidad","caja_chica","conductor"};
        for (String[] regla : permitidos) {
            var con = java.util.Set.of(regla[1].split(","));
            for (String rol : roles) {
                int estado = mvc.perform(get("/api/prueba" + regla[0]).with(user("u").authorities(() -> rol))).andReturn().getResponse().getStatus();
                if (con.contains(rol)) org.junit.jupiter.api.Assertions.assertNotEquals(403, estado, rol + " debería leer " + regla[0]);
                else org.junit.jupiter.api.Assertions.assertEquals(403, estado, rol + " no debería leer " + regla[0]);
            }
        }
    }

    @Test void cabecerasRespetaElRolDeCadaPaso() throws Exception {
        String asignar="{\"trabajadorId\":\"w1\"}";
        String foto="{\"nombre\":\"f.jpg\",\"contenidoBase64\":\"/9j/\"}";
        String verificar="{\"resultado\":\"aprobado\"}";
        String pago="{\"trabajoIds\":[\"t1\"],\"referencia\":\"OP-1\"}";
        // Encargada: asigna y sube foto, pero no verifica ni paga.
        var encargada=user("enc").authorities(() -> "encargado_area");
        mvc.perform(post("/api/prueba/cabeceras/t1/asignar").with(encargada).contentType("application/json").content(asignar)).andExpect(status().isOk());
        mvc.perform(post("/api/prueba/cabeceras/t1/evidencias").with(encargada).contentType("application/json").content(foto)).andExpect(status().isOk());
        mvc.perform(post("/api/prueba/cabeceras/t1/verificar").with(encargada).contentType("application/json").content(verificar)).andExpect(status().isForbidden());
        mvc.perform(post("/api/prueba/cabeceras/pagos").with(encargada).contentType("application/json").content(pago)).andExpect(status().isForbidden());
        // Supervisora verifica; contabilidad paga pero no verifica ni asigna.
        mvc.perform(post("/api/prueba/cabeceras/t1/verificar").with(user("sup").authorities(() -> "supervisora")).contentType("application/json").content(verificar)).andExpect(status().isOk());
        var conta=user("conta").authorities(() -> "contabilidad");
        mvc.perform(post("/api/prueba/cabeceras/pagos").with(conta).contentType("application/json").content(pago)).andExpect(status().isOk());
        mvc.perform(post("/api/prueba/cabeceras/t1/verificar").with(conta).contentType("application/json").content(verificar)).andExpect(status().isForbidden());
        mvc.perform(post("/api/prueba/cabeceras/t1/asignar").with(conta).contentType("application/json").content(asignar)).andExpect(status().isForbidden());
        // Vendedora y conductor no ven ni operan cabeceras.
        for (String rol : new String[]{"vendedora","conductor"}) {
            mvc.perform(get("/api/prueba/cabeceras").with(user("u").authorities(() -> rol))).andExpect(status().isForbidden());
            mvc.perform(get("/api/prueba/cabeceras/evidencias/e1").with(user("u").authorities(() -> rol))).andExpect(status().isForbidden());
        }
        // Solo gerencia administra trabajadores y tarifas de cabecera.
        mvc.perform(post("/api/prueba/administracion/trabajadores").with(encargada).contentType("application/json").content("{\"nombre\":\"X\",\"activo\":true}")).andExpect(status().isForbidden());
    }

    @Test void soloDespachoCompartenUbicacionYSeValidaElRango() throws Exception {
        String punto="{\"lat\":-12.05,\"lng\":-77.04,\"precision\":20}";
        for (String rol : new String[]{"vendedora","contabilidad","encargado_area"}) {
            mvc.perform(put("/api/prueba/despachos/DS-1/ubicacion").with(user("u").authorities(() -> rol)).contentType("application/json").content(punto))
                .andExpect(status().isForbidden());
        }
        mvc.perform(put("/api/prueba/despachos/DS-1/ubicacion").with(user("chofer").authorities(() -> "conductor")).contentType("application/json").content(punto))
            .andExpect(status().isOk());
        mvc.perform(put("/api/prueba/despachos/DS-1/ubicacion").with(user("chofer").authorities(() -> "conductor")).contentType("application/json").content("{\"lat\":95,\"lng\":-77}"))
            .andExpect(status().isBadRequest());
        verify(despachos, times(1)).registrarUbicacion(eq("DS-1"), any(), any());
    }

    @Test void fotoDeCabeceraSeSirveAisladaConSuTipo() throws Exception {
        var foto=new com.latin.dream.erp.domain.entity.EvidenciaCabecera();
        foto.setTipo("image/png"); foto.setContenido(new byte[]{(byte)0x89,'P','N','G',0x0D,0x0A,0x1A,0x0A});
        when(cabeceras.obtenerEvidencia("e1")).thenReturn(foto);
        mvc.perform(get("/api/prueba/cabeceras/evidencias/e1").with(user("sup").authorities(() -> "supervisora")))
            .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
            .andExpect(header().string("X-Content-Type-Options","nosniff"))
            .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("sandbox")));
    }

    @Test void guiaPdfRequiereSesionYSeEntregaComoDocumento() throws Exception {
        mvc.perform(get("/api/prueba/despachos/DS-1/guia-remision")).andExpect(status().isUnauthorized());
        var guia=new com.latin.dream.erp.domain.entity.GuiaRemision();
        guia.setCodigo("DS-1"); guia.setContenido("%PDF-1.4\n%%EOF".getBytes());
        when(despachos.obtenerGuia("DS-1")).thenReturn(guia);
        mvc.perform(get("/api/prueba/despachos/DS-1/guia-remision").with(user("chofer").authorities(() -> "conductor")))
            .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
            .andExpect(header().string("Cache-Control","no-store")).andExpect(content().bytes(guia.getContenido()))
            // M-07: siempre como descarga y aislada, nunca renderizada en el origen de la app
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")))
            .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("sandbox")));
    }

    @Test void guiaPdfSoloParaGerenciaYDespacho() throws Exception {
        // M-01: roles sin relación con despachos no descargan datos de cliente/destino
        for (String rol : new String[]{"vendedora", "contabilidad", "encargado_area", "caja_chica"}) {
            mvc.perform(get("/api/prueba/despachos/DS-1046/guia-remision").with(user("u").authorities(() -> rol)))
                .andExpect(status().isForbidden());
        }
        verify(despachos, never()).obtenerGuia(any());
    }

    @Test void anonimoNoLeeNiModificaDatos() throws Exception {
        mvc.perform(get("/api/prueba/ordenes")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/prueba/ordenes/borrador").contentType("application/json").content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/prueba/comisiones").header("Authorization", "Bearer invalido"))
            .andExpect(status().isUnauthorized());
    }
    @Test void vendedorNoConsultaComisionesNiCambiaDespachos() throws Exception {
        mvc.perform(get("/api/prueba/comisiones").with(user("venta").authorities(() -> "vendedora")))
            .andExpect(status().isForbidden());
        mvc.perform(patch("/api/prueba/despachos/DS-1/estado").with(user("venta").authorities(() -> "vendedora"))
            .contentType("application/json").content("{\"estado\":\"entregado\"}"))
            .andExpect(status().isForbidden());
    }
    @Test void gerenteConsultaComisionesConPrefijoConfigurable() throws Exception {
        mvc.perform(get("/api/prueba/comisiones").with(user("gerente").authorities(() -> "gerente")))
            .andExpect(status().isOk());
    }
    @Test void jwtValidoInyectaElUsuarioRealParaAuditoria() throws Exception {
        var usuario = com.latin.dream.erp.domain.entity.Usuario.builder()
            .correo("venta@ejemplo.test").nombre("Venta").rol("vendedora").activo(true).build();
        when(jwtService.extraerUsername("valido")).thenReturn(usuario.getCorreo());
        when(usuarios.findByCorreo(usuario.getCorreo())).thenReturn(java.util.Optional.of(usuario));
        when(jwtService.esValido("valido", usuario)).thenReturn(true);
        mvc.perform(post("/api/prueba/ordenes/borrador").header("Authorization", "Bearer valido")
            .contentType("application/json").content("{\"modeloId\":\"modelo\",\"cantidad\":2,\"prioridad\":\"Alta\",\"fechaEntrega\":\"2099-01-01\"}"))
            .andExpect(status().isOk());
        verify(ordenes).guardarBorrador(any(), same(usuario));
        usuario.setActivo(false);
        mvc.perform(get("/api/prueba/ordenes").header("Authorization", "Bearer valido"))
            .andExpect(status().isUnauthorized());
    }

    @Test void avanceIncompletoSeRechazaComoPeticionInvalida() throws Exception {
        mvc.perform(post("/api/prueba/produccion/avances").with(user("planta").authorities(() -> "encargado_area"))
            .contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest());
    }
    @Test void rolesDeLecturaNoPuedenModificarCatalogosNiBorradores() throws Exception {
        mvc.perform(put("/api/prueba/ordenes/id/borrador").with(user("chofer").authorities(() -> "conductor"))
            .contentType("application/json").content("{}")) .andExpect(status().isForbidden());
        mvc.perform(delete("/api/prueba/ordenes/id/borrador").with(user("chofer").authorities(() -> "conductor")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/prueba/administracion").with(user("conta").authorities(() -> "contabilidad")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/prueba/despachos").with(user("venta").authorities(() -> "vendedora"))
            .contentType("application/json").content("{}")) .andExpect(status().isForbidden());
        mvc.perform(post("/api/prueba/ordenes").with(user("chofer").authorities(() -> "conductor"))
            .contentType("application/json").content("{}")) .andExpect(status().isForbidden());
    }
    @Test void gerenteAdministraYContabilidadRegistraLiquidacionesYPagos() throws Exception {
        mvc.perform(get("/api/prueba/administracion").with(user("gerente").authorities(() -> "gerente")))
            .andExpect(status().isOk());
        mvc.perform(post("/api/prueba/comisiones/ordenes/id/liquidar").with(user("conta").authorities(() -> "contabilidad")))
            .andExpect(status().isOk());
        mvc.perform(post("/api/prueba/comisiones/liquidaciones/id/pago").with(user("conta").authorities(() -> "contabilidad"))
            .contentType("application/json").content("{\"referencia\":\"OPERACION-1\"}")) .andExpect(status().isOk());
    }
}
