-- ============================================================================
-- PAUSA - Solicitudes Comerciales de Suscripción (Flyway V8)
-- Gestión de solicitudes: compra/cambio de plan, renovación, baja y reembolso
-- Estándar de PK/FK: BIGSERIAL / BIGINT (Long en Java)
-- Idempotente. NO modifica V1..V7.
-- ============================================================================

CREATE TABLE IF NOT EXISTS suscripcion_solicitudes (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    suscripcion_id BIGINT NOT NULL REFERENCES suscripciones(id),
    tipo VARCHAR(30) NOT NULL CHECK (
        tipo IN ('COMPRA_CAMBIO_PLAN', 'RENOVACION', 'BAJA', 'REEMBOLSO')
    ),
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE' CHECK (
        estado IN ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'CANCELADA')
    ),
    plan_solicitado_codigo VARCHAR(30),
    dias_solicitados INT CHECK (
        dias_solicitados IS NULL OR (dias_solicitados >= 1 AND dias_solicitados <= 730)
    ),
    referencia_pago VARCHAR(200),
    motivo TEXT,
    respuesta_admin TEXT,
    solicitado_por_user_id BIGINT NOT NULL REFERENCES usuarios(id),
    resuelto_por_user_id BIGINT REFERENCES usuarios(id),
    resuelto_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_suscripcion_solicitudes_company_estado
    ON suscripcion_solicitudes (company_id, estado, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_suscripcion_solicitudes_estado_fecha
    ON suscripcion_solicitudes (estado, created_at DESC);
