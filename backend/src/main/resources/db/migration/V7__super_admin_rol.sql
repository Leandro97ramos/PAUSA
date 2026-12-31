-- ============================================================================
-- PAUSA - Habilitar rol SUPER_ADMIN en usuarios (Flyway V7)
-- Historia: US-SUS-04 — Panel privado SUPER_ADMIN y trazabilidad comercial
-- Idempotente. NO modifica V1..V6.
-- ============================================================================

ALTER TABLE usuarios
    DROP CONSTRAINT IF EXISTS usuarios_rol_check;

ALTER TABLE usuarios
    DROP CONSTRAINT IF EXISTS chk_usuarios_rol;

ALTER TABLE usuarios
    ADD CONSTRAINT chk_usuarios_rol
    CHECK (rol IN ('ADMIN', 'CAJERO', 'SUPER_ADMIN'));
