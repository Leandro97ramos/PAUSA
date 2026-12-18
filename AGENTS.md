# AGENTS.md — Reglas de Arquitectura y Desarrollo (Proyecto PAUSA)

Este archivo define las reglas obligatorias para trabajar en el monorepo **PAUSA** (gestión de mercadería, punto de venta POS, tesorería, turnos y cuentas corrientes para kioscos y pequeños comercios).

---

## 1. Fuente de Verdad y Flujo de Trabajo
- Antes de implementar cualquier funcionalidad, consultá la documentación técnica en `docs/`:
  - `docs/USER_STORIES.md` (User Stories y Criterios de Aceptación).
  - `docs/01 - Modulos/*.md` (Contratos JSON, componentes y flujos por módulo).
  - `docs/03 - Base de datos/*.md` (Modelo relacional e índices).
  - `docs/04 - Assets/` (Capturas de referencia visual en Figma).
  - `docs/05 - MVP/05.2 Estrategia de Desarrollo y Reglas de Vibe Coding.md` (Orden de Sprints).
- **Alcance acotado:** Implementá únicamente la User Story o tarea solicitada en el prompt actual. No agregues funcionalidades de otros sprints ni botones/flujos fuera de alcance.
- **Orden estricto por historia:** Migración SQL (Flyway) -> Dominio y Casos de Uso -> Controller REST -> Pantalla React.
- **Contrato antes que código:** Si detectás una diferencia entre un `.md` y lo que pide el código, preguntá antes de cambiar nombres de tablas o campos JSON.

---

## 2. Backend (`backend/` — Java 21 + Spring Boot 3 + PostgreSQL)

### Arquitectura Hexagonal Estricta
Cada módulo (`configuracion`, `inventario`, `ventas`, `tesoreria`, `turnos`, `contactos`, `reportes`, `seguridad`) debe respetar estas tres capas:
- **`domain/`**: Entidades de dominio puras, Value Objects, excepciones de negocio y puertos (`in` / `out`). **PROHIBIDO** usar anotaciones de Spring o JPA (`@Entity`, `@Service`, `@Autowired`, `@Transactional`) dentro de `domain/`.
- **`application/`**: Casos de uso (`*UseCase`) que orquestan la lógica, validan reglas de negocio y manejan la frontera transaccional (`@Transactional`).
- **`infrastructure/`**: Adaptadores de entrada (`*Controller`, DTOs de request/response) y adaptadores de salida (`*PersistenceAdapter`, entidades `@Entity`, repositorios JPA, clientes externos como Google Sheets).

### Base de Datos y Tipos de Datos
- **Llaves Primarias y Foráneas:** Unificadas en **`BIGSERIAL` / `BIGINT`** en PostgreSQL y **`Long`** en Java. **PROHIBIDO** usar `UUID` en entidades de negocio o contratos JSON.
- **Dinero y Cantidades:** Usar siempre **`DECIMAL(19,4)`** en PostgreSQL y **`BigDecimal`** en Java. Prohibido usar `double` o `float` para precios, costos, márgenes o stock.
- **Migraciones:** Todo cambio de esquema va en scripts versionados de Flyway (`src/main/resources/db/migration/V{N}__{descripcion}.sql`). No usar `ddl-auto: update` en producción.
- **Multi-local preparado:** Mantener `company_id` en las tablas operativas (operando por defecto con `company_id = 1` en el MVP).
- **Cero `DELETE` físicos:** Nunca eliminar registros con `DELETE` en ventas, productos, configuraciones o movimientos de caja. Usar baja lógica (`visible = false`) o contra-asientos contables de anulación.

---

## 3. Reglas de Negocio Innegociables
1. **Concurrencia de Stock en el POS (sin frenar ventas presenciales):**
   - El descuento de stock al confirmar una venta o conciliación `F10` debe ejecutarse con `UPDATE` atómico en SQL (`stock_actual = stock_actual - :cantidad, version = version + 1, ultima_venta_at = CURRENT_TIMESTAMP`).
   - En ventas presenciales de mostrador, **nunca** bloquear la venta si el stock queda en `<= 0` (solo disparar alerta de auditoría).
   - Usar `@Version` en JPA para prevenir sobrescrituras en ediciones administrativas desde Inventario.
2. **Costo Histórico `O(1)` en Reportes:**
   - Al confirmar cada línea en `detalle_ventas`, copiar obligatoriamente `costo_unitario_historico` desde `productos.precio_costo`. Los reportes de ganancia leen directamente ese snapshot sin cruzar con `historico_precios`.
3. **Motor de Configuraciones de 3 Niveles:**
   - Todos los catálogos dinámicos, listas de billetes rápidos (`BILLETES_RAPIDOS`) y atajos configurables (`ATAJOS_TECLADO`) deben persistirse en `configuracion_tipo` -> `configuracion_cabecera` -> `configuracion_detalle` (con `attribute JSONB`).
   - El catálogo unificado de caja usa `configuracion_tipo = 'CAJA_MOVIMIENTO'` con cabeceras `'MOTIVO_INGRESO'`, `'MOTIVO_EGRESO'` y `'MOTIVO_DEVOLUCION'`.
4. **Seguridad y Turnos:**
   - Ninguna venta o movimiento de caja puede ejecutarse sin un turno en estado `'ABIERTO'` (validar en backend vía interceptor/puerto y resolver `user_id` y `caja_sesion_id` desde el JWT).
   - El Cambio Rápido de Turno permite contraseña/PIN opcional; la advertencia de pendientes al cerrar turno es informativa (no bloqueante); las anulaciones/devoluciones de ventas no requieren clave de supervisor pero exigen motivo y selector explícito de *"Reintegrar al stock"*.
5. **Integración Caja Fuerte (Google Sheets):**
   - Toda extracción o rendición se guarda localmente primero con `sync_status = 'PENDIENTE_SYNC'` y se sincroniza vía OAuth2 con la cuenta personal del comprador usando `retiro_id` como clave de idempotencia.

---

## 4. Frontend (`frontend/` — React + Vite + TypeScript)
- **Navegación Dual:**
  - **Panel Lateral Izquierdo:** Navegación fija de módulos con los atajos configurables (`Alt+V` Ventas, `Alt+S` Inventario, `Alt+C` Tesorería, `Alt+T` Turnos, `Alt+F` Contactos, `Alt+R` Reportes, `Alt+G` Configuración).
  - **Panel Lateral Derecho:** Operativa dinámica del día (ganado en el turno, saldo en efectivo, transferencias y accesos a Historial de Ventas, Artículos Rápidos, Realizar Movimiento `Alt+M`, Control de Cajas y Gestión de Turno). No incluir "Estadísticas" en este panel.
- **Sin catálogos hardcodeados:** Todo selector de marca, categoría, unidad, medio de pago o billete rápido debe consumir `useSettings.ts` y `DynamicSelect.tsx`.
- **Operación por teclado en POS:** Mantener el foco en el input de escáner EAN al cerrar modales (como `Alt+M` o cobro), usar Radio Buttons + botón `Combinar Pagos` para métodos de pago, y conservar el botón `Agregar Promoción` reservado para Fase 2.
- **Protección de vistas:** Respetar permisos granulares por rol/acción (ej. ocultar Reportes BI o columnas configurables como `p. Costo` según configuración/permisos).

---

## 5. Calidad, Git y Verificación
- Antes de dar por terminada una tarea, verificá que el backend compile (`./mvnw test` o `./gradlew test`) y el frontend pase type-check (`npm run build` / `tsc --noEmit`).
- Escribí tests unitarios para lógica crítica: cálculo de las 5 listas de precios con redondeo, descuento atómico de stock, pagos combinados, conciliación `F10` y contra-asientos de caja.
- Formato sugerido de commits por historia: `feat(<modulo>): US-XXX-XX <resumen breve>`.