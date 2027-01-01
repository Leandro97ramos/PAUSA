# Mapa de Arquitectura End-to-End — PAUSA

> Fuente de verdad declarada sobre la propiedad de endpoints, tablas, puertos y servicios del monorepo `pausa-kiosco/`.
> Leer obligatoriamente antes de crear nuevos controladores, servicios, puertos o clientes HTTP.
> Complementar con `graphify-out/GRAPH_REPORT.md` (si está generado) para inspeccionar dependencias reales del código.
> Actualizar este archivo al cerrar cada sprint o al sumar un módulo nuevo.

---

## 1. Propiedad por Recurso (Un solo dueño por endpoint y tabla)

| Módulo | Dominio / Responsabilidad | Backend (Controller + Base Path) | Tablas DB (Escritura) | Frontend (Feature + Service) | Puertos expuestos | Estado |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `auth` | Login, JWT (kiosco/sucursal), operadores y ABM de empleados en tabla dedicada `empleados` | `auth/AuthController.java` (`/api/v1/auth`), `auth/EmployeeController.java` (`/api/v1/empleados`) | `empleados` (ABM con baja lógica), lectura de `usuarios`, `companies` | `shared/services/authService.ts`, `settings/components/EmployeesManager.tsx` | `CurrentUserPort`, `EmployeeRepositoryPort`, `ManageEmployeesUseCase` | ✅ Conectado |
| `shared` | Healthcheck y utilidades transversales (`SecurityConfig`, `JwtService`, `GlobalExceptionHandler`) | `shared/HealthController.java` (`/api/v1/health`) | — | `shared/hooks/useHealthCheck.ts` | — | ✅ Conectado |
| `config` | Motor dinámico de 3 niveles (`01.7`) y parámetros de sistema | `config/ConfigController.java` (`/api/v1/configuraciones`) | `configuracion_tipo`, `configuracion_cabecera`, `configuracion_detalle` | `settings/services/configService.ts` | `ConfigValidationPort`, `ConfigLookupPort` | ✅ Conectado |
| `inventory` | Catálogo maestro, stock por local, ingreso rápido de mercadería, pedido sugerido a proveedores, 5 listas de precios e historial (`01.4`) | `inventory/ProductController.java` (`/api/v1/products`) | `elementos`, `productos`, `productos_precios`, `historico_precios` | `inventory/services/inventoryService.ts`, `StockRestockModal.tsx`, `SupplierOrderModal.tsx` | `PosInventoryPort`, `RestockProductsUseCase` | ✅ Conectado |
| `shifts` | Jornadas comerciales (`Iniciar`/`Terminar Día`), relevo rápido atómico, apertura/cierre/arqueo y ciclo de vida de turnos (`01.3`) | `shifts/ShiftController.java` (`/api/v1/turnos`), `shifts/BusinessDayController.java` (`/api/v1/jornadas`) | `jornadas_comerciales`, `turnos` (+ columnas `jornada_id`, `turno_anterior_id`, `saldo_heredado`) | `shifts/services/shiftsService.ts`, `StartDayModal.tsx`, `HandoverModal.tsx`, `EndDayModal.tsx`, `JornadaSummaryCard.tsx`, `suggestShiftType.ts` | `ActiveShiftPort`, `PendingShiftWarningsPort`, `ShiftTreasuryPort`, `ManageBusinessDayUseCase`, `JornadaConsolidationPort` | ✅ Conectado |
| `treasury` | Sesión de caja, KPIs, movimientos `Alt+M` (`01.2`/`01.8`) y Caja Fuerte + Google Sheets OAuth2 (`01.9`) | `treasury/TreasuryController.java` (`/api/v1/tesoreria`) y `treasury/SafeBoxController.java` (`/api/v1/tesoreria/caja-fuerte`) | `caja_sesiones`, `caja_movimientos`, `retiros_caja_fuerte` | `treasury/services/treasuryService.ts` | `ActiveCashSessionPort`, `ExternalCashFlowsPort`, `SalesCashFlowsPort`, `CreditCashFlowsPort`, `SafeBoxExternalSyncPort` | ✅ Conectado |
| `sales` | POS, pagos combinados, artículos rápidos `F10` y devoluciones (`01.1`) | `sales/SaleController.java` (`/api/v1/ventas`) | `ventas`, `detalle_ventas`, `pagos_venta`, `ventas_rapidas_pendientes`, `ventas_rapidas_imputaciones`, `devoluciones_venta`, `devoluciones_venta_detalle` | `pos/services/posService.ts` | Implementa `SalesCashFlowsPort` y `PendingShiftWarningsPort`; consume `CustomerCreditPort` | ✅ Conectado |
| `contacts` | Proveedores, clientes y cuentas corrientes / fiados (`01.5`) | `contacts/CustomerController.java` (`/api/v1/clientes`) y `contacts/SupplierController.java` (`/api/v1/proveedores`) | `proveedores`, `clientes`, `cuenta_corriente_movimientos` | `contacts/services/contactsService.ts` | `CustomerCreditPort`, `SupplierValidationPort`; implementa `CreditCashFlowsPort` | ✅ Conectado |
| `reports` | BI de solo lectura, ganancia bruta O(1) sobre costo histórico y valorización de stock (`01.6`) | `reports/ReportController.java` (`/api/v1/reportes`, exclusivo `ROLE_ADMIN`) | Solo lectura (SQL nativo) | `reports/services/reportsService.ts` | — | ✅ Conectado |
| `subscriptions` | Planes comerciales (`TRIAL`, `BASE`, `PRO`, `ONLINE`), suscripciones por sucursal, solicitudes comerciales (compra/cambio, renovación, baja, reembolso), políticas de vigencia/gracia/feature flags, guard transversal, panel privado `SUPER_ADMIN`, historial auditable y licencia offline Ed25519 (`02.1`, `US-SUS-01..05`) | `subscriptions/SubscriptionController.java` (`/api/v1/suscripcion`), `subscriptions/SuperAdminSubscriptionController.java` (`/api/v1/super-admin`) | `planes`, `suscripciones`, `suscripcion_historial`, `suscripcion_solicitudes` | `modules/superadmin/services/superAdminService.ts`, `pages/superadmin/SuperAdminPage.tsx`, `shared/services/subscriptionApi.ts` | `PlanRepositoryPort`, `SubscriptionRepositoryPort`, `SubscriptionRequestRepositoryPort`, `SubscriptionSourcePort` (`DatabaseSubscriptionSourceAdapter` en `SAAS` / `OfflineLicenseValidator` Ed25519 en `LOCAL`), `GetCurrentSubscriptionUseCase`, `ManageSubscriptionUseCase`, `ManageSubscriptionRequestsUseCase`, `KioskSubscriptionQueryPort`, `SubscriptionLimitPort`, `@RequiresFeature` | ✅ Completo (`US-SUS-01..05` + Solicitudes Backend) |

---

## 2. Catálogo Detallado de Endpoints Existentes

### `auth` (`/api/v1/auth` y `/api/v1/empleados`)
- `POST /api/v1/auth/login` — Autentica la terminal/kiosco y devuelve JWT (`userId`, `companyId`, `rol`, `nombre`).
- `GET /api/v1/auth/me` — Usuario autenticado actual.
- `GET /api/v1/auth/operadores` — Lista operadores visibles de la sucursal sin hashes.
- `POST /api/v1/auth/cambio-rapido` — Cambio rápido de operador con PIN/contraseña opcional (`RN-TUR-04`).
- `GET /api/v1/empleados?includeHidden=false` — Listado de empleados de la tabla `empleados` por `company_id` (activos para usuarios autenticados; `includeHidden=true` exclusivo `ADMIN`).
- `POST /api/v1/empleados` — Alta de empleado (`nombre`, `rol_operativo`: `CAJERO`/`ENCARGADO`/`ADMIN`, `pin_rapido` opcional BCrypt) en tabla `empleados` (exclusivo `ADMIN`).
- `PUT /api/v1/empleados/{id}` — Edición de empleado, incluyendo setear o limpiar `pin_rapido` (exclusivo `ADMIN`).
- `PATCH /api/v1/empleados/{id}/deactivate` — Baja lógica de empleado (`visible = false`, exclusivo `ADMIN`).

### `shared` (`/api/v1/health`)
- `GET /api/v1/health` — Estado de conectividad backend.

### `config` (`/api/v1/configuraciones`)
- `GET /api/v1/configuraciones/tipos` — Lista de tipos de configuración (Nivel 1).
- `GET /api/v1/configuraciones/cabeceras` — Cabeceras activas enriquecidas (`tipoId`, `tipoNombre`, `esCatalogo`).
- `POST /api/v1/configuraciones/cabeceras` — Alta manual de cabecera (exclusivo `ADMIN`).
- `GET /api/v1/configuraciones/catalogo/{headerCode}?includeHidden=false` — Ítems globales + del local.
- `POST /api/v1/configuraciones/detalles` — Alta de detalle (`RN-CFG-01`).
- `PUT /api/v1/configuraciones/detalles/{id}` — Edición / baja lógica (`RN-CFG-02`, bloqueo global a no-`ADMIN` y protección de ítems críticos).

### `inventory` (`/api/v1/products`)
- `GET /api/v1/products` — Búsqueda paginada (`q`, `categoriaId`, `marcaId`, `soloStockCritico`, `includeHidden`, `page`, `size`).
- `GET /api/v1/products/{id}` — Detalle con listas de precios.
- `POST /api/v1/products` — Alta (`RN-INV-01`, `RN-INV-02`).
- `PUT /api/v1/products/{id}` — Edición con `@Version` (`RN-INV-03`, `RN-INV-04`).
- `PATCH /api/v1/products/{id}/deactivate` — Baja lógica (`visible = false`, `RN-GEN-02`).
- `PATCH /api/v1/products/{id}/reactivate` — Reactivación idempotente de producto oculto (`visible = true`, `RN-GEN-02`).
- `POST /api/v1/products/precios/masivo` — Ajuste porcentual masivo con redondeo.
- `POST /api/v1/products/ingreso-stock` — Ingreso rápido / reposición atómica de stock por lote en una sola transacción (con actualización opcional de costo, recálculo de listas `RN-INV-01` e `historico_precios`).
- `GET /api/v1/products/{id}/historico-precios` — Historial de variaciones de precio.
- `POST /api/v1/products/importar-csv` — Importación masiva de productos desde `.csv` UTF-8 (separador `,` o `;`, valida columnas obligatorias y reporta errores por fila).

### `shifts` (`/api/v1/turnos` y `/api/v1/jornadas`)
- `GET /api/v1/turnos/actual` — Turno abierto de la sucursal y datos de sesión de caja.
- `POST /api/v1/turnos/abrir` — Apertura 1:1 con `caja_sesiones` (`RN-TUR-02`, `RN-TUR-03`).
- `POST /api/v1/turnos/cerrar` — Arqueo flexible y cierre no restrictivo (`RN-TUR-05`, `RN-CAJ-04`).
- `POST /api/v1/turnos/relevo` — Relevo rápido atómico con migración de caja, misma `jornada_id` (cruce de 00:00 hs), `turno_anterior_id`, `saldo_heredado`, PIN opcional y alertas `RN-TUR-05` (`RN-TUR-08`).
- `GET /api/v1/turnos/historial` — Historial paginado de turnos y arqueos con filtros opcionales (`jornadaId`, `turnoId`, `estado`, `empleadoId`, `desde`, `hasta`, `soloConDiferencia`, `page`, `size`).
- `POST /api/v1/jornadas/iniciar` — Inicia jornada comercial, primer turno y sesión de caja en una sola transacción (`RN-TUR-07`).
- `GET /api/v1/jornadas/actual` — Jornada abierta (o `null`), turno activo, operador actual y `ultimo_saldo_cierre`.
- `POST /api/v1/jornadas/terminar` — Cierra el último turno abierto (si existe) y la jornada, devolviendo el Resumen Z Consolidado (`RN-TUR-07`).
- `GET /api/v1/jornadas` — Historial de jornadas comerciales con sus turnos y totales; filtros opcionales (`jornadaId`, `turnoId`, `estado`, `empleadoId`, `desde`, `hasta`, `soloConDiferencia`).
- `GET /api/v1/jornadas/{id}/resumen` — Resumen consolidado puntual de una jornada.

> **Esquema `V4__jornadas_y_relevo_turnos.sql` + `V5__separar_empleados.sql`:** Crea `jornadas_comerciales` (`uq_jornada_abierta_por_company`, `abierta_por_empleado_id`, `cerrada_por_empleado_id`), agrega `jornada_id`, `turno_anterior_id`, `saldo_heredado`, `empleado_id` + `uq_turno_abierto_por_company` en `turnos`, y crea la tabla dedicada `empleados` separada de `usuarios`.
> **Archivos clave agregados:** `BusinessDay.java`, `ManageBusinessDayUseCase.java`, `BusinessDayRepositoryPort.java`, `JornadaConsolidationPort.java`, `BusinessDayService.java`, `BusinessDayController.java`, `BusinessDayEntity.java`, `BusinessDayJpaRepository.java`, `BusinessDayPersistenceAdapter.java`, `JornadaConsolidationAdapter.java`, `ManageEmployeesUseCase.java`, `EmployeeManagementService.java`, `EmployeeController.java`, `StartDayModal.tsx`, `HandoverModal.tsx`, `EndDayModal.tsx`, `JornadaSummaryCard.tsx`, `suggestShiftType.ts`, `EmployeesManager.tsx`.

### `treasury` (`/api/v1/tesoreria` y `/api/v1/tesoreria/caja-fuerte`)
- `GET /api/v1/tesoreria/caja-actual` — KPIs en vivo (incluyendo abonos CC y retiros Caja Fuerte) y movimientos del turno (`RN-CAJ-01`).
- `GET /api/v1/tesoreria/movimientos` — Historial paginado y filtrado de `caja_movimientos` (+ opcional `retiros_caja_fuerte`, ambos aislados por `company_id` vía `JOIN caja_sesiones`). Filtros opcionales: `turnoId`, `jornadaId`, `desde`, `hasta`, `tipo`, `incluirRetiros`, `destino`, `tipoMovimientoConfigId`, `empleadoId`, `q`, `page`, `size`. Incluye `total_ingresos`, `total_egresos`, `total_retiros_caja_fuerte` y `saldo_neto`.
- `POST /api/v1/tesoreria/movimientos` — Registro de ingreso/egreso (`RN-CAJ-02`).
- `POST /api/v1/tesoreria/movimientos/rapido` — Movimiento rápido `Alt+M` con motivo opcional (`RN-CAJ-03`).
- `POST /api/v1/tesoreria/caja-fuerte/retiro` — Extracción a Caja Fuerte con advertencia no bloqueante (`RN-CAJ-02`) y cola local `PENDIENTE_SYNC` (`RN-CAJ-05`).
- `GET /api/v1/tesoreria/caja-fuerte/retiros` — Listado y resumen acumulado de retiros por estado de sincronización (`PENDIENTE_SYNC`, `SINCRONIZADO`, `ERROR`).
- `POST /api/v1/tesoreria/caja-fuerte/retiros/{id}/reintentar` — Reintento manual idempotente de un retiro puntual (`RN-CAJ-05`).
- `POST /api/v1/tesoreria/caja-fuerte/sincronizar` — Sincronización forzada de la cola pendiente/error con Google Sheets OAuth2.

### `sales` (`/api/v1/ventas`)
- `POST /api/v1/ventas` — Venta simple o combinada + artículos rápidos `F10` (`RN-POS-01..05`).
- `GET /api/v1/ventas` — Historial de ventas paginado y filtrado con `totalMonto` agregado (`soloTurnoActual`, `turnoId`, `jornadaId`, `empleadoId`, `metodoPagoId`, `estado`, `q`, `conDevolucion`, `conF10`, `desde`, `hasta`, `page`, `size`).
- `GET /api/v1/ventas/{id}` — Detalle completo con ítems, pagos y devoluciones.
- `GET /api/v1/ventas/rapidas?estado=EN_ESPERA` — Bandeja e historial de `F10`.
- `POST /api/v1/ventas/rapidas/{id}/conciliar` — `VENTA_SUELTA` o imputación `1..N` (`RN-POS-05`).
- `POST /api/v1/ventas/{id}/devolucion` — Devolución parcial/total sin PIN (`RN-POS-06`).

### `contacts` (`/api/v1/clientes` y `/api/v1/proveedores`)
- `GET /api/v1/clientes` — Listado y búsqueda de clientes (`q`, `soloConDeuda`, `includeHidden`).
- `GET /api/v1/clientes/{id}` — Detalle de cliente, saldo actual y crédito disponible.
- `POST /api/v1/clientes` — Alta de cliente con validación de catálogo y estado `ACTIVO` por defecto.
- `PUT /api/v1/clientes/{id}` — Edición de datos, límite y estado crediticio (`ACTIVO` / `SUSPENDIDO`).
- `PATCH /api/v1/clientes/{id}/deactivate` — Baja lógica (`visible = false`, `RN-GEN-02`).
- `GET /api/v1/clientes/{id}/movimientos` — Historial del libro mayor (`CARGO` y `ABONO`, `RN-FIA-01`).
- `POST /api/v1/clientes/{id}/pagos` — Cobro/abono en cuenta corriente asociado al `caja_sesion_id` abierto (`RN-FIA-01`, `RN-FIA-02`).
- `GET /api/v1/proveedores` — Listado y búsqueda de proveedores (`q`, `includeHidden`).
- `GET /api/v1/proveedores/{id}` — Detalle de proveedor.
- `POST /api/v1/proveedores` — Alta de proveedor.
- `PUT /api/v1/proveedores/{id}` — Edición / reactivación de proveedor.
- `PATCH /api/v1/proveedores/{id}/deactivate` — Baja lógica (`visible = false`, `RN-GEN-02`).

### `reports` (`/api/v1/reportes` — Exclusivo `ADMIN`, `RN-REP-02`)
- `GET /api/v1/reportes/resumen` — KPIs de ventas netas, ganancia bruta real O(1) (`costo_unitario_historico`, `RN-REP-01`), serie diaria y desglose por medio de pago (`desde`, `hasta`, `turnoId`, `userId`).
- `GET /api/v1/reportes/valorizacion-stock` — Capital en stock a costo y a Lista 1, conteo de stock bajo/cero/negativo y Top 10 productos en stock crítico.
- `GET /api/v1/reportes/ranking-productos` — Ranking de productos más vendidos con unidades, facturación y ganancia bruta O(1) (`desde`, `hasta`, `turnoId`, `userId`, `limite`).
- `GET /api/v1/reportes/medios-pago` — Desglose porcentual y monetario por medio de pago (`desde`, `hasta`, `turnoId`, `userId`).

### `subscriptions` (`/api/v1/suscripcion` y `/api/v1/super-admin`)
- `GET /api/v1/suscripcion/actual` — Estado efectivo, plan vigente, días restantes/gracia, flag `solo_lectura` y feature flags efectivos del `company_id` del JWT (`US-SUS-02`).
- `GET /api/v1/suscripcion/planes` — Planes contratables activos (`codigo`, `nombre`, `descripcion`, `precio_mensual`, `features`, excluyendo `TRIAL`).
- `GET /api/v1/suscripcion/solicitudes` — Historial de solicitudes comerciales del `company_id` del JWT ordenado por `created_at DESC`.
- `POST /api/v1/suscripcion/solicitudes` — Alta de solicitud (`COMPRA_CAMBIO_PLAN`, `RENOVACION`, `BAJA`, `REEMBOLSO`; exclusivo `ADMIN`; excluido del bloqueo `402 SUBSCRIPTION_SUSPENDED`).
- `PATCH /api/v1/suscripcion/solicitudes/{id}/cancelar` — Cancelación lógica (`CANCELADA`) de una solicitud `PENDIENTE` propia (exclusivo `ADMIN`; excluido del bloqueo `402 SUBSCRIPTION_SUSPENDED`).
- `GET /api/v1/super-admin/kioscos?estado=&venceEnDias=&q=&page=0&size=20` — Listado paginado de kioscos con estado efectivo, KPIs y planes activos (`ROLE_SUPER_ADMIN`, `US-SUS-04`).
- `POST /api/v1/super-admin/kioscos/{companyId}/renovar` — Renueva `1..730` días desde `max(now, fecha_vencimiento)`, pasa a `ACTIVA` y registra `RENOVACION` (`ROLE_SUPER_ADMIN`, `US-SUS-04`).
- `PATCH /api/v1/super-admin/kioscos/{companyId}/plan` — Actualiza plan y/o `overrides_features` y registra `CAMBIO_PLAN` / `OVERRIDE_FEATURE` (`ROLE_SUPER_ADMIN`, `US-SUS-04`).
- `POST /api/v1/super-admin/kioscos/{companyId}/estado` — Suspende/reactiva con motivo obligatorio y trazabilidad (`ROLE_SUPER_ADMIN`, `US-SUS-04`).
- `GET /api/v1/super-admin/kioscos/{companyId}/historial` — Historial auditable ordenado por `created_at DESC` (`ROLE_SUPER_ADMIN`, `US-SUS-04`).

> **Esquema `V7__super_admin_rol.sql` + `V8__suscripcion_solicitudes.sql`:** `V7` amplía el constraint de `usuarios.rol` para admitir `'SUPER_ADMIN'`; `V8` crea `suscripcion_solicitudes` con índices `(company_id, estado, created_at DESC)` y `(estado, created_at DESC)`. Bootstrapper opcional idempotente `SuperAdminBootstrapInitializer` vía `PAUSA_SUPER_ADMIN_EMAIL` / `PAUSA_SUPER_ADMIN_PASSWORD`.
> **Licencia offline (`US-SUS-05`):** Propiedad `pausa.deployment.mode` (`SAAS` por defecto | `LOCAL`) y `pausa.license.file-path`. En `SAAS` usa `DatabaseSubscriptionSourceAdapter`; en `LOCAL` activa `OfflineLicenseValidator` (Ed25519 `java.security`, clave pública embebida en `classpath:license/pausa_license_public.pem`, degradación segura a solo lectura `SUBSCRIPTION_SUSPENDED` ante archivo faltante o firma inválida). Utilidad CLI opcional sin clave privada en el repo: `OfflineLicenseSigner`.

---

## 3. Dependencias Cruzadas Permitidas (Cableado entre Módulos)

- `sales` → consume `ActiveShiftPort`, `PosInventoryPort`, `ConfigValidationPort`, `ConfigLookupPort`, `CustomerCreditPort` (implementado por `contacts`), `CurrentUserPort`.
- `contacts` → consume `ConfigValidationPort`, `ConfigLookupPort`, `ActiveShiftPort`, `ActiveCashSessionPort` (implementado por `treasury`), `CurrentUserPort`.
- `treasury` → consume `ActiveShiftPort`, `ConfigValidationPort`, `ConfigLookupPort`, `CurrentUserPort`, y compone `ExternalCashFlowsPort` a través de `CompositeExternalCashFlowsAdapter` (`SalesCashFlowsPort` de `sales` + `CreditCashFlowsPort` de `contacts` + `SafeBoxWithdrawalJpaRepository` propio); sincroniza retiros vía `SafeBoxExternalSyncPort` (`GoogleSheetsSyncAdapter` + `SafeBoxSyncScheduler`).
- `shifts` → consume `ConfigValidationPort`, `ConfigLookupPort`, `PendingShiftWarningsPort` (implementado por `sales`), `ShiftTreasuryPort` (implementado por `treasury`), `CurrentUserPort`.
- `inventory` → consume `ConfigValidationPort`, `ConfigLookupPort`, `SupplierValidationPort` (implementado por `contacts`), `CurrentUserPort`; en frontend `ProductDrawer.tsx` consume `/api/v1/proveedores` (dueño: `contacts`).
- `pos` (frontend) → lee `/api/v1/products` (dueño: `inventory`), `/api/v1/clientes` (dueño: `contacts`) y `/api/v1/configuraciones/catalogo/*` (dueño: `config`).
- `reports` → módulo analítico de solo lectura con `NamedParameterJdbcTemplate` (SQL nativo sobre `costo_unitario_historico`), consume `CurrentUserPort`; en frontend `ReportsDashboardPage.tsx` lee `/api/v1/auth/operadores` (dueño: `auth`) para filtro de operador.
- `history` (frontend `/historial`, `frontend/src/modules/history/`) → vista agregadora de solo lectura/acciones reutilizando modales existentes (`ReturnSaleModal`, `QuickSaleReconciliationModal`, `JornadaSummaryCard`) y consumiendo endpoints de `sales` (`/api/v1/ventas`), `treasury` (`/api/v1/tesoreria/movimientos`), `shifts` (`/api/v1/jornadas`), `auth` (`/api/v1/empleados`) y `config` (`/api/v1/configuraciones/catalogo/*`). Sin controller ni tablas propias.
- `subscriptions` → consume `CurrentUserPort` y `UserRepositoryPort` (para nombres de actor en historial); resuelve fuente vía `SubscriptionSourcePort` (`DatabaseSubscriptionSourceAdapter` en `SAAS` / `OfflineLicenseValidator` en `LOCAL`); expone `SubscriptionLimitPort` consumido por `auth` (`EmployeeManagementService`, validación `max_empleados` `RN-SUS-05`) y `SubscriptionGuardInterceptor` / `@RequiresFeature` aplicados en `reports` (`reportes_bi`) y `treasury` (`caja_fuerte_sheets` en endpoints de sincronización Google Sheets).

---

## 4. Stubs Temporales y Deuda Técnica Conocida

- Sin stubs activos ni rutas desajustadas tras el cierre del Sprint 4 (`StubCustomerCreditAdapter.java` eliminado y reemplazado por `ContactsService`; `ModulePlaceholderPage` desvinculado de `/contacts` y `/reports`; rutas de todos los `*Service.ts` verificadas 1:1 contra sus `*Controller.java`).

---

## 5. Criterio para Crear un Módulo Nuevo

No está prohibido crear módulos nuevos, pero antes de crear uno fuera de la tabla de la Sección 1 se deben cumplir estas 3 condiciones:

1. **Sin solapamiento**: representa un dominio propio que **no comparte** escritura de tablas ni `basePath` REST con un módulo existente.
2. **Justificación previa en el plan**: explicar qué módulo existente se evaluó y por qué no corresponde ampliarlo.
3. **Registro inmediato**: sumarlo a la Sección 1 (y actualizar Secciones 2 y 3) al cerrar el cambio.
