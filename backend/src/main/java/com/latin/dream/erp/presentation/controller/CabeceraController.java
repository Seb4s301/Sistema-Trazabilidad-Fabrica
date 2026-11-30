package com.latin.dream.erp.presentation.controller;

import com.latin.dream.erp.application.dto.CabeceraDtos;
import com.latin.dream.erp.application.service.CabeceraService;
import com.latin.dream.erp.crosscutting.annotation.UsuarioActual;
import com.latin.dream.erp.domain.entity.Usuario;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Flujo de cabeceras. Los permisos por rol están en SecurityConfig:
 * asignar/foto → encargado_area, supervisora, gerente · verificar → supervisora, gerente ·
 * pagar → gerente, supervisora, contabilidad, caja_chica.
 */
@RestController
@RequestMapping("${api.prefix}/cabeceras")
public class CabeceraController {
    private final CabeceraService service;
    public CabeceraController(CabeceraService service) { this.service = service; }

    @GetMapping
    public Map<String,Object> listar(@RequestParam(required=false) String estado) { return service.listar(estado); }

    @PostMapping("/{id}/asignar")
    public Map<String,Object> asignar(@PathVariable String id, @Valid @RequestBody CabeceraDtos.Asignacion r, @UsuarioActual Usuario usuario) {
        return service.asignar(id, r.trabajadorId(), usuario);
    }

    @PostMapping("/{id}/evidencias")
    public Map<String,Object> subirEvidencia(@PathVariable String id, @Valid @RequestBody CabeceraDtos.Evidencia r, @UsuarioActual Usuario usuario) {
        return service.subirEvidencia(id, r, usuario);
    }

    /**
     * La foto la subió otro usuario: se sirve con su tipo verificado por firma, sin sniffing
     * y con CSP sandbox para que no pueda ejecutar nada en el origen de la app.
     */
    @GetMapping("/evidencias/{id}")
    public ResponseEntity<byte[]> evidencia(@PathVariable String id) {
        var foto = service.obtenerEvidencia(id);
        return ResponseEntity.ok()
            .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .header("Content-Security-Policy", "sandbox; default-src 'none'")
            .header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType(foto.getTipo()))
            .body(foto.getContenido());
    }

    @PostMapping("/{id}/verificar")
    public Map<String,Object> verificar(@PathVariable String id, @Valid @RequestBody CabeceraDtos.Verificacion r, @UsuarioActual Usuario usuario) {
        return service.verificar(id, r, usuario);
    }

    @PostMapping("/pagos")
    public Map<String,Object> pagar(@Valid @RequestBody CabeceraDtos.Pago r, @UsuarioActual Usuario usuario) {
        return service.pagar(r, usuario);
    }
}
