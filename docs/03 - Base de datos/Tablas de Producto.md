## 1. Relación Maestro-Instancia y Estándar de Llaves Primarias

La arquitectura de **Pausa** (Spring Boot Hexagonal + PostgreSQL) unifica todos los identificadores primarios y foráneos en **`BIGINT` (`BIGSERIAL` en DB / `Long` en Java)** y separa la identidad física del producto de su realidad comercial en el punto de venta:

- **Elemento:** Es el "Banco Global de Productos". Contiene datos que no cambian (Código EAN, Nombre, Marca, Categoría, Unidad de Medida, Imagen).
- **Producto:** Es la instancia local. Vincula un `elemento` con una `compañía` para definir el costo, el stock, la ubicación física, el control de concurrencia (`version`) y las fechas de auditoría (`precio_actualizado_at`, `ultima_venta_at`) en ese local específico.

## 2. Definición de Tablas (DDL)

### 2.1. Tabla: `elementos`

Almacena la información técnica y multimedia global del artículo.

```sql
CREATE TABLE elementos (
  id BIGSERIAL PRIMARY KEY,
  codigo_barras VARCHAR(50) UNIQUE NOT NULL, -- EAN-13 o interno
  nombre VARCHAR(255) NOT NULL, -- Ej: '7UP 1.5L'
  descripcion TEXT,
  
  -- Relaciones con Módulo 01.7 (Configuraciones)
  marca_id BIGINT NOT NULL,
  categoria_id BIGINT NOT NULL,
  unidad_medida_id BIGINT NOT NULL, -- Unidades, KG, etc.
  
  imagen_url VARCHAR(255),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_elem_marca FOREIGN KEY (marca_id) REFERENCES configuracion_detalle(id),
  CONSTRAINT fk_elem_cat FOREIGN KEY (categoria_id) REFERENCES configuracion_detalle(id),
  CONSTRAINT fk_elem_unit FOREIGN KEY (unidad_medida_id) REFERENCES configuracion_detalle(id)
);
```

### 2.2. Tabla: `productos`

Representa la existencia, concurrencia y logística del producto en un kiosco determinado.

```sql
CREATE TABLE productos (
  id BIGSERIAL PRIMARY KEY,
  elemento_id BIGINT NOT NULL,
  company_id BIGINT NOT NULL, -- Identificador del Kiosco/Local
  proveedor_id BIGINT,        -- Proveedor habitual opcional
  
  precio_costo DECIMAL(19, 4) NOT NULL DEFAULT 0,
  stock_actual DECIMAL(19, 4) NOT NULL DEFAULT 0,
  stock_minimo DECIMAL(19, 4) NOT NULL DEFAULT 0,
  stock_ideal DECIMAL(19, 4) NOT NULL DEFAULT 0,
  
  ubicacion VARCHAR(100), -- Ej: 'Heladera 1'
  visible BOOLEAN DEFAULT TRUE,
  
  -- Concurrencia y Auditoría Operativa
  version BIGINT NOT NULL DEFAULT 0, -- Control de concurrencia (@Version en JPA)
  precio_actualizado_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, -- Para calcular días desde último cambio de precio
  ultima_venta_at TIMESTAMP NULL, -- Para auditar rotación sin subconsultas en ventas
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  
  CONSTRAINT fk_prod_elem FOREIGN KEY (elemento_id) REFERENCES elementos(id),
  CONSTRAINT unique_prod_company UNIQUE (elemento_id, company_id) -- Evita duplicados en un mismo local
);
```

### 2.3. Tabla: `productos_precios`

Gestiona las **5 listas de precios** requeridas para la flexibilidad comercial.

```sql
CREATE TABLE productos_precios (
  id BIGSERIAL PRIMARY KEY,
  producto_id BIGINT NOT NULL,
  nro_lista INT NOT NULL, -- Del 1 al 5
  
  margen_utilidad DECIMAL(12, 4) NOT NULL, -- % sobre el costo
  precio_final DECIMAL(19, 4) NOT NULL,    -- Resultado calculado (con redondeo opcional a decena/centena)
  
  CONSTRAINT fk_precio_prod FOREIGN KEY (producto_id) REFERENCES productos(id),
  CONSTRAINT unique_lista_prod UNIQUE (producto_id, nro_lista)
);
```

### 2.4. Tabla: `historico_precios` y Estrategia `O(1)` para Reportes

Para evitar que el Módulo 01.6 (Reportes y Estadísticas) ejecute subconsultas temporales costosas al calcular la ganancia histórica de miles de ventas:
1. **Snapshot en `detalle_ventas`**: Cada fila de `detalle_ventas` almacena directamente `costo_unitario_historico DECIMAL(19,4)` copiado de `productos.precio_costo` en el momento exacto de la venta.
2. **Tabla `historico_precios`**: Se escribe únicamente cuando se modifica el costo o precio de un producto y se consulta solo al visualizar la evolución histórica de un artículo puntual.

```sql
CREATE TABLE historico_precios (
  id BIGSERIAL PRIMARY KEY,
  producto_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL, -- Usuario que aplicó el cambio
  precio_costo_anterior DECIMAL(19, 4) NOT NULL,
  precio_costo_nuevo DECIMAL(19, 4) NOT NULL,
  precio_lista1_anterior DECIMAL(19, 4),
  precio_lista1_nuevo DECIMAL(19, 4),
  motivo VARCHAR(100), -- Ej: 'AUMENTO_MASIVO_PORCENTAJE', 'EDICION_MANUAL', 'IMPORTACION_EXCEL'
  fecha_cambio TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  
  CONSTRAINT fk_hist_prod FOREIGN KEY (producto_id) REFERENCES productos(id)
);

CREATE INDEX idx_hist_prod_fecha ON historico_precios(producto_id, fecha_cambio DESC);
```
