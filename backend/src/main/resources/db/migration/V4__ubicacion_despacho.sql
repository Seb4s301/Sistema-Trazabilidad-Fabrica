-- Última ubicación compartida por el conductor de un despacho en tránsito.
-- No es seguimiento en tiempo real: se guarda solo la posición más reciente.
ALTER TABLE despachos ADD COLUMN IF NOT EXISTS ubicacion_lat NUMERIC(9,6);
ALTER TABLE despachos ADD COLUMN IF NOT EXISTS ubicacion_lng NUMERIC(9,6);
ALTER TABLE despachos ADD COLUMN IF NOT EXISTS ubicacion_precision INTEGER;
ALTER TABLE despachos ADD COLUMN IF NOT EXISTS ubicacion_en TIMESTAMP;
ALTER TABLE despachos ADD COLUMN IF NOT EXISTS ubicacion_por VARCHAR(36) REFERENCES usuarios(id);
