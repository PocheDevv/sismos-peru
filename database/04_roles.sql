-- =====================================================================
-- SismosPerú - Roles (HU-36)
-- Solo para una base sismos_peru que ya existía: amplía los roles de la
-- tabla usuario sin tocar los demás datos. Si va a ejecutar 01_schema.sql,
-- no hace falta este script (01 ya trae los 4 roles).
-- Usuarios de prueba: analista / Analista2026! y evaluador / Evaluador2026!
-- =====================================================================
SET NAMES utf8mb4;
USE sismos_peru;

ALTER TABLE usuario DROP CHECK chk_usuario_rol;
ALTER TABLE usuario ADD CONSTRAINT chk_usuario_rol
    CHECK (rol IN ('ADMIN', 'ANALISTA_SISMICO', 'EVALUADOR_DANOS', 'CONSULTA'));

INSERT IGNORE INTO usuario (username, nombre, password_hash, rol, estado) VALUES
('analista',  'Analista sísmico',   '$2a$10$I99LN5AhuGrSPNN7daYNe.iATCnRX15.AXKqHTw1SS1UjhV9VYq0u', 'ANALISTA_SISMICO', 'ACTIVO'),
('evaluador', 'Evaluador de daños', '$2a$10$NpFC.OhA/I4OkkMANUm64ePPUCg7MHQjSnnej3XTjNJX1tW.7BpI6', 'EVALUADOR_DANOS',  'ACTIVO');
