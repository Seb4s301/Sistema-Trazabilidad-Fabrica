package com.latin.dream.erp.config;

import com.latin.dream.erp.domain.entity.Usuario;
import com.latin.dream.erp.infrastructure.security.JwtAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * Configuración de infraestructura: Spring Security + JWT.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig implements WebMvcConfigurer {

    private final JwtAuthFilter jwtAuthFilter;

    @Value("${app.cors.allowed-origins:http://localhost:4200,http://127.0.0.1:4200,http://localhost:4201,http://127.0.0.1:4201}")
    private String[] corsAllowedOrigins;

    @Value("${api.prefix:/api/v1}")
    private String apiPrefix;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * M-02: CORS con credenciales solo para una lista EXPLÍCITA de orígenes exactos.
     * Se usa setAllowedOrigins (coincidencia exacta), nunca patrones; un comodín o un
     * origen mal formado en CORS_ALLOWED_ORIGINS aborta el arranque.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(validarOrigenes(corsAllowedOrigins));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Requested-With"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /** Cada origen debe ser exactamente esquema://host[:puerto], sin comodines, rutas ni "null". */
    static List<String> validarOrigenes(String[] origenes) {
        List<String> limpios = Arrays.stream(origenes == null ? new String[0] : origenes)
            .map(String::trim).filter(o -> !o.isEmpty()).map(o -> o.endsWith("/") ? o.substring(0, o.length() - 1) : o).toList();
        if (limpios.isEmpty()) {
            throw new IllegalStateException("CORS_ALLOWED_ORIGINS está vacío: define los orígenes exactos del frontend.");
        }
        for (String origen : limpios) {
            if (origen.contains("*") || origen.equalsIgnoreCase("null")
                || !origen.matches("(?i)https?://[a-z0-9.-]+(:\\d{1,5})?")) {
                throw new IllegalStateException("Origen CORS no permitido: '" + origen + "'. Usa orígenes exactos como "
                    + "https://erp.midominio.com (sin comodines ni rutas); con credenciales un comodín permite robar sesiones.");
            }
        }
        return limpios;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/auth/login", apiPrefix + "/auth/refresh", apiPrefix + "/auth/logout").permitAll()
                .requestMatchers(apiPrefix + "/administracion/**").hasAnyAuthority("gerente", "supervisora")
                // Cabeceras: asignar y subir foto (encargada), verificar (supervisora/gerente), pagar (gerencia y contabilidad).
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/cabeceras/*/asignar", apiPrefix + "/cabeceras/*/evidencias").hasAnyAuthority("gerente", "supervisora", "encargado_area")
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/cabeceras/*/verificar").hasAnyAuthority("gerente", "supervisora")
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/cabeceras/pagos").hasAnyAuthority("gerente", "supervisora", "contabilidad", "caja_chica")
                .requestMatchers(apiPrefix + "/cabeceras/**").hasAnyAuthority("gerente", "supervisora", "encargado_area", "contabilidad", "caja_chica")
                // M-01: la guía de remisión (datos de cliente/destino) solo para gerencia y despacho
                .requestMatchers(org.springframework.http.HttpMethod.GET, apiPrefix + "/despachos/*/guia-remision").hasAnyAuthority("gerente", "supervisora", "conductor")
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/comisiones/**").hasAnyAuthority("gerente", "supervisora", "contabilidad", "caja_chica")
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/despachos/**").hasAnyAuthority("gerente", "supervisora", "conductor")
                .requestMatchers(org.springframework.http.HttpMethod.PUT, apiPrefix + "/despachos/**").hasAnyAuthority("gerente", "supervisora", "conductor")
                .requestMatchers(org.springframework.http.HttpMethod.PUT, apiPrefix + "/ordenes/**").hasAnyAuthority("gerente", "supervisora", "vendedora")
                .requestMatchers(org.springframework.http.HttpMethod.DELETE, apiPrefix + "/ordenes/**").hasAnyAuthority("gerente", "supervisora", "vendedora")
                .requestMatchers(apiPrefix + "/comisiones/**").hasAnyAuthority("gerente", "supervisora", "contabilidad", "caja_chica")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, apiPrefix + "/despachos/**").hasAnyAuthority("gerente", "supervisora", "conductor")
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/produccion/**").hasAnyAuthority("gerente", "supervisora", "encargado_area")
                .requestMatchers(org.springframework.http.HttpMethod.POST, apiPrefix + "/ordenes/**").hasAnyAuthority("gerente", "supervisora", "vendedora")
                // Lectura por módulo (misma matriz que AuthService.ACCESO en el frontend).
                .requestMatchers(org.springframework.http.HttpMethod.GET, apiPrefix + "/resumen", apiPrefix + "/resumen/**").hasAnyAuthority("gerente", "supervisora")
                .requestMatchers(org.springframework.http.HttpMethod.GET, apiPrefix + "/ordenes", apiPrefix + "/ordenes/**").hasAnyAuthority("gerente", "supervisora", "vendedora", "encargado_area", "contabilidad", "caja_chica")
                .requestMatchers(org.springframework.http.HttpMethod.GET, apiPrefix + "/produccion", apiPrefix + "/produccion/**").hasAnyAuthority("gerente", "supervisora", "encargado_area", "vendedora", "contabilidad", "caja_chica")
                // Lotes disponibles solo sirve para programar un despacho.
                .requestMatchers(org.springframework.http.HttpMethod.GET, apiPrefix + "/despachos/lotes-disponibles").hasAnyAuthority("gerente", "supervisora", "conductor")
                .requestMatchers(org.springframework.http.HttpMethod.GET, apiPrefix + "/despachos", apiPrefix + "/despachos/**").hasAnyAuthority("gerente", "supervisora", "conductor", "vendedora", "contabilidad", "caja_chica")
                // /catalogos (modelos y opciones de formulario) y /auth quedan para cualquier sesión válida.
                .anyRequest().authenticated()
            )
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, ex) -> response.sendError(401))
                .accessDeniedHandler((request, response, ex) -> response.sendError(403)))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new HandlerMethodArgumentResolver() {

            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(com.latin.dream.erp.crosscutting.annotation.UsuarioActual.class)
                    && Usuario.class.isAssignableFrom(parameter.getParameterType());
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof Usuario) {
                    return auth.getPrincipal();
                }
                return null;
            }
        });
    }
}
