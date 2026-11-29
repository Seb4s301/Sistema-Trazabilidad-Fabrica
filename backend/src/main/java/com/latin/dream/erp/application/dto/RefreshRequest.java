package com.latin.dream.erp.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO de entrada para renovar la sesión con un refresh token (A-02).
 */
public record RefreshRequest(
    @NotBlank(message = "El refresh token es obligatorio")
    @Size(max = 4096, message = "Refresh token inválido")
    String refreshToken
) {}
