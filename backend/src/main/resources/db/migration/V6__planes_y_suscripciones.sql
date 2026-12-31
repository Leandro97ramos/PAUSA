-- ============================================================================
-- PAUSA - Módulo de Suscripciones, Planes y Permisos (Flyway V6)
-- Historia: US-SUS-01 — Catálogo de planes, suscripciones e historial
-- Estándar de PK/FK: BIGSERIAL / BIGINT (Long en Java)
-- Estándar financiero: DECIMAL(19, 4) (BigDecimal en Java)
-- Idempotente. NO modifica V1..V5.
-- ============================================================================

-- 1. Catálogo de planes comerciales
CREATE TABLE IF NOT EXISTS planes (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(30) UNIQUE NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    descripcion TEXT,
    precio_mensual DECIMAL(19, 4) NOT NULL DEFAULT 0 CHECK (precio_mensual >= 0),
    features JSONB NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Suscripción vigente por sucursal (1:1 con companies)
CREATE TABLE IF NOT EXISTS suscripciones (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id),
    plan_id BIGINT NOT NULL REFERENCES planes(id),
    estado VARCHAR(20) NOT NULL CHECK (estado IN ('TRIAL', 'ACTIVA', 'GRACIA', 'SUSPENDIDA')),
    fecha_inicio TIMESTAMP NOT NULL,
    fecha_vencimiento TIMESTAMP NOT NULL,
    dias_gracia INT NOT NULL DEFAULT 7 CHECK (dias_gracia >= 0),
    overrides_features JSONB NOT NULL DEFAULT '{}'::jsonb,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. Historial auditable inmutable de cambios de suscripción (cero DELETE físico)
CREATE TABLE IF NOT EXISTS suscripcion_historial (
    id BIGSERIAL PRIMARY KEY,
    suscripcion_id BIGINT NOT NULL REFERENCES suscripciones(id),
    company_id BIGINT NOT NULL REFERENCES companies(id),
    tipo_evento VARCHAR(30) NOT NULL CHECK (
        tipo_evento IN (
            'ALTA_TRIAL',
            'RENOVACION',
            'CAMBIO_PLAN',
            'OVERRIDE_FEATURE',
            'SUSPENSION',
            'REACTIVACION',
            'GRACIA_AUTO'
        )
    ),
    plan_anterior_codigo VARCHAR(30),
    plan_nuevo_codigo VARCHAR(30),
    dias_agregados INT,
    referencia_pago VARCHAR(200),
    motivo TEXT,
    actor_user_id BIGINT REFERENCES usuarios(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 4. Índices de consulta comercial y auditoría
CREATE INDEX IF NOT EXISTS idx_suscripciones_estado_vencimiento
    ON suscripciones (estado, fecha_vencimiento);

CREATE INDEX IF NOT EXISTS idx_suscripcion_historial_company
    ON suscripcion_historial (company_id, created_at DESC);

-- 5. Seed idempotente de los 4 planes base con su matriz exacta de features
INSERT INTO planes (codigo, nombre, descripcion, precio_mensual, features, activo)
VALUES
    (
        'TRIAL',
        'PAUSA Trial',
        'Período de prueba inicial con módulos Pro habilitados (14-30 días)',
        0.0000,
        '{"catalogo_maestro": true, "reportes_bi": true, "caja_fuerte_sheets": true, "ticket_termico": true, "tienda_online": false, "max_empleados": 5, "max_sucursales": 1}'::jsonb,
        TRUE
    ),
    (
        'BASE',
        'PAUSA Base',
        'Plan Mostrador para operación diaria de caja e inventario básico',
        0.0000,
        '{"catalogo_maestro": false, "reportes_bi": false, "caja_fuerte_sheets": false, "ticket_termico": true, "tienda_online": false, "max_empleados": 3, "max_sucursales": 1}'::jsonb,
        TRUE
    ),
    (
        'PRO',
        'PAUSA Pro',
        'Plan Gestión + BI con Catálogo Maestro, Reportes y Caja Fuerte Sheets',
        0.0000,
        '{"catalogo_maestro": true, "reportes_bi": true, "caja_fuerte_sheets": true, "ticket_termico": true, "tienda_online": false, "max_empleados": 10, "max_sucursales": 3}'::jsonb,
        TRUE
    ),
    (
        'ONLINE',
        'PAUSA Online',
        'Plan Omnicanal completo incluyendo Tienda Online y mayores límites',
        0.0000,
        '{"catalogo_maestro": true, "reportes_bi": true, "caja_fuerte_sheets": true, "ticket_termico": true, "tienda_online": true, "max_empleados": 20, "max_sucursales": 5}'::jsonb,
        TRUE
    )
ON CONFLICT (codigo) DO NOTHING;

-- 6. Alta automática idempotente de suscripción PRO (ACTIVA, 365 días) para companies existentes
INSERT INTO suscripciones (
    company_id,
    plan_id,
    estado,
    fecha_inicio,
    fecha_vencimiento,
    dias_gracia,
    overrides_features
)
SELECT
    c.id,
    p.id,
    'ACTIVA',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP + INTERVAL '365 days',
    7,
    '{}'::jsonb
FROM companies c
CROSS JOIN planes p
WHERE p.codigo = 'PRO'
ON CONFLICT (company_id) DO NOTHING;
