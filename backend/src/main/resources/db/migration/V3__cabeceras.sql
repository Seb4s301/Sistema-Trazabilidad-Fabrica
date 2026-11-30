-- Cabeceras: asignación a trabajadores, evidencia fotográfica, verificación y pago por trabajador.
-- Reemplaza el cálculo por orden del área de comisiones "cabeceras" (las filas antiguas se conservan como histórico).

-- Personal de taller (sin acceso al sistema).
CREATE TABLE IF NOT EXISTS trabajadores (
    id VARCHAR(36) PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    nombre VARCHAR(100) NOT NULL,
    area VARCHAR(30) NOT NULL DEFAULT 'cabeceras',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP NOT NULL DEFAULT LOCALTIMESTAMP
);

-- Monto fijo por unidad según modelo de cabecera, medida y material.
CREATE TABLE IF NOT EXISTS tarifas_cabecera (
    id VARCHAR(36) PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    modelo_cabecera VARCHAR(100) NOT NULL,
    medida VARCHAR(50) NOT NULL,
    material VARCHAR(100) NOT NULL,
    monto_unitario NUMERIC(12,2) NOT NULL CHECK (monto_unitario >= 0),
    vigente_desde DATE NOT NULL,
    vigente_hasta DATE,
    creado_en TIMESTAMP NOT NULL DEFAULT LOCALTIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_tarifas_cabecera ON tarifas_cabecera(modelo_cabecera, medida, material, vigente_desde);

-- Un trabajo por cada orden que incluye cabecera.
-- estado: por_asignar, asignado, en_revision, aprobado, pagado
CREATE TABLE IF NOT EXISTS trabajos_cabecera (
    id VARCHAR(36) PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    orden_id VARCHAR(36) NOT NULL UNIQUE REFERENCES ordenes(id),
    modelo_cabecera VARCHAR(100) NOT NULL,
    medida VARCHAR(50) NOT NULL,
    material VARCHAR(100) NOT NULL,
    unidades INTEGER NOT NULL CHECK (unidades >= 1),
    estado VARCHAR(20) NOT NULL DEFAULT 'por_asignar',
    trabajador_id VARCHAR(36) REFERENCES trabajadores(id),
    asignado_por VARCHAR(36) REFERENCES usuarios(id),
    asignado_en TIMESTAMP,
    verificado_por VARCHAR(36) REFERENCES usuarios(id),
    verificado_en TIMESTAMP,
    motivo_rechazo VARCHAR(500),
    monto_unitario NUMERIC(12,2),
    monto NUMERIC(14,2),
    pagado_por VARCHAR(36) REFERENCES usuarios(id),
    pagado_en TIMESTAMP,
    referencia_pago VARCHAR(200),
    creado_en TIMESTAMP NOT NULL DEFAULT LOCALTIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_trabajos_cabecera_estado ON trabajos_cabecera(estado);
CREATE INDEX IF NOT EXISTS idx_trabajos_cabecera_trabajador ON trabajos_cabecera(trabajador_id);

-- Todas las fotos enviadas, incluidas las rechazadas.
CREATE TABLE IF NOT EXISTS evidencias_cabecera (
    id VARCHAR(36) PRIMARY KEY DEFAULT (gen_random_uuid()::text),
    trabajo_id VARCHAR(36) NOT NULL REFERENCES trabajos_cabecera(id),
    contenido BYTEA NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    subido_por VARCHAR(36) NOT NULL REFERENCES usuarios(id),
    subido_en TIMESTAMP NOT NULL,
    resultado VARCHAR(20) NOT NULL DEFAULT 'pendiente',
    nota VARCHAR(500)
);
CREATE INDEX IF NOT EXISTS idx_evidencias_cabecera_trabajo ON evidencias_cabecera(trabajo_id);
