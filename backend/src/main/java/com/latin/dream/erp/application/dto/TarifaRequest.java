package com.latin.dream.erp.application.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
public record TarifaRequest(@NotBlank String modeloId,@NotNull @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal precioBase,
    @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer=3,fraction=2) BigDecimal porcentaje,
    @NotNull LocalDate vigenteDesde,LocalDate vigenteHasta, @Pattern(regexp="tapiceria|carpinteria|cabeceras") String area, @Size(max=30) String subarea) {
    public TarifaRequest(String modeloId, BigDecimal precioBase, BigDecimal porcentaje, LocalDate vigenteDesde, LocalDate vigenteHasta, String area) {
        this(modeloId,precioBase,porcentaje,vigenteDesde,vigenteHasta,area,null);
    }
    public TarifaRequest(String modeloId, BigDecimal precioBase, BigDecimal porcentaje, LocalDate vigenteDesde, LocalDate vigenteHasta) {
        this(modeloId,precioBase,porcentaje,vigenteDesde,vigenteHasta,"tapiceria");
    }
}
