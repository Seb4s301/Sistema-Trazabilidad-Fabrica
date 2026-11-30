package com.latin.dream.erp.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Foto enviada como prueba de una cabecera terminada. Se conservan también las rechazadas. */
@Entity @Table(name="evidencias_cabecera")
@Getter @Setter @NoArgsConstructor
public class EvidenciaCabecera {
    public static final String PENDIENTE="pendiente", APROBADO="aprobado", RECHAZADO="rechazado";

    @Id @GeneratedValue(strategy=GenerationType.UUID) private String id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="trabajo_id",nullable=false) private TrabajoCabecera trabajo;
    @Column(nullable=false,columnDefinition="bytea") private byte[] contenido;
    @Column(nullable=false,length=20) private String tipo; // image/jpeg o image/png
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="subido_por",nullable=false) private Usuario subidoPor;
    @Column(name="subido_en",nullable=false) private LocalDateTime subidoEn;
    @Column(nullable=false,length=20) private String resultado = PENDIENTE;
    @Column(length=500) private String nota;
}
