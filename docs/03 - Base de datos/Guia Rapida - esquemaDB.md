# Guía Rápida — `esquemaDB.drawio` (PAUSA)

Referencia rápida para leer el diagrama relacional de las **22 tablas** de PAUSA.

---

## 1. Código de Colores por Módulo

| Color en el diagrama | Hex | Módulo(s) | Dominio |
| :--- | :--- | :--- | :--- |
| **Gris oscuro** | `#1E293B` | Core | Sucursales y usuarios del sistema |
| **Violeta** | `#6D28D9` | `01.7` | Motor de configuraciones, catálogos dinámicos y parámetros |
| **Verde** | `#047857` | `01.4` | Catálogo maestro, stock por local, listas de precios e historial |
| **Ámbar / Naranja** | `#B45309` | `01.5` | Proveedores, clientes y libro mayor de cuentas corrientes (Fiados) |
| **Azul** | `#1D4ED8` | `01.2`, `01.3`, `01.8`, `01.9` | Turnos, sesiones de caja, movimientos rápidos y retiros a Caja Fuerte |
| **Rojo / Bordó** | `#BE123C` | `01.1` | Ventas del POS, pagos combinados, artículos rápidos `F10` y devoluciones |

---

## 2. Función de cada Tabla

### Gris oscuro — Core y Seguridad
- **`companies`**: Representa cada kiosco o sucursal. Aísla datos operativos (`productos`, `turnos`, `ventas`, `clientes`) para escalar a múltiples locales.
- **`usuarios`**: Cajeros y administradores (`ADMIN` / `CAJERO`) con credenciales de acceso y `pin_rapido_hash` opcional para cambios rápidos de turno.

### Violeta — Configuraciones (`01.7`)
- **`configuracion_tipo`**: Nivel 1 del motor de catálogos. Agrupa grandes universos (`PRODUCTO`, `TESORERIA`, `CAJA_MOVIMIENTO`, `TURNOS`, `CONTACTOS`, `SISTEMA`).
- **`configuracion_cabecera`**: Nivel 2. Define cada catálogo concreto dentro de un tipo (`CATEGORIAS`, `MARCAS`, `METODOS_PAGO`, `TIPO_TURNO`, etc.).
- **`configuracion_detalle`**: Nivel 3. Almacena los valores reales que consumen los desplegables y parámetros del sistema (con `attribute JSONB` para IVA, comisiones, billetes rápidos o ID de Google Sheets).

### Verde — Inventario y Precios (`01.4`)
- **`elementos`**: Banco global del producto físico (código de barras EAN, nombre, marca, categoría, unidad de medida e imagen), independiente del local.
- **`productos`**: Instancia comercial de un elemento en una sucursal específica. Guarda costo, stock actual/mínimo/ideal, ubicación, `version` (`@Version` para concurrencia) y fechas de auditoría (`precio_actualizado_at`, `ultima_venta_at`).
- **`productos_precios`**: Guarda hasta 5 listas de precios por producto (`nro_lista` 1 a 5), con su margen de utilidad y precio final calculado.
- **`historico_precios`**: Registro de auditoría cada vez que cambia el costo o el precio de lista 1 de un producto, indicando quién y por qué lo modificó.

### Ámbar / Naranja — Contactos y Fiados (`01.5`)
- **`proveedores`**: Directorio de proveedores habituales del local para vincular productos y facilitar reposición/pagos.
- **`clientes`**: Cartera de clientes con teléfono (para recordatorios por WhatsApp), límite de crédito y `saldo_actual` en caché.
- **`cuenta_corriente_movimientos`**: Libro mayor (ledger) de fiados. Registra cada `CARGO` (venta a crédito) y `ABONO` (pago ingresado en caja) para mantener el saldo auditable.

### Azul — Turnos, Tesorería y Caja Fuerte (`01.2`, `01.3`, `01.8`, `01.9`)
- **`turnos`**: Controla los bloques de trabajo del personal (`ABIERTO` / `CERRADO`). Habilita el POS y evita que un usuario tenga dos turnos abiertos a la vez en el mismo local.
- **`caja_sesiones`**: Sesión financiera vinculada **1 a 1** con un turno. Registra saldo inicial, efectivo teórico vs. real al cierre, diferencia y desglose opcional de billetes (`JSONB`).
- **`caja_movimientos`**: Entradas y salidas de efectivo que no son ventas directas (gastos, pagos a proveedores, ingreso de cambio vía `Alt+M`), con motivo opcional para agilizar el mostrador.
- **`retiros_caja_fuerte`**: Extracciones de efectivo del cajón hacia la caja fuerte/dueño con cola de sincronización local (`PENDIENTE_SYNC`, `SINCRONIZADO`, `ERROR`) hacia Google Sheets.

### Rojo / Bordó — Ventas / POS (`01.1`)
- **`ventas`**: Cabecera de cada operación cobrada en el POS (`CONFIRMADA`, `ANULADA`, `DEVUELTA_PARCIAL`), asociada al turno, cajero y cliente opcional.
- **`detalle_ventas`**: Líneas vendidas en cada operación. Guarda cantidad, lista aplicada, precio cobrado y `costo_unitario_historico` (snapshot inmutable para calcular ganancias O(1) en Reportes `01.6`).
- **`pagos_venta`**: Desglose de cobro de cada venta para soportar pagos simples o combinados (ej. parte Efectivo, parte Transferencia o Fiado).
- **`ventas_rapidas_pendientes`**: Controla el ciclo de vida de los artículos rápidos `F10` (`EN_ESPERA`, `VENTA_SUELTA`, `CONCILIADA`) y su saldo pendiente de imputar.
- **`ventas_rapidas_imputaciones`**: Registra el desglose `1..N` cuando una venta rápida `F10` se concilia contra productos reales del inventario para descontar stock y calcular ganancia.
- **`devoluciones_venta`**: Cabecera de auditoría de devoluciones o anulaciones, con motivo obligatorio y flag `reintegro_stock`.
- **`devoluciones_venta_detalle`**: Detalle puntual por ítem devuelto dentro de una venta (soporta devoluciones parciales desde el historial).

---

## 3. Cómo leer las etiquetas y flechas del diagrama
- **`PK`** (rojo): Llave primaria (`BIGSERIAL`).
- **`FK`** (azul): Llave foránea (`BIGINT`) con el nombre de la tabla destino a la derecha (`-> tabla`).
- **`UQ`** (violeta): Campo con restricción de unicidad (`UNIQUE`).
- **Flechas Crow's Foot**:
  - `1:1` — Relación exacta uno a uno (ej. `turnos` ↔ `caja_sesiones`).
  - `1:N` — Un registro padre tiene muchos hijos (ej. `ventas` → `detalle_ventas`).
  - `0..1:N` — El padre es opcional/nullable (ej. `clientes` → `ventas` o `productos` → `detalle_ventas` por `F10`).
  - `1:5` — Hasta 5 listas de precios por producto (`productos` → `productos_precios`).
- **Nota visual**: Para evitar telarañas de líneas, las llaves foráneas repetitivas hacia `companies`, `usuarios` y `configuracion_detalle` están indicadas directamente en cada fila con `-> tabla`.
