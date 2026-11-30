package com.latin.dream.erp.presentation.controller;
import com.latin.dream.erp.application.service.CatalogoGestionService;
import com.latin.dream.erp.application.dto.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("${api.prefix}/administracion")
public class AdministracionController {
    private final CatalogoGestionService service;
    private final com.latin.dream.erp.application.service.CabeceraService cabeceras;
    public AdministracionController(CatalogoGestionService service, com.latin.dream.erp.application.service.CabeceraService cabeceras) { this.service=service; this.cabeceras=cabeceras; }
    @GetMapping("/cabeceras") public Object catalogoCabeceras() { return cabeceras.catalogo(); }
    @PostMapping("/trabajadores") public Object crearTrabajador(@Valid @RequestBody CabeceraDtos.TrabajadorRequest r) { return cabeceras.trabajador(null,r); }
    @PutMapping("/trabajadores/{id}") public Object editarTrabajador(@PathVariable String id,@Valid @RequestBody CabeceraDtos.TrabajadorRequest r) { return cabeceras.trabajador(id,r); }
    @PostMapping("/tarifas-cabecera") public Object crearTarifaCabecera(@Valid @RequestBody CabeceraDtos.TarifaCabeceraRequest r) { return cabeceras.tarifa(null,r); }
    @PutMapping("/tarifas-cabecera/{id}") public Object editarTarifaCabecera(@PathVariable String id,@Valid @RequestBody CabeceraDtos.TarifaCabeceraRequest r) { return cabeceras.tarifa(id,r); }
    @GetMapping public Object listar() { return service.listar(); }
    /** A-03: protegido por SecurityConfig (/administracion/** → gerente, supervisora). */
    @GetMapping("/usuarios") public Object usuarios() { return service.usuarios(); }
    @PostMapping("/modelos") public Object crearModelo(@Valid @RequestBody ModeloRequest r) { return service.modelo(null,r); }
    @PutMapping("/modelos/{id}") public Object editarModelo(@PathVariable String id,@Valid @RequestBody ModeloRequest r) { return service.modelo(id,r); }
    @PostMapping("/tarifas") public Object crearTarifa(@Valid @RequestBody TarifaRequest r) { return service.tarifa(null,r); }
    @PutMapping("/tarifas/{id}") public Object editarTarifa(@PathVariable String id,@Valid @RequestBody TarifaRequest r) { return service.tarifa(id,r); }
}
