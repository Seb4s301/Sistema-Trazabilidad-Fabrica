package com.latin.dream.erp.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Personal de taller que fabrica cabeceras. No inicia sesión en el sistema. */
@Entity @Table(name="trabajadores")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Trabajador {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private String id;
    @Column(nullable=false,length=100) private String nombre;
    @Builder.Default @Column(nullable=false,length=30) private String area = "cabeceras";
    @Builder.Default @Column(nullable=false) private Boolean activo = true;
    @Column(name="creado_en",nullable=false) private LocalDateTime creadoEn;
    @PrePersist void onCreate() { if (creadoEn==null) creadoEn=LocalDateTime.now(); }
}
