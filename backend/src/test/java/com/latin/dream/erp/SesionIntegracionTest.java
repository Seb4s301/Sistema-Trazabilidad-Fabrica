package com.latin.dream.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.domain.repository.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * A-02 / A-03 / M-05 / M-06 de extremo a extremo (HTTP + filtro JWT + BD H2).
 */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:sesiones;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.show-sql=false", "spring.sql.init.mode=never", "spring.flyway.enabled=false", "app.seed.enabled=false",
    "jwt.secret=clave-de-prueba-aislada-de-mas-de-32-bytes", "jwt.expiration=3600000", "api.prefix=/api/v1"
})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD) // limitador de login limpio por prueba
class SesionIntegracionTest {

    static final String COOKIE = "ld_refresh";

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

    MvcResult login(String correo, String password, boolean recordar) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content(json.writeValueAsString(Map.of("correo", correo, "password", password, "recordar", recordar))))
            .andExpect(status().isOk()).andReturn();
    }

    String token(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }

    Cookie refresh(MvcResult r) {
        Cookie c = r.getResponse().getCookie(COOKIE);
        assertNotNull(c, "el login/refresh debe entregar la cookie del refresh token");
        return c;
    }

    @Test void refreshTokenSoloViajaEnCookieHttpOnlySecureSameSiteStrict() throws Exception {
        MvcResult sesion = login("gerente@ejemplo.test", "Clave-Segura-1", false);
        JsonNode cuerpo = json.readTree(sesion.getResponse().getContentAsString());
        assertFalse(cuerpo.has("refreshToken"), "M-06: el refresh token no debe ser legible por JavaScript");
        assertEquals(3600, cuerpo.get("expiraEn").asLong());

        String setCookie = sesion.getResponse().getHeader("Set-Cookie");
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Secure"));
        assertTrue(setCookie.contains("SameSite=Strict"));
        assertTrue(setCookie.contains("Path=/api/v1/auth"));
        assertFalse(setCookie.contains("Max-Age"), "sin Recordarme la cookie es de sesión");

        String persistente = login("gerente@ejemplo.test", "Clave-Segura-1", true).getResponse().getHeader("Set-Cookie");
        assertTrue(persistente.contains("Max-Age=604800"), "con Recordarme la cookie persiste 7 días");
    }

    @Test void logoutRevocaAccessYRefreshDeInmediatoYBorraLaCookie() throws Exception {
        MvcResult sesion = login("gerente@ejemplo.test", "Clave-Segura-1", true);
        String access = token(sesion);
        Cookie refresh = refresh(sesion);

        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + access)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + refresh.getValue())).andExpect(status().isUnauthorized());

        MvcResult salida = mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + access)
                .header("X-Requested-With", "XMLHttpRequest").cookie(refresh))
            .andExpect(status().isNoContent()).andReturn();
        assertEquals(0, salida.getResponse().getCookie(COOKIE).getMaxAge(), "logout borra la cookie");

        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + access)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "XMLHttpRequest").cookie(refresh))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("SESION_INVALIDA"));

        String nuevo = token(login("gerente@ejemplo.test", "Clave-Segura-1", false));
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + nuevo)).andExpect(status().isOk());
    }

    @Test void logoutSoloConLaCookieTambienRevoca() throws Exception {
        MvcResult sesion = login("gerente@ejemplo.test", "Clave-Segura-1", false);
        mvc.perform(post("/api/v1/auth/logout").header("X-Requested-With", "XMLHttpRequest").cookie(refresh(sesion)))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + token(sesion))).andExpect(status().isUnauthorized());
    }

    @Test void refreshConCookieRotaYConservaRecordarme() throws Exception {
        MvcResult sesion = login("gerente@ejemplo.test", "Clave-Segura-1", true);
        MvcResult renovada = mvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "XMLHttpRequest").cookie(refresh(sesion)))
            .andExpect(status().isOk()).andReturn();
        assertTrue(renovada.getResponse().getHeader("Set-Cookie").contains("Max-Age=604800"));
        mvc.perform(get("/api/v1/catalogos").header("Authorization", "Bearer " + token(renovada))).andExpect(status().isOk());

        // sin cookie, o sin la cabecera anti-CSRF, no se renueva
        mvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "XMLHttpRequest")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh(sesion))).andExpect(status().isBadRequest());
        // un access token puesto en la cookie no sirve para renovar
        mvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "XMLHttpRequest").cookie(new Cookie(COOKIE, token(sesion))))
            .andExpect(status().isUnauthorized());
    }

    @Test void loginSeBloqueaTrasVariosFallosYNoRevelaSiElCorreoExiste() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                    .content("{\"correo\":\"gerente@ejemplo.test\",\"password\":\"mala-" + i + "\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"));
        }
        // bloqueado incluso con la contraseña correcta
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"correo\":\"gerente@ejemplo.test\",\"password\":\"Clave-Segura-1\"}"))
            .andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.codigo").value("DEMASIADOS_INTENTOS"));
        // un correo inexistente responde igual que uno real con contraseña errónea
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"correo\":\"nadie@ejemplo.test\",\"password\":\"x\"}"))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"));
        // otros usuarios no quedan afectados
        login("chofer@ejemplo.test", "Clave-Segura-2", false);
    }

    @Test void catalogoGeneralNoExponeUsuariosYElListadoEsSoloParaAdministracion() throws Exception {
        String chofer = token(login("chofer@ejemplo.test", "Clave-Segura-2", false));
        String gerente = token(login("gerente@ejemplo.test", "Clave-Segura-1", false));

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
