package com.latin.dream.erp.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Cabecera de una orden: se asigna a un trabajador, se comprueba con foto y se le paga.
 * Estados: por_asignar → asignado → en_revision → aprobado → pagado (un rechazo vuelve a asignado).
 */
@Entity @Table(name="trabajos_cabecera")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TrabajoCabecera {
    public static final String POR_ASIGNAR="por_asignar", ASIGNADO="asignado", EN_REVISION="en_revision", APROBADO="aprobado", PAGADO="pagado";
    public static final List<String> ESTADOS=List.of(POR_ASIGNAR,ASIGNADO,EN_REVISION,APROBADO,PAGADO);

    @Id @GeneratedValue(strategy=GenerationType.UUID) private String id;
    @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="orden_id",nullable=false,unique=true) private Orden orden;
    @Column(name="modelo_cabecera",nullable=false,length=100) private String modeloCabecera;
    @Column(nullable=false,length=50) private String medida;
    @Column(nullable=false,length=100) private String material;
    @Column(nullable=false) private Integer unidades;
    @Builder.Default @Column(nullable=false,length=20) private String estado = POR_ASIGNAR;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="trabajador_id") private Trabajador trabajador;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="asignado_por") private Usuario asignadoPor;
    @Column(name="asignado_en") private LocalDateTime asignadoEn;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="verificado_por") private Usuario verificadoPor;
    @Column(name="verificado_en") private LocalDateTime verificadoEn;
    @Column(name="motivo_rechazo",length=500) private String motivoRechazo;
    @Column(name="monto_unitario",precision=12,scale=2) private BigDecimal montoUnitario;
    @Column(precision=14,scale=2) private BigDecimal monto;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="pagado_por") private Usuario pagadoPor;
    @Column(name="pagado_en") private LocalDateTime pagadoEn;
    @Column(name="referencia_pago",length=200) private String referenciaPago;
    @Column(name="creado_en",nullable=false) private LocalDateTime creadoEn;
    @PrePersist void onCreate() { if (creadoEn==null) creadoEn=LocalDateTime.now(); }
}
