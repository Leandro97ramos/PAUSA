# Reglas de Negocio — PAUSA (Versión Confirmada)

Catálogo oficial de reglas de negocio para guiar el desarrollo y las pruebas unitarias en **Spring Boot (Hexagonal)** y **React**.
Cada regla tiene un código único (`RN-XXX-NN`) pensado para referenciarse directamente en prompts de Antigravity y en tests unitarios (`@Test void shouldEnforce_RN_POS_01()`).

---

## 1. Reglas Generales y Auditoría (`RN-GEN`)
- **`RN-GEN-01` — Identificadores y Precisión Financiera**: Todas las entidades utilizan `Long` (`BIGSERIAL`/`BIGINT`) como PK/FK. Todos los importes monetarios y cantidades de stock se calculan con `BigDecimal` (`DECIMAL(19,4)`), prohibiendo `float`/`double`.
- **`RN-GEN-02` — Prohibición de Borrado Físico**: Ningún registro maestro o transaccional se elimina físicamente (`DELETE`). Los maestros se desactivan con `visible = FALSE`; las operaciones financieras (ventas, caja, fiados) se corrigen únicamente mediante contra-asientos auditados (`devoluciones_venta`, `caja_movimientos`, `cuenta_corriente_movimientos`).
- **`RN-GEN-03` — Aislamiento Multi-Sucursal**: Toda consulta y operación comercial filtra obligatoriamente por `company_id` resuelto desde el usuario autenticado (JWT), nunca confiado ciegamente desde el frontend.

---

## 2. Configuraciones y Parámetros (`RN-CFG` — Módulo 01.7)
- **`RN-CFG-01` — Unicidad de Códigos**: No pueden existir dos `configuracion_detalle` activos con el mismo `code` dentro de la misma `configuracion_cabecera` y `company_id` (ni duplicados globales donde `company_id IS NULL`).
- **`RN-CFG-02` — Protección de Parámetros de Sistema**: Los registros con `system_parameter = TRUE` (ej. `SAFE_BOX_SPREADSHEET_ID`, `POS_SHOW_COST_COLUMN`) solo pueden ser editados por usuarios con rol `ADMIN` y no pueden desactivarse (`visible = FALSE`).
- **`RN-CFG-03` — Validación de Dominio en Catálogos**: Cuando un módulo recibe un `*_config_id` (ej. `metodo_pago_config_id`, `tipo_turno_config_id`), el backend debe verificar que exista, esté `visible = TRUE` y pertenezca a la cabecera esperada.

---

## 3. Inventario y Precios (`RN-INV` — Módulo 01.4)
- **`RN-INV-01` — Cálculo de Listas de Precios (IVA incluido en costo)**:
  - `productos.precio_costo` se carga **con IVA incluido**.
  - Cada producto soporta hasta 5 listas (`nro_lista` 1 a 5) calculadas con la fórmula:
    `precio_final = redondear(precio_costo * (1 + margen_utilidad / 100))`
  - El redondeo es opcional y configurable (arriba/abajo a la decena o centena).
  - `iva_config_id` se conserva como dato informativo/impositivo sin volver a sumarse sobre `precio_costo`.
- **`RN-INV-02` — Relación Maestro-Instancia**: `elementos.codigo_barras` es único globalmente. En `productos`, un mismo `elemento_id` no puede repetirse dentro de la misma `company_id`.
- **`RN-INV-03` — Historial Obligatorio de Precios**: Toda modificación manual, masiva (%) o por importación Excel que altere `precio_costo` o `precio_final` de la Lista 1 debe insertar una fila en `historico_precios` con valores anterior/nuevo, `user_id` y `motivo`, y actualizar `productos.precio_actualizado_at`.
- **`RN-INV-04` — Concurrencia Optimista en Edición**: Al guardar cambios desde `ProductDrawer`, JPA valida `productos.version`. Si otro usuario modificó el producto en paralelo, se rechaza con `409 Conflict` para evitar pisar precios o stock.
- **`RN-INV-05` — Semáforo de Stock**: Si `stock_actual <= stock_minimo`, el producto entra en alerta de stock crítico para los reportes y avisos del panel.

---

## 4. Turnos (`RN-TUR` — Módulo 01.3)
- **`RN-TUR-01` — Turno Obligatorio para Operar**: El POS (`01.1`) y los movimientos de caja (`01.2`/`01.8`) rechazan (`403 Forbidden` / error de dominio) cualquier operación si no existe un turno en estado `ABIERTO`.
- **`RN-TUR-02` — Un Solo Turno Abierto por Usuario/Local**: Un usuario no puede abrir un segundo turno mientras tenga uno en estado `ABIERTO` en la misma `company_id` (respaldado por índice único parcial en PostgreSQL).
- **`RN-TUR-03` — Vínculo 1:1 con Sesión de Caja**: Abrir un turno crea atómicamente (`@Transactional`) su `caja_sesiones` asociada con `saldo_inicial = fondo_caja_inicial`. Cerrar el turno cierra su `caja_sesiones`.
- **`RN-TUR-04` — Cambio Rápido de Turno**: El cambio de operador desde el modal no exige deslogueo completo y el PIN/contraseña es **opcional** (configurable) para agilizar el mostrador.
- **`RN-TUR-05` — Cierre No Restrictivo**: Si al intentar cerrar turno hay ventas en curso o `ventas_rapidas_pendientes` en estado `EN_ESPERA`, el sistema muestra una **advertencia informativa**, pero **no bloquea** el cierre para permitir que el próximo turno continúe operando.
- **`RN-TUR-06` — Separación Kiosco (`usuarios`) vs. Empleado (`empleados`)**: La sesión JWT principal pertenece al **kiosco / sucursal** (`usuarios` + `company_id`). Los **empleados** viven en la tabla dedicada **`empleados`** (`nombre`, `rol_operativo` `CAJERO`/`ENCARGADO`/`ADMIN`, `pin_rapido_hash` opcional, `visible`) completamente separada de `usuarios`. Los empleados rotan como operadores dentro de los turnos (`turnos.empleado_id`, `jornadas_comerciales.abierta_por_empleado_id` / `cerrada_por_empleado_id`) sin cerrar sesión ni redirigir a `/login`, mientras `user_id` conserva la cuenta autenticada del kiosco, manteniendo el sistema desacoplado para convivir a futuro con ventas online.
- **`RN-TUR-07` — Jornada Comercial (Iniciar / Terminar Día)**: La jornada comercial agrupa uno o más turnos consecutivos de forma independiente al cambio de fecha a las 00:00 hs. Solo puede existir **1 jornada `ABIERTA`** y **1 turno `ABIERTO`** por `company_id` (respaldado por índices únicos parciales en PostgreSQL). Al terminar el día se cierra el último turno abierto (si lo hay) y se emite el Resumen Z Consolidado.
- **`RN-TUR-08` — Relevo Rápido Atómico con Migración de Caja**: El relevo ejecuta en una sola transacción el cierre del turno/caja saliente y la apertura del turno entrante dentro de la **misma `jornada_id`**, guardando `turno_anterior_id` y `saldo_heredado`. Migra `saldo_final_real` → `saldo_inicial` por defecto (o permite ajuste explícito dejando trazabilidad), valida `pin_rapido_hash` solo si el empleado entrante tiene PIN configurado y devuelve alertas no bloqueantes (`RN-TUR-05`).

---

## 5. Ventas / POS, Artículos Rápidos y Devoluciones (`RN-POS` — Módulo 01.1)
- **`RN-POS-01` — Descuento Atómico sin Bloqueo en Mostrador**: Al confirmar una venta presencial, el stock se descuenta con `UPDATE` atómico (`stock_actual = stock_actual - :cantidad`, `version = version + 1`, `ultima_venta_at = NOW()`). Si `stock_actual` queda en `<= 0`, **la venta nunca se bloquea**; se emite una alerta de auditoría. *(En futuros canales online sí se exigirá `stock_actual >= cantidad`).*
- **`RN-POS-02` — Snapshot O(1) de Costo Histórico**: Cada línea de `detalle_ventas` (y de `ventas_rapidas_imputaciones`) copia `productos.precio_costo` en `costo_unitario_historico` al momento exacto de la operación. Ese valor es inmutable y es la única fuente para calcular ganancia bruta en Reportes (`01.6`).
- **`RN-POS-03` — Consistencia de Pagos Combinados y Cálculo de Vuelto**:
  - Los pagos electrónicos (`TRANSFERENCIA`, `DEBITO`, `CREDITO`) y `FIADO` **nunca generan vuelto** y no pueden exceder el saldo pendiente de la venta.
  - Solo el tramo en **Efectivo** puede superar el saldo pendiente para calcular vuelto (ej. venta `$5.000`, transferencia `$4.000` → saldo `$1.000`; entrega `$2.000` en efectivo → vuelto = `$1.000`).
  - En `pagos_venta` se guarda siempre el **monto neto imputado** (`$4.000` Transferencia + `$1.000` Efectivo), garantizando `SUM(pagos_venta.monto) == ventas.total`.
- **`RN-POS-04` — Venta Fiada Exige Cliente y Crédito**: Si alguno de los pagos corresponde a `METODOS_PAGO = 'FIADO'`, `cliente_id` es obligatorio, su estado de crédito debe ser `ACTIVO` y `(saldo_actual + monto_fiado) <= limite_credito`.
- **`RN-POS-05` — Ciclo de Vida Artículo Rápido (`F10`)**:
  - Todo ítem con `es_rapido = TRUE` (`producto_id IS NULL`) crea un registro en `ventas_rapidas_pendientes` con estado `EN_ESPERA` y `saldo_pendiente = subtotal`.
  - Desde la Bandeja de Conciliación se puede: (a) marcar como `VENTA_SUELTA` (`saldo_pendiente = 0`, sin impacto en stock), o (b) imputar contra `1..N` productos reales en `ventas_rapidas_imputaciones`, descontando su stock de forma atómica hasta llevar `saldo_pendiente` a `0` (`CONCILIADA`).
- **`RN-POS-06` — Devoluciones Puntuales por Ítem y Medio de Reintegro Flexible**:
  - No requiere PIN de supervisor.
  - Exige seleccionar `motivo_devolucion_config_id`, `reintegro_stock` (`true`/`false`) y el **medio de reintegro** (`metodo_reintegro_config_id`: `EFECTIVO`, `TRANSFERENCIA` o `ABONO` en cuenta corriente), independientemente de cómo haya pagado originalmente el cliente.
  - Solo suma stock si `reintegro_stock = TRUE`.
  - Solo resta del efectivo teórico de la caja si el medio de reintegro elegido es `EFECTIVO`.
  - Actualiza `ventas.estado` a `DEVUELTA_PARCIAL` o `ANULADA` (si se devuelve el 100%).

---

## 6. Tesorería, Movimientos Rápidos y Caja Fuerte (`RN-CAJ` — Módulos 01.2, 01.8, 01.9)
- **`RN-CAJ-01` — Fórmula de Efectivo Teórico**:
  `saldo_final_teorico = saldo_inicial + SUM(ventas_efectivo) + SUM(abonos_fiados_efectivo) + SUM(caja_movimientos WHERE es_ingreso = TRUE) - SUM(caja_movimientos WHERE es_ingreso = FALSE) - SUM(retiros_caja_fuerte) - SUM(devoluciones_en_efectivo)`.
- **`RN-CAJ-02` — Egresos Mayores al Efectivo Teórico (Advertencia No Bloqueante)**: Si un egreso (`caja_movimientos` o `retiros_caja_fuerte`) supera el efectivo teórico actual del cajón, el sistema muestra una **advertencia clara con botón de "Confirmar igual"**, permitiendo completar la operación sin trabar el mostrador.
- **`RN-CAJ-03` — Agilidad en Movimiento Rápido (`Alt+M`)**: `tipo_movimiento_config_id` es opcional; solo son obligatorios `es_ingreso`, `monto > 0`, `descripcion` y `destino`.
- **`RN-CAJ-04` — Arqueo de Cierre Flexible**: No se aplica arqueo ciego en MVP 1. El cajero puede cargar `saldo_final_real` como monto directo o usando la calculadora de billetes (`detalle_billetes` JSONB). Si `diferencia != 0`, la sesión queda en estado `DESCUADRADA`; si es `0`, queda `CERRADA`.
- **`RN-CAJ-05` — Idempotencia de Caja Fuerte (Google Sheets)**: Cada retiro se guarda localmente como `PENDIENTE_SYNC` y descuenta inmediatamente del efectivo teórico. El sincronizador envía `retiro_id` a Google Sheets evitando filas duplicadas ante reintentos por cortes de internet.

---

## 7. Contactos y Cuenta Corriente / Fiados (`RN-FIA` — Módulo 01.5)
- **`RN-FIA-01` — Libro Mayor como Fuente de Verdad**: Todo cambio en la deuda de un cliente debe generar un movimiento (`CARGO` suma deuda, `ABONO` resta deuda) en `cuenta_corriente_movimientos`. `clientes.saldo_actual` se actualiza en la misma transacción `@Transactional`.
- **`RN-FIA-02` — Cobro de Deuda Impacta en Caja**: Todo `ABONO` registrado sobre una cuenta corriente debe asociarse al `caja_sesion_id` abierto y reflejarse en la tesorería del turno según el `metodo_pago_config_id` usado.

---

## 8. Reportes y BI (`RN-REP` — Módulo 01.6)
- **`RN-REP-01` — Ganancia Bruta Real**: Se calcula exclusivamente con `SUM(detalle_ventas.subtotal - (detalle_ventas.cantidad * detalle_ventas.costo_unitario_historico))` sobre ventas no anuladas (restando ítems devueltos), garantizando que los aumentos posteriores de costos no distorsionen el pasado.
- **`RN-REP-02` — Restricción de Acceso**: Las pantallas y endpoints de reportes de rentabilidad y valorización de stock están restringidos al rol `ADMIN`.
