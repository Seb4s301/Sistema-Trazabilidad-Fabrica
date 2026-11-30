# Documentación técnica

- [Seguridad: correcciones del pentest](seguridad.md): hallazgos A-01 a A-04 y M-01 a M-07, variables de entorno y comprobaciones.
- [Manifiestos de dependencias](dependencias.md): análisis de importaciones, versiones estables y manifiestos de referencia [npm](package.json) y [Maven](pom.xml).
- Base de datos y pruebas: más abajo.

# Base de datos y pruebas

El esquema se gestiona con **Flyway** (M-03) mediante migraciones versionadas en [db/migration](../backend/src/main/resources/db/migration):

- `V1__esquema_inicial.sql`: el esquema que antes estaba en `schema.sql`.
- `V2__token_version_usuarios.sql`: columna `usuarios.token_version` para revocar sesiones (A-02).

Flyway aplica cada migración **una sola vez** y lo registra en `flyway_schema_history`; ya no se ejecuta DDL en cada arranque. En una base existente sin historial, la primera ejecución la marca como versión 1 (baseline) sin volver a correr V1 y aplica solo las siguientes. Para cambiar el esquema, agrega un archivo nuevo `V<n>__descripcion.sql`; nunca edites uno ya aplicado (Flyway lo detecta y no arranca). `flyway clean` está deshabilitado.

La base de Supabase ya está migrada: tiene baseline en V1 y V2 aplicada. Quien haga pull no necesita ejecutar SQL a mano; basta con arrancar el backend. Para desactivar Flyway puntualmente, usa `FLYWAY_ENABLED=false`.

Las nuevas columnas son `ordenes.solicitud_id`, `despachos.solicitud_id` y `despachos.entregado_en`. La tabla nueva `liquidaciones_comision` conserva importes liquidados y registros de pago. `despacho_lotes` e `historial_ordenes`, ya existentes, ahora tienen entidades y flujos de aplicación.

Las pruebas de integración usan H2 en memoria con repositorios, restricciones, bloqueos de fila y transacciones reales. El bloqueo asesor de PostgreSQL se sustituye en ese entorno: no certifican por sí solas el comportamiento de ese bloqueo ni ejecutan cambios contra Supabase. Las pruebas desactivan Flyway (`spring.flyway.enabled=false`) y crean el esquema en H2.

Pruebas de seguridad: `JwtSeguridadTest`, `SesionIntegracionTest`, `LoginRateLimiterTest`, `CorsOrigenesTest` y `SeguridadApiTest`. Detalle en [seguridad.md](seguridad.md).
