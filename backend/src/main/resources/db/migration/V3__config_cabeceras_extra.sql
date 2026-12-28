-- ============================================================================
-- PAUSA - Cabeceras y Catálogos Adicionales del Módulo 01.7 (Flyway V3)
-- Idempotente (ON CONFLICT DO NOTHING) sin alterar V1 ni V2.
-- Incluye: UBICACIONES, DESTINOS_CAJA y UNIDADES_REDONDEO.
-- ============================================================================

-- 1. Cabeceras adicionales (Nivel 2)
INSERT INTO configuracion_cabecera (config_type_id, name, code, visible)
VALUES
    ((SELECT id FROM configuracion_tipo WHERE name = 'PRODUCTO'), 'Ubicaciones de Producto', 'UBICACIONES', TRUE),
    ((SELECT id FROM configuracion_tipo WHERE name = 'CAJA_MOVIMIENTO'), 'Destinos / Orígenes de Caja', 'DESTINOS_CAJA', TRUE),
    ((SELECT id FROM configuracion_tipo WHERE name = 'PRODUCTO'), 'Unidades de Redondeo', 'UNIDADES_REDONDEO', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Si en un entorno local previo se había inicializado la cabecera temporal DESTINO_ORIGEN,
-- se oculta lógicamente (RN-GEN-02) para evitar duplicados junto a DESTINOS_CAJA.
UPDATE configuracion_cabecera
SET visible = FALSE
WHERE code = 'DESTINO_ORIGEN';

-- 2. Ítems semilla globales para UBICACIONES (Nivel 3)
INSERT INTO configuracion_detalle (config_header_id, company_id, name, code, system_parameter, attribute, visible)
VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UBICACIONES'), NULL, 'Heladera', 'HELADERA', FALSE, '{}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UBICACIONES'), NULL, 'Góndola', 'GONDOLA', FALSE, '{}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UBICACIONES'), NULL, 'Mostrador', 'MOSTRADOR', FALSE, '{}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UBICACIONES'), NULL, 'Depósito', 'DEPOSITO', FALSE, '{}'::jsonb, TRUE)
ON CONFLICT (config_header_id, code) WHERE company_id IS NULL DO NOTHING;

-- 3. Ítems semilla globales para DESTINOS_CAJA (Nivel 3)
INSERT INTO configuracion_detalle (config_header_id, company_id, name, code, system_parameter, attribute, visible)
VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'DESTINOS_CAJA'), NULL, 'Caja Local', 'CAJA_LOCAL', FALSE, '{}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'DESTINOS_CAJA'), NULL, 'Caja Fuerte', 'CAJA_FUERTE', FALSE, '{}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'DESTINOS_CAJA'), NULL, 'Proveedor', 'PROVEEDOR', FALSE, '{}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'DESTINOS_CAJA'), NULL, 'Banco / Transferencia', 'BANCO_TRANSFERENCIA', FALSE, '{}'::jsonb, TRUE)
ON CONFLICT (config_header_id, code) WHERE company_id IS NULL DO NOTHING;

-- 4. Ítems semilla globales para UNIDADES_REDONDEO (Nivel 3, attribute JSONB estructurado)
INSERT INTO configuracion_detalle (config_header_id, company_id, name, code, system_parameter, attribute, visible)
VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_REDONDEO'), NULL, 'Sin Redondeo', 'NINGUNO', FALSE, '{"direccion": "NINGUNO", "multiplo": 1}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_REDONDEO'), NULL, 'Hacia Arriba - Decena ($10)', 'ARRIBA_DECENA', FALSE, '{"direccion": "ARRIBA", "multiplo": 10}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_REDONDEO'), NULL, 'Hacia Abajo - Decena ($10)', 'ABAJO_DECENA', FALSE, '{"direccion": "ABAJO", "multiplo": 10}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_REDONDEO'), NULL, 'Hacia Arriba - Centena ($100)', 'ARRIBA_CENTENA', FALSE, '{"direccion": "ARRIBA", "multiplo": 100}'::jsonb, TRUE),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_REDONDEO'), NULL, 'Hacia Abajo - Centena ($100)', 'ABAJO_CENTENA', FALSE, '{"direccion": "ABAJO", "multiplo": 100}'::jsonb, TRUE)
ON CONFLICT (config_header_id, code) WHERE company_id IS NULL DO NOTHING;
