# Graph Report - pausa-kiosco  (2026-12-22)

## Corpus Check
- 181 files · ~79,336 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 1515 nodes · 2761 edges · 112 communities (110 shown, 2 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 136 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `30a0082a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- [[_COMMUNITY_Community 0|Community 0]]
- [[_COMMUNITY_Community 1|Community 1]]
- [[_COMMUNITY_Community 2|Community 2]]
- [[_COMMUNITY_Community 3|Community 3]]
- [[_COMMUNITY_Community 4|Community 4]]
- [[_COMMUNITY_Community 5|Community 5]]
- [[_COMMUNITY_Community 6|Community 6]]
- [[_COMMUNITY_Community 7|Community 7]]
- [[_COMMUNITY_Community 8|Community 8]]
- [[_COMMUNITY_Community 9|Community 9]]
- [[_COMMUNITY_Community 10|Community 10]]
- [[_COMMUNITY_Community 11|Community 11]]
- [[_COMMUNITY_Community 12|Community 12]]
- [[_COMMUNITY_Community 13|Community 13]]
- [[_COMMUNITY_Community 14|Community 14]]
- [[_COMMUNITY_Community 15|Community 15]]
- [[_COMMUNITY_Community 16|Community 16]]
- [[_COMMUNITY_Community 17|Community 17]]
- [[_COMMUNITY_Community 18|Community 18]]
- [[_COMMUNITY_Community 19|Community 19]]
- [[_COMMUNITY_Community 20|Community 20]]
- [[_COMMUNITY_Community 21|Community 21]]
- [[_COMMUNITY_Community 22|Community 22]]
- [[_COMMUNITY_Community 23|Community 23]]
- [[_COMMUNITY_Community 24|Community 24]]
- [[_COMMUNITY_Community 25|Community 25]]
- [[_COMMUNITY_Community 26|Community 26]]
- [[_COMMUNITY_Community 27|Community 27]]
- [[_COMMUNITY_Community 28|Community 28]]
- [[_COMMUNITY_Community 29|Community 29]]
- [[_COMMUNITY_Community 30|Community 30]]
- [[_COMMUNITY_Community 31|Community 31]]
- [[_COMMUNITY_Community 32|Community 32]]
- [[_COMMUNITY_Community 33|Community 33]]
- [[_COMMUNITY_Community 34|Community 34]]
- [[_COMMUNITY_Community 35|Community 35]]
- [[_COMMUNITY_Community 36|Community 36]]
- [[_COMMUNITY_Community 37|Community 37]]
- [[_COMMUNITY_Community 38|Community 38]]
- [[_COMMUNITY_Community 39|Community 39]]
- [[_COMMUNITY_Community 40|Community 40]]
- [[_COMMUNITY_Community 41|Community 41]]
- [[_COMMUNITY_Community 42|Community 42]]
- [[_COMMUNITY_Community 43|Community 43]]
- [[_COMMUNITY_Community 44|Community 44]]
- [[_COMMUNITY_Community 45|Community 45]]
- [[_COMMUNITY_Community 46|Community 46]]
- [[_COMMUNITY_Community 61|Community 61]]
- [[_COMMUNITY_Community 63|Community 63]]
- [[_COMMUNITY_Community 64|Community 64]]
- [[_COMMUNITY_Community 65|Community 65]]
- [[_COMMUNITY_Community 66|Community 66]]
- [[_COMMUNITY_Community 67|Community 67]]
- [[_COMMUNITY_Community 68|Community 68]]
- [[_COMMUNITY_Community 69|Community 69]]
- [[_COMMUNITY_Community 70|Community 70]]
- [[_COMMUNITY_Community 71|Community 71]]
- [[_COMMUNITY_Community 72|Community 72]]
- [[_COMMUNITY_Community 73|Community 73]]
- [[_COMMUNITY_Community 74|Community 74]]
- [[_COMMUNITY_Community 75|Community 75]]
- [[_COMMUNITY_Community 76|Community 76]]
- [[_COMMUNITY_Community 77|Community 77]]
- [[_COMMUNITY_Community 78|Community 78]]
- [[_COMMUNITY_Community 79|Community 79]]
- [[_COMMUNITY_Community 80|Community 80]]
- [[_COMMUNITY_Community 81|Community 81]]
- [[_COMMUNITY_Community 82|Community 82]]
- [[_COMMUNITY_Community 83|Community 83]]
- [[_COMMUNITY_Community 84|Community 84]]
- [[_COMMUNITY_Community 85|Community 85]]
- [[_COMMUNITY_Community 86|Community 86]]
- [[_COMMUNITY_Community 87|Community 87]]
- [[_COMMUNITY_Community 88|Community 88]]
- [[_COMMUNITY_Community 89|Community 89]]
- [[_COMMUNITY_Community 90|Community 90]]
- [[_COMMUNITY_Community 91|Community 91]]
- [[_COMMUNITY_Community 92|Community 92]]
- [[_COMMUNITY_Community 93|Community 93]]
- [[_COMMUNITY_Community 94|Community 94]]
- [[_COMMUNITY_Community 95|Community 95]]
- [[_COMMUNITY_Community 96|Community 96]]
- [[_COMMUNITY_Community 97|Community 97]]
- [[_COMMUNITY_Community 98|Community 98]]
- [[_COMMUNITY_Community 99|Community 99]]
- [[_COMMUNITY_Community 100|Community 100]]
- [[_COMMUNITY_Community 101|Community 101]]
- [[_COMMUNITY_Community 102|Community 102]]
- [[_COMMUNITY_Community 103|Community 103]]
- [[_COMMUNITY_Community 104|Community 104]]

## God Nodes (most connected - your core abstractions)
1. `formatCurrencyARS()` - 40 edges
2. `ContactsService` - 23 edges
3. `from()` - 22 edges
4. `from()` - 17 edges
5. `useShift()` - 17 edges
6. `useCatalogue()` - 17 edges
7. `ConfigService` - 15 edges
8. `InventoryService` - 15 edges
9. `useAuth()` - 15 edges
10. `Override` - 14 edges

## Surprising Connections (you probably didn't know these)
- `from()` --calls--> `isStockCritico()`  [INFERRED]
  backend/src/main/java/com/pausa/api/inventory/infrastructure/adapter/in/web/ProductController.java → backend/src/main/java/com/pausa/api/inventory/domain/model/Product.java
- `from()` --calls--> `diasDesdeUltimoCambioPrecio()`  [INFERRED]
  backend/src/main/java/com/pausa/api/inventory/infrastructure/adapter/in/web/ProductController.java → backend/src/main/java/com/pausa/api/inventory/domain/model/Product.java
- `from()` --calls--> `getPrecioLista1()`  [INFERRED]
  backend/src/main/java/com/pausa/api/inventory/infrastructure/adapter/in/web/ProductController.java → backend/src/main/java/com/pausa/api/inventory/domain/model/Product.java
- `ExpandedSaleItems()` --calls--> `useSaleDetailQuery()`  [EXTRACTED]
  frontend/src/modules/contacts/components/CustomerLedgerDrawer.tsx → frontend/src/modules/pos/hooks/usePos.ts
- `ContactsService` --implements--> `CustomerCreditPort`  [EXTRACTED]
  backend/src/main/java/com/pausa/api/contacts/application/service/ContactsService.java → backend/src/main/java/com/pausa/api/sales/application/service/SaleService.java

## Import Cycles
- None detected.

## Communities (112 total, 2 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.07
Nodes (35): BigDecimal, BulkPriceUpdateCommand, BulkPriceUpdateResult, ConfigValidationPort, CreateProductCommand, CurrentUserPort, IdentityInput, List (+27 more)

### Community 1 - "Community 1"
Cohesion: 0.05
Nodes (45): ProcessSaleCommand, SaleConfirmationResult, Long, RegisterReturnCommand, ReturnSaleResult, Long, PagedSales, SaleFullDetail (+37 more)

### Community 2 - "Community 2"
Cohesion: 0.17
Nodes (15): ConfigDetail, ConfigHeader, CreateConfigDetailCommand, CurrentUserPort, List, Transactional, UpdateConfigDetailCommand, ConfigDetailRepositoryPort (+7 more)

### Community 3 - "Community 3"
Cohesion: 0.09
Nodes (30): ActiveShiftPort, ConfigLookupPort, ConfigValidationPort, CurrentUserPort, CustomerCreditPort, List, Long, Override (+22 more)

### Community 4 - "Community 4"
Cohesion: 0.07
Nodes (45): ActiveShiftPort, BigDecimal, CashDashboardView, CashMovementRepositoryPort, CashSession, CashSessionRepositoryPort, ConfigLookupPort, ConfigValidationPort (+37 more)

### Community 5 - "Community 5"
Cohesion: 0.08
Nodes (34): BulkPriceUpdateResult, BulkPriceUpdateUseCase, GetMapping, GetPriceHistoryQuery, IdentityInput, List, Long, ManageProductUseCase (+26 more)

### Community 6 - "Community 6"
Cohesion: 0.09
Nodes (23): BigDecimal, CloseShiftCommand, CloseShiftResult, ConfigLookupPort, ConfigValidationPort, CurrentUserPort, Integer, Map (+15 more)

### Community 7 - "Community 7"
Cohesion: 0.15
Nodes (15): AuthUseCase, AuthResult, CurrentUserPort, JwtService, List, Long, OperatorSummary, Override (+7 more)

### Community 8 - "Community 8"
Cohesion: 0.12
Nodes (31): BulkPriceUpdateModal(), BulkPriceUpdateModalProps, ProductDrawer(), ProductDrawerProps, StockAlerts(), StockAlertsProps, computeClientPreviewPrice(), useBulkPriceUpdate() (+23 more)

### Community 9 - "Community 9"
Cohesion: 0.14
Nodes (19): ProductTable(), ProductTableProps, posService, CreateReturnPayload, CreateSaleConfirmationResponse, CreateSalePayload, PagedPosProductsResponse, PagedSalesResponse (+11 more)

### Community 10 - "Community 10"
Cohesion: 0.07
Nodes (17): String, String, String, String, String, String, String, String (+9 more)

### Community 11 - "Community 11"
Cohesion: 0.14
Nodes (17): AccessDeniedException, ApiError, String, ConflictException, DomainException, ResponseEntity, AuthenticatedUser, DomainException (+9 more)

### Community 12 - "Community 12"
Cohesion: 0.13
Nodes (19): ConfigDetail, ConfigHeader, GetCatalogueQuery, GetMapping, List, ListConfigHeadersQuery, Long, ManageConfigDetailUseCase (+11 more)

### Community 13 - "Community 13"
Cohesion: 0.10
Nodes (26): ActiveShiftInfo, ActiveShiftPort, Long, Optional, Override, ShiftRepositoryPort, ActiveShiftPort, BigDecimal (+18 more)

### Community 14 - "Community 14"
Cohesion: 0.09
Nodes (20): JwtService, Override, AuthenticatedUser, Optional, String, PasswordEncoder, String, Bean (+12 more)

### Community 15 - "Community 15"
Cohesion: 0.14
Nodes (17): ActiveShiftView, CloseShiftResult, GetMapping, ManageShiftUseCase, PostMapping, ResponseEntity, CloseShiftRequest, CloseShiftResponse (+9 more)

### Community 16 - "Community 16"
Cohesion: 0.17
Nodes (18): DraftImputation, QuickSaleReconciliationModal(), QuickSaleReconciliationModalProps, ALLOWED_REFUND_CODES, ReturnSaleModal(), ReturnSaleModalProps, SalesHistoryModal(), SalesHistoryModalProps (+10 more)

### Community 17 - "Community 17"
Cohesion: 0.16
Nodes (19): useShift(), CustomerLedgerDrawer(), ExpandedSaleItems(), QuickMovementModal(), QuickMovementModalProps, SafeBoxTransferModal(), SafeBoxTransferModalProps, normalizeWhatsAppPhone() (+11 more)

### Community 18 - "Community 18"
Cohesion: 0.17
Nodes (15): AuthTokenResponse, AuthResult, AuthUseCase, GetMapping, List, OperatorSummary, PostMapping, ResponseEntity (+7 more)

### Community 19 - "Community 19"
Cohesion: 0.27
Nodes (9): ModulePlaceholderPage(), ModulePlaceholderPageProps, HealthResponse, useHealthCheck(), apiGet(), apiPatch(), apiPost(), apiPut() (+1 more)

### Community 20 - "Community 20"
Cohesion: 0.17
Nodes (18): ShiftContext, ShiftContextValue, ShiftProvider(), BASE_DENOMINATIONS, CloseShiftModal(), CloseShiftModalProps, useSettings, useCurrentShiftQuery() (+10 more)

### Community 21 - "Community 21"
Cohesion: 0.25
Nodes (13): DynamicSelectProps, useConfigHeaders(), useCreateConfigItem(), useSystemParameters(), useToggleConfigVisibility(), useUpdateConfigItem(), ConfigManagerPage(), configService (+5 more)

### Community 22 - "Community 22"
Cohesion: 0.12
Nodes (23): AccountMovementResponse, AccountPaymentResponse, BigDecimal, AccountMovement, Customer, GetMapping, List, Long (+15 more)

### Community 23 - "Community 23"
Cohesion: 0.12
Nodes (23): AppLayout(), NAV_MODULES, NavModuleItem, AppRouter(), ProtectedShell(), AuthContext, AuthContextValue, AuthProvider() (+15 more)

### Community 24 - "Community 24"
Cohesion: 0.20
Nodes (15): AccountPaymentResult, BigDecimal, CreateCustomerCommand, CreateSupplierCommand, Customer, List, Long, Override (+7 more)

### Community 25 - "Community 25"
Cohesion: 0.18
Nodes (10): PausaApplication, ApplicationArguments, ApplicationRunner, Override, PasswordEncoder, String, Transactional, UserRepositoryPort (+2 more)

### Community 26 - "Community 26"
Cohesion: 0.32
Nodes (5): AllocationResult, BigDecimal, List, PaymentAllocationCalculator, PaymentAttempt

### Community 27 - "Community 27"
Cohesion: 0.36
Nodes (8): treasuryService, CashMovementItem, RegisterMovementPayload, RegisterSafeBoxWithdrawalPayload, SafeBoxListResponse, SafeBoxSyncStatus, SafeBoxWithdrawalItem, SyncBatchResponse

### Community 28 - "Community 28"
Cohesion: 0.13
Nodes (23): GetMapping, Instant, List, Long, PaymentMethodBreakdown, ReportsQueryUseCase, ResponseEntity, SalesSummaryReport (+15 more)

### Community 29 - "Community 29"
Cohesion: 0.13
Nodes (22): KpiCard(), KpiCardProps, PaymentMethodsChart(), PIE_COLORS, SalesAndProfitChart(), TopProductsChart(), useOperatorsForReportsQuery(), useSalesSummaryQuery() (+14 more)

### Community 30 - "Community 30"
Cohesion: 0.21
Nodes (7): AuthResult, List, Long, OperatorSummary, String, UserSummary, AuthUseCase

### Community 31 - "Community 31"
Cohesion: 0.24
Nodes (7): List, Long, QuickSalePending, ReconcileCommand, ReconcileResult, String, ReconcileQuickSaleUseCase

### Community 32 - "Community 32"
Cohesion: 0.47
Nodes (4): GetMapping, ResponseEntity, HealthResponse, HealthController

### Community 33 - "Community 33"
Cohesion: 0.33
Nodes (5): CreateProductCommand, Long, Product, UpdateProductCommand, ManageProductUseCase

### Community 34 - "Community 34"
Cohesion: 0.32
Nodes (5): ConfigDetail, CreateConfigDetailCommand, Long, UpdateConfigDetailCommand, ManageConfigDetailUseCase

### Community 35 - "Community 35"
Cohesion: 0.32
Nodes (5): Long, PagedResult, Product, SearchFilter, SearchProductsQuery

### Community 36 - "Community 36"
Cohesion: 0.29
Nodes (4): CashDashboardView, MovementItemView, RegisterMovementCommand, TreasuryUseCase

### Community 37 - "Community 37"
Cohesion: 0.47
Nodes (4): List, Long, PriceHistoryEntry, GetPriceHistoryQuery

### Community 38 - "Community 38"
Cohesion: 0.40
Nodes (3): CatalogueResult, String, GetCatalogueQuery

### Community 39 - "Community 39"
Cohesion: 0.60
Nodes (3): ConfigHeader, List, ListConfigHeadersQuery

### Community 40 - "Community 40"
Cohesion: 0.40
Nodes (3): BulkPriceUpdateCommand, BulkPriceUpdateResult, BulkPriceUpdateUseCase

### Community 41 - "Community 41"
Cohesion: 0.50
Nodes (3): Long, String, AuthenticatedUser()

### Community 43 - "Community 43"
Cohesion: 0.20
Nodes (14): AnalyticsRepositoryPort, BigDecimal, CurrentUserPort, List, Long, Override, PaymentMethodBreakdown, ReportDateFilter (+6 more)

### Community 44 - "Community 44"
Cohesion: 0.14
Nodes (14): CatalogueResult, Long, Optional, Override, String, ActiveShiftView, OpenShiftCommand, Optional (+6 more)

### Community 45 - "Community 45"
Cohesion: 0.22
Nodes (18): CustomerFormModal(), CustomerFormModalProps, CustomerLedgerDrawerProps, SupplierFormModal(), SupplierFormModalProps, useContactsMutations(), useSuppliersQuery(), ContactsPage() (+10 more)

### Community 46 - "Community 46"
Cohesion: 0.18
Nodes (15): GetMapping, List, Long, ManageSuppliersUseCase, PatchMapping, PostMapping, PutMapping, ResponseEntity (+7 more)

### Community 61 - "Community 61"
Cohesion: 0.19
Nodes (13): GetMapping, Long, PostMapping, ResponseEntity, SafeBoxUseCase, SafeBoxWithdrawal, String, RegisterSafeBoxWithdrawalRequest (+5 more)

### Community 63 - "Community 63"
Cohesion: 0.19
Nodes (10): AccountMovement, AccountPaymentResult, CreateCustomerCommand, Customer, List, Long, RegisterAccountPaymentCommand, String (+2 more)

### Community 64 - "Community 64"
Cohesion: 0.12
Nodes (15): 1. Propiedad por Recurso (Un solo dueño por endpoint y tabla), 2. Catálogo Detallado de Endpoints Existentes, 3. Dependencias Cruzadas Permitidas (Cableado entre Módulos), 4. Stubs Temporales y Deuda Técnica Conocida, 5. Criterio para Crear un Módulo Nuevo, `auth` (`/api/v1/auth`), `config` (`/api/v1/configuraciones`), `contacts` (`/api/v1/clientes` y `/api/v1/proveedores`) (+7 more)

### Community 65 - "Community 65"
Cohesion: 0.26
Nodes (10): ChangeCalculator(), ChangeCalculatorProps, CombinedPaymentModal(), CombinedPaymentModalProps, PaymentLeg, QuickItemModal(), QuickItemModalProps, useCustomersQuery() (+2 more)

### Community 66 - "Community 66"
Cohesion: 0.22
Nodes (11): AccountMovementRepositoryPort, ActiveCashSessionPort, AccountMovement, ActiveShiftPort, ConfigLookupPort, ConfigValidationPort, CurrentUserPort, CustomerRepositoryPort (+3 more)

### Community 67 - "Community 67"
Cohesion: 0.26
Nodes (7): CreateSupplierCommand, List, Long, String, Supplier, UpdateSupplierCommand, ManageSuppliersUseCase

### Community 68 - "Community 68"
Cohesion: 0.32
Nodes (6): AuthenticatedUser, Long, Override, String, CurrentUserPort, SpringSecurityCurrentUserAdapter

### Community 69 - "Community 69"
Cohesion: 0.18
Nodes (7): Long, RegisterSafeBoxWithdrawalCommand, SafeBoxListView, SafeBoxWithdrawal, String, SyncBatchResult, SafeBoxUseCase

### Community 70 - "Community 70"
Cohesion: 0.15
Nodes (13): **4. Módulo 01.3 — Gestión de Turnos**, **US-TES-04: Conciliación por Medio de Pago en el Dashboard y Cierre de Caja**, **US-TES-05: Registro del efectivo contado (ingreso manual directo o arqueo asistido opcional por billetes)**, **US-TES-06: Anulación o reversión de movimientos manuales erróneos mediante contra-asiento**, **US-TES-07: Historial de sesiones de caja y gestión de diferencias (DESCUADRADA)**, **US-TUR-00: Historia Principal de Gestión de Turnos**, **US-TUR-01: Apertura de turno con Fondo de Caja Inicial y bloqueo sin turno activo (POST /api/v1/turnos/abrir)**, **US-TUR-02: Cambio Rápido de Turno (Fast Shift Change) con contraseña y conteo de horas** (+5 more)

### Community 71 - "Community 71"
Cohesion: 0.15
Nodes (13): **5. Módulo 01.4 — Inventario (Stock y Precios)**, **US-INV-00: Historia Principal de Inventario**, **US-INV-01: Alta y edición de productos en ProductDrawer con catálogos dinámicos e imagen (Alt + S)**, **US-INV-02: Semáforo de Stock Crítico y cálculo de reposición hacia Stock Ideal**, **US-INV-03: Aumento masivo de precios por porcentaje (%), edición conjunta y opciones de redondeo**, **US-INV-04: Auditoría de antigüedad de último cambio de precio y fecha de última venta**, **US-INV-05: Importación desde Excel y auditoría en historico\_precios**, **US-INV-06: Control de concurrencia atómica de stock en el POS sin frenar ventas de mostrador** (+5 more)

### Community 72 - "Community 72"
Cohesion: 0.27
Nodes (7): List, PaymentMethodBreakdown, ReportDateFilter, SalesSummaryReport, StockValuationReport, TopProductRankingItem, ReportsQueryUseCase

### Community 73 - "Community 73"
Cohesion: 0.17
Nodes (11): **11. Base de Datos (03) y Roadmap MVP 1 (05)**, **1. Visión General del Proyecto (00)**, **Catálogo de User Stories y Criterios de Aceptación — Proyecto PAUSA (Gestión de Productos y Kiosco)**, **Resumen de Archivos Relevados en Google Drive**, **US-DBC-01: Jerarquía de 3 niveles en Configuraciones, Índices y Datos Semilla**, **US-DBP-01: Arquitectura Maestro-Instancia y Unificación de Llaves Primarias en BIGINT / Long**, **US-MVP-01: Contratos REST del Sprint 1 y Conexiones Cross-Module**, **US-VIS-00: Épica General del Ecosistema PAUSA** (+3 more)

### Community 74 - "Community 74"
Cohesion: 0.17
Nodes (12): **8. Módulo 01.7 — Configuraciones y Parámetros**, **US-CFG-00: Historia Principal de Configuraciones**, **US-CFG-01: Administración de catálogos dinámicos unificados y atributos JSON (Alt + G)**, **US-CFG-02: Panel de Parámetros de Sistema (system\_parameter: true) y Selector Dinámico (DynamicSelect.tsx)**, **US-CFG-03: Alta rápida in-situ desde el componente DynamicSelect.tsx**, **US-CFG-04: Protección de integridad referencial (baja lógica) y ordenamiento de catálogos**, **US-CFG-05: Parametrización de reglas operativas del negocio (Listas de Precios, Redondeo, Arqueo y Alertas)**, **US-CFG-06: Configuración de Impresión de Tickets y Conexión OAuth2 con Google Sheets** (+4 more)

### Community 75 - "Community 75"
Cohesion: 0.18
Nodes (10): 1. Confirmación de Venta (`POST /api/v1/ventas`), 2. Conciliación de Venta Rápida F10 (`POST /api/v1/ventas/rapidas/{id}/conciliar`), 3. Anulación o Devolución (`POST /api/v1/ventas/{id}/devolucion`), Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos, Conexión (Interfaz y Navegación), Contratos (Front ⮕ Back) (+2 more)

### Community 76 - "Community 76"
Cohesion: 0.18
Nodes (10): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos y Concurrencia, Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Estrategia de Concurrencia de Stock en el POS, Estructura de Tablas Vinculadas, Frontend (React) (+2 more)

### Community 77 - "Community 77"
Cohesion: 0.18
Nodes (10): 1. Código de Colores por Módulo, 2. Función de cada Tabla, 3. Cómo leer las etiquetas y flechas del diagrama, Azul — Turnos, Tesorería y Caja Fuerte (`01.2`, `01.3`, `01.8`, `01.9`), Gris oscuro — Core y Seguridad, Guía Rápida — `esquemaDB.drawio` (PAUSA), Rojo / Bordó — Ventas / POS (`01.1`), Verde — Inventario y Precios (`01.4`) (+2 more)

### Community 78 - "Community 78"
Cohesion: 0.20
Nodes (9): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos (Integración con Configuraciones), Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo, Relación con `configuracion_detalle` (+1 more)

### Community 79 - "Community 79"
Cohesion: 0.20
Nodes (9): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos (Integración con Tesorería y Configuraciones), Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo, Relación con `configuracion_detalle` (+1 more)

### Community 80 - "Community 80"
Cohesion: 0.20
Nodes (9): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos (Integración Multi-Módulo), Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo, Relación con `configuracion_detalle` (Módulo 01.7) (+1 more)

### Community 81 - "Community 81"
Cohesion: 0.20
Nodes (9): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos (Estrategia de Lectura), Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo, Relación con `configuracion_detalle` (+1 more)

### Community 82 - "Community 82"
Cohesion: 0.20
Nodes (9): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos (Integración Estandarizada con Configuraciones y Tesorería), Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo, Relación con `configuracion_detalle` (Esquema Unificado) (+1 more)

### Community 83 - "Community 83"
Cohesion: 0.20
Nodes (9): 1. Reglas Generales y Auditoría (`RN-GEN`), 2. Configuraciones y Parámetros (`RN-CFG` — Módulo 01.7), 3. Inventario y Precios (`RN-INV` — Módulo 01.4), 4. Turnos (`RN-TUR` — Módulo 01.3), 5. Ventas / POS, Artículos Rápidos y Devoluciones (`RN-POS` — Módulo 01.1), 6. Tesorería, Movimientos Rápidos y Caja Fuerte (`RN-CAJ` — Módulos 01.2, 01.8, 01.9), 7. Contactos y Cuenta Corriente / Fiados (`RN-FIA` — Módulo 01.5), 8. Reportes y BI (`RN-REP` — Módulo 01.6) (+1 more)

### Community 84 - "Community 84"
Cohesion: 0.20
Nodes (9): 1. Reglas Generales y Auditoría (`RN-GEN`), 2. Configuraciones y Parámetros (`RN-CFG` — Módulo 01.7), 3. Inventario y Precios (`RN-INV` — Módulo 01.4), 4. Turnos (`RN-TUR` — Módulo 01.3), 5. Ventas / POS, Artículos Rápidos y Devoluciones (`RN-POS` — Módulo 01.1), 6. Tesorería, Movimientos Rápidos y Caja Fuerte (`RN-CAJ` — Módulos 01.2, 01.8, 01.9), 7. Contactos y Cuenta Corriente / Fiados (`RN-FIA` — Módulo 01.5), 8. Reportes y BI (`RN-REP` — Módulo 01.6) (+1 more)

### Community 85 - "Community 85"
Cohesion: 0.20
Nodes (9): 1. Fuente de Verdad y Flujo de Trabajo, 2. Backend (`backend/` — Java 21 + Spring Boot 3 + PostgreSQL), 3. Reglas de Negocio Innegociables, 4. Frontend (`frontend/` — React + Vite + TypeScript), 5. Arquitectura End-to-End, Graphify y Prevención de Duplicados, 6. Calidad, Git y Verificación, AGENTS.md — Reglas de Arquitectura y Desarrollo (Proyecto PAUSA), Arquitectura Hexagonal Estricta (+1 more)

### Community 86 - "Community 86"
Cohesion: 0.22
Nodes (8): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos (Gestión de Cola Local), Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo, Tabla: `retiros_caja_fuerte`

### Community 87 - "Community 87"
Cohesion: 0.22
Nodes (9): **2. Módulo 01.1 — Ventas (POS)**, **US-POS-00: Historia Principal del Punto de Venta**, **US-POS-01: Venta de artículo catalogado por escáner EAN o buscador, edición de ítem y confirmación de venta**, **US-POS-02: Gestión de ventas simultáneas mediante pestañas (Tabs) y atajos F1-F10**, **US-POS-03: Buscador global predictivo (máx. 10 resultados) y Árbol de Variantes por teclado**, **US-POS-04: Venta Rápida al vuelo (F10) y conciliación posterior en N productos o como "Venta Suelta"**, **US-POS-05: Procesamiento de Pagos Combinados y confirmación de acreditación digital**, **US-POS-06: Selección de Lista de Precios (1 a 5) y Calculadora de Vuelto con botones rápidos** (+1 more)

### Community 88 - "Community 88"
Cohesion: 0.22
Nodes (9): **6. Módulo 01.5 — Contactos (Clientes y Fiados)**, **US-CLI-00: Historia Principal de Clientes y Cuentas Corrientes**, **US-CLI-01: Alta de clientes con Límite de Crédito y Directorio con barra de progreso (POST /api/v1/clientes)**, **US-CLI-02: Control de crédito disponible en ventas al "Fiado" desde el POS (hasAvailableCredit)**, **US-CLI-03: Cobro de deuda (ABONO) con impacto transaccional en Tesorería (POST /api/v1/clientes/{id}/pagos) y recordatorio por WhatsApp**, **US-CLI-04: Edición de clientes y gestión manual del estado crediticio**, **US-CLI-05: Detalle de productos en cada CARGO y emisión de recibo de ABONO**, **US-CLI-06: Directorio y ABM de Proveedores** (+1 more)

### Community 89 - "Community 89"
Cohesion: 0.25
Nodes (7): Archivos Involucrados, Backend (Spring Boot - Hexagonal), Base de Datos, Conexión (Interfaz y Navegación), Contrato (Front ⮕ Back), Frontend (React), Objetivo del Módulo

### Community 90 - "Community 90"
Cohesion: 0.25
Nodes (7): 1. Diagrama de Relaciones, 2.1. Tabla: `configuracion_tipo`, 2.2. Tabla: `configuracion_cabecera`, 2.3. Tabla: `configuracion_detalle`, 2. Definición de Tablas (DDL), 3. Estrategia de Indexación, 4. Ejemplo de Datos (Semilla)

### Community 91 - "Community 91"
Cohesion: 0.25
Nodes (7): 1. Configuración Inicial de Entorno, 2. Levantar Base de Datos (PostgreSQL 16), 3. Levantar Backend (Spring Boot 3 + Flyway), 4. Levantar Frontend (React + Vite + TailwindCSS), Atajos de Navegación Base, PAUSA — Sistema de Gestión de Kiosco, Requisitos Previos

### Community 92 - "Community 92"
Cohesion: 0.29
Nodes (6): 1. Relación Maestro-Instancia y Estándar de Llaves Primarias, 2.1. Tabla: `elementos`, 2.2. Tabla: `productos`, 2.3. Tabla: `productos_precios`, 2.4. Tabla: `historico_precios` y Estrategia `O(1)` para Reportes, 2. Definición de Tablas (DDL)

### Community 93 - "Community 93"
Cohesion: 0.38
Nodes (4): SafeBoxUseCase, Scheduled, SafeBoxSyncScheduler, SchedulingEnableConfig

### Community 94 - "Community 94"
Cohesion: 0.33
Nodes (5): 1. Estándares Arquitectónicos, 2. Diagrama Entidad-Relación (ER), 3. Mapa de Tablas por Módulo (22 Tablas), 4. Archivos SQL para Flyway, Esquema Relacional Completo — PAUSA

### Community 95 - "Community 95"
Cohesion: 0.33
Nodes (5): 🔗 Conexiones (Cross-Module), 📉 Contratos de API (Sprint 1), 🛠️ Core: [[01.4 - Módulo de Inventario]], 🎯 Objetivo del Sprint 1, Roadmap MVP 1

### Community 96 - "Community 96"
Cohesion: 0.33
Nodes (6): **10. Módulo 01.9 — Control de Caja (Local-Externa)**, **US-SAF-00: Historia Principal de Caja Fuerte y Sincronización Externa**, **US-SAF-01: Extracción segura en dos pasos y encolado local (POST /api/v1/tesoreria/caja-fuerte/retiro)**, **US-SAF-02: Sincronización con Cuenta Personal de Google Sheets, Semáforo de Auditoría y Reintento Manual**, **US-SAF-03: Historial de retiros, saldo acumulado en Caja Fuerte y Rendición del Dueño**, **US-SAF-04: Idempotencia en Google Sheets y alerta por expiración o revocación de credenciales OAuth2**

### Community 97 - "Community 97"
Cohesion: 0.40
Nodes (4): 05.2 — Estrategia de Desarrollo y Reglas para Vibe Coding (Proyecto PAUSA), 1. Estrategia de Implementación por Sprints (Cortes Verticales), 2. Reglas de Oro del Proyecto (`AGENTS.md` / `.cursorrules`), 3. Guía Práctica para hacer Vibe Coding Prolijo

### Community 98 - "Community 98"
Cohesion: 0.60
Nodes (3): BigDecimal, ConflictException, InsufficientTheoreticalCashWarningException

### Community 99 - "Community 99"
Cohesion: 0.40
Nodes (5): **3. Módulo 01.2 — Tesorería (Caja y Movimientos)**, **US-TES-00: Historia Principal de Tesorería**, **US-TES-01: Dashboard de Caja Actual en tiempo real y Tabla de Movimientos Diarios (Alt + C)**, **US-TES-02: Registro de ingresos y egresos de caja validados contra saldo disponible (POST /api/v1/tesoreria/movimientos)**, **US-TES-03: Ciclo de estados de la sesión de caja (ABIERTA, CERRADA, DESCUADRADA)**

### Community 100 - "Community 100"
Cohesion: 0.40
Nodes (5): **9. Módulo 01.8 — Realizar Movimiento Rápido**, **US-MOV-00: Historia Principal de Movimiento Rápido**, **US-MOV-01: Modal global (Alt + M), validación en tiempo real y persistencia segura vía JWT (POST /api/v1/tesoreria/movimientos/rapido)**, **US-MOV-02: Vinculación opcional con Proveedor y adjunto de comprobante en movimientos rápidos**, **US-MOV-03: Retorno inmediato de foco al POS y emisión opcional de vale interno de caja**

### Community 101 - "Community 101"
Cohesion: 0.50
Nodes (4): **12.1. User Stories de Borrador y Visión General fusionadas (evitando duplicación)**, **12.2. Historias que estaban sueltas al final del documento (antiguas Secciones 16 y 18) y códigos duplicados corregidos**, **12.3. Notas obsoletas y Archivos en Google Drive listos para eliminar**, **12. Apartado Final: Elementos Repetidos, Fusionados o Para Eliminar**

### Community 102 - "Community 102"
Cohesion: 0.50
Nodes (4): **7. Módulo 01.6 — Reportes y Estadísticas (BI)**, **US-REP-00: Historia Principal de Reportes y BI**, **US-REP-01: KPIs generales con Costo Histórico de bajo costo computacional O(1) (GET /api/v1/reportes/kpis-generales)**, **US-REP-02: Gráficos de Ventas vs. Costos, Ventas por Categoría y Widget Top 10 Stock Crítico (SalesChart.tsx)**

### Community 103 - "Community 103"
Cohesion: 0.50
Nodes (3): 3.1. Estructura de Carpetas en `src/`, 3.2. Reglas de UI, Teclado y Estado, Reglas de Desarrollo Frontend — React & TypeScript

## Knowledge Gaps
- **461 isolated node(s):** `String`, `OperatorSummary`, `Long`, `UserSummary`, `OperatorSummary` (+456 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **2 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ResourceNotFoundException` connect `Community 11` to `Community 0`, `Community 2`, `Community 66`, `Community 3`, `Community 4`, `Community 6`, `Community 7`, `Community 13`?**
  _High betweenness centrality (0.038) - this node is a cross-community bridge._
- **Why does `getPrecioLista1()` connect `Community 0` to `Community 5`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Why does `from()` connect `Community 5` to `Community 0`?**
  _High betweenness centrality (0.020) - this node is a cross-community bridge._
- **What connects `String`, `OperatorSummary`, `Long` to the rest of the system?**
  _461 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.07315233785822021 - nodes in this community are weakly interconnected._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.05423728813559322 - nodes in this community are weakly interconnected._
- **Should `Community 3` be split into smaller, more focused modules?**
  _Cohesion score 0.08677098150782361 - nodes in this community are weakly interconnected._