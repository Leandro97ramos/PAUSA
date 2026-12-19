# Mapa de Arquitectura End-to-End — PAUSA

> Fuente de verdad declarada sobre la propiedad de endpoints, tablas, puertos y servicios del monorepo `pausa-kiosco/`.
> Leer obligatoriamente antes de crear nuevos controladores, servicios, puertos o clientes HTTP.
> Complementar con `graphify-out/GRAPH_REPORT.md` (si está generado) para inspeccionar dependencias reales del código.
> Actualizar este archivo al cerrar cada sprint o al sumar un módulo nuevo.

---

## 1. Propiedad por Recurso (Un solo dueño por endpoint y tabla)

| Módulo | Dominio / Responsabilidad | Backend (Controller + Base Path) | Tablas DB (Escritura) | Frontend (Feature + Service) | Puertos expuestos | Estado |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `auth` | Login, JWT, operadores, cambio rápido de turno | `auth/AuthController.java` (`/api/v1/auth`) | Lectura de `usuarios`, `companies` | `auth/services/authService.ts` | `CurrentUserPort` | ✅ Conectado |
| `shared` | Healthcheck y utilidades transversales (`SecurityConfig`, `JwtService`, `GlobalExceptionHandler`) | `shared/HealthController.java` (`/api/v1/health`) | — | `shared/hooks/useHealthCheck.ts` | — | ✅ Conectado |
| `config` | Motor dinámico de 3 niveles (`01.7`) y parámetros de sistema | `config/ConfigController.java` (`/api/v1/configuraciones`) | `configuracion_tipo`, `configuracion_cabecera`, `configuracion_detalle` | `settings/services/settingsService.ts` *(revisar duplicado `configService.ts`)* | `ConfigValidationPort` | ✅ Conectado |
| `inventory` | Catálogo maestro, stock por local, 5 listas de precios e historial (`01.4`) | `inventory/ProductController.java` (`/api/v1/products`) | `elementos`, `productos`, `productos_precios`, `historico_precios` | `inventory/services/inventoryService.ts` | `InventoryStockPort` | ⚠️ 3 rutas desajustadas |
| `shifts` | Apertura, cierre/arqueo y ciclo de vida de turnos (`01.3`) | `shifts/ShiftController.java` (`/api/v1/turnos`) | `turnos` | `shifts/services/shiftsService.ts` | `ActiveShiftPort` | ✅ Conectado |
| `treasury` | Sesión de caja, KPIs y movimientos rápidos `Alt+M` (`01.2` / `01.8`) | `treasury/TreasuryController.java` (`/api/v1/tesoreria`) | `caja_sesiones`, `caja_movimientos` | `treasury/services/treasuryService.ts` | `ExternalCashFlowsPort`, `PendingShiftWarningsPort` | ✅ Conectado |
| `sales` | POS, pagos combinados, artículos rápidos `F10` y devoluciones (`01.1`) | `sales/SaleController.java` (`/api/v1/ventas`) | `ventas`, `detalle_ventas`, `pagos_venta`, `ventas_rapidas_pendientes`, `ventas_rapidas_imputaciones`, `devoluciones_venta`, `devoluciones_venta_detalle` | `pos/services/posService.ts` | Implementa `ExternalCashFlowsPort` y `PendingShiftWarningsPort`; consume `CustomerCreditPort` | ✅ Conectado |
| `contacts` | Proveedores, clientes y cuentas corrientes / fiados (`01.5`) | Pendiente (`/api/v1/clientes` y `/api/v1/proveedores` previstos) | `proveedores`, `clientes`, `cuenta_corriente_movimientos` | Placeholder (`Alt+F`) | — | ⏳ Sprint 4 |
| `safebox` *(o dentro de `treasury`)* | Retiros a Caja Fuerte y sync offline a Google Sheets (`01.9`) | Pendiente (`/api/v1/tesoreria/caja-fuerte` previsto) | `retiros_caja_fuerte` | Pendiente | — | ⏳ Sprint 4 |
| `reports` | BI, ganancia bruta O(1) y valorización de stock (`01.6`) | Pendiente (`/api/v1/reportes` previsto) | Solo lectura | Placeholder (`Alt+R`) | — | ⏳ Sprint 4 |

---

## 2. Catálogo Detallado de Endpoints Existentes

### `auth` (`/api/v1/auth`)
- `POST /api/v1/auth/login` — Autentica y devuelve JWT (`userId`, `companyId`, `rol`, `nombre`).
- `GET /api/v1/auth/me` — Usuario autenticado actual.
- `GET /api/v1/auth/operadores` — Lista operadores visibles de la sucursal sin hashes.
- `POST /api/v1/auth/cambio-rapido` — Cambio rápido de operador con PIN/contraseña opcional (`RN-TUR-04`).

### `shared` (`/api/v1/health`)
- `GET /api/v1/health` — Estado de conectividad backend.

### `config` (`/api/v1/configuraciones`)
- `GET /api/v1/configuraciones/cabeceras` — Cabeceras activas.
- `GET /api/v1/configuraciones/catalogo/{headerCode}?includeHidden=false` — Ítems globales + del local.
- `POST /api/v1/configuraciones/detalles` — Alta de detalle (`RN-CFG-01`).
- `PUT /api/v1/configuraciones/detalles/{id}` — Edición / baja lógica (`RN-CFG-02`).

### `inventory` (`/api/v1/products`)
- `GET /api/v1/products` — Búsqueda paginada (`q`, `categoriaId`, `marcaId`, `soloStockCritico`, `includeHidden`, `page`, `size`).
- `GET /api/v1/products/{id}` — Detalle con listas de precios.
- `POST /api/v1/products` — Alta (`RN-INV-01`, `RN-INV-02`).
- `PUT /api/v1/products/{id}` — Edición con `@Version` (`RN-INV-03`, `RN-INV-04`).
- `PATCH /api/v1/products/{id}/deactivate` — Baja lógica (`visible = false`, `RN-GEN-02`).
- `POST /api/v1/products/precios/masivo` — Ajuste porcentual masivo con redondeo.
- `GET /api/v1/products/{id}/historico-precios` — Historial de variaciones de precio.

### `shifts` (`/api/v1/turnos`)
- `GET /api/v1/turnos/actual` — Turno abierto y datos de sesión de caja.
- `POST /api/v1/turnos/abrir` — Apertura 1:1 con `caja_sesiones` (`RN-TUR-02`, `RN-TUR-03`).
- `POST /api/v1/turnos/cerrar` — Arqueo flexible y cierre no restrictivo (`RN-TUR-05`, `RN-CAJ-04`).
- `GET /api/v1/turnos/historial` — Historial paginado de turnos y arqueos.

### `treasury` (`/api/v1/tesoreria`)
- `GET /api/v1/tesoreria/caja-actual` — KPIs en vivo y movimientos del turno (`RN-CAJ-01`).
- `POST /api/v1/tesoreria/movimientos` — Registro de ingreso/egreso (`RN-CAJ-02`).
- `POST /api/v1/tesoreria/movimientos/rapido` — Movimiento rápido `Alt+M` con motivo opcional (`RN-CAJ-03`).

### `sales` (`/api/v1/ventas`)
- `POST /api/v1/ventas` — Venta simple o combinada + artículos rápidos `F10` (`RN-POS-01..05`).
- `GET /api/v1/ventas` — Historial de ventas del turno / filtrado.
- `GET /api/v1/ventas/{id}` — Detalle completo con ítems, pagos y devoluciones.
- `GET /api/v1/ventas/rapidas?estado=EN_ESPERA` — Bandeja e historial de `F10`.
- `POST /api/v1/ventas/rapidas/{id}/conciliar` — `VENTA_SUELTA` o imputación `1..N` (`RN-POS-05`).
- `POST /api/v1/ventas/{id}/devolucion` — Devolución parcial/total sin PIN (`RN-POS-06`).

---

## 3. Dependencias Cruzadas Permitidas (Cableado entre Módulos)

- `sales` → consume `ActiveShiftPort`, `InventoryStockPort`, `ConfigValidationPort`, `CustomerCreditPort`.
- `treasury` → consume `ActiveShiftPort`, `ExternalCashFlowsPort` (implementado por `sales`), `ConfigValidationPort`.
- `shifts` → consume `ConfigValidationPort`, `PendingShiftWarningsPort` (implementado por `sales`), crea `caja_sesiones` en `treasury`.
- `inventory` → consume `ConfigValidationPort` y `CurrentUserPort`.
- `pos` (frontend) → lee `/api/v1/products` (dueño: `inventory`) y `/api/v1/configuraciones/catalogo/*` (dueño: `config`).

---

## 4. Stubs Temporales y Deuda Técnica Conocida

- **`StubCustomerCreditAdapter.java`**: reemplazar en Sprint 4 al implementar `01.5` (Contactos y Fiados).
- **`AuthController.java` duplicado**: revisar y eliminar la copia bajo `shared/infrastructure/adapter/in/web/` (dejar únicamente `auth/AuthController.java`).
- **3 rutas desajustadas en `inventoryService.ts`**:
  - `/price-history` → debe ser `/historico-precios`.
  - `/visibility` → debe ser `/deactivate`.
  - `/bulk-price-update` → debe ser `/precios/masivo`.
- **Servicios de configuración en frontend**: revisar si `configService.ts` y `settingsService.ts` se duplican y dejar uno solo.

---

## 5. Criterio para Crear un Módulo Nuevo

No está prohibido crear módulos nuevos, pero antes de crear uno fuera de la tabla de la Sección 1 se deben cumplir estas 3 condiciones:

1. **Sin solapamiento**: representa un dominio propio que **no comparte** escritura de tablas ni `basePath` REST con un módulo existente.
2. **Justificación previa en el plan**: explicar qué módulo existente se evaluó y por qué no corresponde ampliarlo.
3. **Registro inmediato**: sumarlo a la Sección 1 (y actualizar Secciones 2 y 3) al cerrar el cambio.
