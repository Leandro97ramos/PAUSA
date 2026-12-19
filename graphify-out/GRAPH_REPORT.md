# Graph Report - .  (2026-12-18)

## Corpus Check
- 167 files · ~67,942 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 1024 nodes · 1975 edges · 63 communities (61 shown, 2 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 161 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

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

## God Nodes (most connected - your core abstractions)
1. `formatCurrencyARS()` - 29 edges
2. `from()` - 22 edges
3. `compilerOptions` - 17 edges
4. `InventoryService` - 15 edges
5. `useCatalogue()` - 15 edges
6. `ConfigService` - 14 edges
7. `from()` - 14 edges
8. `useAuth()` - 13 edges
9. `useShift()` - 13 edges
10. `ProductController` - 12 edges

## Surprising Connections (you probably didn't know these)
- `from()` --calls--> `getPrecioLista1()`  [INFERRED]
  backend/src/main/java/com/pausa/api/inventory/infrastructure/adapter/in/web/ProductController.java → backend/src/main/java/com/pausa/api/inventory/domain/model/Product.java
- `from()` --calls--> `totalIngresos()`  [INFERRED]
  backend/src/main/java/com/pausa/api/treasury/infrastructure/adapter/in/web/TreasuryController.java → backend/src/main/java/com/pausa/api/treasury/domain/model/TheoreticalCashCalculator.java
- `from()` --calls--> `totalEgresos()`  [INFERRED]
  backend/src/main/java/com/pausa/api/treasury/infrastructure/adapter/in/web/TreasuryController.java → backend/src/main/java/com/pausa/api/treasury/domain/model/TheoreticalCashCalculator.java
- `from()` --calls--> `efectivoTeorico()`  [INFERRED]
  backend/src/main/java/com/pausa/api/treasury/infrastructure/adapter/in/web/TreasuryController.java → backend/src/main/java/com/pausa/api/treasury/domain/model/TheoreticalCashCalculator.java
- `DraftImputation` --references--> `PosCatalogProduct`  [EXTRACTED]
  frontend/src/modules/pos/components/QuickSaleReconciliationModal.tsx → frontend/src/modules/pos/types/pos.types.ts

## Import Cycles
- None detected.

## Communities (63 total, 2 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (47): UserSummary, BigDecimal, BulkPriceUpdateCommand, BulkPriceUpdateResult, ConfigValidationPort, CreateProductCommand, CurrentUserPort, IdentityInput (+39 more)

### Community 1 - "Community 1"
Cohesion: 0.05
Nodes (45): ProcessSaleCommand, SaleConfirmationResult, Long, RegisterReturnCommand, ReturnSaleResult, Long, PagedSales, SaleFullDetail (+37 more)

### Community 2 - "Community 2"
Cohesion: 0.06
Nodes (32): AccessDeniedException, CatalogueResult, ConfigDetail, ConfigHeader, CreateConfigDetailCommand, CurrentUserPort, List, Long (+24 more)

### Community 3 - "Community 3"
Cohesion: 0.07
Nodes (37): ActiveShiftInfo, ActiveShiftPort, ActiveShiftPort, ConfigLookupPort, ConfigValidationPort, CurrentUserPort, List, Long (+29 more)

### Community 4 - "Community 4"
Cohesion: 0.09
Nodes (35): ActiveShiftPort, BigDecimal, CashDashboardView, CashSession, ConfigLookupPort, ConfigValidationPort, CurrentUserPort, Integer (+27 more)

### Community 5 - "Community 5"
Cohesion: 0.07
Nodes (37): BigDecimal, Instant, BulkPriceUpdateResult, BulkPriceUpdateUseCase, GetMapping, GetPriceHistoryQuery, IdentityInput, List (+29 more)

### Community 6 - "Community 6"
Cohesion: 0.07
Nodes (31): ActiveShiftView, BigDecimal, CloseShiftCommand, CloseShiftResult, ConfigLookupPort, ConfigValidationPort, CurrentUserPort, Integer (+23 more)

### Community 7 - "Community 7"
Cohesion: 0.08
Nodes (24): AuthUseCase, AuthResult, CurrentUserPort, JwtService, List, Long, OperatorSummary, Override (+16 more)

### Community 8 - "Community 8"
Cohesion: 0.12
Nodes (31): BulkPriceUpdateModal(), BulkPriceUpdateModalProps, ProductDrawer(), ProductDrawerProps, StockAlerts(), StockAlertsProps, computeClientPreviewPrice(), useBulkPriceUpdate() (+23 more)

### Community 9 - "Community 9"
Cohesion: 0.12
Nodes (27): ProductTable(), ProductTableProps, QuickItemModal(), QuickItemModalProps, SearchProductModal(), SearchProductModalProps, resolvePriceForList(), usePosProductSearch() (+19 more)

### Community 10 - "Community 10"
Cohesion: 0.08
Nodes (15): String, String, String, String, String, String, String, DomainException (+7 more)

### Community 11 - "Community 11"
Cohesion: 0.19
Nodes (13): ApiError, String, ConflictException, DomainException, ResponseEntity, DomainException, ExceptionHandler, ForbiddenOperationException (+5 more)

### Community 12 - "Community 12"
Cohesion: 0.13
Nodes (19): ConfigDetail, ConfigHeader, GetCatalogueQuery, GetMapping, List, ListConfigHeadersQuery, Long, ManageConfigDetailUseCase (+11 more)

### Community 13 - "Community 13"
Cohesion: 0.08
Nodes (23): dependencies, lucide-react, react, react-dom, react-router-dom, @tanstack/react-query, devDependencies, autoprefixer (+15 more)

### Community 14 - "Community 14"
Cohesion: 0.13
Nodes (15): JwtService, Override, PasswordEncoder, String, Bean, CorsConfigurationSource, FilterChain, HttpSecurity (+7 more)

### Community 15 - "Community 15"
Cohesion: 0.14
Nodes (17): ActiveShiftView, CloseShiftResult, GetMapping, ManageShiftUseCase, PostMapping, ResponseEntity, CloseShiftRequest, CloseShiftResponse (+9 more)

### Community 16 - "Community 16"
Cohesion: 0.14
Nodes (16): NAV_MODULES, NavModuleItem, DraftImputation, QuickSaleReconciliationModal(), QuickSaleReconciliationModalProps, ALLOWED_REFUND_CODES, ReturnSaleModal(), ReturnSaleModalProps (+8 more)

### Community 17 - "Community 17"
Cohesion: 0.19
Nodes (16): useShift(), ChangeCalculator(), ChangeCalculatorProps, CombinedPaymentModal(), CombinedPaymentModalProps, PaymentLeg, QuickMovementModal(), QuickMovementModalProps (+8 more)

### Community 18 - "Community 18"
Cohesion: 0.17
Nodes (15): AuthTokenResponse, AuthResult, AuthUseCase, GetMapping, List, OperatorSummary, PostMapping, ResponseEntity (+7 more)

### Community 19 - "Community 19"
Cohesion: 0.18
Nodes (14): AuthContext, AuthContextValue, QuickShiftSwitchModal(), QuickShiftSwitchModalProps, ApiClientError, apiGet(), apiPatch(), apiPost() (+6 more)

### Community 20 - "Community 20"
Cohesion: 0.19
Nodes (14): BASE_DENOMINATIONS, CloseShiftModal(), CloseShiftModalProps, DynamicSelect(), OpenShiftModal(), OpenShiftModalProps, useSettings, useShiftMutations() (+6 more)

### Community 21 - "Community 21"
Cohesion: 0.25
Nodes (13): DynamicSelectProps, useConfigHeaders(), useCreateConfigItem(), useSystemParameters(), useToggleConfigVisibility(), useUpdateConfigItem(), ConfigManagerPage(), configService (+5 more)

### Community 22 - "Community 22"
Cohesion: 0.11
Nodes (18): compilerOptions, allowImportingTsExtensions, isolatedModules, jsx, lib, module, moduleDetection, moduleResolution (+10 more)

### Community 23 - "Community 23"
Cohesion: 0.18
Nodes (12): AppLayout(), AppRouter(), ProtectedShell(), AuthProvider(), useAuth(), LoginPage(), ModulePlaceholderPage(), ModulePlaceholderPageProps (+4 more)

### Community 24 - "Community 24"
Cohesion: 0.21
Nodes (13): CashDashboardView, GetMapping, MovementItemView, PostMapping, RegisterMovementCommand, ResponseEntity, TreasuryUseCase, CashDashboardResponse (+5 more)

### Community 25 - "Community 25"
Cohesion: 0.18
Nodes (10): PausaApplication, ApplicationArguments, ApplicationRunner, Override, PasswordEncoder, String, Transactional, UserRepositoryPort (+2 more)

### Community 26 - "Community 26"
Cohesion: 0.22
Nodes (7): AllocationResult, BigDecimal, List, Test, PaymentAllocationCalculator, PaymentAllocationCalculatorTest, PaymentAttempt

### Community 27 - "Community 27"
Cohesion: 0.29
Nodes (10): ShiftContext, ShiftContextValue, ShiftProvider(), useCurrentShiftQuery(), useCurrentCashQuery(), treasuryService, CurrentShiftResponse, CashDashboardResponse (+2 more)

### Community 28 - "Community 28"
Cohesion: 0.14
Nodes (13): compilerOptions, allowImportingTsExtensions, isolatedModules, lib, module, moduleDetection, moduleResolution, noEmit (+5 more)

### Community 29 - "Community 29"
Cohesion: 0.26
Nodes (5): BigDecimal, RoundingRule, Test, PricingCalculator, PricingCalculatorTest

### Community 30 - "Community 30"
Cohesion: 0.21
Nodes (7): AuthResult, List, Long, OperatorSummary, String, UserSummary, AuthUseCase

### Community 31 - "Community 31"
Cohesion: 0.24
Nodes (7): List, Long, QuickSalePending, ReconcileCommand, ReconcileResult, String, ReconcileQuickSaleUseCase

### Community 32 - "Community 32"
Cohesion: 0.27
Nodes (6): GetMapping, ResponseEntity, Test, HealthResponse, HealthController, HealthControllerTest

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

## Knowledge Gaps
- **241 isolated node(s):** `String`, `OperatorSummary`, `Long`, `UserSummary`, `OperatorSummary` (+236 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **2 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Sale` connect `Community 1` to `Community 0`?**
  _High betweenness centrality (0.064) - this node is a cross-community bridge._
- **Why does `getPrecioLista1()` connect `Community 0` to `Community 5`?**
  _High betweenness centrality (0.042) - this node is a cross-community bridge._
- **Why does `from()` connect `Community 5` to `Community 0`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._
- **What connects `String`, `OperatorSummary`, `Long` to the rest of the system?**
  _241 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.05671466353217749 - nodes in this community are weakly interconnected._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.05423728813559322 - nodes in this community are weakly interconnected._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.06359189378057302 - nodes in this community are weakly interconnected._