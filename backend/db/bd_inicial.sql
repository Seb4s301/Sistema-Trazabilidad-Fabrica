-- ============================================================================
-- Latin Dream · Base de datos inicial (desde cero)
-- Sistema de trazabilidad de producción — fábrica de colchones (Lima, Perú)
--
-- Para una BD PostgreSQL VACÍA (primera ejecución).
-- Uso: Supabase → SQL Editor → pegar este archivo completo → Run.
--
-- Crea el esquema final (equivalente a las migraciones V1–V4 ya aplicadas)
-- y carga usuarios, trabajadores, catálogo y datos demo.
--
-- Contraseña de todos los usuarios:  Latin2026!
-- (hash BCrypt generado con el BCryptPasswordEncoder del backend)
--
-- Al arrancar el backend, Flyway ve tablas sin historial, marca la BD como
-- línea base V1 y aplica V2–V4, que son idempotentes (IF NOT EXISTS).
-- Este archivo está fuera de db/migration: Flyway nunca lo ejecuta solo.
-- Si agregas una migración nueva, refleja el cambio también aquí.
-- ============================================================================

BEGIN;

-- ============================================================================
-- 1. ESQUEMA
-- ============================================================================

-- Usuarios del sistema
-- rol: gerente, supervisora, vendedora, encargado_area, contabilidad, caja_chica, conductor
CREATE TABLE usuarios (
    id             VARCHAR(36)  PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    nombre         VARCHAR(100) NOT NULL,
    correo         VARCHAR(150) NOT NULL UNIQUE,
    password       VARCHAR(255) NOT NULL,
    rol            VARCHAR(50)  NOT NULL,
    turno          VARCHAR(20),                       -- Turno A / Turno B
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    token_version  INTEGER      NOT NULL DEFAULT 0,   -- claim "ver" del JWT; +1 invalida sesiones
    creado_en      TIMESTAMP    NOT NULL DEFAULT LOCALTIMESTAMP,
    actualizado_en TIMESTAMP    NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Modelos de colchón
CREATE TABLE modelos (
    id          VARCHAR(36)  PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    codigo      VARCHAR(20)  NOT NULL UNIQUE,
    nombre      VARCHAR(100) NOT NULL,
    categoria   VARCHAR(50)  NOT NULL,   -- 1.5 Plazas, 2 Plazas, Queen, King
    dimensiones VARCHAR(100) NOT NULL,   -- ej. "160 × 200 cm · Altura: 30 cm"
    relleno     VARCHAR(100) NOT NULL,   -- Resortes Ensacados, Memory Foam, etc.
    activo      BOOLEAN      NOT NULL DEFAULT TRUE
);

-- Órdenes de fabricación (modelo/cantidad/prioridad/fecha opcionales para borradores)
-- estado: borrador, pendiente_corte, en_proceso, calidad, listo_despacho, completado, cancelado
CREATE TABLE ordenes (
    id             VARCHAR(36)   PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    numero         VARCHAR(20)   NOT NULL UNIQUE,     -- OP-AAAA-NNNN
    solicitud_id   VARCHAR(36),                       -- idempotencia de creación
    modelo_id      VARCHAR(36)   REFERENCES modelos(id),
    cantidad       INTEGER       CHECK (cantidad >= 1),
    prioridad      VARCHAR(20),                       -- Alta, Normal, Baja
    fecha_entrega  DATE,
    observaciones  VARCHAR(1000),
    estado         VARCHAR(30)   NOT NULL DEFAULT 'borrador',
    registrado_por VARCHAR(36)   REFERENCES usuarios(id),
    turno          VARCHAR(20),
    creado_en      TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP,
    actualizado_en TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Lotes (un lote por orden)
CREATE TABLE lotes (
    id             VARCHAR(36) PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    codigo         VARCHAR(20) NOT NULL UNIQUE,       -- LT-AAMM-NNNN
    orden_id       VARCHAR(36) NOT NULL REFERENCES ordenes(id),
    unidades       INTEGER     NOT NULL CHECK (unidades >= 1),
    area_actual    VARCHAR(30) NOT NULL DEFAULT 'Corte', -- Corte, Ensamblaje, Tapizado, Calidad, Listo
    fecha_entrega  DATE        NOT NULL,
    retrasado      BOOLEAN     NOT NULL DEFAULT FALSE,
    creado_en      TIMESTAMP   NOT NULL DEFAULT LOCALTIMESTAMP,
    actualizado_en TIMESTAMP   NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Avances de lote (trazabilidad por movimiento de área)
CREATE TABLE lote_avances (
    id             VARCHAR(36)   PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    lote_id        VARCHAR(36)   NOT NULL REFERENCES lotes(id),
    area_origen    VARCHAR(30),
    area_destino   VARCHAR(30)   NOT NULL,
    responsable_id VARCHAR(36)   NOT NULL REFERENCES usuarios(id),
    inicio         TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP,
    fin            TIMESTAMP,
    resultado      VARCHAR(20),                       -- aprobado, rechazado (solo en Calidad)
    notas          VARCHAR(1000),
    creado_en      TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Historial de estados de órdenes
CREATE TABLE historial_ordenes (
    id              VARCHAR(36)   PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    orden_id        VARCHAR(36)   NOT NULL REFERENCES ordenes(id),
    estado_anterior VARCHAR(30),
    estado_nuevo    VARCHAR(30)   NOT NULL,
    usuario_id      VARCHAR(36)   REFERENCES usuarios(id),
    fecha           TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP,
    notas           VARCHAR(1000)
);

-- Despachos
-- estado: programado, transito, entregado, cancelado
CREATE TABLE despachos (
    id                     VARCHAR(36)  PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    codigo                 VARCHAR(20)  NOT NULL UNIQUE, -- DS-XXXX
    solicitud_id           VARCHAR(36),                  -- idempotencia de creación
    cliente                VARCHAR(150) NOT NULL,
    destino                VARCHAR(200) NOT NULL,
    unidades               INTEGER      NOT NULL CHECK (unidades >= 1),
    estado                 VARCHAR(30)  NOT NULL DEFAULT 'programado',
    fecha_salida           DATE,
    hora_salida            TIME,
    fecha_entrega_estimada DATE,
    hora_entrega_estimada  TIME,
    entregado_en           TIMESTAMP,
    vehiculo               VARCHAR(50),
    conductor              VARCHAR(100),
    guia_remision_nombre   VARCHAR(200),
    -- Última ubicación compartida por el conductor (no es seguimiento en tiempo real)
    ubicacion_lat          NUMERIC(9,6),
    ubicacion_lng          NUMERIC(9,6),
    ubicacion_precision    INTEGER,
    ubicacion_en           TIMESTAMP,
    ubicacion_por          VARCHAR(36)  REFERENCES usuarios(id),
    creado_en              TIMESTAMP    NOT NULL DEFAULT LOCALTIMESTAMP,
    actualizado_en         TIMESTAMP    NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Archivo de la guía de remisión de cada despacho
CREATE TABLE guias_remision (
    codigo    VARCHAR(20) PRIMARY KEY REFERENCES despachos(codigo),
    contenido BYTEA       NOT NULL
);

-- Lotes asignados a un despacho
CREATE TABLE despacho_lotes (
    id          VARCHAR(36) PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    despacho_id VARCHAR(36) NOT NULL REFERENCES despachos(id),
    lote_id     VARCHAR(36) NOT NULL REFERENCES lotes(id),
    cantidad    INTEGER     NOT NULL CHECK (cantidad >= 1),
    creado_en   TIMESTAMP   NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Precios de comisión por modelo, área y subárea
-- area: tapiceria, carpinteria
-- subarea: tapiceria-1..3, carpinteria-tarimas-1..2, carpinteria-cabeceras-1..2
CREATE TABLE precios_comision (
    id            VARCHAR(36)   PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    modelo_id     VARCHAR(36)   NOT NULL REFERENCES modelos(id),
    categoria     VARCHAR(50)   NOT NULL,
    area          VARCHAR(20)   NOT NULL DEFAULT 'tapiceria',
    subarea       VARCHAR(30)   NOT NULL,
    precio_base   NUMERIC(12,2) NOT NULL,
    porcentaje    NUMERIC(5,2)  NOT NULL,             -- % de comisión
    vigente_desde DATE          NOT NULL,
    vigente_hasta DATE,
    creado_en     TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Comisiones liquidadas (una por orden, área y subárea)
CREATE TABLE liquidaciones_comision (
    id              VARCHAR(36)   PRIMARY KEY,
    orden_id        VARCHAR(36)   NOT NULL REFERENCES ordenes(id),
    area            VARCHAR(20)   NOT NULL DEFAULT 'tapiceria',
    subarea         VARCHAR(30)   NOT NULL,
    periodo         VARCHAR(7)    NOT NULL,           -- AAAA-MM
    modelo          VARCHAR(100)  NOT NULL,
    categoria       VARCHAR(50)   NOT NULL,
    relleno         VARCHAR(100)  NOT NULL,
    unidades        INTEGER       NOT NULL CHECK (unidades > 0),
    precio_base     NUMERIC(12,2) NOT NULL,
    porcentaje      NUMERIC(5,2)  NOT NULL,
    monto           NUMERIC(14,2) NOT NULL,
    liquidado_en    TIMESTAMP     NOT NULL,
    liquidado_por   VARCHAR(36)   NOT NULL REFERENCES usuarios(id),
    pagado_en       TIMESTAMP,
    pagado_por      VARCHAR(36)   REFERENCES usuarios(id),
    referencia_pago VARCHAR(200)
);

-- Personal de taller (sin acceso al sistema)
CREATE TABLE trabajadores (
    id        VARCHAR(36)  PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    nombre    VARCHAR(100) NOT NULL,
    area      VARCHAR(30)  NOT NULL DEFAULT 'cabeceras',
    activo    BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP    NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Monto fijo por unidad según modelo de cabecera, medida y material
CREATE TABLE tarifas_cabecera (
    id              VARCHAR(36)   PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    modelo_cabecera VARCHAR(100)  NOT NULL,
    medida          VARCHAR(50)   NOT NULL,
    material        VARCHAR(100)  NOT NULL,
    monto_unitario  NUMERIC(12,2) NOT NULL CHECK (monto_unitario >= 0),
    vigente_desde   DATE          NOT NULL,
    vigente_hasta   DATE,
    creado_en       TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Un trabajo de cabecera por orden
-- estado: por_asignar, asignado, en_revision, aprobado, pagado
CREATE TABLE trabajos_cabecera (
    id              VARCHAR(36)   PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    orden_id        VARCHAR(36)   NOT NULL UNIQUE REFERENCES ordenes(id),
    modelo_cabecera VARCHAR(100)  NOT NULL,
    medida          VARCHAR(50)   NOT NULL,
    material        VARCHAR(100)  NOT NULL,
    unidades        INTEGER       NOT NULL CHECK (unidades >= 1),
    estado          VARCHAR(20)   NOT NULL DEFAULT 'por_asignar',
    trabajador_id   VARCHAR(36)   REFERENCES trabajadores(id),
    asignado_por    VARCHAR(36)   REFERENCES usuarios(id),
    asignado_en     TIMESTAMP,
    verificado_por  VARCHAR(36)   REFERENCES usuarios(id),
    verificado_en   TIMESTAMP,
    motivo_rechazo  VARCHAR(500),
    monto_unitario  NUMERIC(12,2),
    monto           NUMERIC(14,2),
    pagado_por      VARCHAR(36)   REFERENCES usuarios(id),
    pagado_en       TIMESTAMP,
    referencia_pago VARCHAR(200),
    creado_en       TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Fotos de evidencia de cabeceras (se guardan también las rechazadas)
CREATE TABLE evidencias_cabecera (
    id         VARCHAR(36)  PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    trabajo_id VARCHAR(36)  NOT NULL REFERENCES trabajos_cabecera(id),
    contenido  BYTEA        NOT NULL,
    tipo       VARCHAR(20)  NOT NULL,
    subido_por VARCHAR(36)  NOT NULL REFERENCES usuarios(id),
    subido_en  TIMESTAMP    NOT NULL,
    resultado  VARCHAR(20)  NOT NULL DEFAULT 'pendiente',
    nota       VARCHAR(500)
);

-- Índices
CREATE INDEX        idx_usuarios_correo               ON usuarios(correo);
CREATE INDEX        idx_ordenes_numero                ON ordenes(numero);
CREATE INDEX        idx_ordenes_estado                ON ordenes(estado);
CREATE UNIQUE INDEX uq_ordenes_solicitud              ON ordenes(solicitud_id);
CREATE INDEX        idx_lotes_codigo                  ON lotes(codigo);
CREATE INDEX        idx_lotes_area                    ON lotes(area_actual);
CREATE INDEX        idx_despachos_estado              ON despachos(estado);
CREATE UNIQUE INDEX uq_despachos_solicitud            ON despachos(solicitud_id);
CREATE INDEX        idx_despacho_lotes_lote           ON despacho_lotes(lote_id);
CREATE INDEX        idx_liquidaciones_periodo         ON liquidaciones_comision(periodo);
CREATE UNIQUE INDEX uq_liquidaciones_orden_subarea    ON liquidaciones_comision(orden_id, area, subarea);
CREATE UNIQUE INDEX uq_tarifas_cabecera               ON tarifas_cabecera(modelo_cabecera, medida, material, vigente_desde);
CREATE INDEX        idx_trabajos_cabecera_estado      ON trabajos_cabecera(estado);
CREATE INDEX        idx_trabajos_cabecera_trabajador  ON trabajos_cabecera(trabajador_id);
CREATE INDEX        idx_evidencias_cabecera_trabajo   ON evidencias_cabecera(trabajo_id);

-- Row Level Security (Supabase)
-- Se activa SIN políticas: la API pública de Supabase (claves anon/authenticated)
-- no puede leer ni escribir nada. El backend se conecta como "postgres", dueño de
-- las tablas, y los dueños no quedan sujetos a RLS (no se usa FORCE), así que la
-- aplicación funciona igual.
ALTER TABLE usuarios               ENABLE ROW LEVEL SECURITY;
ALTER TABLE modelos                ENABLE ROW LEVEL SECURITY;
ALTER TABLE ordenes                ENABLE ROW LEVEL SECURITY;
ALTER TABLE lotes                  ENABLE ROW LEVEL SECURITY;
ALTER TABLE lote_avances           ENABLE ROW LEVEL SECURITY;
ALTER TABLE historial_ordenes      ENABLE ROW LEVEL SECURITY;
ALTER TABLE despachos              ENABLE ROW LEVEL SECURITY;
ALTER TABLE guias_remision         ENABLE ROW LEVEL SECURITY;
ALTER TABLE despacho_lotes         ENABLE ROW LEVEL SECURITY;
ALTER TABLE precios_comision       ENABLE ROW LEVEL SECURITY;
ALTER TABLE liquidaciones_comision ENABLE ROW LEVEL SECURITY;
ALTER TABLE trabajadores           ENABLE ROW LEVEL SECURITY;
ALTER TABLE tarifas_cabecera       ENABLE ROW LEVEL SECURITY;
ALTER TABLE trabajos_cabecera      ENABLE ROW LEVEL SECURITY;
ALTER TABLE evidencias_cabecera    ENABLE ROW LEVEL SECURITY;

-- ============================================================================
-- 2. DATOS
-- ============================================================================

-- Usuarios del sistema · contraseña de todos: Latin2026!
INSERT INTO usuarios (nombre, correo, password, rol, turno) VALUES
    ('José Martínez',   'jose.martinez@latindream.com',   '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'gerente',        'Turno A'),
    ('María Rojas',     'maria.rojas@latindream.com',     '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'supervisora',    'Turno A'),
    ('Valeria Soto',    'valeria.soto@latindream.com',    '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'vendedora',      'Turno A'),
    ('Roberto Díaz',    'roberto.diaz@latindream.com',    '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'encargado_area', 'Turno A'),
    ('Lucía Fernández', 'lucia.fernandez@latindream.com', '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'contabilidad',   'Turno A'),
    ('Carmen Torres',   'carmen.torres@latindream.com',   '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'caja_chica',     'Turno A'),
    ('Diego Ruiz',      'diego.ruiz@latindream.com',      '$2a$10$zz1cpL5CXTjyvcM21j4tUewJ/qpJ0vpKzBunmGqAaifg/kI/rFnEa', 'conductor',      'Turno A');

-- Personal de taller (cabeceras)
INSERT INTO trabajadores (nombre, area) VALUES
    ('Carlos Quispe', 'cabeceras'),
    ('Ana Huamán',    'cabeceras'),
    ('Luis Paredes',  'cabeceras');

-- Modelos de colchón
INSERT INTO modelos (codigo, nombre, categoria, dimensiones, relleno) VALUES
    ('CP-001', 'Comfort Plus', 'Queen',      '160 × 200 cm · Altura: 30 cm', 'Resortes Ensacados'),
    ('DR-002', 'Dream Rest',   'King',       '180 × 200 cm · Altura: 30 cm', 'Memory Foam'),
    ('ES-003', 'Eco Sleep',    '2 Plazas',   '140 × 190 cm · Altura: 26 cm', 'Resortes Ensacados'),
    ('PR-004', 'Premium Rest', '1.5 Plazas', '120 × 190 cm · Altura: 26 cm', 'Memory Foam');

-- Precios de comisión (Tapicería, subárea 1)
INSERT INTO precios_comision (modelo_id, categoria, area, subarea, precio_base, porcentaje, vigente_desde)
SELECT m.id, m.categoria, 'tapiceria', 'tapiceria-1', p.base, p.pct, (CURRENT_DATE - INTERVAL '3 months')::date
FROM modelos m
JOIN (VALUES ('CP-001', 400.00, 6.00),
             ('DR-002', 500.00, 5.00),
             ('ES-003', 250.00, 4.00),
             ('PR-004', 200.00, 4.00)) AS p(codigo, base, pct)
  ON p.codigo = m.codigo;

-- Tarifas de cabecera: base por medida + extra por material + extra por modelo
INSERT INTO tarifas_cabecera (modelo_cabecera, medida, material, monto_unitario, vigente_desde)
SELECT mo.modelo, me.medida, ma.material, me.base + ma.extra + mo.extra, (CURRENT_DATE - INTERVAL '3 months')::date
FROM (VALUES ('Capitoné', 5.00), ('Lisa', 0.00)) AS mo(modelo, extra)
CROSS JOIN (VALUES ('1.5 Plazas', 12.00), ('2 Plazas', 14.00), ('Queen', 16.00), ('King', 18.00)) AS me(medida, base)
CROSS JOIN (VALUES ('Tela', 0.00), ('Cuerina', 3.00)) AS ma(material, extra);

-- Órdenes demo (registradas por la supervisora)
INSERT INTO ordenes (numero, modelo_id, cantidad, prioridad, fecha_entrega, estado, registrado_por, turno)
SELECT o.numero, m.id, o.cantidad, o.prioridad, CURRENT_DATE + o.dias, o.estado,
       (SELECT id FROM usuarios WHERE correo = 'maria.rojas@latindream.com'), 'Turno A'
FROM (VALUES
    ('OP-2026-0420', 'CP-001', 120, 'Alta',    4, 'pendiente_corte'),
    ('OP-2026-0419', 'ES-003',  60, 'Normal',  2, 'pendiente_corte'),
    ('OP-2026-0418', 'CP-001', 180, 'Alta',   -1, 'en_proceso'),
    ('OP-2026-0417', 'DR-002',  80, 'Normal',  3, 'en_proceso'),
    ('OP-2026-0416', 'PR-004', 110, 'Baja',    5, 'en_proceso'),
    ('OP-2026-0415', 'CP-001', 160, 'Alta',   -2, 'en_proceso'),
    ('OP-2026-0414', 'ES-003', 110, 'Normal',  1, 'calidad'),
    ('OP-2026-0413', 'PR-004',  80, 'Normal', -3, 'listo_despacho')
) AS o(numero, modelo, cantidad, prioridad, dias, estado)
JOIN modelos m ON m.codigo = o.modelo;

-- Un lote por orden
INSERT INTO lotes (codigo, orden_id, unidades, area_actual, fecha_entrega, retrasado)
SELECT l.codigo, o.id, o.cantidad, l.area, o.fecha_entrega, l.retrasado
FROM (VALUES
    ('LT-2610-0420', 'OP-2026-0420', 'Corte',      FALSE),
    ('LT-2610-0419', 'OP-2026-0419', 'Corte',      FALSE),
    ('LT-2610-0418', 'OP-2026-0418', 'Ensamblaje', TRUE),
    ('LT-2610-0417', 'OP-2026-0417', 'Ensamblaje', FALSE),
    ('LT-2610-0416', 'OP-2026-0416', 'Tapizado',   FALSE),
    ('LT-2610-0415', 'OP-2026-0415', 'Tapizado',   TRUE),
    ('LT-2610-0414', 'OP-2026-0414', 'Calidad',    FALSE),
    ('LT-2610-0413', 'OP-2026-0413', 'Listo',      FALSE)
) AS l(codigo, orden, area, retrasado)
JOIN ordenes o ON o.numero = l.orden;

-- Despachos demo
INSERT INTO despachos (codigo, cliente, destino, unidades, estado, fecha_salida, fecha_entrega_estimada, vehiculo, conductor) VALUES
    ('DS-1048', 'Comercial Andina', 'Lima Centro', 80, 'programado', CURRENT_DATE, CURRENT_DATE, 'LD-201', 'Diego Ruiz'),
    ('DS-1047', 'Casa Norte',       'Lima Norte',  60, 'transito',   CURRENT_DATE, CURRENT_DATE, 'LD-202', 'Carla Vega'),
    ('DS-1046', 'Muebles del Sur',  'Lima Sur',    40, 'entregado',  CURRENT_DATE, CURRENT_DATE, 'LD-203', 'Marco Silva');

COMMIT;

-- Verificación
SELECT nombre, correo, rol FROM usuarios ORDER BY rol;
