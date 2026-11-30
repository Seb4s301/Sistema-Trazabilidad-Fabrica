# Manifiestos de dependencias

Análisis del 29 de noviembre de 2026: se revisaron las importaciones de 40 archivos TypeScript/JavaScript del frontend y sus pruebas, 72 archivos Java del backend y sus pruebas, y las dependencias cargadas desde `angular.json`, `tsconfig.json`, `application.yml` y la configuración Maven.

## Archivos generados

- [`package.json`](package.json): 13 dependencias de producción y 4 de desarrollo del frontend, con versiones exactas tomadas del lockfile validado del proyecto.
- [`pom.xml`](pom.xml): 19 dependencias directas del backend, incluidos los componentes de ejecución, los procesadores de anotaciones y las pruebas. El parent Spring Boot 4.2.0 fija las versiones compatibles que no llevan un número explícito.

Estos archivos son manifiestos de referencia. El POM tiene empaquetado `pom` para permitir consultar y resolver el inventario sin compilar una aplicación vacía dentro de `docs/`. Los manifiestos de trabajo siguen siendo [`frontend/package.json`](../frontend/package.json), [`frontend/package-lock.json`](../frontend/package-lock.json) y [`backend/pom.xml`](../backend/pom.xml); la configuración de compilación y los comandos se ejecutan en sus respectivos módulos.

## Frontend: correspondencia con el código

| Dependencia | Versión | Evidencia o finalidad |
|---|---|---|
| `@angular/core` | 22.3.0 | Componentes, inyección y módulos en `src/app`; arranque en `src/main.ts`. |
| `@angular/common` | 22.3.0 | `CommonModule` y el submódulo `@angular/common/http`. |
| `@angular/forms` | 22.3.0 | Formularios de acceso, órdenes, producción y despacho. |
| `@angular/router` | 22.3.0 | Rutas, navegación y guardas. |
| `@angular/platform-browser` | 22.3.0 | `BrowserModule` y `@angular/platform-browser/animations` en `app.module.ts`. |
| `@angular/platform-browser-dynamic` | 22.3.0 | `platformBrowserDynamic` en `src/main.ts`. |
| `@angular/compiler` | 22.3.0 | Compilador requerido por el arranque dinámico de Angular. |
| `@angular/animations` | 22.3.0 | Soporte requerido por `BrowserAnimationsModule`. |
| `bootstrap` | 5.3.9 | CSS incorporado desde `angular.json`. |
| `chart.js` | 4.6.2 | Gráficos en `features/resumen/resumen.component.ts`. |
| `rxjs` | 7.8.2 | Observables en servicios, guardas e interceptor; incluye `rxjs/operators`. |
| `tslib` | 2.9.1 | Helpers de TypeScript con `importHelpers: true` en `tsconfig.json`. |
| `zone.js` | 0.16.3 | Polyfill de `angular.json` y detección de cambios basada en Zone.js. |
| `@angular/build` | 22.3.0 | Constructores `application` y `dev-server` en `angular.json`. Desarrollo. |
| `@angular/cli` | 22.3.0 | Comandos `ng serve` y `ng build`. Desarrollo. |
| `@angular/compiler-cli` | 22.3.0 | Compilación Angular y comprobación de plantillas. Desarrollo. |
| `typescript` | 6.0.3 | Compilación y `require('typescript')` en las pruebas de regresión. Desarrollo. |

Se usa la rama estable de TypeScript compatible con Angular 22, aunque exista una versión mayor de TypeScript. Los submódulos como `@angular/common/http` y `rxjs/operators` pertenecen a sus paquetes principales: no se instalan por separado. Las dependencias transitivas y los peers, como Popper declarado por Bootstrap, los resuelve npm; el lockfile del frontend conserva el árbol completo.

## Backend: correspondencia con el código

Los artefactos sin versión explícita heredan su versión del BOM de Spring Boot 4.2.0.

| Artefacto Maven | Versión o gestión | Evidencia o finalidad |
|---|---|---|
| `org.springframework.boot:spring-boot-starter-webmvc` | 4.2.0 | Controladores, HTTP, Spring MVC y `jakarta.servlet.*`; incluye Jackson para HTTP. |
| `org.springframework.boot:spring-boot-starter-data-jpa` | 4.2.0 | Repositorios, `jakarta.persistence.*`, transacciones, JDBC e Hibernate. |
| `org.springframework.boot:spring-boot-starter-security` | 4.2.0 | `org.springframework.security.*`, filtros y BCrypt. |
| `org.springframework.boot:spring-boot-starter-validation` | 4.2.0 | `jakarta.validation.*` en DTOs y controladores. |
| `org.postgresql:postgresql` | 42.7.15 | Driver de `application.yml`. Ejecución. |
| `org.springframework.boot:spring-boot-starter-flyway` | 4.2.0 | Autoconfiguración y motor de migraciones SQL. |
| `org.flywaydb:flyway-database-postgresql` | 12.11.0 (BOM) | Soporte de PostgreSQL para Flyway. |
| `io.jsonwebtoken:jjwt-api` | 0.13.0 | Importaciones `io.jsonwebtoken.*` para emitir y validar tokens. |
| `io.jsonwebtoken:jjwt-impl` | 0.13.0 | Implementación JWT. Ejecución. |
| `io.jsonwebtoken:jjwt-jackson` | 0.13.0 | Serialización interna de JWT. Ejecución. |
| `org.apache.commons:commons-lang3` | 3.22.0 | `StringUtils` en `NumeroOrdenService` y `ProduccionService`. |
| `org.apache.poi:poi` | 6.0.0 | Importaciones `org.apache.poi.ss.usermodel.*`. |
| `org.apache.poi:poi-ooxml` | 6.0.0 | `XSSFWorkbook` para exportar reportes XLSX. |
| `org.projectlombok:lombok` | 1.18.48 | `@Data`, `@Builder` y constructores; procesador de anotaciones. |
| `org.springframework.boot:spring-boot-configuration-processor` | 4.2.0 | Metadatos de las clases `@ConfigurationProperties`; procesador de anotaciones. |
| `net.bytebuddy:byte-buddy-agent` | 1.18.17 (BOM) | Agente precargado en las pruebas mediante la configuración de Surefire. Pruebas. |
| `com.h2database:h2` | 2.5.252 | Base en memoria de las pruebas de integración. Pruebas. |
| `org.springframework.boot:spring-boot-starter-webmvc-test` | 4.2.0 | MockMvc, JUnit Jupiter, Mockito, Hamcrest y utilidades de Spring Test. Pruebas. |
| `org.springframework.boot:spring-boot-starter-security-test` | 4.2.0 | `SecurityMockMvcRequestPostProcessors` y soporte de pruebas de seguridad. Pruebas. |

Spring Boot proporciona también las importaciones `org.springframework.boot.*`, `org.springframework.beans.*`, `org.springframework.context.*`, `org.springframework.core.*` y el logging `org.slf4j.*` con Logback a través de sus starters. Jackson aporta `com.fasterxml.jackson.annotation.*` y `tools.jackson.databind.*`; la serialización interna de JJWT usa Jackson 2. No hace falta declarar individualmente estas dependencias transitivas.

El POM operativo configura además los plugins de compilación, Surefire y empaquetado de Spring Boot, y registra explícitamente Lombok y el procesador de configuración. Sus versiones se heredan del parent; no son librerías que se deduzcan de las importaciones.

## Herramientas y uso

- Java 25 LTS, versión de referencia en [`.java-version`](../.java-version).
- Maven 3.10.2, fijado por [Maven Wrapper](../backend/.mvn/wrapper/maven-wrapper.properties).
- Node.js 26.13.1 LTS, fijado en [`frontend/.nvmrc`](../frontend/.nvmrc).
- npm 11.20.0, indicado en `packageManager`.

Para instalar y verificar el proyecto:

```powershell
cd frontend
npm ci
npm test
npm run build
cd ../backend
.\mvnw.cmd clean verify
```

En Linux/macOS se usa `./mvnw` en lugar de `.\mvnw.cmd`. Para inspeccionar el inventario Maven desde `backend` se puede ejecutar `.\mvnw.cmd -f ../docs/pom.xml dependency:tree`; para instalar únicamente el inventario npm, `npm install --prefix docs` desde la raíz. Esta última operación no prepara ni compila la aplicación: para trabajar en ella se usa `frontend/`.

No se genera `requirements.txt` porque no hay código Python en la aplicación. `node:*`, `java.*` y `javax.crypto.*` pertenecen a las bibliotecas estándar; `com.latin.dream.*` y las importaciones relativas son código local. La fuente Inter se carga desde Google Fonts por HTTP y PostgreSQL en Supabase es un servicio externo, no un paquete npm o Maven.

Cuando cambien los manifiestos operativos, actualiza estas copias de referencia y vuelve a comprobar que las versiones npm coincidan con el lockfile y que el POM conserve todas las dependencias directas y su BOM.

## Validación realizada

- Las 17 versiones npm coinciden con `frontend/package-lock.json`; todas las importaciones externas detectadas están cubiertas por el manifiesto.
- Las 19 dependencias Maven conservan las versiones declaradas, scopes y atributos `optional` del POM operativo.
- Maven completó `validate` y `help:effective-pom` correctamente sobre `docs/pom.xml`; todas sus dependencias directas resuelven versiones estables, incluidas las heredadas del BOM.
