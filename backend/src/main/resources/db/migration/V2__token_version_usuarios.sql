-- A-02 (seguridad): versión de sesión por usuario.
-- Va como claim "ver" en cada JWT; incrementarla (logout) invalida todos los tokens previos.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS token_version INTEGER NOT NULL DEFAULT 0;
