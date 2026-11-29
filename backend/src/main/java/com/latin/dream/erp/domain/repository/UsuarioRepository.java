package com.latin.dream.erp.domain.repository;

import com.latin.dream.erp.domain.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

/**
 * Interfaz de repositorio de dominio para Usuario.
 * Define el contrato de acceso a datos sin exponer la tecnología subyacente.
 */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, String> {

    Optional<Usuario> findByCorreo(String correo);

    /** Listado mínimo para administración (A-03): sin correo ni contraseña. */
    List<UsuarioResumen> findAllByOrderByNombreAsc();

    /**
     * Revoca de forma atómica todas las sesiones del usuario (A-02): incremento en la BD,
     * sin leer-modificar-escribir, para que dos logouts simultáneos no se pisen.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Usuario u set u.tokenVersion = u.tokenVersion + 1 where u.id = :id")
    int incrementarTokenVersion(@Param("id") String id);

    /** Proyección de solo lectura con los campos imprescindibles. */
    interface UsuarioResumen {
        String getId();
        String getNombre();
        String getRol();
        String getTurno();
        Boolean getActivo();
    }
}
