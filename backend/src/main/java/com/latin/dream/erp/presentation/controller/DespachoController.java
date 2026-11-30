package com.latin.dream.erp.presentation.controller;

import com.latin.dream.erp.application.service.DespachoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("${api.prefix}/despachos")
public class DespachoController {

    private final DespachoService despachoService;

    public DespachoController(DespachoService despachoService) {
        this.despachoService = despachoService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getDespachos() {
        return ResponseEntity.ok(despachoService.getDespachosData());
    }

    @PatchMapping("/{codigo}/estado")
    public ResponseEntity<Map<String, Object>> actualizarEstado(@PathVariable String codigo,
                                                                @RequestBody Map<String, String> payload,
            @com.latin.dream.erp.crosscutting.annotation.UsuarioActual com.latin.dream.erp.domain.entity.Usuario usuario) {
        String estado = payload.get("estado");
        return ResponseEntity.ok(despachoService.actualizarEstado(codigo, estado, usuario));
    }
    /** Última ubicación del conductor. PUT /despachos/** ya está limitado a gerente, supervisora y conductor. */
    @PutMapping("/{codigo}/ubicacion")
    public ResponseEntity<?> ubicacion(@PathVariable String codigo,@jakarta.validation.Valid @RequestBody com.latin.dream.erp.application.dto.UbicacionRequest request,
            @com.latin.dream.erp.crosscutting.annotation.UsuarioActual com.latin.dream.erp.domain.entity.Usuario usuario) {
        return ResponseEntity.ok(despachoService.registrarUbicacion(codigo,request,usuario));
    }
    @GetMapping("/lotes-disponibles")
    public ResponseEntity<?> disponibles() { return ResponseEntity.ok(despachoService.disponibles()); }

    /**
     * M-01: solo gerente, supervisora y conductor (regla en SecurityConfig).
     * M-07: el PDF lo subió otro usuario, así que se entrega SIEMPRE como descarga (attachment),
     * nunca para renderizarse dentro del origen de la app, y con CSP sandbox por si el
     * navegador intentara abrirlo igualmente.
     */
    @GetMapping(value="/{codigo}/guia-remision",produces="application/pdf")
    public ResponseEntity<byte[]> guia(@PathVariable String codigo) {
        var guia=despachoService.obtenerGuia(codigo);
        var disposicion=org.springframework.http.ContentDisposition.attachment()
            .filename("guia-remision-"+guia.getCodigo().replaceAll("[^A-Za-z0-9-]","")+".pdf").build();
        return ResponseEntity.ok()
            .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,disposicion.toString())
            .header("Cache-Control","no-store")
            .header("Content-Security-Policy","sandbox; default-src 'none'")
            .header("X-Content-Type-Options","nosniff")
            .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
            .body(guia.getContenido());
    }
    @PostMapping
    public ResponseEntity<?> crear(@jakarta.validation.Valid @RequestBody com.latin.dream.erp.application.dto.DespachoRequest request,
            @com.latin.dream.erp.crosscutting.annotation.UsuarioActual com.latin.dream.erp.domain.entity.Usuario usuario) {
        return ResponseEntity.ok(despachoService.crear(request,usuario));
    }
    @PutMapping("/{codigo}")
    public ResponseEntity<?> editar(@PathVariable String codigo,@jakarta.validation.Valid @RequestBody com.latin.dream.erp.application.dto.DespachoRequest request,
            @com.latin.dream.erp.crosscutting.annotation.UsuarioActual com.latin.dream.erp.domain.entity.Usuario usuario) {
        return ResponseEntity.ok(despachoService.editar(codigo,request,usuario));
    }
}
