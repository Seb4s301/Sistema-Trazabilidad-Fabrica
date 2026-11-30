package com.latin.dream.erp.application.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTOs del flujo de cabeceras: asignación, evidencia, verificación, pago y catálogos. */
public final class CabeceraDtos {
    private CabeceraDtos() {}

    public static final String MEDIDAS = "1\\.5 Plazas|2 Plazas|Queen|King";

    /** Cabecera pedida dentro de una orden. Si medida viene vacía se usa la categoría del modelo de colchón. */
    public record CabeceraOrden(@NotBlank @Size(max=100) String modelo,
                                @Pattern(regexp=MEDIDAS, message="Medida inválida") String medida,
                                @NotBlank @Size(max=100) String material) {}

    public record Asignacion(@NotBlank String trabajadorId) {}

    public record Evidencia(@NotBlank @Size(max=200) String nombre,
                            @NotBlank @Size(max=6990508) String contenidoBase64) {}

    public record Verificacion(@NotBlank @Pattern(regexp="aprobado|rechazado") String resultado,
                               @Size(max=500) String nota) {}

    public record Pago(@NotEmpty @Size(max=200) List<@NotBlank String> trabajoIds,
                       @NotBlank @Size(max=200) String referencia) {}

    public record TrabajadorRequest(@NotBlank @Size(max=100) String nombre, @NotNull Boolean activo) {}

    public record TarifaCabeceraRequest(@NotBlank @Size(max=100) String modeloCabecera,
                                        @NotBlank @Pattern(regexp=MEDIDAS, message="Medida inválida") String medida,
                                        @NotBlank @Size(max=100) String material,
                                        @NotNull @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal montoUnitario,
                                        @NotNull LocalDate vigenteDesde, LocalDate vigenteHasta) {}
}
