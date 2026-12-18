-- ============================================================================
-- PAUSA - Datos Semilla Mínimos para Operar el MVP (Flyway V2)
-- Habilita: Login, Catálogo/Inventario (01.4), Turnos (01.3),
--           Tesorería/Movimientos (01.2 / 01.8), Fiados (01.5) y POS (01.1)
-- ============================================================================

-- 1. Sucursal inicial
INSERT INTO companies (nombre, direccion, activo)
VALUES ('PAUSA Kiosco Central', 'Dirección a definir', TRUE);

-- 2. Usuario administrador inicial (reemplazar password_hash por BCrypt real en entorno)
INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible)
VALUES (
    (SELECT id FROM companies WHERE nombre = 'PAUSA Kiosco Central' LIMIT 1),
    'Administrador',
    'admin',
    'admin@pausa.local',
    '$2a$10$REEMPLAZAR_CON_HASH_BCRYPT_REAL',
    'ADMIN',
    TRUE
);

-- 3. Tipos de Configuración (Nivel 1)
INSERT INTO configuracion_tipo (name, catalogue) VALUES
    ('PRODUCTO', TRUE),
    ('TESORERIA', TRUE),
    ('CAJA_MOVIMIENTO', TRUE),
    ('TURNOS', TRUE),
    ('CONTACTOS', TRUE),
    ('SISTEMA', FALSE);

-- 4. Cabeceras de Configuración (Nivel 2)
INSERT INTO configuracion_cabecera (config_type_id, name, code) VALUES
    ((SELECT id FROM configuracion_tipo WHERE name = 'PRODUCTO'), 'Categorías de Producto', 'CATEGORIAS'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'PRODUCTO'), 'Marcas', 'MARCAS'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'PRODUCTO'), 'Unidades de Medida', 'UNIDADES_MEDIDA'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'PRODUCTO'), 'Alícuotas de IVA', 'ALICUOTAS_IVA'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'TESORERIA'), 'Métodos de Pago', 'METODOS_PAGO'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'TESORERIA'), 'Billetes Rápidos POS', 'BILLETES_RAPIDOS'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'CAJA_MOVIMIENTO'), 'Motivos de Ingreso', 'MOTIVO_INGRESO'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'CAJA_MOVIMIENTO'), 'Motivos de Egreso', 'MOTIVO_EGRESO'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'CAJA_MOVIMIENTO'), 'Motivos de Devolución', 'MOTIVO_DEVOLUCION'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'TURNOS'), 'Tipos de Turno', 'TIPO_TURNO'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'CONTACTOS'), 'Tipos de Cliente', 'TIPO_CLIENTE'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'CONTACTOS'), 'Estados de Crédito', 'ESTADO_CREDITO'),
    ((SELECT id FROM configuracion_tipo WHERE name = 'SISTEMA'), 'Parámetros del Sistema', 'PARAMETROS_SISTEMA');

-- 5. Detalles de Configuración (Nivel 3)

-- 5.1 Categorías
INSERT INTO configuracion_detalle (config_header_id, name, code, attribute) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'CATEGORIAS'), 'Golosinas', 'GOLOSINAS', '{"iva_default": 21, "utilidad_sugerida": 50.0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'CATEGORIAS'), 'Bebidas', 'BEBIDAS', '{"iva_default": 21, "utilidad_sugerida": 45.0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'CATEGORIAS'), 'Cigarrillos', 'CIGARRILLOS', '{"iva_default": 21, "utilidad_sugerida": 15.0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'CATEGORIAS'), 'Almacén y Snacks', 'ALMACEN', '{"iva_default": 21, "utilidad_sugerida": 40.0}'::jsonb);

-- 5.2 Marcas (mínima requerida por elementos.marca_id NOT NULL)
INSERT INTO configuracion_detalle (config_header_id, name, code) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MARCAS'), 'Genérica / Sin Marca', 'GENERICA'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MARCAS'), 'Coca-Cola', 'COCA_COLA'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MARCAS'), 'Arcor', 'ARCOR');

-- 5.3 Unidades de Medida (mínima requerida por elementos.unidad_medida_id NOT NULL)
INSERT INTO configuracion_detalle (config_header_id, name, code, attribute) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_MEDIDA'), 'Unidad', 'UNIDAD', '{"permite_decimales": false}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_MEDIDA'), 'Kilogramo', 'KG', '{"permite_decimales": true}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'UNIDADES_MEDIDA'), 'Litro', 'LITRO', '{"permite_decimales": true}'::jsonb);

-- 5.4 Alícuotas de IVA
INSERT INTO configuracion_detalle (config_header_id, name, code, attribute) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'ALICUOTAS_IVA'), 'IVA 21%', 'IVA_21', '{"porcentaje": 21.0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'ALICUOTAS_IVA'), 'IVA 10.5%', 'IVA_10_5', '{"porcentaje": 10.5}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'ALICUOTAS_IVA'), 'Exento 0%', 'IVA_0', '{"porcentaje": 0.0}'::jsonb);

-- 5.5 Métodos de Pago (POS)
INSERT INTO configuracion_detalle (config_header_id, name, code, attribute) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'METODOS_PAGO'), 'Efectivo', 'EFECTIVO', '{"impacta_caja_fisica": true, "comision": 0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'METODOS_PAGO'), 'Transferencia / QR', 'TRANSFERENCIA', '{"impacta_caja_fisica": false, "comision": 0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'METODOS_PAGO'), 'Tarjeta Débito', 'DEBITO', '{"impacta_caja_fisica": false, "comision": 0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'METODOS_PAGO'), 'Tarjeta Crédito', 'CREDITO', '{"impacta_caja_fisica": false, "comision": 5.0}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'METODOS_PAGO'), 'Cuenta Corriente (Fiado)', 'FIADO', '{"impacta_caja_fisica": false, "requiere_cliente": true}'::jsonb);

-- 5.6 Billetes Rápidos para Calculadora de Vuelto (ARS)
INSERT INTO configuracion_detalle (config_header_id, name, code, attribute) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'BILLETES_RAPIDOS'), '$1.000', 'BILLETE_1000', '{"valor": 1000}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'BILLETES_RAPIDOS'), '$2.000', 'BILLETE_2000', '{"valor": 2000}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'BILLETES_RAPIDOS'), '$10.000', 'BILLETE_10000', '{"valor": 10000}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'BILLETES_RAPIDOS'), '$20.000', 'BILLETE_20000', '{"valor": 20000}'::jsonb);

-- 5.7 Motivos de Movimientos de Caja y Devoluciones (Módulos 01.2, 01.8, 01.1)
INSERT INTO configuracion_detalle (config_header_id, name, code) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_INGRESO'), 'Ingreso de Cambio', 'INGRESO_CAMBIO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_INGRESO'), 'Ajuste de Caja Positivo', 'AJUSTE_POSITIVO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_EGRESO'), 'Pago a Proveedor', 'PAGO_PROVEEDOR'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_EGRESO'), 'Compra de Insumos / Gastos Local', 'GASTOS_LOCAL'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_EGRESO'), 'Retiro de Socio / Dueño', 'RETIRO_SOCIO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_DEVOLUCION'), 'Error de Carga en POS', 'ERROR_CARGA'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_DEVOLUCION'), 'Producto Defectuoso / Vencido', 'PRODUCTO_DEFECTUOSO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'MOTIVO_DEVOLUCION'), 'Cambio Solicitado por Cliente', 'CAMBIO_CLIENTE');

-- 5.8 Tipos de Turno (Módulo 01.3)
INSERT INTO configuracion_detalle (config_header_id, name, code) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO'), 'Mañana', 'MANANA'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO'), 'Tarde', 'TARDE'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO'), 'Noche', 'NOCHE'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_TURNO'), 'Refuerzo / Fin de Semana', 'REFUERZO');

-- 5.9 Contactos / Fiados (Módulo 01.5)
INSERT INTO configuracion_detalle (config_header_id, name, code) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_CLIENTE'), 'Vecino / Particular', 'VECINO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_CLIENTE'), 'Empleado', 'EMPLEADO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'TIPO_CLIENTE'), 'Comercio / Mayorista', 'MAYORISTA'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'ESTADO_CREDITO'), 'Activo', 'ACTIVO'),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'ESTADO_CREDITO'), 'Suspendido por Morosidad', 'SUSPENDIDO');

-- 5.10 Parámetros de Sistema (system_parameter = TRUE)
INSERT INTO configuracion_detalle (config_header_id, name, code, system_parameter, attribute) VALUES
    ((SELECT id FROM configuracion_cabecera WHERE code = 'PARAMETROS_SISTEMA'), 'Google Sheets Caja Fuerte ID', 'SAFE_BOX_SPREADSHEET_ID', TRUE, '{"spreadsheet_id": ""}'::jsonb),
    ((SELECT id FROM configuracion_cabecera WHERE code = 'PARAMETROS_SISTEMA'), 'Mostrar columna Precio Costo en POS', 'POS_SHOW_COST_COLUMN', TRUE, '{"enabled": false}'::jsonb);
