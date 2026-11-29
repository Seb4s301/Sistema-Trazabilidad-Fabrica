package com.latin.dream.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.domain.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * A-02 / A-03 de extremo a extremo (HTTP + filtro JWT + BD H2).
 */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:sesiones;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.show-sql=false", "spring.sql.init.mode=never", "app.seed.enabled=false",
    "jwt.secret=clave-de-prueba-aislada-de-mas-de-32-bytes", "jwt.expiration=3600000", "api.prefix=/api/v1"
})
@AutoConfigureMockMvc
class SesionIntegracionTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    final ObjectMapper json = new ObjectMapper();

    @BeforeEach void crearUsuarios() {
        usuarios.deleteAll();
        usuarios.save(Usuario.builder().nombre("Gerente").correo("gerente@ejemplo.test").rol("gerente")
            .password(encoder.encode("Clave-Segura-1")).activo(true).build());
        usuarios.save(Usuario.builder().nombre("Chofer").correo("chofer@ejemplo.test").rol("conductor")
            .password(encoder.encode("Clave-Segura-2")).activo(true).build());
    }

    JsonNode login(String correo, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("correo", correo, "password", password))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test void logoutRevocaAccessYRefreshTokenDeInmediato() throws Exception {
        JsonNode sesion = login("gerente@ejemplo.test", "Clave-Segura-1");
        String access = sesion.get("token").asText();
        String refresh = sesion.get("refreshToken").asText();
        assertEquals(3600, sesion.get("expiraEn").asLong());

        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + access)).andExpect(status().isOk());
        // un refresh token no sirve para llamar a la API
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + refresh)).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + access)).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + access)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", refresh))))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("SESION_INVALIDA"));
        // tras volver a iniciar sesión todo funciona de nuevo
        String nuevo = login("gerente@ejemplo.test", "Clave-Segura-1").get("token").asText();
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + nuevo)).andExpect(status().isOk());
    }

    @Test void refreshEmiteUnParNuevoYUnAccessTokenNoSirveParaRefrescar() throws Exception {
        JsonNode sesion = login("gerente@ejemplo.test", "Clave-Segura-1");
        String body = mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", sesion.get("refreshToken").asText()))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String access = json.readTree(body).get("token").asText();
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + access)).andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", sesion.get("token").asText()))))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
    }

    @Test void catalogoGeneralNoExponeUsuariosYElListadoEsSoloParaAdministracion() throws Exception {
        String chofer = login("chofer@ejemplo.test", "Clave-Segura-2").get("token").asText();
        String gerente = login("gerente@ejemplo.test", "Clave-Segura-1").get("token").asText();

        String catalogo = mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + chofer))
            .andExpect(status().isOk()).andExpect(jsonPath("$.usuarios").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        assertFalse(catalogo.contains("@ejemplo.test"), "El catálogo no debe filtrar correos");

        mvc.perform(get("/api/v1/administracion/usuarios").header("Authorization", "Bearer " + chofer))
            .andExpect(status().isForbidden());
        String lista = mvc.perform(get("/api/v1/administracion/usuarios").header("Authorization", "Bearer " + gerente))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].nombre").exists()).andExpect(jsonPath("$[0].rol").exists())
            .andReturn().getResponse().getContentAsString();
        assertFalse(lista.contains("@ejemplo.test") || lista.contains("correo") || lista.contains("password"));
    }
}
