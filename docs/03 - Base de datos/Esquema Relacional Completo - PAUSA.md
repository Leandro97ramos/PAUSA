# Esquema Relacional Completo — PAUSA

Documento maestro de base de datos relacional (**PostgreSQL 15+ / Flyway**) consolidando los módulos **01.1 a 01.9**.

## 1. Estándares Arquitectónicos
- **Identificadores**: Todas las PK y FK usan `BIGSERIAL` / `BIGINT` (`Long` en Java / Spring Boot).
- **Precisión monetaria y de stock**: `DECIMAL(19, 4)` (`BigDecimal` en Java).
- **Sin borrado físico**: Baja lógica mediante `visible = FALSE` en catálogos/maestros y contra-asientos (`devoluciones_venta`, `caja_movimientos`, `cuenta_corriente_movimientos`) en tablas financieras.
- **Concurrencia de stock en POS**: Columna `version` en `productos` (`@Version` en JPA) + descuento atómico en SQL sin bloquear ventas presenciales si `stock_actual <= 0`.
- **Rentabilidad histórica O(1)**: `detalle_ventas` y `ventas_rapidas_imputaciones` guardan `costo_unitario_historico` al momento de la venta para que el Módulo `01.6` (Reportes) sume directamente sin consultar `historico_precios`.

---

## 2. Diagrama Entidad-Relación (ER)

```mermaid
erDiagram
    companies ||--o{ usuarios : tiene
    companies ||--o{ configuracion_detalle : personaliza
    companies ||--o{ proveedores : opera_con
    companies ||--o{ clientes : atiende
    companies ||--o{ productos : gestiona
    companies ||--o{ turnos : abre
    companies ||--o{ caja_sesiones : registra
    companies ||--o{ ventas : factura

    configuracion_tipo ||--o{ configuracion_cabecera : agrupa
    configuracion_cabecera ||--o{ configuracion_detalle : contiene
    configuracion_detalle |o--o{ configuracion_detalle : padre_de

    elementos ||--o{ productos : instancia
    proveedores |o--o{ productos : provee
    productos ||--o{ productos_precios : listas_1_a_5
    productos ||--o{ historico_precios : audita_cambios
    usuarios ||--o{ historico_precios : aplica

    usuarios ||--o{ turnos : opera
    turnos ||--|| caja_sesiones : vincula_1_a_1
    caja_sesiones ||--o{ caja_movimientos : registra
    caja_sesiones ||--o{ retiros_caja_fuerte : extrae_a_sheets

    turnos ||--o{ ventas : agrupa
    usuarios ||--o{ ventas : vende
    clientes |o--o{ ventas : compra
    ventas ||--o{ detalle_ventas : contiene
    productos |o--o{ detalle_ventas : vendido_en
    ventas ||--o{ pagos_venta : cobra_con

    detalle_ventas ||--o| ventas_rapidas_pendientes : f10_en_espera
    ventas_rapidas_pendientes ||--o{ ventas_rapidas_imputaciones : concilia_1_a_N
    productos ||--o{ ventas_rapidas_imputaciones : descuenta_stock

    ventas ||--o{ devoluciones_venta : devuelve
    devoluciones_venta ||--o{ devoluciones_venta_detalle : items_devueltos
    detalle_ventas ||--o{ devoluciones_venta_detalle : referencia

    clientes ||--o{ cuenta_corriente_movimientos : ledger
    ventas |o--o{ cuenta_corriente_movimientos : cargo_fiado
    caja_sesiones |o--o{ cuenta_corriente_movimientos : abono_en_caja
```

---

## 3. Mapa de Tablas por Módulo (22 Tablas)

| Dominio / Módulo | Tablas | Rol principal |
| :--- | :--- | :--- |
| **Core & Seguridad** | `companies`, `usuarios` | Soporte multi-local, roles (`ADMIN`/`CAJERO`) y PIN rápido opcional para cambio de turno. |
| **01.7 Configuraciones** | `configuracion_tipo`, `configuracion_cabecera`, `configuracion_detalle` | Motor dinámico de 3 niveles con `JSONB` y unicidad por `(company_id, config_header_id, code)`. |
| **01.5 Contactos / Fiados** | `proveedores`, `clientes`, `cuenta_corriente_movimientos` | Directorio de proveedores/clientes, límite de crédito y libro mayor (`CARGO`/`ABONO`). |
| **01.4 Inventario** | `elementos`, `productos`, `productos_precios`, `historico_precios` | Modelo Maestro-Instancia, 5 listas de precios, `@Version` y auditoría de precios. |
| **01.3 Turnos** | `turnos` | Bloqueo operativo del POS (un único turno `ABIERTO` por usuario/local vía índice único parcial). |
| **01.2 / 01.8 / 01.9 Tesorería** | `caja_sesiones`, `caja_movimientos`, `retiros_caja_fuerte` | Sesión de caja 1:1 con turno, movimientos rápidos (motivo opcional) y cola offline hacia Google Sheets. |
| **01.1 Ventas (POS)** | `ventas`, `detalle_ventas`, `pagos_venta`, `ventas_rapidas_pendientes`, `ventas_rapidas_imputaciones`, `devoluciones_venta`, `devoluciones_venta_detalle` | Ventas multipago, conciliación `1..N` de artículos rápidos `F10` y devoluciones puntuales por ítem. |

---

## 4. Archivos SQL para Flyway
En esta misma carpeta (`03 - Base de datos`) se encuentran los dos scripts listos para copiar a `src/main/resources/db/migration/`:
1. **`V1__init_schema.sql`**: Creación completa de las 22 tablas, restricciones `CHECK`, claves foráneas e índices operativos y de BI.
2. **`V2__seed_minimo.sql`**: Sucursal inicial, usuario administrador y todos los catálogos mínimos (`CATEGORIAS`, `MARCAS`, `UNIDADES_MEDIDA`, `ALICUOTAS_IVA`, `METODOS_PAGO`, `BILLETES_RAPIDOS`, `MOTIVO_INGRESO`, `MOTIVO_EGRESO`, `MOTIVO_DEVOLUCION`, `TIPO_TURNO`, `TIPO_CLIENTE`, `ESTADO_CREDITO`, `PARAMETROS_SISTEMA`).
