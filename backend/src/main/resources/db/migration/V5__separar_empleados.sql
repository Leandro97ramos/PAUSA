-- ============================================================================
-- PAUSA - Separación de Empleados (operadores de mostrador) vs Usuarios (JWT)
-- Flyway V5 — Idempotente. NO modifica V1..V4.
-- ============================================================================

-- 1. Tabla empleados (operadores de mostrador por sucursal)
CREATE TABLE IF NOT EXISTS empleados (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    nombre VARCHAR(150) NOT NULL,
    rol_operativo VARCHAR(30) NOT NULL DEFAULT 'CAJERO'
        CHECK (rol_operativo IN ('CAJERO', 'ENCARGADO', 'ADMIN')),
    pin_rapido_hash VARCHAR(255),
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_empleados_company_visible
    ON empleados(company_id, visible);

CREATE UNIQUE INDEX IF NOT EXISTS uq_empleados_company_nombre_activo
    ON empleados(company_id, LOWER(TRIM(nombre)))
    WHERE visible = TRUE;

-- 2. Columnas FK en turnos y jornadas_comerciales (nullable para históricos)
ALTER TABLE turnos
    ADD COLUMN IF NOT EXISTS empleado_id BIGINT REFERENCES empleados(id);

CREATE INDEX IF NOT EXISTS idx_turnos_empleado
    ON turnos(empleado_id);

ALTER TABLE jornadas_comerciales
    ADD COLUMN IF NOT EXISTS abierta_por_empleado_id BIGINT REFERENCES empleados(id),
    ADD COLUMN IF NOT EXISTS cerrada_por_empleado_id BIGINT REFERENCES empleados(id);

-- 3. Migrar operadores iniciales a partir de usuarios visibles existentes (idempotente)
INSERT INTO empleados (company_id, nombre, rol_operativo, pin_rapido_hash, visible)
SELECT DISTINCT ON (u.company_id, LOWER(TRIM(u.nombre)))
       u.company_id,
       TRIM(u.nombre),
       CASE
           WHEN UPPER(u.rol) IN ('ADMIN', 'ENCARGADO', 'CAJERO') THEN UPPER(u.rol)
           ELSE 'CAJERO'
       END,
       u.pin_rapido_hash,
       TRUE
FROM usuarios u
WHERE u.visible = TRUE
  AND TRIM(u.nombre) <> ''
ORDER BY u.company_id, LOWER(TRIM(u.nombre)), u.id ASC
ON CONFLICT (company_id, LOWER(TRIM(nombre))) WHERE visible = TRUE DO NOTHING;

-- Garantizar al menos un empleado inicial por empresa existente si quedó vacía
INSERT INTO empleados (company_id, nombre, rol_operativo, visible)
SELECT c.id, 'Administrador', 'ADMIN', TRUE
FROM companies c
WHERE NOT EXISTS (
    SELECT 1 FROM empleados e WHERE e.company_id = c.id AND e.visible = TRUE
)
ON CONFLICT (company_id, LOWER(TRIM(nombre))) WHERE visible = TRUE DO NOTHING;
