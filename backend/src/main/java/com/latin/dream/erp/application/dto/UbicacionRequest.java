package com.latin.dream.erp.application.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/** Posición que envía el navegador del conductor (Geolocation API). precision en metros. */
public record UbicacionRequest(
    @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal lat,
    @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal lng,
    @Min(0) @Max(100000) Integer precision
) {}
