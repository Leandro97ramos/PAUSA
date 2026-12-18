## 1. Diagrama de Relaciones

Para este motor de configuraciones, la jerarquía es estrictamente descendente. El nivel de "Detalle" es el que finalmente se consume en el negocio (por ejemplo, en el Módulo de Inventario).


## 2. Definición de Tablas (DDL)

### 2.1. Tabla: `configuracion_tipo`

Es el nivel más alto. Define el "universo" al que pertenece la configuración.

- **Ejemplos:** `SISTEMA`, `PRODUCTO`, `TESORERIA`.

```
CREATE TABLE configuracion_tipo (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    catalogue BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### 2.2. Tabla: `configuracion_cabecera`

Agrupa conceptos dentro de un tipo. Permite organizar los catálogos.

- **Ejemplos:** `MARCAS`, `CATEGORIAS`, `METODOS_PAGO`.
```
CREATE TABLE configuracion_cabecera (
    id BIGSERIAL PRIMARY KEY,
    config_type_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(50) UNIQUE NOT NULL, -- Ej: 'CAT_PROD'
    visible BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_config_type FOREIGN KEY (config_type_id) REFERENCES configuracion_tipo(id)
);
```

### 2.3. Tabla: `configuracion_detalle`

Es el dato atómico que utiliza el software. Aquí es donde se delega la responsabilidad de los campos del inventario.

```
CREATE TABLE configuracion_detalle (
    id BIGSERIAL PRIMARY KEY,
    config_header_id BIGINT NOT NULL,
    company_id BIGINT, -- Para escalabilidad multi-local
    name VARCHAR(255) NOT NULL,
    code VARCHAR(50) NOT NULL, -- Ej: 'BEBIDAS'
    description TEXT,
    parent BIGINT, -- Para estructuras jerárquicas (Subcategorías)
    system_parameter BOOLEAN DEFAULT FALSE,
    attribute JSONB, -- Almacena parámetros extra (ej: % de IVA o colores)
    visible BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_config_header FOREIGN KEY (config_header_id) REFERENCES configuracion_cabecera(id),
    CONSTRAINT fk_parent_detail FOREIGN KEY (parent) REFERENCES configuracion_detalle(id)
);
```


## 3. Estrategia de Indexación

Para que el POS y el Inventario no tengan demoras al cargar los Selects, es vital aplicar estos índices:

1. **Index por Código:** Las búsquedas en el backend (Spring Boot) se harán mayormente por el campo `code` de la cabecera.
    
    - `CREATE INDEX idx_header_code ON configuracion_cabecera(code);`
        
2. **Index por Relación:** Para agilizar el filtrado de detalles por cabecera.
    
    - `CREATE INDEX idx_detail_header ON configuracion_detalle(config_header_id);`



## 4. Ejemplo de Datos (Semilla)

Para testear tu **Sprint 1 (Inventario)**, podrías insertar estos datos:

1. **Tipo:** `PRODUCTO`
    
2. **Cabecera:** `CATEGORIAS` (vinculada a PRODUCTO)
    
3. **Detalle:** `GOLOSINAS`, `BEBIDAS`, `CIGARRILLOS`.
    

En el campo `attribute` del detalle `BEBIDAS`, podrías guardar:

```
{
  "iva_default": 21,
  "utilidad_sugerida": 45.0
}
```

