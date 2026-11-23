package com.latin.dream.erp.domain.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "guias_remision")
@Data
public class GuiaRemision {
    @Id
    @Column(length = 20)
    private String codigo;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] contenido;
}
