---
trigger: glob
globs: ["frontend/**"]
description: Convenciones técnicas de React, TypeScript, TailwindCSS, React Query, navegación dual y operación por teclado para PAUSA.
---

# Reglas de Desarrollo Frontend — React & TypeScript

### 3.1. Estructura de Carpetas en `src/`
* `src/app/`: Router principal, `AppLayout.tsx` (navegación dual), `AuthContext` y `ShiftContext`.
* `src/modules/<modulo>/`: `pages/`, `components/`, `hooks/`, `services/` (llamadas Axios/Fetch tipadas) y `types/`.
* `src/shared/`: `components/` (`DynamicSelect.tsx`, `QuickMovementModal.tsx`), `hooks/` (`useSettings.ts`, `useKeyboardShortcuts.ts`) y `utils/` (formateo de moneda ARS y fechas).

### 3.2. Reglas de UI, Teclado y Estado
* **Navegación Dual obligatoria:** Panel Lateral Izquierdo con navegación fija de módulos (atajos configurables desde `useSettings.ts`) y Panel Lateral Derecho con la operativa dinámica del día (ganado en el turno, saldo en efectivo, transferencias y accesos a Historial de Ventas, Artículos Rápidos, Realizar Movimiento `Alt+M`, Control de Cajas y Gestión de Turno — sin incluir "Estadísticas").
* **Cero catálogos hardcodeados:** Todo selector de marca, categoría, unidad, medio de pago o billete rápido (`BILLETES_RAPIDOS`) debe consumir `useSettings.ts` y `DynamicSelect.tsx` (con alta rápida in-situ cuando corresponda).
* **Operación 100% por teclado en POS:** Mantener el foco en el input principal de escáner EAN al abrir y cerrar modales (como `Alt+M` o cobro). Usar Radio Buttons + botón `Combinar Pagos` para métodos de pago, y conservar el botón `Agregar Promoción` reservado para Fase 2.
* **Validación y Estado:** Usar React Query (`@tanstack/react-query`) para estado servidor e invalidación de caché (ej. tras `POST /api/v1/ventas` invalidar caja actual, stock y ventas rápidas), y Zod + React Hook Form para formularios.
* **Verificación:** Ejecutar `npm run build` o `npx tsc --noEmit` antes de dar por cerrada cualquier historia de frontend.
