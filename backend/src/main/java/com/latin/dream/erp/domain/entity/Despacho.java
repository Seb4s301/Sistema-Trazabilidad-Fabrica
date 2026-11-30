package com.latin.dream.erp.domain.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Entidad de dominio: Despacho y Transporte.
 */
@Entity
@Table(name = "despachos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Despacho {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, length = 20, unique = true)
    private String codigo; // DS-XXXX

    @Column(name="solicitud_id",unique=true,length=36)
    private String solicitudId;

    @Column(name="entregado_en")
    private LocalDateTime entregadoEn;

    @Column(nullable = false, length = 150)
    private String cliente;

    @Column(nullable = false, length = 200)
    private String destino;

    @Column(nullable = false)
    private Integer unidades;

    @Column(nullable = false, length = 30)
    private String estado; // programado, transito, entregado, cancelado

    @Column(name = "fecha_salida")
    private LocalDate fechaSalida;

    @Column(name = "fecha_entrega_estimada")
    private LocalDate fechaEntregaEstimada;

    @Column(name = "hora_salida")
    private LocalTime horaSalida;

    @Column(name = "hora_entrega_estimada")
    private LocalTime horaEntregaEstimada;

    @Column(name = "guia_remision_nombre", length = 200)
    private String guiaRemisionNombre;

    @Column(length = 50)
    private String vehiculo;

    @Column(length = 100)
    private String conductor;

    /** Última ubicación compartida por el conductor (no es seguimiento en tiempo real). */
    @Column(name = "ubicacion_lat", precision = 9, scale = 6)
    private java.math.BigDecimal ubicacionLat;

    @Column(name = "ubicacion_lng", precision = 9, scale = 6)
    private java.math.BigDecimal ubicacionLng;

    @Column(name = "ubicacion_precision")
    private Integer ubicacionPrecision;

    @Column(name = "ubicacion_en")
    private LocalDateTime ubicacionEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ubicacion_por")
    private Usuario ubicacionPor;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;

    @PrePersist
    void onCreate() {
        this.creadoEn = LocalDateTime.now();
        this.actualizadoEn = LocalDateTime.now();
    }

    @PreUpdate
    void onUpdate() {
        this.actualizadoEn = LocalDateTime.now();
    }
}
