package com.latin.dream.erp.presentation.controller;

import com.latin.dream.erp.application.service.ComisionesService;
import com.latin.dream.erp.application.service.ReporteExcelService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller de presentación: Comisiones por producto.
 * Principio de Responsabilidad Única (SRP): expone los endpoints HTTP para consulta
 * y exportación de comisiones.
 */
@RestController
@RequestMapping("${api.prefix}/comisiones")
public class ComisionesController {

    private final ComisionesService comisionesService;
    private final ReporteExcelService reporteExcelService;
    private final com.latin.dream.erp.application.service.CabeceraService cabeceraService;

    public ComisionesController(ComisionesService comisionesService,
                                ReporteExcelService reporteExcelService,
                                com.latin.dream.erp.application.service.CabeceraService cabeceraService) {
        this.comisionesService = comisionesService;
        this.reporteExcelService = reporteExcelService;
        this.cabeceraService = cabeceraService;
    }

    /** Cabeceras: se paga por trabajador según los trabajos aprobados en el período. */
    @GetMapping("/cabeceras")
    public ResponseEntity<Map<String, Object>> getComisionesCabeceras(@RequestParam(required=false) String periodo) {
        return ResponseEntity.ok(cabeceraService.comisiones(ComisionesService.periodo(periodo)));
    }

    @GetMapping("/cabeceras/reporte/excel")
    public ResponseEntity<byte[]> exportarCabecerasExcel(@RequestParam(required=false) String periodo) {
        byte[] excelBytes = reporteExcelService.exportarComisionesCabeceras(ComisionesService.periodo(periodo));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Reporte_Cabeceras_LatinDream.xlsx\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(excelBytes);
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getComisiones(@RequestParam(required=false) String periodo, @RequestParam(defaultValue="tapiceria") String area, @RequestParam(required=false) String subarea) {
        return ResponseEntity.ok(comisionesService.getComisionesData(ComisionesService.periodo(periodo),com.latin.dream.erp.domain.entity.AreaComision.validar(area),subarea));
    }

    @GetMapping("/reporte/excel")
    public ResponseEntity<byte[]> exportarReporteExcel(@RequestParam(required=false) String periodo, @RequestParam(defaultValue="tapiceria") String area, @RequestParam(required=false) String subarea) {
        byte[] excelBytes = reporteExcelService.exportarReporteComisiones(ComisionesService.periodo(periodo),com.latin.dream.erp.domain.entity.AreaComision.validar(area),subarea);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Reporte_Comisiones_LatinDream.xlsx\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(excelBytes);
    }
    @PostMapping("/ordenes/{id}/liquidar")
    public ResponseEntity<?> liquidar(@PathVariable String id,@RequestParam(defaultValue="tapiceria") String area,@RequestParam(required=false) String subarea,@com.latin.dream.erp.crosscutting.annotation.UsuarioActual com.latin.dream.erp.domain.entity.Usuario usuario) {
        return ResponseEntity.ok(comisionesService.liquidar(id,area,subarea,usuario));
    }
    @PostMapping("/liquidaciones/{id}/pago")
    public ResponseEntity<?> pagar(@PathVariable String id,@RequestBody Map<String,String> body,
            @com.latin.dream.erp.crosscutting.annotation.UsuarioActual com.latin.dream.erp.domain.entity.Usuario usuario) {
        comisionesService.pagar(id,body.get("referencia"),usuario); return ResponseEntity.ok(Map.of("mensaje","Pago registrado"));
    }
}
