# Roadmap MVP 2 — Preparación Comercial y Producción (Proyecto PAUSA)

> **Estado base heredado (MVP 1 — `v1.0-mvp`):** Core operativo 100% funcional y aislado multi-kiosco (`company_id` desde JWT), 120/120 tests en verde sobre PostgreSQL 16 real, migraciones `V1`–`V5` selladas e inmutables, POS con footer unificado y lazy load global, Turnos/Jornadas con `empleados` separados de `usuarios`, Inventario completo, Fiados, Caja Fuerte \+ Google Sheets y BI.

### 🎯 Objetivo del MVP 2

- Convertir **PAUSA** de un sistema operativo de mostrador en un **producto SaaS comercializable y listo para producción**, capaz de dar de alta kioscos de forma autónoma, cobrar suscripciones por plan, diferenciar la propuesta de valor con el Catálogo Maestro, respaldar automáticamente los datos y emitir tickets térmicos en mostrador.  
- Mantener la **Arquitectura Hexagonal estricta**, la compatibilidad hacia atrás con las migraciones `V1`–`V5` y el desarrollo por **cortes verticales verificables** (Flyway SQL ⮕ Dominio/UseCase ⮕ REST Controller \+ Tests ⮕ Pantalla React).

---

## 📋 Checklist Maestro de Módulos (MVP 2\)

- [ ] **Sprint 5 — Motor Comercial y Permisos:** \[\[02.1\_suscripciones\_y\_planes\]\] (`V6__planes_y_suscripciones.sql`)  
- [ ] **Sprint 6 — Adquisición Autónoma y Onboarding:** \[\[02.3\_registro\_y\_onboarding\]\] (`V7__registro_y_onboarding.sql`)  
- [ ] **Sprint 7 — Diferenciador Comercial:** \[\[02.4\_catalogo\_maestro\]\] (`V8__catalogo_maestro.sql`)  
- [ ] **Sprint 8 — Resiliencia y Salida a Producción:** \[\[02.5\_backup\_y\_despliegue\]\] (`V9__backup_logs.sql` opcional \+ Docker/HTTPS)  
- [ ] **Sprint 9 — Hardware de Mostrador:** \[\[02.6\_ticket\_termico\]\] (Ticket No Fiscal 58mm/80mm \+ Cierre Z)

---

## 🗺️ Plan de Sprints por Cortes Verticales

Continúa la numeración de `05.2 Estrategia de Desarrollo` (Sprints 0–4 correspondieron al MVP 1).

| Sprint | Foco Principal | Módulo y Alcance | Migración Flyway | Entregable Verificable |
| :---- | :---- | :---- | :---- | :---- |
| **Sprint 5** | Motor de Suscripciones y Feature Flags | **\[\[02.1\_suscripciones\_y\_planes\]\]**: Planes (`TRIAL`, `BASE`, `PRO`, `ONLINE`) con flags en `JSONB`, estados (`TRIAL`, `ACTIVA`, `GRACIA`, `SUSPENDIDA`), guard `@RequiresFeature`, modo solo lectura al vencer, indicadores UI y Panel Privado `SUPER_ADMIN`. | `V6__planes_y_suscripciones.sql` | Un kiosco `BASE` bloquea módulos `PRO` con `403 FEATURE_NOT_IN_PLAN`; `SUPER_ADMIN` renueva/cambia planes desde UI sin tocar SQL. |
| **Sprint 6** | Registro Self-Service y Onboarding | **\[\[02.3\_registro\_y\_onboarding\]\]**: Alta atómica `/registro` con `TRIAL` automático, aceptación trazable de T\&C, asistente de 3 pasos al primer inicio, recuperación de contraseña por email (SMTP \+ token hasheado) y alta de sucursal adicional aislada. | `V7__registro_y_onboarding.sql` | Un kiosco nuevo se registra solo en \<1 min, completa el onboarding y llega a su primera venta; el flujo de reset de clave funciona por email. |
| **Sprint 7** | Catálogo Maestro Comercial | **\[\[02.4\_catalogo\_maestro\]\]**: Columna `elementos.es_maestro`, autocompletado por EAN en `ProductDrawer`, modal "Explorar Catálogo Maestro" para alta en lote ("Arranque en 1 Día"), UX de ficha compartida sin `409` inesperados y curación CSV desde `SUPER_ADMIN`. | `V8__catalogo_maestro.sql` | Al escanear un EAN curado en un kiosco `PRO`, se precargan nombre, marca, categoría, unidad e imagen y el foco salta directo a costo y stock. |
| **Sprint 8** | Backups, Restauración y Deploy Productivo | **\[\[02.5\_backup\_y\_despliegue\]\]**: Backup diario automático (`pg_dump -Fc` \+ retención 7d/4s \+ copia externa R2/S3 o Drive), panel de estado \+ "Exportar mis datos" por `company_id`, script de restauración segura con respaldo previo y `docker-compose.prod.yml` con perfil `prod` \+ HTTPS. | `V9__backup_logs.sql` *(opcional)* | Stack completo levantado con 1 comando, HTTPS activo, seeders `dev`/`demo` deshabilitados y restauración probada en entorno limpio. |
| **Sprint 9** | Ticket Térmico No Fiscal y Cierre Z | **\[\[02.6\_ticket\_termico\]\]**: Plantilla térmica optimizada 58mm / 80mm (`@media print` \+ configuración de cabecera/pie por kiosco), impresión opcional al cobrar en POS, reimpresión desde `/historial` y ticket de Cierre de Turno / Jornada (Cierre Z). | *(Usa `configuracion_detalle` existente)* | Impresión limpia en ticketera térmica 58mm/80mm (sin cortar totales ni romper márgenes) tanto en venta como en cierre de turno. |

---

## 🛠️ Detalle Técnico por Sprint

### Sprint 5 — \[\[02.1\_suscripciones\_y\_planes\]\]

- **Entidades:** `Plan`, `Suscripcion`, `HistorialSuscripcion` (trazabilidad de renovaciones, pagos manuales y suspensiones).  
- **Lógica de Negocio:**  
  - Evaluar permisos de módulo en backend vía `@RequiresFeature("...")` usando el `company_id` del JWT (nunca solo en frontend).  
  - Estados con ciclo de vida claro: `TRIAL` ⮕ `ACTIVA` ⮕ `GRACIA` (5–7 días con aviso no bloqueante) ⮕ `SUSPENDIDA` (bloquea escrituras con `402/403 SUBSCRIPTION_SUSPENDED`, mantiene lectura de datos históricos).  
  - Aislamiento estricto del rol `SUPER_ADMIN` respecto a los roles locales (`ADMIN`/`CAJERO`).  
  - Soporte opcional de licencia firmada (Ed25519 / JWT) para instalaciones locales offline.  
- **🔗 Conexiones (Cross-Module):**  
  - **\[\[01.7 \- Módulo de Configuraciones y Parámetros\]\]**: Muestra estado de plan y límites en Configuración.  
  - **\[\[02.3\_registro\_y\_onboarding\]\]**: El registro crea automáticamente la suscripción `TRIAL`.  
  - **\[\[02.4\_catalogo\_maestro\]\]**: Los endpoints del Catálogo Maestro exigen `@RequiresFeature("CATALOGO_MAESTRO")`.  
- **📉 Contratos de API clave:**  
  - `GET /api/v1/suscripcion/actual`: Plan, vencimiento, estado y mapa de feature flags del kiosco autenticado.  
  - `GET /api/v1/super-admin/kioscos`: Listado filtrable por estado/vencimiento.  
  - `POST /api/v1/super-admin/kioscos/{companyId}/renovar`: Extensión por `N` días con referencia de pago.  
  - `PATCH /api/v1/super-admin/kioscos/{companyId}/plan`: Cambio de plan y overrides de features.

---

### Sprint 6 — \[\[02.3\_registro\_y\_onboarding\]\]

- **Entidades:** `PasswordResetToken`, campos de auditoría legal en `companies` / `usuarios` (`terminos_version`, `terminos_aceptados_at`).  
- **Lógica de Negocio:**  
  - Transacción atómica en `/register-kiosco`: crea `companies`, `usuarios` (`ADMIN` con BCrypt), `empleados` (`ADMIN`), configuraciones mínimas si aplican y suscripción `TRIAL`.  
  - Rate limiting por IP en endpoints públicos (`/register-kiosco`, `/forgot-password`).  
  - `forgot-password` siempre devuelve respuesta genérica para evitar enumeración de cuentas; token hasheado de un solo uso con TTL de 30 min.  
  - Onboarding automático solo si `totalProductos == 0 && totalJornadas == 0`, siempre omitible.  
- **🔗 Conexiones (Cross-Module):**  
  - **\[\[02.1\_suscripciones\_y\_planes\]\]**: Asigna el plan `TRIAL` inicial y respeta límites de sucursales.  
  - **\[\[01.3 \- Módulo de Gestión de Turnos\]\]**: Paso 3 del onboarding abre la primera Jornada Comercial.  
  - **\[\[01.4 \- Módulo de Inventario (Stock)\]\]**: Paso 2 enlaza a alta rápida, CSV o Catálogo Maestro.  
- **📉 Contratos de API clave:**  
  - `POST /api/v1/auth/register-kiosco`: Alta self-service \+ emisión de JWT.  
  - `GET /api/v1/onboarding/estado`: Progreso dinámico de los 3 pasos.  
  - `POST /api/v1/auth/forgot-password` y `POST /api/v1/auth/reset-password`: Recuperación segura por email.

---

### Sprint 7 — \[\[02.4\_catalogo\_maestro\]\]

- **Entidades:** Extensión de `elementos` (`es_maestro BOOLEAN NOT NULL DEFAULT FALSE`).  
- **Lógica de Negocio:**  
  - Códigos internos genéricos (`INT-{companyId}-...`) jamás pueden marcarse como `es_maestro = TRUE`.  
  - Toda ficha `es_maestro = TRUE` exige que `marca_id`, `categoria_id` y `unidad_medida_id` referencien ítems globales (`company_id IS NULL`) de `configuracion_detalle`.  
  - Incorporación en lote crea filas en `productos` para el `company_id` actual con `stock_actual = 0` y `precio_costo = 0` (filtrables luego con "Sin precio").  
  - En `ProductDrawer.tsx`, si `elementoCompartido == true`, los campos globales quedan en solo lectura con insignia "Catálogo Maestro" y solo se editan los datos propios del local (evitando `409 INV_SHARED_ELEMENT_IMMUTABLE`).  
- **🔗 Conexiones (Cross-Module):**  
  - **\[\[01.4 \- Módulo de Inventario (Stock)\]\]**: `ProductDrawer` y listado de Inventario.  
  - **\[\[02.1\_suscripciones\_y\_planes\]\]**: Controlado por `@RequiresFeature("CATALOGO_MAESTRO")`.  
- **📉 Contratos de API clave:**  
  - `GET /api/v1/catalogo-maestro/buscar?codigoBarras={ean}`: Autocompletado instantáneo por EAN.  
  - `GET /api/v1/catalogo-maestro/explorar?q=&categoriaId=&marcaId=&page=&size=`: Catálogo paginado excluyendo ítems ya presentes en el local.  
  - `POST /api/v1/catalogo-maestro/incorporar-lote`: Alta masiva en `productos` del kiosco.  
  - `POST /api/v1/super-admin/catalogo-maestro/importar-csv`: Curación masiva por `SUPER_ADMIN`.

---

### Sprint 8 — \[\[02.5\_backup\_y\_despliegue\]\]

- **Entidades / Artefactos:** `BackupLog` (`V9__backup_logs.sql` opcional), scripts `backup_db.sh` y `restore_backup.sh`, `docker-compose.prod.yml`, configuración de Nginx/Caddy \+ HTTPS, `application-prod.yml`.  
- **Lógica de Negocio:**  
  - Backup diario automático (04:00 AM) con `pg_dump -Fc`, validación de integridad (`pg_restore --list`), checksum SHA-256, retención `7 diarias + 4 semanales` y copia externa (R2/S3 o Drive).  
  - Restauración siempre exige confirmación explícita y genera primero un backup preventivo del estado actual antes de sobrescribir.  
  - En SaaS multi-tenant, el dueño de kiosco **nunca** accede al dump global; usa "Exportar mis datos" (ZIP/CSV filtrado estrictamente por su `company_id`).  
  - En perfil `prod`: todos los seeders `dev`/`demo` quedan apagados, `JWT_SECRET` es obligatorio por env var y CORS restringido al dominio productivo.  
- **🔗 Conexiones (Cross-Module):**  
  - **\[\[02.1\_suscripciones\_y\_planes\]\]**: Panel de backups globales vive bajo `SUPER_ADMIN`; exportación propia disponible para `ADMIN` del kiosco.  
- **📉 Contratos de API clave:**  
  - `GET /api/v1/super-admin/backups` y `POST /api/v1/super-admin/backups/ejecutar`: Historial y disparo manual.  
  - `GET /api/v1/exportar/mis-datos`: Descarga ZIP/CSV aislada por `company_id`.  
  - `GET /actuator/health`: Healthcheck productivo para Docker.

---

### Sprint 9 — \[\[02.6\_ticket\_termico\]\]

- **Entidades / Configuración:** Parámetros en `configuracion_detalle` (cabecera del local, dirección/teléfono, mensaje al pie, ancho de papel `58mm` / `80mm`, auto-impresión tras cobrar).  
- **Lógica de Negocio:**  
  - Comprobante **explicitamente No Fiscal** ("Documento no válido como factura") con detalle de ítems, subtotales, descuento, medio(s) de pago, vuelto y fecha/hora/empleado.  
  - Ticket de **Cierre de Turno / Jornada (Cierre Z)** con totales por medio de pago, movimientos de caja, arqueo declarado vs. esperado y diferencia.  
  - Renderizado limpio por `@media print` en navegador (cero dependencias de drivers propietarios) con opción de reimpresión desde `/historial`.  
- **🔗 Conexiones (Cross-Module):**  
  - **\[\[01.1 \- Módulo de Ventas (POS)\]\]**: Botón / opción de imprimir al confirmar cobro y reimpresión en `/historial`.  
  - **\[\[01.3 \- Módulo de Gestión de Turnos\]\]**: Impresión de comprobante al cerrar turno o jornada.  
  - **\[\[01.7 \- Módulo de Configuraciones y Parámetros\]\]**: Personalización de encabezado, pie y ancho de rollo.  
- **📉 Contratos de API clave:**  
  - Reutiliza `GET /api/v1/ventas/{id}` y `GET /api/v1/turnos/{id}/resumen` (o snapshot enriquecido) \+ `GET /api/v1/configuraciones` para datos del local.

---

## 🔒 Reglas de Oro e Invariantes para el MVP 2

1. **Inmutabilidad de Migraciones MVP 1:** Prohibido editar `V1`–`V5`. Todo cambio de esquema del MVP 2 entra exclusivamente a partir de `V6`.  
2. **Estándar de Datos:** Todas las tablas nuevas usan `BIGSERIAL`/`BIGINT` (`Long`), montos en `DECIMAL(19,4)` (`BigDecimal`) y cero `DELETE` físico.  
3. **Aislamiento Multi-Tenant Estricto:** Todo endpoint de negocio deriva `company_id` del JWT. Los endpoints `SUPER_ADMIN` viven bajo `/api/v1/super-admin/**` y devuelven `403` ante cualquier cuenta de kiosco.  
4. **Arquitectura Hexagonal \+ Vibe Coding Disciplinado:** Un solo User Story por prompt, Backend probado antes de Frontend, commits atómicos por historia (`feat(suscripciones): US-SUS-01 ...`) y cobertura de tests en las reglas críticas (feature flags, aislamiento `SUPER_ADMIN`, registro atómico, catálogo maestro y exportación filtrada por `company_id`).

---

## ⏸️ Alcance Diferido / Post-MVP 2

- **Módulo `02.2` — Control de Acceso en Mostrador por PIN de Supervisor:** Documentado en la planificación general, queda pausado como iteración opcional posterior a los 5 módulos núcleo de este roadmap.  
- **Cobro Automático de Suscripciones (Webhooks Mercado Pago):** En MVP 2 la renovación se gestiona desde el Panel `SUPER_ADMIN` con referencia de pago; la automatización por webhook entra en la etapa siguiente una vez validados los primeros clientes pagos.  
- **PAUSA Online (Tienda Web Take Away \+ Red Local de Motomandados):** Fase comercial posterior (Plan `ONLINE`), ya contemplada como flag en `V6`.