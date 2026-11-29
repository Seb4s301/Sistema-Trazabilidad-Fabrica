# Base de datos y pruebas

El esquema se gestiona con **Flyway** (M-03) mediante migraciones versionadas en [db/migration](../backend/src/main/resources/db/migration):

- `V1__esquema_inicial.sql`: el esquema que antes estaba en `schema.sql`.
- `V2__token_version_usuarios.sql`: columna `usuarios.token_version` para revocar sesiones (A-02).

Flyway aplica cada migración **una sola vez** y lo registra en `flyway_schema_history`; ya no se ejecuta DDL en cada arranque. En una base existente sin historial, la primera ejecución la marca como versión 1 (baseline) sin volver a correr V1 y aplica solo las siguientes. Para cambiar el esquema, agrega un archivo nuevo `V<n>__descripcion.sql`; nunca edites uno ya aplicado (Flyway lo detecta y no arranca). `flyway clean` está deshabilitado.

Las nuevas columnas son `ordenes.solicitud_id`, `despachos.solicitud_id` y `despachos.entregado_en`. La tabla nueva `liquidaciones_comision` conserva importes liquidados y registros de pago. `despacho_lotes` e `historial_ordenes`, ya existentes, ahora tienen entidades y flujos de aplicación.

Las pruebas de integración usan H2 en memoria con repositorios, restricciones, bloqueos de fila y transacciones reales. El bloqueo asesor de PostgreSQL se sustituye en ese entorno: no certifican por sí solas el comportamiento de ese bloqueo ni ejecutan cambios contra Supabase.
