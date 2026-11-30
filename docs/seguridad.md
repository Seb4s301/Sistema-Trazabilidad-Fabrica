# Seguridad: correcciones del pentest

Este documento resume cómo se corrigieron los hallazgos de severidad **alta** (A-01 a A-04) y **media** (M-01 a M-07) del informe de pentesting. Indica qué cambió, dónde está el código y cómo comprobarlo.

Commits en `fix/seguridad-hallazgos-altos`:

- `9765148`: A-01, A-02 y A-03.
- `e8b5118`: A-04 (Angular 17 → 21).
- `18ce5d8`: M-01 a M-07.

Rutas abreviadas: `backend/…/` equivale a `backend/src/main/java/com/latin/dream/erp/`.

---

## Hallazgos altos

### A-01 · Clave JWT débil o de ejemplo

- `JwtConfig` valida `JWT_SECRET` al arrancar. El backend **no arranca** si la clave falta, tiene menos de 32 bytes, es un valor de ejemplo conocido (`123456`, `secret`, `cambia_esta_clave…`) o tiene muy poca variedad de caracteres. El mensaje de error no muestra la clave.
- La vida del refresh token debe ser mayor que la del access token. Si el access token dura más de 2 horas, se registra un aviso.
- Código: `backend/…/infrastructure/security/JwtConfig.java`.
- Prueba: `JwtSeguridadTest`.

> Una clave que estuvo alguna vez en git se considera comprometida: hay que rotarla aunque se haya borrado del repositorio.

### A-02 · Tokens sin revocación y con vida larga

- **Access token:** 1 hora (`JWT_EXPIRATION=3600000`). **Refresh token:** 7 días (`JWT_REFRESH_EXPIRATION`).
- Cada token lleva `iss`, `aud`, `typ` (`access` o `refresh`) y `ver`. El servidor exige `iss` y `aud`, y no acepta un refresh token como access token ni a la inversa.
- **Revocación:** la columna `usuarios.token_version` se copia en el claim `ver`. El logout la incrementa de forma atómica, así que todos los tokens anteriores del usuario dejan de valer en todos los dispositivos.
- **Rotación:** cada `/auth/refresh` emite un refresh token nuevo.
- El filtro JWT sigue comprobando en cada petición que el usuario esté activo.
- Código: `JwtService.java`, `AuthService.java`, `AuthController.java`, `UsuarioRepository.incrementarTokenVersion`.
- Migración: `V2__token_version_usuarios.sql`.
- Prueba: `SesionIntegracionTest`.

### A-03 · Exposición de usuarios en `/catalogos`

- `GET /catalogos` ya no devuelve la lista de usuarios.
- Nuevo `GET /administracion/usuarios`, solo para gerente y supervisora. Devuelve `id`, `nombre`, `rol`, `turno` y `activo`, **sin correos**.
- Código: `CatalogoController.java`, `AdministracionController.java`, `CatalogoGestionService.usuarios()`.

### A-04 · Angular 17 sin soporte

- Actualizado a **Angular 22.3.0**, TypeScript 6.0.3 y Zone.js 0.16.3 con las migraciones oficiales de Angular. Se conserva explícitamente la detección de cambios y el transporte XHR de la aplicación.
- El proyecto usa **npm 11.20.0**, declarado en `packageManager`, y el constructor actual `@angular/build` (esbuild).
- El lockfile se instala con `npm ci`. `npm audit` reportó **0 vulnerabilidades**, tanto en producción como en desarrollo, el 29 de noviembre de 2026; vuelve a ejecutarlo para revisar los avisos vigentes.
- **Versión de referencia: Node.js 26.13.1 LTS**, indicada en `frontend/.nvmrc`.
- El backend usa Java 25 LTS y Spring Boot 4.2.0; sus dependencias de seguridad y JSON se gestionan con el BOM de Spring Boot. Las versiones completas están en la sección «Pila Tecnológica» del [README](../README.md).

---

## Hallazgos medios

### M-01 · Guía de remisión accesible a cualquier rol

- `GET /despachos/{codigo}/guia-remision` solo lo permiten gerente, supervisora y conductor. El resto recibe `403`.
- El frontend oculta el botón con `AuthService.puedeVerGuiaRemision()`.
- Código: `SecurityConfig.java`.
- Prueba: `SeguridadApiTest.guiaPdfSoloParaGerenciaYDespacho`.

### M-02 · CORS con patrones y credenciales

- Se usan orígenes exactos (`setAllowedOrigins`) en lugar de patrones.
- `SecurityConfig.validarOrigenes` impide arrancar si `CORS_ALLOWED_ORIGINS` contiene `*`, subdominios comodín, `null`, rutas o una lista vacía.
- Las cabeceras permitidas son explícitas: `Authorization`, `Content-Type`, `Accept` y `X-Requested-With`.
- Prueba: `CorsOrigenesTest`.

### M-03 · DDL ejecutado en cada arranque

- `schema.sql` pasó a ser la migración Flyway `V1__esquema_inicial.sql`, y `spring.sql.init.mode` quedó en `never`.
- Detalle en [README.md](README.md) de esta carpeta.

### M-04 · Información sensible en logs

- `JPA_SHOW_SQL=false`. Los loggers de Hibernate SQL y de parámetros están en `WARN`, y el nivel general es `INFO` (`APP_LOG_LEVEL`).
- Las respuestas de error no incluyen stack trace ni mensaje interno. Los errores no controlados se registran solo en el servidor.
- Se quitó el `scan` de `logback-spring.xml`.

### M-05 · Sin protección contra fuerza bruta en el login

- `LoginRateLimiter` permite **5 fallos por correo** en 15 minutos y **20 intentos por IP** en 5 minutos. Al superarlos, responde `429 Too Many Requests` con `Retry-After`. Un login correcto reinicia el contador del correo.
- BCrypt se ejecuta siempre, también con un hash señuelo cuando el correo no existe, para que el tiempo de respuesta no revele qué correos están registrados.
- Detrás de un proxy, usa `FORWARD_HEADERS_STRATEGY=native` para que se vea la IP real del cliente.
- El contador vive en memoria. Con varias instancias del backend, cada una cuenta por separado.
- Pruebas: `LoginRateLimiterTest` y `SesionIntegracionTest`.

### M-06 · Tokens guardados en `localStorage`

- El **refresh token** viaja solo en la cookie `ld_refresh`, con `HttpOnly`, `Secure`, `SameSite=Strict` y `Path=/api/v1/auth`. JavaScript no puede leerla.
  - Sin "Recordarme": cookie de sesión, que se borra al cerrar el navegador.
  - Con "Recordarme": dura 7 días.
- El **access token** se guarda solo en memoria. Al recargar la página, la app llama a `/auth/refresh` (`provideAppInitializer`) y recupera la sesión.
- `/auth/refresh` y `/auth/logout` exigen la cabecera `X-Requested-With: XMLHttpRequest` como defensa anti-CSRF.
- Al arrancar, el frontend borra las claves `token`, `refreshToken` y `usuario` que dejaron versiones anteriores.
- `index.html` incluye una Content-Security-Policy estricta (`script-src 'self'`, `object-src 'none'`, `frame-src 'none'`). Si cambia la URL del backend en producción, hay que agregarla a `connect-src`.
- `AUTH_COOKIE_SECURE=true` por defecto. Chrome, Edge y Firefox aceptan la cookie también en `http://localhost`.
- Código: `RefreshTokenCookie.java`, `AuthController.java`, `frontend/src/app/core/auth.service.ts` y `auth.interceptor.ts`.

### M-07 · PDF subido mostrado dentro de la app

- Se eliminaron el iframe y `bypassSecurityTrustResourceUrl`. La guía se **descarga** como archivo.
- El backend responde con `Content-Disposition: attachment`, `Content-Security-Policy: sandbox; default-src 'none'`, `X-Content-Type-Options: nosniff` y `Cache-Control: no-store`.
- Código: `DespachoController.java`, `frontend/src/app/features/despacho/detalle-despacho-modal.component.ts`.

---

## Variables de entorno

| Variable | Valor por defecto | Uso |
|---|---|---|
| `JWT_SECRET` | *(obligatoria)* | Clave HMAC de al menos 32 bytes aleatorios. |
| `JWT_EXPIRATION` | `3600000` | Vida del access token en ms. |
| `JWT_REFRESH_EXPIRATION` | `604800000` | Vida del refresh token en ms. |
| `JWT_ISSUER` / `JWT_AUDIENCE` | `latin-dream-erp` / `latin-dream-erp-web` | Claims `iss` y `aud`. |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200,http://127.0.0.1:4200` | Orígenes exactos, separados por comas. |
| `AUTH_COOKIE_SECURE` | `true` | Atributo `Secure` de la cookie de refresh. |
| `FORWARD_HEADERS_STRATEGY` | `none` | `native` detrás de un proxy. |
| `FLYWAY_ENABLED` | `true` | Migraciones al arrancar. |
| `JPA_SHOW_SQL` | `false` | No activar en producción. |
| `APP_LOG_LEVEL` | `INFO` | Nivel de log de la capa de presentación. |

La plantilla completa está en [`.env.example`](../.env.example).

## Cómo comprobarlo

```bash
cd backend
./mvnw clean verify   # Java 25; 51 pruebas, incluidas las de seguridad
./mvnw spring-boot:run # debe mostrar "Successfully validated/applied ... migrations"

cd ../frontend
npm ci
npm test              # 15 pruebas
npm run build
npm audit --omit=dev  # consulta los avisos vigentes
```

Comprobaciones manuales:

- Tras iniciar sesión, en DevTools → Application → Local Storage no aparece ningún token. En Cookies aparece `ld_refresh` marcada como HttpOnly.
- Con 6 contraseñas incorrectas seguidas para el mismo correo, el login muestra el mensaje de espera (`429`).
- Si un usuario con rol `vendedora` llama a `/despachos/{codigo}/guia-remision`, recibe `403`.
- Después de cerrar sesión, el token anterior devuelve `401`.
