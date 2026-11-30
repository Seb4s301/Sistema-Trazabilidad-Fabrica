package com.latin.dream.erp.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Monto por unidad que se paga al trabajador según modelo de cabecera, medida y material. */
@Entity @Table(name="tarifas_cabecera")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TarifaCabecera {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private String id;
    @Column(name="modelo_cabecera",nullable=false,length=100) private String modeloCabecera;
    @Column(nullable=false,length=50) private String medida;
    @Column(nullable=false,length=100) private String material;
    @Column(name="monto_unitario",nullable=false,precision=12,scale=2) private BigDecimal montoUnitario;
    @Column(name="vigente_desde",nullable=false) private LocalDate vigenteDesde;
    @Column(name="vigente_hasta") private LocalDate vigenteHasta;
    @Column(name="creado_en",nullable=false) private LocalDateTime creadoEn;
    @PrePersist void onCreate() { if (creadoEn==null) creadoEn=LocalDateTime.now(); }

    public boolean vigenteEn(LocalDate fecha) {
        return !vigenteDesde.isAfter(fecha) && (vigenteHasta==null || !vigenteHasta.isBefore(fecha));
    }
}
