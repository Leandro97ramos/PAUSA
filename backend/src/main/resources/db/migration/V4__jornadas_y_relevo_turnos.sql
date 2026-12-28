-- ============================================================================
-- PAUSA - Jornadas Comerciales y Relevo Rápido de Turnos (Flyway V4)
-- Idempotente. NO modifica V1, V2 ni V3.
-- ============================================================================

-- 1. Tabla jornadas_comerciales (Iniciar Día / Terminar Día)
CREATE TABLE IF NOT EXISTS jornadas_comerciales (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    abierta_por_user_id BIGINT NOT NULL REFERENCES usuarios(id),
    cerrada_por_user_id BIGINT REFERENCES usuarios(id),
    fecha_apertura TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_cierre TIMESTAMP,
    fondo_inicial DECIMAL(19, 4) NOT NULL DEFAULT 0,
    saldo_final_consolidado DECIMAL(19, 4),
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTA' CHECK (estado IN ('ABIERTA', 'CERRADA')),
    observaciones TEXT
);

CREATE INDEX IF NOT EXISTS idx_jornadas_company_estado
    ON jornadas_comerciales(company_id, estado);

CREATE UNIQUE INDEX IF NOT EXISTS uq_jornada_abierta_por_company
    ON jornadas_comerciales(company_id)
    WHERE estado = 'ABIERTA';

-- 2. Extensión de tabla turnos (compatible con turnos históricos existentes)
ALTER TABLE turnos
    ADD COLUMN IF NOT EXISTS jornada_id BIGINT REFERENCES jornadas_comerciales(id),
    ADD COLUMN IF NOT EXISTS turno_anterior_id BIGINT REFERENCES turnos(id),
    ADD COLUMN IF NOT EXISTS saldo_heredado DECIMAL(19, 4);

CREATE INDEX IF NOT EXISTS idx_turnos_jornada
    ON turnos(jornada_id);

-- Garantizar 1 solo turno ABIERTO por sucursal (evita colisiones en caja física)
CREATE UNIQUE INDEX IF NOT EXISTS uq_turno_abierto_por_company
    ON turnos(company_id)
    WHERE estado = 'ABIERTO';

-- 3. Atributos sugeridos opcionales (hora_inicio, orden) en TIPO_TURNO si aún no existen
UPDATE configuracion_detalle
SET attribute = '{"hora_inicio": "08:00", "orden": 1}'::jsonb
WHERE code = 'MANANA'
  AND config_header_id = (SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO')
  AND attribute IS NULL;

UPDATE configuracion_detalle
SET attribute = '{"hora_inicio": "14:00", "orden": 2}'::jsonb
WHERE code = 'TARDE'
  AND config_header_id = (SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO')
  AND attribute IS NULL;

UPDATE configuracion_detalle
SET attribute = '{"hora_inicio": "20:00", "orden": 3}'::jsonb
WHERE code = 'NOCHE'
  AND config_header_id = (SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO')
  AND attribute IS NULL;

UPDATE configuracion_detalle
SET attribute = '{"hora_inicio": "10:00", "orden": 4}'::jsonb
WHERE code = 'REFUERZO'
  AND config_header_id = (SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO')
  AND attribute IS NULL;
