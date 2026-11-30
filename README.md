# Latin Dream — ERP de Producción y Trazabilidad Industrial

Sistema integral de gestión de producción, trazabilidad de lotes por etapas, control de despachos y cálculo de comisiones para la fábrica de colchones **Latin Dream** (Lima, Perú).

---

## 📑 Tabla de Contenidos

1. [Arquitectura de N Capas](#1-arquitectura-de-n-capas)
2. [Cumplimiento de Principios SOLID](#2-cumplimiento-de-principios-solid)
3. [Librerías Clave y su Uso](#3-librerías-clave-y-su-uso)
4. [Mapa de APIs RESTful](#4-mapa-de-apis-restful)
5. [Catálogo de Servicios](#5-catálogo-de-servicios)
6. [Pila Tecnológica](#6-pila-tecnológica)
7. [Instalación y Puesta en Marcha](#7-instalación-y-puesta-en-marcha)
8. [Usuarios y Credenciales de Acceso](#8-usuarios-y-credenciales-de-acceso)
9. [Seguridad: correcciones del pentest](#9-seguridad-correcciones-del-pentest)

---

## 1. Arquitectura de N Capas

El proyecto implementa una arquitectura desacoplada en **N capas**, garantizando alta cohesión, bajo acoplamiento y un flujo unidireccional de dependencias:

```
┌─────────────────────────────────────────────────────────────┐
│                 CAPA DE PRESENTACIÓN                        │
│   • Controllers REST (Spring Web)                           │
│   • UI / Single Page Application (Angular 22 + Bootstrap 5) │
└──────────────────────────────┬──────────────────────────────┘
                               │ (Consume DTOs)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 CAPA DE APLICACIÓN                          │
│   • Servicios de Orquestación y Casos de Uso                │
│   • Generación de Reportes Excel (Apache POI)               │
│   • DTOs (Request / Response) & Mappers                     │
└──────────────────────────────┬──────────────────────────────┘
                               │ (Accede al Dominio)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 CAPA DE DOMINIO                             │
│   • Entidades de Negocio (JPA / Hibernate)                  │
│   • Interfaces de Repositorios (Spring Data JPA)            │
│   • Reglas y Restricciones de Negocio                       │
└──────────────────────────────┬──────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 CAPA DE INFRAESTRUCTURA                     │
│   • Persistencia PostgreSQL (Supabase / Pooler)             │
│   • Seguridad JWT (Filtros, Tokens, Hasheo BCrypt)          │
│   • Logging y Configuración de Sistema (Logback)            │
└─────────────────────────────────────────────────────────────┘
  ▲                                                       ▲
  └─────────────── CAPA TRANSVERSAL (CROSSCUTTING) ───────┘
                  • Manejador Global de Excepciones
                  • Anotaciones (@UsuarioActual)
```

### Estructura de Paquetes en el Backend (`backend/src/main/java/com/latin/dream/erp/`):

```
backend/
├── presentation/
│   └── controller/
│       ├── AdministracionController.java # Modelos, tarifas y lista de usuarios (gerencia)
│       ├── AuthController.java          # Login, refresh (cookie) y logout
│       ├── CatalogoController.java      # Modelos, medidas y materiales
│       ├── ComisionesController.java    # Cálculo y exportación de comisiones
│       ├── DashboardController.java     # KPIs de planta y gráfico donut/ritmo
│       ├── DespachoController.java      # Flota, rutas y confirmación de entrega
│       ├── OrdenController.java         # Gestión del ciclo de órdenes
│       └── ProduccionController.java    # Kanban de trazabilidad y avances
├── application/
│   ├── dto/
│   │   ├── AuthRequest.java / AuthResponse.java
│   │   ├── OrdenRequest.java / OrdenResponse.java
│   └── service/
│       ├── AuthService.java             # Validación de credenciales y roles
│       ├── ComisionesService.java       # Auditoría de comisiones por modelo
│       ├── DashboardService.java        # Consolidación de métricas ejecutivas
│       ├── DespachoService.java         # Operaciones de rutas y despachos
│       ├── NumeroOrdenService.java      # Generador de correlativo OP-AAAA-NNNN
│       ├── OrdenService.java            # Casos de uso de órdenes de fabricación
│       ├── ProduccionService.java       # Lógica de lotes y movimiento de etapas
│       └── ReporteExcelService.java     # Motor de exportación XLSX (Apache POI)
├── domain/
│   ├── entity/
│   │   ├── Despacho.java                # Unidad de transporte y entrega
│   │   ├── Lote.java                    # Unidad de trazabilidad en planta
│   │   ├── LoteAvance.java              # Historial de cambios de etapa
│   │   ├── Modelo.java                  # Ficha técnica de colchón
│   │   ├── Orden.java                   # Pedido de fabricación
│   │   ├── PrecioComision.java          # Tarifario de comisiones vigente
│   │   └── Usuario.java                 # Operador o directivo de planta
│   └── repository/
│       ├── DespachoRepository.java
│       ├── LoteAvanceRepository.java
│       ├── LoteRepository.java
│       ├── ModeloRepository.java
│       ├── OrdenRepository.java
│       ├── PrecioComisionRepository.java
│       └── UsuarioRepository.java
├── infrastructure/
│   └── security/
│       ├── JwtAuthFilter.java           # Interceptor de tokens Bearer
│       ├── JwtConfig.java               # Valida JWT_SECRET al arrancar; expiración, iss y aud
│       ├── JwtService.java              # Firma HMAC, claims typ/ver/iss/aud y validación
│       ├── LoginRateLimiter.java        # Bloqueo por intentos fallidos (correo e IP)
│       └── RefreshTokenCookie.java      # Cookie HttpOnly del refresh token
├── crosscutting/
│   ├── annotation/
│   │   └── UsuarioActual.java           # Inyección de usuario autenticado
│   └── exception/
│       ├── BusinessException.java       # Excepciones de negocio tipadas
│       └── GlobalExceptionHandler.java  # Respuestas HTTP uniformes {codigo, mensaje}
└── config/
    ├── DataSeeder.java                  # Poblador de datos en PostgreSQL
    ├── DatabaseUrlEnvironmentPostProcessor.java
    ├── SecurityConfig.java              # Reglas CORS y filtros de seguridad
    └── SeedProperties.java              # Propiedades de inicio
```

Recursos (`backend/src/main/resources/`): `application.yml`, `logback-spring.xml` y `db/migration/` con las migraciones Flyway (`V1__esquema_inicial.sql`, `V2__token_version_usuarios.sql`).

---

## 2. Cumplimiento de Principios SOLID

| Principio | Aplicación en el Proyecto |
|---|---|
| **S — Single Responsibility (Responsabilidad Única)** | Cada clase tiene una sola razón para cambiar. Por ejemplo, `ReporteExcelService` se encarga exclusivamente de maquetar hojas de cálculo con Apache POI; `NumeroOrdenService` solo gestiona correlativos; y `ComisionesController` solo recibe y responde peticiones HTTP sin ejecutar lógica de persistencia. |
| **O — Open/Closed (Abierto/Cerrado)** | Los componentes están abiertos a extensión y cerrados a modificación. La entidad `LoteAvance` permite añadir nuevos tipos de trazabilidad y áreas productivas sin alterar la estructura básica de `Lote`. Los filtros de ordenación aceptan especificaciones dinámicas vía Spring Data JPA. |
| **L — Liskov Substitution (Sustitución de Liskov)** | Los repositorios heredan de `JpaRepository` sin alterar el contrato base. Las respuestas de los controladores manejan tipos de retorno coherentes (`ResponseEntity<T>`), permitiendo sustituciones transparentes en pruebas unitarias y mocks. |
| **I — Interface Segregation (Segregación de Interfaces)** | En lugar de un repositorio o servicio monolítico masivo, existen repositorios específicos por entidad (`LoteRepository`, `DespachoRepository`, `PrecioComisionRepository`). Ninguna clase se ve forzada a depender de métodos de persistencia que no utiliza. |
| **D — Dependency Inversion (Inversión de Dependencias)** | Los servicios y controladores dependen exclusivamente de interfaces y abstracciones (`OrdenRepository`, `PasswordEncoder`, `AuthenticationManager`), inyectadas por Spring IoC mediante inyección por constructor. El dominio no depende de la base de datos ni de frameworks externos. |

---

## 3. Librerías Clave y su Uso

### A) Apache POI (`org.apache.poi:poi` & `poi-ooxml` v6.0.0)
- **Dónde se usa**: [`ReporteExcelService.java`](file:///c:/Users/Sebas301/Documents/GitHub/Sistema-Trazabilidad-Fabrica/backend/src/main/java/com/latin/dream/erp/application/service/ReporteExcelService.java).
- **Propósito**: Generación nativa en memoria de reportes ejecutivos en formato Microsoft Excel (`.xlsx`).
- **Características aplicadas**:
  - Creación de hojas de cálculo con `XSSFWorkbook` y `XSSFSheet`.
  - Estilización corporativa: encabezados oscuros, fuentes tipográficas destacadas y paleta industrial Latin Dream.
  - Formato numérico contable (`$#,##0.00`) para precios base y comisiones.
  - Fila de sumatorias y totales dinámicos.
  - Ajuste automático del ancho de columnas (`sheet.autoSizeColumn()`).
  - Transmisión en streaming mediante `ByteArrayOutputStream` hacia el navegador.

### B) Logback (`ch.qos.logback` vía SLF4J)
- **Dónde se usa**: Configurado en [`logback-spring.xml`](file:///c:/Users/Sebas301/Documents/GitHub/Sistema-Trazabilidad-Fabrica/backend/src/main/resources/logback-spring.xml) y utilizado en todas las capas mediante `LoggerFactory.getLogger(...)`.
- **Propósito**: Trazabilidad detallada, auditoría operativa y diagnóstico de incidentes en producción.
- **Características aplicadas**:
  - Salida coloreada en consola con indicación de hilo, clase y nivel.
  - `RollingFileAppender` persistiendo en `logs/erp-produccion.log`.
  - Rotación automática diaria y compresión en archivos `.gz` con política de retención de 30 días y límite de 1 GB.
  - Nivel `INFO` por defecto, configurable con `APP_LOG_LEVEL`. No se registran sentencias SQL ni sus parámetros (`JPA_SHOW_SQL=false`), y los errores 500 no devuelven detalle interno al cliente.

### C) Apache Commons Lang (`org.apache.commons:commons-lang3` v3.22.0)
- **Dónde se usa**: [`NumeroOrdenService.java`](file:///c:/Users/Sebas301/Documents/GitHub/Sistema-Trazabilidad-Fabrica/backend/src/main/java/com/latin/dream/erp/application/service/NumeroOrdenService.java), [`DespachoService.java`](file:///c:/Users/Sebas301/Documents/GitHub/Sistema-Trazabilidad-Fabrica/backend/src/main/java/com/latin/dream/erp/application/service/DespachoService.java), [`ProduccionService.java`](file:///c:/Users/Sebas301/Documents/GitHub/Sistema-Trazabilidad-Fabrica/backend/src/main/java/com/latin/dream/erp/application/service/ProduccionService.java) y [`ReporteExcelService.java`](file:///c:/Users/Sebas301/Documents/GitHub/Sistema-Trazabilidad-Fabrica/backend/src/main/java/com/latin/dream/erp/application/service/ReporteExcelService.java).
- **Propósito**: Robustez en el manejo de cadenas, protección contra valores nulos y formateo de correlativos.
- **Funciones clave utilizadas**:
  - `StringUtils.leftPad(...)`: Generación de secuencias con relleno de ceros (`OP-2026-0001`).
  - `StringUtils.defaultIfBlank(...)`: Sustitución segura de valores nulos o vacíos por valores por defecto.
  - `StringUtils.capitalize(...)` y `StringUtils.lowerCase(...)`: Estandarización de estados de lote y despacho.
  - `StringUtils.split(...)`: Extracción segura de nombres para generar iniciales de avatares.

---

## 4. Mapa de APIs RESTful

Prefijo base: `http://localhost:8080/api/v1`

| Método | Endpoint | Descripción | Body / Parámetros | Respuesta / Códigos |
|---|---|---|---|---|
| `POST` | `/auth/login` | Inicia sesión. Devuelve el access token (1 h) y deja el refresh token en la cookie `ld_refresh` (HttpOnly). | `{ "correo": "...", "password": "...", "recordar": false }` | `200 OK`: `{ token, expiraEn, tipo, nombre, correo, rol }` + `Set-Cookie`<br>`401` credenciales o usuario inactivo<br>`429` demasiados intentos (`Retry-After`) |
| `POST` | `/auth/refresh` | Canjea la cookie `ld_refresh` por un access token nuevo y rota la cookie. | Cabecera `X-Requested-With: XMLHttpRequest` | `200 OK`: igual que login<br>`401` sesión inválida o revocada |
| `POST` | `/auth/logout` | Revoca todas las sesiones del usuario (access y refresh) y borra la cookie. | Cabecera `X-Requested-With: XMLHttpRequest` (+ Bearer si existe) | `204 No Content` |
| `GET` | `/resumen` | Datos del dashboard: KPIs, ritmo, gráfico donut y seguimiento. | Ninguno | `200 OK`: `DashboardData` JSON |
| `GET` | `/ordenes` | Lista de órdenes de fabricación con filtros. | `?estado=&prioridad=` | `200 OK`: `List<OrdenResponse>` |
| `GET` | `/ordenes/{numero}` | Detalle de orden por código correlativo. | `numero` (path) | `200 OK`: `OrdenResponse`<br>`404 Not Found` |
| `POST` | `/ordenes/borrador` | Guarda orden preliminar en estado borrador. | `OrdenRequest` JSON | `200 OK`: `OrdenResponse` |
| `POST` | `/ordenes/{id}/crear` | Confirma orden y crea su lote inicial en Corte. | `id` (path) | `200 OK`: `OrdenResponse` |
| `GET` | `/produccion` | Vista Kanban: lotes clasificados por 5 etapas de planta. | Ninguno | `200 OK`: `{ metricas, areas, totalLotes, totalUnidades }` |
| `GET` | `/produccion/lotes` | Lista plana de todos los lotes de planta. | Ninguno | `200 OK`: `List<LoteDto>` |
| `POST` | `/produccion/avances` | Registra el movimiento de un lote a una nueva etapa. | `{ "lote_id": "...", "area_destino": "...", "notas": "..." }` | `200 OK`: Lote actualizado |
| `GET` | `/comisiones` | Cálculo de comisiones por modelo y distribución. | Ninguno | `200 OK`: `ComisionesData` JSON |
| `GET` | `/comisiones/reporte/excel` | Descarga de reporte Excel (.xlsx) con Apache POI. | Ninguno | `200 OK`: Archivo binario `Reporte_Comisiones_LatinDream.xlsx` |
| `GET` | `/despachos` | Lista de rutas de despacho del día e historial. | Ninguno | `200 OK`: `DespachosData` JSON |
| `PATCH` | `/despachos/{codigo}/estado` | Actualiza estado de despacho (`transito`, `entregado`). | `{ "estado": "entregado" }` | `200 OK`: `{ codigo, estado, mensaje }` |
| `GET` | `/despachos/{codigo}/guia-remision` | Descarga la guía de remisión (PDF como adjunto). Solo gerente, supervisora y conductor. | `codigo` (path) | `200 OK`: PDF `attachment`<br>`403 Forbidden` para otros roles |
| `GET` | `/catalogos` | Catálogo de modelos, medidas y rellenos (ya no incluye usuarios). | Ninguno | `200 OK`: `{ modelos, dimensiones, rellenos, ... }` |
| `GET` | `/administracion/usuarios` | Lista de usuarios sin correos. Solo gerente y supervisora. | Ninguno | `200 OK`: `[{ id, nombre, rol, turno, activo }]`<br>`403 Forbidden` |

---

## 5. Catálogo de Servicios

### Backend (Spring Boot Services):
1. **`AuthService`**: Valida credenciales (BCrypt en tiempo constante), aplica el límite de intentos, emite access y refresh tokens, los renueva con rotación y revoca sesiones en el logout.
2. **`OrdenService`**: Gestiona el ciclo de vida de órdenes, validaciones de fecha de entrega y creación del lote inicial.
3. **`NumeroOrdenService`**: Asigna correlativos atómicos únicos por año (`OP-AAAA-NNNN`) usando Apache Commons.
4. **`ProduccionService`**: Agrupa y procesa lotes en áreas de trabajo (`Corte`, `Ensamblaje`, `Tapizado`, `Calidad`, `Listo`) y registra transiciones.
5. **`DashboardService`**: Agrega estadísticas en tiempo real de producción, lotes retrasados y estados del flujo.
6. **`ComisionesService`**: Calcula tarifas vigentes, montos devengados, comisiones pendientes y distribución porcentual.
7. **`DespachoService`**: Controla la asignación de choferes, unidades en ruta y actualización del estado de entrega.
8. **`ReporteExcelService`**: Ensambla libros Excel XLSX con estilos, formatos numéricos y metadatos usando Apache POI.

### Frontend (Angular Services):
1. **`AuthService`**: Mantiene el access token solo en memoria; el refresh token vive en una cookie `HttpOnly; Secure; SameSite=Strict` que JavaScript no puede leer. Al recargar, la sesión se recupera desde esa cookie. Incluye observables de autenticación e interceptor HTTP Bearer con renovación automática.
2. **`OrdenesService`**: Consume `/api/v1/ordenes` y `/api/v1/catalogos` para listas y creación de pedidos.
3. **`ProduccionService`**: Conecta el tablero Kanban interactivo y emite avances de área.
4. **`DashboardService`**: Proporciona datos para Chart.js y tarjetas métricas.
5. **`ComisionesService`**: Consume comisiones dinámicas y activa la descarga del Excel generado por Apache POI.
6. **`DespachosService`**: Consulta despachos activos y actualiza estados de ruta.

---

## 6. Pila Tecnológica

- **Frontend**: Angular y CLI 22.3.0, TypeScript 6.0.3, SCSS modular, Bootstrap 5.3.9, Chart.js 4.6.2, RxJS 7.8.2, Zone.js 0.16.3 y tslib 2.9.1. Compilación con `@angular/build` (esbuild).
- **Backend**: Java 25 LTS (Temurin 25.0.5.1), Spring Boot 4.2.0, Spring Data JPA 4.2.0, Spring Security 7.2.0, Hibernate ORM 7.4.15.Final y Jackson 3.1.8 para HTTP.
- **Librerías Auxiliares**: Apache POI 6.0.0, Apache Commons Lang3 3.22.0, Logback 1.6.6, JJWT 0.13.0 y Lombok 1.18.48. JJWT usa Jackson 2.21.8 internamente; ambas ramas de Jackson son gestionadas por Spring Boot.
- **Base de Datos**: PostgreSQL 17 alojado en **Supabase**, controlador JDBC 42.7.15 y migraciones **Flyway** 12.11.0. Las pruebas usan H2 2.5.252 aislada.
- **Gestión de Dependencias**: Maven 3.10.2 mediante Maven Wrapper (Backend), Node.js 26.13.1 LTS y npm 11.20.0 (Frontend).

Versiones verificadas el 29 de noviembre de 2026. Spring Boot gestiona las versiones compatibles de Spring Data, Spring Security, Hibernate, Jackson, Logback y Flyway mediante su BOM; no se actualizan individualmente fuera de esa combinación. TypeScript permanece en la última rama 6.0 compatible con Angular 22. `npm audit` reportó 0 vulnerabilidades en producción y desarrollo tras una instalación limpia con `npm ci`.

El servidor PostgreSQL de Supabase es un servicio externo: actualizar el controlador JDBC no cambia su versión. Cualquier actualización del servidor se realiza desde Supabase y requiere una migración independiente; este cambio mantiene la instancia existente.

---

## 7. Instalación y Puesta en Marcha

### Requisitos Previos:
- Java JDK 25 LTS; la versión de referencia está en `.java-version`. Configura `JAVA_HOME` con ese JDK.
- Node.js 26.13.1 LTS (`frontend/.nvmrc`) y npm 11.20.0 (`frontend/package.json`). Angular 22 admite Node.js `^22.22.3 || ^24.15.0 || >=26.0.0`.
- Maven Wrapper incluido; no se necesita instalar Maven globalmente. En Windows usa `.\mvnw.cmd` en lugar de `./mvnw`.
- Acceso a internet para conectar con Supabase PostgreSQL.

### 1. Configurar variables de entorno:
Copia `.env.example` a `.env` en la raíz y completa `DB_URL`, `DB_USER`, `DB_PASSWORD` y `JWT_SECRET`. `.env` nunca se sube a git.

`JWT_SECRET` es obligatorio: el backend no arranca si falta, tiene menos de 32 bytes o es un valor de ejemplo. Genera uno propio:
```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```
Usa `JWT_EXPIRATION=3600000` (1 hora). Las demás variables tienen valores por defecto documentados en `.env.example`.

### 2. Ejecutar el Backend:
```bash
cd backend
./mvnw spring-boot:run
```
*El backend iniciará en `http://localhost:8081/api/v1`, aplicará con Flyway las migraciones pendientes de `backend/src/main/resources/db/migration` y validará las tablas. La semilla solo se activa con `APP_SEED_ENABLED=true`.*

### 3. Ejecutar el Frontend:
```bash
cd frontend
npm ci
npm run start -- --port 4200
```
*Abrir navegador en `http://localhost:4200/`.* Tras actualizar las dependencias, ejecuta `npm ci` para instalar las versiones del lockfile.

En desarrollo, el frontend apunta a `http://localhost:8081/api/v1` (`frontend/src/environments/environment.ts`). Si el backend corre en 8080, pon `SERVER_PORT=8081` en `.env` o ajusta ese archivo.

---

## 8. Usuarios y Credenciales de Acceso

Con `APP_SEED_ENABLED=true` se crean los siguientes usuarios si la tabla está vacía. Sus contraseñas corresponden a `APP_SEED_PASSWORD`:

| Nombre | Correo Electrónico | Contraseña | Rol / Permiso |
|---|---|---|---|
| **María Rojas** | `maria.rojas@latindream.com` | `APP_SEED_PASSWORD` | **Supervisora** (Acceso global de planta) |
| **José Martínez** | `jose.martinez@latindream.com` | `APP_SEED_PASSWORD` | **Gerente** (Dirección y comisiones) |
| **Valeria Soto** | `valeria.soto@latindream.com` | `APP_SEED_PASSWORD` | **Vendedora** (Ingreso de órdenes) |
| **Roberto Díaz** | `roberto.diaz@latindream.com` | `APP_SEED_PASSWORD` | **Encargado de Área** (Avances de lote) |
| **Lucía Fernández** | `lucia.fernandez@latindream.com` | `APP_SEED_PASSWORD` | **Contabilidad** (Auditoría de comisiones) |
| **Diego Ruiz** | `diego.ruiz@latindream.com` | `APP_SEED_PASSWORD` | **Conductor** (Despacho y entrega) |

## Correcciones y operación

- Configura una clave JWT aleatoria de al menos 32 bytes en `JWT_SECRET`. Los secretos publicados anteriormente deben rotarse en el proveedor; quitarlos del repositorio no los revoca.
- `APP_SEED_ENABLED` está desactivado por defecto y controla toda la carga de datos de prueba.
- Cada modelo define su categoría, dimensiones y relleno; la orden usa esas especificaciones.
- Producción avanza Corte → Ensamblaje → Tapizado → Calidad → Listo. La salida de Calidad exige `aprobado`; `rechazado` permite volver a Tapizado.
- Las comisiones se dividen en Tapicería (`tapiceria`), Carpintería (`carpinteria`) y Cabeceras (`cabeceras`). Cada orden tiene tarifas, liquidaciones y pagos independientes por área. Las consultas `/comisiones`, `/comisiones/reporte/excel` y la acción `/comisiones/ordenes/{id}/liquidar` aceptan `area` como parámetro; si se omite, usan Tapicería. Las tarifas se configuran por modelo y área desde `/administracion`.
- Las comisiones se consultan por mes de creación de la orden y usan la tarifa vigente en su fecha de registro. La liquidación se habilita solo después de la entrega total y congela cantidades, precio, porcentaje e importe. El pago requiere una referencia y conserva usuario y fecha. Pantalla y Excel comparten el cálculo y el período.
- En producción, sirve el frontend junto a un proxy para `/api/v1` hacia el backend.
- Comprobaciones: en `backend`, `./mvnw clean verify`; en `frontend`, `npm test` y `npm run build`.

## Flujos operativos completos

- **Borradores:** admiten campos parciales. Se pueden retomar desde Órdenes, editar y eliminar; la confirmación exige todos los datos y una fecha de entrega vigente. El creador original se conserva en la auditoría.
- **Creación directa:** guarda y confirma dentro de una transacción. `solicitudId` permite repetir una petición sin duplicarla; si cambian los datos, usa otro identificador.
- **Producción:** ofrece Kanban y lista en escritorio, instrucciones de fabricación e historial de cada lote. Al completar todas las entregas de una orden, sale del tablero activo. El historial sigue disponible desde Órdenes.
- **Despachos:** permite varios lotes y, para cada uno, lote completo o cantidad parcial. Al programar reserva las unidades; editar un despacho programado recalcula la reserva. Cancelar antes de salir libera el saldo. Las transiciones son Programado → En tránsito → Entregado, o Programado → Cancelado. Entregado y Cancelado son terminales.
- **Despachos anteriores sin asociaciones:** se pueden asociar sus lotes desde Editar, incluso si ya estaban en tránsito. No se permite confirmar entregas sin lotes.
- **Comisiones:** Estimado / Sin tarifa → Pendiente (liquidado, tras entrega total) → Pagado (con referencia). No se ejecutan transferencias bancarias: se registra un pago realizado.
- **Modelos y tarifas:** gerencia y supervisión gestionan el catálogo desde `/administracion`. Las especificaciones de modelos usados quedan protegidas; pueden desactivarse. Las vigencias de tarifas no se solapan y los importes liquidados permanecen inmutables.
- **Acceso:** ningún token se guarda en `localStorage` ni `sessionStorage`. Sin Recordarme, la cookie de sesión se borra al cerrar el navegador; al marcarlo, persiste 7 días. Tras 5 intentos fallidos el correo se bloquea 15 minutos. La recuperación de contraseña queda pendiente de definición; la interfaz informa de ello.
- **Encabezado:** búsqueda por orden o modelo y consulta de alertas de retraso actuales.

### Comprobaciones locales

`./mvnw clean verify` ejecuta 51 pruebas de permisos y regresión, además de recorridos con repositorios y transacciones reales sobre H2 aislada, y genera el JAR ejecutable. El bloqueo asesor específico de PostgreSQL se sustituye en esas pruebas; nunca se escriben datos de prueba en Supabase. `npm test` ejecuta 15 pruebas de edición, reintentos, sesiones y cantidades de despacho. `npm run build` valida las plantillas Angular y genera producción en `frontend/dist/erp-produccion-frontend`.

El esquema inicial (migración V1) agrega el área a tarifas y liquidaciones, conserva los registros anteriores en Tapicería y permite una liquidación por orden y área. Flyway la aplica al iniciar el backend. Carpintería y Cabeceras requieren sus propias tarifas; hasta configurarlas, sus comisiones muestran «Sin tarifa».

Las subáreas de comisiones son Tapicería 1, 2 y 3; Carpintería - Tarimas 1 y 2; Carpintería - Cabeceras 1 y 2. Cabeceras permanece como área única. Las tarifas y liquidaciones son independientes por subárea. La API acepta `subarea` (`tapiceria-1` a `tapiceria-3`, `carpinteria-tarimas-1/2`, `carpinteria-cabeceras-1/2`, `cabeceras`); si se omite, usa la primera subárea del área. La actualización SQL conserva los registros anteriores en Tapicería 1 o Carpintería - Tarimas 1 según corresponda, y mantiene Cabeceras sin subdividir. No se duplican tarifas ni pagos históricos.

---

## 9. Seguridad: correcciones del pentest

Se corrigieron los 4 hallazgos de severidad alta y los 7 de severidad media del informe de pentesting. El detalle de cada uno, con archivos y pruebas, está en [docs/seguridad.md](docs/seguridad.md).

| ID | Hallazgo | Corrección |
|---|---|---|
| A-01 | Clave JWT débil o de ejemplo | El backend valida `JWT_SECRET` al arrancar (≥ 32 bytes, sin valores de ejemplo) y no arranca si no cumple. |
| A-02 | Tokens sin revocación y con vida larga | Access token de 1 h + refresh token de 7 días con rotación. El logout incrementa `usuarios.token_version` e invalida todas las sesiones. Los tokens llevan `iss`, `aud` y `typ`. |
| A-03 | `/catalogos` exponía usuarios y correos | Ya no devuelve usuarios. Existe `/administracion/usuarios`, sin correos y solo para gerencia. |
| A-04 | Angular 17 sin soporte | Actualizado a Angular 22.3, con TypeScript 6.0 y Node.js 26 LTS. |
| M-01 | Cualquier rol podía descargar guías de remisión | Solo gerente, supervisora y conductor. |
| M-02 | CORS con patrones y credenciales | Orígenes exactos; un comodín en `CORS_ALLOWED_ORIGINS` impide arrancar. |
| M-03 | DDL ejecutado en cada arranque | Migraciones versionadas con Flyway. |
| M-04 | SQL y detalle interno en logs | Sin SQL en logs, nivel INFO y errores 500 sin detalle. |
| M-05 | Sin protección contra fuerza bruta | 5 fallos por correo bloquean 15 min; 20 intentos por IP en 5 min. Responde `429`. |
| M-06 | Tokens en `localStorage` | Refresh token en cookie `HttpOnly; Secure; SameSite=Strict`; access token solo en memoria. CSP en `index.html`. |
| M-07 | PDF subido mostrado en un iframe | La guía se descarga como adjunto, con CSP `sandbox`. |

### Qué cambia al hacer pull

1. **`.env`**: añade un `JWT_SECRET` propio y robusto (ver sección 7). Recomendado: `JWT_EXPIRATION=3600000`.
2. **Herramientas y dependencias**: usa Java 25 LTS, ejecuta `./mvnw clean verify` en `backend` y `npm ci` en `frontend` con Node.js 26.13.1 LTS. El wrapper descarga Maven 3.10.2 y verifica su SHA-256.
3. **Base de datos**: no hay que correr SQL a mano. Al arrancar, Flyway marca la base existente como versión 1 y aplica `V2` (columna `token_version`). Ya se aplicó en Supabase.
4. **Sesión**: tras actualizar, todos deben iniciar sesión de nuevo; los tokens que versiones anteriores guardaban en el navegador se borran.
5. **Uso diario**: "Recordarme" mantiene la sesión 7 días; sin marcarlo, termina al cerrar el navegador. La guía de remisión ya no se previsualiza: se descarga.
6. **Producción detrás de un proxy**: usa `FORWARD_HEADERS_STRATEGY=native` para que el bloqueo por IP vea la IP real, y define `CORS_ALLOWED_ORIGINS` con el dominio exacto.}
