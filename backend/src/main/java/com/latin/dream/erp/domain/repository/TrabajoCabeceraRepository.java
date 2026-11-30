package com.latin.dream.erp.domain.repository;

import com.latin.dream.erp.domain.entity.TrabajoCabecera;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.*;

public interface TrabajoCabeceraRepository extends JpaRepository<TrabajoCabecera,String> {
    @EntityGraph(attributePaths={"orden","trabajador","verificadoPor","pagadoPor"})
    List<TrabajoCabecera> findAllByOrderByCreadoEnDesc();

    /** Trabajos aprobados o pagados cuya verificación cae en el rango (el periodo de pago). */
    @EntityGraph(attributePaths={"orden","trabajador","verificadoPor","pagadoPor"})
    List<TrabajoCabecera> findByEstadoInAndVerificadoEnGreaterThanEqualAndVerificadoEnLessThan(Collection<String> estados,LocalDateTime desde,LocalDateTime hasta);

    Optional<TrabajoCabecera> findByOrdenId(String ordenId);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TrabajoCabecera t where t.id=:id")
    Optional<TrabajoCabecera> bloquearPorId(@Param("id") String id);
}
