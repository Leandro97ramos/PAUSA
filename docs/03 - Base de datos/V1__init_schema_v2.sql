-- ============================================================================
-- PAUSA - Esquema Relacional Completo (PostgreSQL 15+ / Flyway V1)
-- Estándar de PK/FK: BIGSERIAL / BIGINT (Long en Java)
-- Estándar financiero: DECIMAL(19, 4) (BigDecimal en Java)
-- Sin borrado físico: baja lógica (visible = FALSE) o contra-asientos
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. CORE MULTI-SUCURSAL Y SEGURIDAD
-- ----------------------------------------------------------------------------

CREATE TABLE companies (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    cuit VARCHAR(20),
    direccion VARCHAR(255),
    telefono VARCHAR(50),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE usuarios (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    username VARCHAR(80) UNIQUE NOT NULL,
    email VARCHAR(150) UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    pin_rapido_hash VARCHAR(255), -- Opcional para cambio rápido de turno
    rol VARCHAR(30) NOT NULL CHECK (rol IN ('ADMIN', 'CAJERO')),
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_usuarios_company FOREIGN KEY (company_id) REFERENCES companies(id)
);

CREATE INDEX idx_usuarios_company ON usuarios(company_id);

-- ----------------------------------------------------------------------------
-- 2. MOTOR DE CONFIGURACIONES Y PARÁMETROS (Módulo 01.7)
-- ----------------------------------------------------------------------------

CREATE TABLE configuracion_tipo (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) UNIQUE NOT NULL,
    catalogue BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE configuracion_cabecera (
    id BIGSERIAL PRIMARY KEY,
    config_type_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) UNIQUE NOT NULL,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_config_type FOREIGN KEY (config_type_id) REFERENCES configuracion_tipo(id)
);

CREATE TABLE configuracion_detalle (
    id BIGSERIAL PRIMARY KEY,
    config_header_id BIGINT NOT NULL,
    company_id BIGINT, -- NULL = global del sistema; con valor = específico del local
    name VARCHAR(255) NOT NULL,
    code VARCHAR(50) NOT NULL,
    description TEXT,
    parent BIGINT, -- Jerarquía opcional (ej. Subcategorías)
    system_parameter BOOLEAN NOT NULL DEFAULT FALSE,
    attribute JSONB, -- Metadatos dinámicos (IVA, comisión, color, billetes, etc.)
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_config_header FOREIGN KEY (config_header_id) REFERENCES configuracion_cabecera(id),
    CONSTRAINT fk_config_detalle_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_parent_detail FOREIGN KEY (parent) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_header_code ON configuracion_cabecera(code);
CREATE INDEX idx_detail_header ON configuracion_detalle(config_header_id);
CREATE UNIQUE INDEX uq_config_detalle_global
    ON configuracion_detalle(config_header_id, code)
    WHERE company_id IS NULL;
CREATE UNIQUE INDEX uq_config_detalle_company
    ON configuracion_detalle(company_id, config_header_id, code)
    WHERE company_id IS NOT NULL;

-- ----------------------------------------------------------------------------
-- 3. CONTACTOS: PROVEEDORES Y CLIENTES / FIADOS (Módulo 01.5)
-- ----------------------------------------------------------------------------

CREATE TABLE proveedores (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    telefono VARCHAR(50),
    cuit VARCHAR(20),
    email VARCHAR(150),
    notas TEXT,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prov_company FOREIGN KEY (company_id) REFERENCES companies(id)
);

CREATE INDEX idx_proveedores_company ON proveedores(company_id);

CREATE TABLE clientes (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    telefono VARCHAR(50), -- Formato internacional para WhatsApp (wa.me)
    tipo_cliente_config_id BIGINT,
    estado_credito_config_id BIGINT,
    limite_credito DECIMAL(19, 4) NOT NULL DEFAULT 0,
    saldo_actual DECIMAL(19, 4) NOT NULL DEFAULT 0, -- Caché sincronizado con cuenta_corriente_movimientos
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cli_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_cli_tipo FOREIGN KEY (tipo_cliente_config_id) REFERENCES configuracion_detalle(id),
    CONSTRAINT fk_cli_estado_cred FOREIGN KEY (estado_credito_config_id) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_clientes_company_nombre ON clientes(company_id, nombre);

-- ----------------------------------------------------------------------------
-- 4. INVENTARIO Y CATÁLOGO MAESTRO (Módulo 01.4)
-- ----------------------------------------------------------------------------

CREATE TABLE elementos (
    id BIGSERIAL PRIMARY KEY,
    codigo_barras VARCHAR(50) UNIQUE NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    descripcion TEXT,
    marca_id BIGINT NOT NULL,
    categoria_id BIGINT NOT NULL,
    unidad_medida_id BIGINT NOT NULL,
    imagen_url VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_elem_marca FOREIGN KEY (marca_id) REFERENCES configuracion_detalle(id),
    CONSTRAINT fk_elem_cat FOREIGN KEY (categoria_id) REFERENCES configuracion_detalle(id),
    CONSTRAINT fk_elem_unit FOREIGN KEY (unidad_medida_id) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_elementos_nombre ON elementos(nombre);
CREATE INDEX idx_elementos_categoria ON elementos(categoria_id);

CREATE TABLE productos (
    id BIGSERIAL PRIMARY KEY,
    elemento_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    proveedor_id BIGINT,
    iva_config_id BIGINT, -- Opcional: alícuota desde configuracion_detalle.attribute
    precio_costo DECIMAL(19, 4) NOT NULL DEFAULT 0,
    stock_actual DECIMAL(19, 4) NOT NULL DEFAULT 0,
    stock_minimo DECIMAL(19, 4) NOT NULL DEFAULT 0,
    stock_ideal DECIMAL(19, 4) NOT NULL DEFAULT 0,
    ubicacion VARCHAR(100),
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0, -- @Version en JPA para bloqueo optimista
    precio_actualizado_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ultima_venta_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prod_elem FOREIGN KEY (elemento_id) REFERENCES elementos(id),
    CONSTRAINT fk_prod_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_prod_prov FOREIGN KEY (proveedor_id) REFERENCES proveedores(id),
    CONSTRAINT fk_prod_iva FOREIGN KEY (iva_config_id) REFERENCES configuracion_detalle(id),
    CONSTRAINT unique_prod_company UNIQUE (elemento_id, company_id)
);

CREATE INDEX idx_productos_company_visible ON productos(company_id, visible);
CREATE INDEX idx_productos_stock_critico ON productos(company_id, stock_actual, stock_minimo) WHERE visible = TRUE;

CREATE TABLE productos_precios (
    id BIGSERIAL PRIMARY KEY,
    producto_id BIGINT NOT NULL,
    nro_lista INT NOT NULL CHECK (nro_lista BETWEEN 1 AND 5),
    margen_utilidad DECIMAL(12, 4) NOT NULL,
    precio_final DECIMAL(19, 4) NOT NULL,
    CONSTRAINT fk_precio_prod FOREIGN KEY (producto_id) REFERENCES productos(id),
    CONSTRAINT unique_lista_prod UNIQUE (producto_id, nro_lista)
);

CREATE TABLE historico_precios (
    id BIGSERIAL PRIMARY KEY,
    producto_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    precio_costo_anterior DECIMAL(19, 4) NOT NULL,
    precio_costo_nuevo DECIMAL(19, 4) NOT NULL,
    precio_lista1_anterior DECIMAL(19, 4),
    precio_lista1_nuevo DECIMAL(19, 4),
    motivo VARCHAR(100),
    fecha_cambio TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_hist_prod FOREIGN KEY (producto_id) REFERENCES productos(id),
    CONSTRAINT fk_hist_user FOREIGN KEY (user_id) REFERENCES usuarios(id)
);

CREATE INDEX idx_hist_prod_fecha ON historico_precios(producto_id, fecha_cambio DESC);

-- ----------------------------------------------------------------------------
-- 5. TURNOS Y TESORERÍA (Módulos 01.3, 01.2, 01.8 y 01.9)
-- ----------------------------------------------------------------------------

CREATE TABLE turnos (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    tipo_turno_config_id BIGINT NOT NULL,
    fecha_apertura TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_cierre TIMESTAMP,
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTO' CHECK (estado IN ('ABIERTO', 'CERRADO')),
    observaciones TEXT,
    CONSTRAINT fk_turno_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_turno_user FOREIGN KEY (user_id) REFERENCES usuarios(id),
    CONSTRAINT fk_turno_tipo FOREIGN KEY (tipo_turno_config_id) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_turnos_company_estado ON turnos(company_id, estado);
CREATE UNIQUE INDEX uq_turno_abierto_por_usuario
    ON turnos(company_id, user_id)
    WHERE estado = 'ABIERTO';

CREATE TABLE caja_sesiones (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    turno_id BIGINT UNIQUE NOT NULL, -- Relación 1:1 con turnos
    user_id BIGINT NOT NULL,
    fecha_apertura TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    saldo_inicial DECIMAL(19, 4) NOT NULL DEFAULT 0,
    fecha_cierre TIMESTAMP,
    saldo_final_teorico DECIMAL(19, 4),
    saldo_final_real DECIMAL(19, 4),
    diferencia DECIMAL(19, 4),
    detalle_billetes JSONB, -- Opcional: desglose de calculadora de billetes (US-TES-05)
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTA' CHECK (estado IN ('ABIERTA', 'CERRADA', 'DESCUADRADA')),
    CONSTRAINT fk_caja_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_caja_turno FOREIGN KEY (turno_id) REFERENCES turnos(id),
    CONSTRAINT fk_caja_user FOREIGN KEY (user_id) REFERENCES usuarios(id)
);

CREATE INDEX idx_caja_sesiones_company_estado ON caja_sesiones(company_id, estado);

CREATE TABLE caja_movimientos (
    id BIGSERIAL PRIMARY KEY,
    caja_sesion_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    tipo_movimiento_config_id BIGINT, -- Opcional en movimientos rápidos (01.8)
    destino VARCHAR(100), -- Ej: 'CAJA_LOCAL', 'CAJA_FUERTE', 'PROVEEDOR'
    es_ingreso BOOLEAN NOT NULL,
    monto DECIMAL(19, 4) NOT NULL CHECK (monto > 0),
    descripcion TEXT NOT NULL,
    referencia_externa VARCHAR(100),
    comprobante_url VARCHAR(255),
    fecha_movimiento TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mov_caja_sesion FOREIGN KEY (caja_sesion_id) REFERENCES caja_sesiones(id),
    CONSTRAINT fk_mov_user FOREIGN KEY (user_id) REFERENCES usuarios(id),
    CONSTRAINT fk_mov_tipo_config FOREIGN KEY (tipo_movimiento_config_id) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_caja_mov_sesion_fecha ON caja_movimientos(caja_sesion_id, fecha_movimiento DESC);

CREATE TABLE retiros_caja_fuerte (
    id BIGSERIAL PRIMARY KEY,
    caja_sesion_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    monto DECIMAL(19, 4) NOT NULL CHECK (monto > 0),
    fecha_retiro TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    observaciones TEXT,
    sync_status VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE_SYNC'
        CHECK (sync_status IN ('PENDIENTE_SYNC', 'SINCRONIZADO', 'ERROR')),
    sync_intentos INT NOT NULL DEFAULT 0,
    fecha_sincronizacion TIMESTAMP,
    CONSTRAINT fk_retiro_caja_sesion FOREIGN KEY (caja_sesion_id) REFERENCES caja_sesiones(id),
    CONSTRAINT fk_retiro_user FOREIGN KEY (user_id) REFERENCES usuarios(id)
);

CREATE INDEX idx_retiros_sync_status ON retiros_caja_fuerte(sync_status, fecha_retiro);

-- ----------------------------------------------------------------------------
-- 6. VENTAS / POS (Módulo 01.1)
-- ----------------------------------------------------------------------------

CREATE TABLE ventas (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    turno_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    cliente_id BIGINT, -- Obligatorio en lógica de negocio si incluye pago FIADO
    nro_comprobante VARCHAR(50),
    total DECIMAL(19, 4) NOT NULL CHECK (total >= 0),
    estado VARCHAR(20) NOT NULL DEFAULT 'CONFIRMADA'
        CHECK (estado IN ('CONFIRMADA', 'ANULADA', 'DEVUELTA_PARCIAL')),
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_venta_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_venta_turno FOREIGN KEY (turno_id) REFERENCES turnos(id),
    CONSTRAINT fk_venta_user FOREIGN KEY (user_id) REFERENCES usuarios(id),
    CONSTRAINT fk_venta_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id)
);

CREATE INDEX idx_ventas_company_fecha ON ventas(company_id, fecha DESC);
CREATE INDEX idx_ventas_turno ON ventas(turno_id);
CREATE INDEX idx_ventas_cliente ON ventas(cliente_id) WHERE cliente_id IS NOT NULL;

CREATE TABLE detalle_ventas (
    id BIGSERIAL PRIMARY KEY,
    venta_id BIGINT NOT NULL,
    producto_id BIGINT, -- NULL solo cuando es_rapido = TRUE (F10)
    descripcion_manual VARCHAR(255), -- Usado en artículos rápidos F10
    es_rapido BOOLEAN NOT NULL DEFAULT FALSE,
    nro_lista INT NOT NULL DEFAULT 1 CHECK (nro_lista BETWEEN 1 AND 5),
    cantidad DECIMAL(19, 4) NOT NULL CHECK (cantidad > 0),
    precio_unitario_aplicado DECIMAL(19, 4) NOT NULL,
    descuento DECIMAL(19, 4) NOT NULL DEFAULT 0,
    costo_unitario_historico DECIMAL(19, 4) NOT NULL DEFAULT 0, -- Snapshot O(1) para BI (01.6)
    subtotal DECIMAL(19, 4) NOT NULL,
    CONSTRAINT fk_det_venta FOREIGN KEY (venta_id) REFERENCES ventas(id),
    CONSTRAINT fk_det_producto FOREIGN KEY (producto_id) REFERENCES productos(id),
    CONSTRAINT chk_det_producto_o_rapido CHECK (
        (es_rapido = FALSE AND producto_id IS NOT NULL) OR
        (es_rapido = TRUE)
    )
);

CREATE INDEX idx_detalle_ventas_venta ON detalle_ventas(venta_id);
CREATE INDEX idx_detalle_ventas_producto ON detalle_ventas(producto_id) WHERE producto_id IS NOT NULL;

CREATE TABLE pagos_venta (
    id BIGSERIAL PRIMARY KEY,
    venta_id BIGINT NOT NULL,
    metodo_pago_config_id BIGINT NOT NULL,
    monto DECIMAL(19, 4) NOT NULL CHECK (monto > 0),
    CONSTRAINT fk_pago_venta FOREIGN KEY (venta_id) REFERENCES ventas(id),
    CONSTRAINT fk_pago_metodo FOREIGN KEY (metodo_pago_config_id) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_pagos_venta_venta ON pagos_venta(venta_id);
CREATE INDEX idx_pagos_venta_metodo ON pagos_venta(metodo_pago_config_id);

CREATE TABLE ventas_rapidas_pendientes (
    id BIGSERIAL PRIMARY KEY,
    detalle_venta_id BIGINT UNIQUE NOT NULL,
    monto_original DECIMAL(19, 4) NOT NULL CHECK (monto_original > 0),
    saldo_pendiente DECIMAL(19, 4) NOT NULL CHECK (saldo_pendiente >= 0),
    estado VARCHAR(20) NOT NULL DEFAULT 'EN_ESPERA'
        CHECK (estado IN ('EN_ESPERA', 'VENTA_SUELTA', 'CONCILIADA')),
    conciliado_por_user_id BIGINT,
    conciliado_at TIMESTAMP,
    CONSTRAINT fk_vrp_detalle FOREIGN KEY (detalle_venta_id) REFERENCES detalle_ventas(id),
    CONSTRAINT fk_vrp_user FOREIGN KEY (conciliado_por_user_id) REFERENCES usuarios(id)
);

CREATE INDEX idx_vrp_estado ON ventas_rapidas_pendientes(estado);

CREATE TABLE ventas_rapidas_imputaciones (
    id BIGSERIAL PRIMARY KEY,
    venta_rapida_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    cantidad DECIMAL(19, 4) NOT NULL CHECK (cantidad > 0),
    monto_imputado DECIMAL(19, 4) NOT NULL CHECK (monto_imputado > 0),
    costo_unitario_historico DECIMAL(19, 4) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vri_venta_rapida FOREIGN KEY (venta_rapida_id) REFERENCES ventas_rapidas_pendientes(id),
    CONSTRAINT fk_vri_producto FOREIGN KEY (producto_id) REFERENCES productos(id)
);

CREATE INDEX idx_vri_venta_rapida ON ventas_rapidas_imputaciones(venta_rapida_id);

CREATE TABLE devoluciones_venta (
    id BIGSERIAL PRIMARY KEY,
    venta_id BIGINT NOT NULL,
    turno_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    motivo_devolucion_config_id BIGINT NOT NULL,
    metodo_reintegro_config_id BIGINT NOT NULL, -- Efectivo, Transferencia o Abono CC (RN-POS-06)
    reintegro_stock BOOLEAN NOT NULL DEFAULT FALSE,
    monto_devuelto DECIMAL(19, 4) NOT NULL CHECK (monto_devuelto > 0),
    observaciones TEXT,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_dev_venta FOREIGN KEY (venta_id) REFERENCES ventas(id),
    CONSTRAINT fk_dev_turno FOREIGN KEY (turno_id) REFERENCES turnos(id),
    CONSTRAINT fk_dev_user FOREIGN KEY (user_id) REFERENCES usuarios(id),
    CONSTRAINT fk_dev_motivo FOREIGN KEY (motivo_devolucion_config_id) REFERENCES configuracion_detalle(id),
    CONSTRAINT fk_dev_metodo_reintegro FOREIGN KEY (metodo_reintegro_config_id) REFERENCES configuracion_detalle(id)
);

CREATE INDEX idx_devoluciones_venta ON devoluciones_venta(venta_id);

CREATE TABLE devoluciones_venta_detalle (
    id BIGSERIAL PRIMARY KEY,
    devolucion_id BIGINT NOT NULL,
    detalle_venta_id BIGINT NOT NULL,
    producto_id BIGINT,
    cantidad DECIMAL(19, 4) NOT NULL CHECK (cantidad > 0),
    monto_reintegro DECIMAL(19, 4) NOT NULL CHECK (monto_reintegro > 0),
    CONSTRAINT fk_dev_det_cabecera FOREIGN KEY (devolucion_id) REFERENCES devoluciones_venta(id),
    CONSTRAINT fk_dev_det_linea FOREIGN KEY (detalle_venta_id) REFERENCES detalle_ventas(id),
    CONSTRAINT fk_dev_det_producto FOREIGN KEY (producto_id) REFERENCES productos(id)
);

CREATE INDEX idx_dev_det_devolucion ON devoluciones_venta_detalle(devolucion_id);

-- ----------------------------------------------------------------------------
-- 7. LIBRO MAYOR DE CUENTA CORRIENTE / FIADOS (Módulo 01.5)
-- ----------------------------------------------------------------------------

CREATE TABLE cuenta_corriente_movimientos (
    id BIGSERIAL PRIMARY KEY,
    cliente_id BIGINT NOT NULL,
    venta_id BIGINT, -- Presente cuando tipo_movimiento = 'CARGO' por venta fiada
    caja_sesion_id BIGINT, -- Presente cuando tipo_movimiento = 'ABONO' cobrado en turno
    metodo_pago_config_id BIGINT, -- Efectivo / Transferencia al registrar un abono
    user_id BIGINT NOT NULL,
    tipo_movimiento VARCHAR(20) NOT NULL CHECK (tipo_movimiento IN ('CARGO', 'ABONO')),
    monto DECIMAL(19, 4) NOT NULL CHECK (monto > 0),
    descripcion TEXT,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cc_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id),
    CONSTRAINT fk_cc_venta FOREIGN KEY (venta_id) REFERENCES ventas(id),
    CONSTRAINT fk_cc_caja_sesion FOREIGN KEY (caja_sesion_id) REFERENCES caja_sesiones(id),
    CONSTRAINT fk_cc_metodo_pago FOREIGN KEY (metodo_pago_config_id) REFERENCES configuracion_detalle(id),
    CONSTRAINT fk_cc_user FOREIGN KEY (user_id) REFERENCES usuarios(id)
);

CREATE INDEX idx_cc_mov_cliente_fecha ON cuenta_corriente_movimientos(cliente_id, fecha DESC);
