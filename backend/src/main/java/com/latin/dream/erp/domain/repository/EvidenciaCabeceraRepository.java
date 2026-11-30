package com.latin.dream.erp.domain.repository;

import com.latin.dream.erp.domain.entity.EvidenciaCabecera;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.*;

public interface EvidenciaCabeceraRepository extends JpaRepository<EvidenciaCabecera,String> {

    /** Metadatos de las fotos (sin el contenido binario), la más reciente primero. */
    @Query("select e.id as id, e.trabajo.id as trabajoId, e.tipo as tipo, e.subidoEn as subidoEn, e.resultado as resultado, "
        + "e.nota as nota, u.nombre as subidoPor from EvidenciaCabecera e join e.subidoPor u "
        + "where e.trabajo.id in :trabajoIds order by e.subidoEn desc")
    List<Resumen> resumenPorTrabajos(@Param("trabajoIds") Collection<String> trabajoIds);

    Optional<EvidenciaCabecera> findFirstByTrabajoIdAndResultadoOrderBySubidoEnDesc(String trabajoId,String resultado);

    interface Resumen {
        String getId(); String getTrabajoId(); String getTipo(); LocalDateTime getSubidoEn();
        String getResultado(); String getNota(); String getSubidoPor();
    }
}
