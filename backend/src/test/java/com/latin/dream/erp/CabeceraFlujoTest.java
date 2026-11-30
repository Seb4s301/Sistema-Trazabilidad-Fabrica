package com.latin.dream.erp;

import com.latin.dream.erp.application.dto.*;
import com.latin.dream.erp.application.service.*;
import com.latin.dream.erp.crosscutting.exception.BusinessException;
import com.latin.dream.erp.domain.entity.*;
import com.latin.dream.erp.domain.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:cabeceras;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.show-sql=false", "spring.sql.init.mode=never", "spring.flyway.enabled=false", "app.seed.enabled=false",
    "jwt.secret=clave-de-prueba-aislada-de-mas-de-32-bytes", "api.prefix=/api/v1"
})
@Transactional
class CabeceraFlujoTest {
    static final String JPG = Base64.getEncoder().encodeToString(new byte[]{(byte)0xFF,(byte)0xD8,(byte)0xFF,(byte)0xE0,1,2,3});
    static final String PNG = Base64.getEncoder().encodeToString(new byte[]{(byte)0x89,'P','N','G','\r','\n',0x1A,'\n',0});

    @Autowired OrdenService ordenes;
    @Autowired CabeceraService cabeceras;
    @Autowired ReporteExcelService reportes;
    @Autowired UsuarioRepository usuarios;
    @Autowired ModeloRepository modelos;
    @Autowired TrabajoCabeceraRepository trabajos;
    @Autowired EvidenciaCabeceraRepository evidencias;
    @MockitoBean JdbcTemplate jdbc;

    Usuario encargada, supervisora, contabilidad; Modelo modelo; String ana, luis;

    @BeforeEach void datos() {
        encargada=usuario("encargado_area"); supervisora=usuario("supervisora"); contabilidad=usuario("contabilidad");
        modelo=modelos.saveAndFlush(Modelo.builder().codigo("M-"+UUID.randomUUID().toString().substring(0,8))
            .nombre("Modelo prueba").categoria("Queen").dimensiones("160x200").relleno("Espuma").activo(true).build());
        ana=(String)cabeceras.trabajador(null,new CabeceraDtos.TrabajadorRequest("Ana",true)).get("id");
        luis=(String)cabeceras.trabajador(null,new CabeceraDtos.TrabajadorRequest("Luis",true)).get("id");
        cabeceras.tarifa(null,new CabeceraDtos.TarifaCabeceraRequest("Capitoné","Queen","Cuerina",new BigDecimal("24.00"),LocalDate.now().minusMonths(1),null));
    }
    Usuario usuario(String rol) {
        return usuarios.saveAndFlush(Usuario.builder().nombre(rol).correo(UUID.randomUUID()+"@test.local").password("x").rol(rol).turno("Turno A").activo(true).build());
    }
    OrdenResponse orden(int cantidad, CabeceraDtos.CabeceraOrden cabecera) {
        OrdenRequest r=new OrdenRequest(); r.setModeloId(modelo.getId()); r.setCantidad(cantidad); r.setPrioridad("Alta");
        r.setFechaEntrega(LocalDate.now().plusDays(5)); r.setSolicitudId(UUID.randomUUID().toString()); r.setCabecera(cabecera);
        return ordenes.crear(r,supervisora);
    }
    String trabajoDe(OrdenResponse o) { return trabajos.findByOrdenId(o.getId()).orElseThrow().getId(); }

    @Test void flujoCompletoConRechazoAprobacionYPagoPorTrabajador() throws Exception {
        // Medida vacía → se toma la del colchón (Queen).
        OrdenResponse o=orden(3,new CabeceraDtos.CabeceraOrden("Capitoné",null,"Cuerina"));
        assertEquals("por_asignar",o.getCabecera().get("estado"));
        assertEquals("Queen",o.getCabecera().get("medida"));
        String id=trabajoDe(o);

        // No se puede subir foto ni verificar sin asignar.
        assertThrows(BusinessException.class,()->cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f.jpg",JPG),encargada));
        cabeceras.asignar(id,ana,encargada);
        cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f.jpg",JPG),encargada);
        assertEquals("en_revision",trabajos.findById(id).orElseThrow().getEstado());

        // Rechazo: exige motivo y vuelve a asignado conservando la foto rechazada.
        assertThrows(BusinessException.class,()->cabeceras.verificar(id,new CabeceraDtos.Verificacion("rechazado"," "),supervisora));
        cabeceras.verificar(id,new CabeceraDtos.Verificacion("rechazado","La medida no es Queen"),supervisora);
        TrabajoCabecera t=trabajos.findById(id).orElseThrow();
        assertEquals("asignado",t.getEstado()); assertEquals("La medida no es Queen",t.getMotivoRechazo());

        // Nueva foto y aprobación: se congela 24 × 3.
        cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f2.png",PNG),encargada);
        var aprobado=cabeceras.verificar(id,new CabeceraDtos.Verificacion("aprobado",null),supervisora);
        assertEquals("aprobado",aprobado.get("estado"));
        assertEquals(0,new BigDecimal("72.00").compareTo((BigDecimal)aprobado.get("monto")));
        var fotos=evidencias.resumenPorTrabajos(List.of(id));
        assertEquals(2,fotos.size());
        assertEquals(List.of("aprobado","rechazado"),fotos.stream().map(EvidenciaCabeceraRepository.Resumen::getResultado).toList());
        assertEquals("image/png",evidencias.findById(fotos.get(0).getId()).orElseThrow().getTipo());

        // Comisiones del mes agrupadas por trabajador.
        var filas=(List<Map<String,Object>>)cabeceras.comisiones(YearMonth.now()).get("filas");
        assertEquals(1,filas.size());
        assertEquals("Ana",filas.get(0).get("trabajador"));
        assertEquals(0,new BigDecimal("72.00").compareTo((BigDecimal)filas.get(0).get("pendiente")));

        // Pago con referencia, idempotente con la misma referencia.
        var pago=cabeceras.pagar(new CabeceraDtos.Pago(List.of(id),"YAPE-001"),contabilidad);
        assertEquals(1,pago.get("pagados"));
        assertEquals(0,cabeceras.pagar(new CabeceraDtos.Pago(List.of(id),"YAPE-001"),contabilidad).get("pagados"));
        assertThrows(BusinessException.class,()->cabeceras.pagar(new CabeceraDtos.Pago(List.of(id),"OTRA"),contabilidad));
        filas=(List<Map<String,Object>>)cabeceras.comisiones(YearMonth.now()).get("filas");
        assertEquals(0,BigDecimal.ZERO.compareTo((BigDecimal)filas.get(0).get("pendiente")));
        assertEquals("pagado",trabajos.findById(id).orElseThrow().getEstado());

        try (var libro=new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(reportes.exportarComisionesCabeceras(YearMonth.now())))) {
            assertEquals("Ana",libro.getSheetAt(0).getRow(4).getCell(0).getStringCellValue());
            assertEquals(72.0,libro.getSheetAt(0).getRow(4).getCell(7).getNumericCellValue());
        }
    }

    @Test void ordenSinCabeceraNoCreaTrabajo() {
        OrdenResponse o=orden(2,null);
        assertNull(o.getCabecera());
        assertTrue(trabajos.findByOrdenId(o.getId()).isEmpty());
    }

    @Test void aprobarSinTarifaNoCongelaMonto() {
        String id=trabajoDe(orden(2,new CabeceraDtos.CabeceraOrden("Lisa","King","Tela")));
        cabeceras.asignar(id,luis,encargada);
        cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f.jpg",JPG),encargada);
        var e=assertThrows(BusinessException.class,()->cabeceras.verificar(id,new CabeceraDtos.Verificacion("aprobado",null),supervisora));
        assertEquals("TARIFA_REQUERIDA",e.getCodigo());
        assertEquals("en_revision",trabajos.findById(id).orElseThrow().getEstado());
    }

    @Test void fotoQueNoEsImagenSeRechaza() {
        String id=trabajoDe(orden(1,new CabeceraDtos.CabeceraOrden("Capitoné","Queen","Cuerina")));
        cabeceras.asignar(id,ana,encargada);
        String pdf=Base64.getEncoder().encodeToString("%PDF-1.4".getBytes());
        assertEquals("FOTO_INVALIDA",assertThrows(BusinessException.class,()->cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f.jpg",pdf),encargada)).getCodigo());
        byte[] grande=new byte[5*1024*1024+1]; grande[0]=(byte)0xFF; grande[1]=(byte)0xD8; grande[2]=(byte)0xFF;
        String b64=Base64.getEncoder().encodeToString(grande);
        assertEquals("FOTO_INVALIDA",assertThrows(BusinessException.class,()->cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f.jpg",b64),encargada)).getCodigo());
        assertEquals("asignado",trabajos.findById(id).orElseThrow().getEstado());
    }

    @Test void pagoNoMezclaTrabajadoresNiPagaSinAprobar() {
        String a=trabajoDe(orden(1,new CabeceraDtos.CabeceraOrden("Capitoné","Queen","Cuerina")));
        String b=trabajoDe(orden(1,new CabeceraDtos.CabeceraOrden("Capitoné","Queen","Cuerina")));
        for (var par : List.of(List.of(a,ana),List.of(b,luis))) {
            cabeceras.asignar(par.get(0),par.get(1),encargada);
            cabeceras.subirEvidencia(par.get(0),new CabeceraDtos.Evidencia("f.jpg",JPG),encargada);
        }
        cabeceras.verificar(a,new CabeceraDtos.Verificacion("aprobado",null),supervisora);
        assertEquals("CABECERA_NO_APROBADA",assertThrows(BusinessException.class,()->cabeceras.pagar(new CabeceraDtos.Pago(List.of(b),"R"),contabilidad)).getCodigo());
        cabeceras.verificar(b,new CabeceraDtos.Verificacion("aprobado",null),supervisora);
        assertEquals("PAGO_VARIOS_TRABAJADORES",assertThrows(BusinessException.class,()->cabeceras.pagar(new CabeceraDtos.Pago(List.of(a,b),"R"),contabilidad)).getCodigo());
        // Una vez enviada la foto ya no se reasigna.
        assertThrows(BusinessException.class,()->cabeceras.asignar(a,luis,encargada));
    }

    @Test void tarifaNuevaCierraLaAnteriorYNoSeSolapa() {
        LocalDate hoy=LocalDate.now();
        cabeceras.tarifa(null,new CabeceraDtos.TarifaCabeceraRequest("Capitoné","Queen","Cuerina",new BigDecimal("30.00"),hoy,null));
        var opciones=cabeceras.opciones();
        assertEquals(List.of("Capitoné"),opciones.get("modelos"));
        assertThrows(BusinessException.class,()->cabeceras.tarifa(null,new CabeceraDtos.TarifaCabeceraRequest("Capitoné","Queen","Cuerina",new BigDecimal("31.00"),hoy,null)));
        String id=trabajoDe(orden(2,new CabeceraDtos.CabeceraOrden("Capitoné","Queen","Cuerina")));
        cabeceras.asignar(id,ana,encargada);
        cabeceras.subirEvidencia(id,new CabeceraDtos.Evidencia("f.jpg",JPG),encargada);
        assertEquals(0,new BigDecimal("60.00").compareTo((BigDecimal)cabeceras.verificar(id,new CabeceraDtos.Verificacion("aprobado",null),supervisora).get("monto")));
    }
}
