package com.latin.dream.erp.domain.repository;

import com.latin.dream.erp.domain.entity.TarifaCabecera;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TarifaCabeceraRepository extends JpaRepository<TarifaCabecera,String> {
    List<TarifaCabecera> findByModeloCabeceraAndMedidaAndMaterial(String modeloCabecera,String medida,String material);
    List<TarifaCabecera> findAllByOrderByModeloCabeceraAscMedidaAscMaterialAscVigenteDesdeDesc();
}
