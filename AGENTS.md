# AGENTS.md — Reglas de Arquitectura y Desarrollo (Proyecto PAUSA)

Este archivo define las reglas obligatorias para trabajar en el monorepo **PAUSA** (gestión de mercadería, punto de venta POS, tesorería, turnos y cuentas corrientes para kioscos y pequeños comercios).

## 1. Fuente de Verdad y Flujo de Trabajo
- Antes de implementar cualquier funcionalidad, consultá la documentación técnica en `docs/`:
  - `docs/ARCHITECTURE_MAP.md` (Propiedad de endpoints, tablas, puertos, servicios y deuda técnica actual).
  - `graphify-out/GRAPH_REPORT.md` (Si existe, para entender dependencias reales y nodos centrales antes de buscar archivos a ciegas).
  - `docs/05 - MVP/REGLAS_DE_NEGOCIO_confirmadas.md` (Única fuente de verdad de reglas `RN-*`).
  - `docs/USER_STORIES.md` (User Stories y Criterios de Aceptación).
  - `docs/01 - Modulos/*.md` (Contratos JSON, componentes y flujos por módulo).
  - `docs/03 - Base de datos/*.md` (Modelo relacional e índices).
  - `docs/04 - Assets/` (Capturas de referencia visual en Figma).
  - `docs/05 - MVP/05.2 Estrategia de Desarrollo y Reglas de Vibe Coding.md` (Orden de Sprints).
- **Alcance acotado:** Implementá únicamente la User Story o tarea solicitada en el prompt actual. No agregues funcionalidades de otros sprints ni botones/flujos fuera de alcance.
- **Orden estricto por historia:** Migración SQL (Flyway) -> Dominio y Casos de Uso -> Controller REST -> Pantalla React.
- **Contrato antes que código:** Si detectás una diferencia entre un `.md` y lo que pide el código, preguntá antes de cambiar nombres de tablas o campos JSON.

## 2. Backend (`backend/` — Java 21 + Spring Boot 3 + PostgreSQL)

### Arquitectura Hexagonal Estricta
Cada módulo del backend (`auth`, `config`, `inventory`, `shifts`, `treasury`, `contacts`, `sales`, `reports`, `shared`) debe respetar estas tres capas:
- **`domain/`**: Entidades de dominio puras, Value Objects, excepciones de negocio y puertos (`in` / `out`). **PROHIBIDO** usar anotaciones de Spring o JPA (`@Entity`, `@Service`, `@Autowired`, `@Transactional`) dentro de `domain/`.
- **`application/`**: Casos de uso (`*UseCase`) que orquestan la lógica, validan reglas de negocio y manejan la frontera transaccional (`@Transactional`).
- **`infrastructure/`**: Adaptadores de entrada (`*Controller`, DTOs de request/response) y adaptadores de salida (`*PersistenceAdapter`, entidades `@Entity`, repositorios JPA, clientes externos como Google Sheets).

### Base de Datos y Tipos de Datos
- **Llaves Primarias y Foráneas:** Unificadas en **`BIGSERIAL` / `BIGINT`** en PostgreSQL y **`Long`** en Java. **PROHIBIDO** usar `UUID` en entidades de negocio o contratos JSON.
- **Dinero y Cantidades:** Usar siempre **`DECIMAL(19,4)`** en PostgreSQL y **`BigDecimal`** en Java. Prohibido usar `double` o `float` para precios, costos, márgenes o stock.
- **Migraciones inmutables:** Todo cambio de esquema va en scripts versionados de Flyway (`src/main/resources/db/migration/V{N}__{descripcion}.sql`). **Ninguna migración Flyway ya aplicada (`V1`, `V2`, `V3`, `V4`, ...) se modifica**; todo cambio o ajuste nuevo entra obligatoriamente en una versión nueva (`V{N+1}__...`). No usar `ddl-auto: update` en producción.
- **Multi-local preparado:** Mantener `company_id` en las tablas operativas, **resuelto siempre desde el JWT** (nunca confiado ciegamente desde el frontend).
- **Cero `DELETE` físicos:** Nunca eliminar registros con `DELETE` en ventas, productos, configuraciones o movimientos de caja. Usar baja lógica (`visible = false`) o contra-asientos contables de anulación.

## 3. Reglas de Negocio Innegociables
1. **Concurrencia de Stock en el POS (sin frenar ventas presenciales):**
   - El descuento de stock al confirmar una venta o conciliación `F10` debe ejecutarse con `UPDATE` atómico en SQL (`stock_actual = stock_actual - :cantidad, version = version + 1, ultima_venta_at = CURRENT_TIMESTAMP`).
   - En ventas presenciales de mostrador, **nunca** bloquear la venta si el stock queda en `<= 0` (solo disparar alerta de auditoría).
   - Usar `@Version` en JPA para prevenir sobrescrituras en ediciones administrativas desde Inventario (`409 Conflict`).
2. **Costo Histórico `O(1)` en Reportes:**
   - Al confirmar cada línea en `detalle_ventas` (y `ventas_rapidas_imputaciones`), copiar obligatoriamente `costo_unitario_historico` desde `productos.precio_costo`. Los reportes de ganancia leen directamente ese snapshot sin cruzar con `historico_precios`.
3. **Precios con IVA incluido (`RN-INV-01`):**
   - `productos.precio_costo` ya incluye IVA. Calcular `precio_final = redondear(precio_costo * (1 + margen_utilidad / 100))`. `iva_config_id` se conserva como dato informativo.
4. **Pagos Combinados y Vuelto (`RN-POS-03`):**
   - Medios electrónicos (`TRANSFERENCIA`, `DEBITO`, `CREDITO`) y `FIADO` nunca generan vuelto ni superan el saldo pendiente.
   - Solo el tramo en efectivo puede exceder el saldo para calcular vuelto; en `pagos_venta` se guarda siempre el monto neto imputado (`SUM(pagos_venta.monto) == ventas.total`).
5. **Motor de Configuraciones de 3 Niveles:**
   - Todos los catálogos dinámicos y billetes rápidos (`BILLETES_RAPIDOS`) deben persistirse en `configuracion_tipo` -> `configuracion_cabecera` -> `configuracion_detalle` (con `attribute JSONB`).
   - El catálogo unificado de caja usa `configuracion_tipo = 'CAJA_MOVIMIENTO'` con cabeceras `'MOTIVO_INGRESO'`, `'MOTIVO_EGRESO'` y `'MOTIVO_DEVOLUCION'`.
6. **Seguridad, Turnos, Caja y Devoluciones:**
   - La sesión JWT principal autentica al **kiosco / sucursal** (`company_id`); los empleados rotan como operadores dentro de los turnos del POS sin desloguear la terminal ni pasar por `/login`, atribuyendo ventas y movimientos al empleado del turno activo (`RN-TUR-06`).
   - Ninguna venta o movimiento de caja puede ejecutarse sin un turno en estado `'ABIERTO'` (validar en backend vía `ActiveShiftPort` por `company_id`, manteniendo 1 jornada y 1 turno abierto por sucursal según `RN-TUR-07`).
   - El Relevo Rápido (`POST /api/v1/turnos/relevo`) es atómico, conserva la misma `jornada_id` incluso tras cruzar medianoche, migra `saldo_final_real` → `saldo_inicial` con trazabilidad y valida PIN rápido solo si el empleado lo tiene configurado (`RN-TUR-04`, `RN-TUR-08`); las advertencias de pendientes al cerrar/relevar son informativas y no bloqueantes (`RN-TUR-05`).
   - Los egresos mayores al efectivo teórico muestran advertencia con botón **"Confirmar igual"** (`RN-CAJ-02`).
   - Las anulaciones/devoluciones de ventas no requieren clave de supervisor, exigen motivo obligatorio, medio de reintegro (`EFECTIVO`, `TRANSFERENCIA` o `ABONO`, independiente del pago original) y selector explícito de *"Reintegrar al stock"* (`RN-POS-06`).
7. **Integración Caja Fuerte (Google Sheets):**
   - Toda extracción o rendición se guarda localmente primero con `sync_status = 'PENDIENTE_SYNC'` y se sincroniza vía OAuth2 con la cuenta personal del comprador usando `retiro_id` como clave de idempotencia.

## 4. Frontend (`frontend/` — React + Vite + TypeScript)
- **Navegación Dual:**
  - **Panel Lateral Izquierdo:** Navegación fija de módulos con los atajos (`Alt+V` Ventas, `Alt+S` Inventario, `Alt+C` Tesorería, `Alt+T` Turnos, `Alt+F` Contactos, `Alt+R` Reportes, `Alt+G` Configuración).
  - **Panel Lateral Derecho:** Operativa dinámica del día (ganado en el turno, saldo en efectivo, transferencias y accesos a Historial de Ventas, Artículos Rápidos, Realizar Movimiento `Alt+M`, Control de Cajas y Gestión de Turno). No incluir "Estadísticas" en este panel.
- **Sin catálogos hardcodeados:** Todo selector de marca, categoría, unidad, medio de pago o billete rápido debe consumir `useSettings.ts` y `DynamicSelect.tsx`.
- **Operación por teclado en POS:** Mantener el foco en el input de escáner EAN al cerrar modales (como `Alt+M` o cobro), usar Radio Buttons + botón `Combinar Pagos` para métodos de pago, y conservar el botón `Agregar Promoción` reservado para Fase 2.
- **Protección de vistas:** Respetar permisos granulares por rol/acción (ej. ocultar Reportes BI o columnas configurables como `p. Costo` según configuración/permisos).

## 5. Arquitectura End-to-End, Graphify y Prevención de Duplicados
1. **Lectura obligatoria antes de diseñar o crear código:**
   - Leé `docs/ARCHITECTURE_MAP.md` antes de crear cualquier `Controller`, puerto (`port/in`, `port/out`), servicio de aplicación o cliente HTTP `*Service.ts` en frontend.
   - Si existe `graphify-out/GRAPH_REPORT.md`, consultalo para entender dependencias reales y nodos centrales antes de hacer búsquedas masivas.
2. **Un solo dueño por recurso y tabla:**
   - Cada `basePath` REST (`/api/v1/<recurso>`) y cada tabla de escritura de PostgreSQL pertenece a un único módulo listado en `docs/ARCHITECTURE_MAP.md`.
   - Prohibido crear controladores o servicios duplicados dentro de `shared/` o en carpetas paralelas con nombres similares (ej. `item/` o `itemProduct/` cuando ya existe `inventory/`).
   - Un único archivo `*Service.ts` por feature en `frontend/src/features/<feature>/services/`.
3. **Literalidad de contratos HTTP:**
   - Toda ruta HTTP consumida desde el frontend debe copiarse literalmente del `@RequestMapping` / `@GetMapping` / `@PostMapping` / `@PutMapping` / `@PatchMapping` del `Controller` Java correspondiente (nunca traducir nombres entre inglés y español ni adivinar paths).
4. **Creación de nuevos módulos (permitida con criterio):**
   - Se puede crear un módulo nuevo cuando realmente represente un dominio propio que **no comparta** escritura de tablas ni `basePath` con un módulo existente.
   - Antes de crearlo, indicá brevemente en el plan qué módulo existente evaluaste y por qué no corresponde ampliarlo.
5. **Definition of Done (cierre obligatorio de cada cambio o sprint):**
   - Actualizar `docs/ARCHITECTURE_MAP.md` agregando endpoints nuevos, puertos expuestos, dependencias cruzadas y eliminando stubs o deuda técnica ya resuelta.
   - Si se modificó la estructura de módulos o dependencias y `graphify` está disponible en el entorno, refrescar el grafo (`graphify update .`).

## 6. Calidad, Git y Verificación
- Antes de dar por terminada una tarea, verificá que el backend compile (`./mvnw test` / `.\mvnw.cmd test`) y el frontend pase type-check (`npm run build` / `tsc --noEmit`).
- Escribí tests unitarios para lógica crítica: cálculo de las 5 listas de precios con redondeo, descuento atómico de stock, pagos combinados y vuelto, conciliación `F10`, devoluciones y contra-asientos de caja.
- Formato sugerido de commits por historia: `feat(<modulo>): US-XXX-XX <resumen breve>`.
