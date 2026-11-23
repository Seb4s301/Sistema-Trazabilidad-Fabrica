package com.latin.dream.erp.domain.entity;

import com.latin.dream.erp.crosscutting.exception.BusinessException;
import java.util.List;

public final class AreaComision {
    public static final String TAPICERIA = "tapiceria";
    public static final List<String> TODAS = List.of(TAPICERIA, "carpinteria", "cabeceras");
    public static List<String> subareas(String area) {
        return switch (validar(area)) {
            case "tapiceria" -> List.of("tapiceria-1", "tapiceria-2", "tapiceria-3");
            case "carpinteria" -> List.of("carpinteria-tarimas-1", "carpinteria-tarimas-2", "carpinteria-cabeceras-1", "carpinteria-cabeceras-2");
            default -> List.of("cabeceras");
        };
    }
    public static String validarSubarea(String area, String subarea) {
        List<String> disponibles = subareas(area);
        if (subarea == null) return disponibles.get(0);
        if (!disponibles.contains(subarea)) throw new BusinessException("SUBAREA_COMISION_INVALIDA", "La subárea no pertenece al área seleccionada");
        return subarea;
    }
    private AreaComision() {}
    public static String validar(String area) {
        if (area == null) return TAPICERIA;
        if (!TODAS.contains(area)) throw new BusinessException("AREA_COMISION_INVALIDA", "Selecciona Tapicería, Carpintería o Cabeceras");
        return area;
    }
}
