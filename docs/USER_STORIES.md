# **Catálogo de User Stories y Criterios de Aceptación — Proyecto PAUSA (Gestión de Productos y Kiosco)**

**Carpeta raíz del proyecto:** [PAUSA - gestion kiosco](https://drive.google.com/drive/folders/1T35CuPO5iuiZOWiwiuhL-ACj7p2uAK6l)

Este documento consolida, refina y estructura las Historias de Usuario (User Stories) bajo el formato estándar (Como \[rol], quiero \[objetivo/funcionalidad], para \[beneficio/valor de negocio]) junto con sus Criterios de Aceptación (Given / When / Then y checklist de validación) para cada uno de los archivos relevados en el repositorio del proyecto **PAUSA**.

# **Resumen de Archivos Relevados en Google Drive**

|Carpeta|Archivo|Estado en Drive|Rol en el Backlog|
|-|-|-|-|
|01 - Modulos|[Borrador 'casos de uso'.md](https://drive.google.com/file/d/13MOAonjgqSAyL-VGSKhIcsDxWyefRn41/view?usp=drivesdk)|Con contenido (2.17 KB)|Borrador inicial de historias de venta, inventario, precios, variantes y turnos|
|00 - Proyecto - visión general|[Proyecto Pausa - Visión General.md](https://drive.google.com/file/d/14DPD7neePGmvk8P3U0mKm--zKeQ6rP85/view?usp=drivesdk)|Con contenido (4.63 KB)|Épicas transversales, propuesta de valor, seguridad, integraciones y MVP|
|01 - Modulos|[01.1 - Módulo de Ventas (POS).md](https://drive.google.com/file/d/1zcjzMepYXbR2iK-3onNZg4T4IHF4z8kO/view?usp=drivesdk)|Con contenido (4.29 KB)|Cobro de alta velocidad, pestañas, F10, pagos combinados y buscador POS|
|01 - Modulos|[01.4 - Módulo de Inventario (Stock).md](https://drive.google.com/file/d/1eJF1XM1rDaebZlsfnJfhBei1eWKBDrIl/view?usp=drivesdk)|Con contenido (4.64 KB)|ABM maestro de artículos, costos, márgenes, alertas de stock y acciones masivas|
|01 - Modulos|[01.7 - Módulo de Configuraciones y Parámetros.md](https://drive.google.com/file/d/1CjshQO5DIx8l1WjT6VGv1OYw-X1j4VM7/view?usp=drivesdk)|Con contenido (3.73 KB)|Gestor de catálogos dinámicos, parámetros de sistema y selector reutilizable|
|03 - Base de datos|[Tablas de Producto.md](https://drive.google.com/file/d/1vaIF4DATQKQFRVReoVW3rM4kPGRWxFVR/view?usp=drivesdk)|Con contenido (2.82 KB)|Arquitectura Maestro-Instancia (`elementos`, `productos`, `productos\_precios`)|
|03 - Base de datos|[Tablas de Configuración.md](https://drive.google.com/file/d/10XShyNOOEamAOksuf3mxcZRpOMG9ZWcj/view?usp=drivesdk)|Con contenido (2.99 KB)|Jerarquía de 3 niveles (`configuracion\_tipo`, `cabecera`, `detalle`), JSONB e índices|
|05 - MVP|[05.1 Roadmap MVP 1 - Ciclo de Vida del Producto.md](https://drive.google.com/file/d/1Nnq-lSnNPb4dnU16ciOfG1D3RGqQ1Zx0/view?usp=drivesdk)|Con contenido (1.46 KB)|Contratos API del Sprint 1, unicidad EAN, auditoría y valorización de stock|
|01 - Modulos|6 archivos de módulos (01.2, 01.3, 01.5, 01.6, 01.8, 01.9)|Con contenido completo|User Stories y Criterios de Aceptación detallados para Tesorería, Turnos, Contactos, Reportes, Movimientos Rápidos y Caja Fuerte|

# **1. Visión General del Proyecto (00)**

Archivo fuente: [Proyecto Pausa - Visión General.md](https://drive.google.com/file/d/14DPD7neePGmvk8P3U0mKm--zKeQ6rP85/view?usp=drivesdk) en [00 - Proyecto - visión general](https://drive.google.com/drive/folders/1sOLGwb4APJ9PrBoptBlGd5SxGzrWipc4).

## **US-VIS-00: Épica General del Ecosistema PAUSA**

* **Como** dueño de un kiosco o pequeño comercio,
* **quiero** gestionar mi catálogo, ventas de mostrador, tesorería con sincronización en Google Sheets, cuentas corrientes ("fiados") y permisos de empleados en una única plataforma ágil,
* **para** proteger mis márgenes frente a la inflación, evitar descontrol financiero y escalar hacia canales digitales (Marketplace y WhatsApp).

## **US-VIS-01: Control de accesos y permisos granulares por módulo y acción**

* **Como** propietario o administrador del comercio,
* **quiero** configurar permisos granulares por rol y por usuario tanto a nivel de pantalla/módulo como a nivel de acción específica,
* **para** permitir que un vendedor opere el POS y cobre, pero impedirle eliminar productos, ver reportes de ganancia neta o reducir precios sin autorización.
* **Criterios de Aceptación:**

  1. El administrador puede habilitar o restringir el acceso a cada módulo completo (Inventario, POS, Tesorería, Turnos, Contactos/Fiados, Reportes, Configuraciones, Caja Fuerte) por usuario.
* Dentro del POS e Inventario, las acciones sensibles (eliminar\_producto, modificar\_precio\_en\_venta, aplicar\_descuento, ver\_rentabilidad) validan el permiso puntual del usuario activo.

  1. Si un vendedor sin permiso intenta ejecutar una acción restringida, el sistema bloquea la operación o solicita autorización.

## **US-VIS-02: Preparación de conectores de Ecosistema (Marketplace, WhatsApp y Logística)**

* **Como** comerciante suscripto al ecosistema PAUSA,

  1. **quiero** que mi catálogo local exponga stock y precios vigentes mediante contratos desacoplados hacia una tienda online/WhatsApp y permita recibir catálogos de proveedores,
* **para** expandir mis ventas fuera del mostrador sin duplicar la carga administrativa.
* **Criterios de Aceptación:**

  1. Los productos marcados con visible: true exponen su stock y precio vigente mediante puertos de arquitectura hexagonal listos para E-commerce y WhatsApp.

## **US-VIS-03: Arquitectura de Navegación Dual (Menú Izquierdo + Panel Dinámico del Día) y Mapa Oficial de Atajos**

* **Como** operador del kiosco,
* **quiero** contar con una barra lateral izquierda fija para navegar entre los módulos principales usando los atajos oficiales de las User Stories, y un panel lateral derecho dedicado exclusivamente a la operativa dinámica del día en curso,
* **para** cambiar de módulo sin usar el mouse y monitorear en vivo el estado de mi turno sin salir de la pantalla principal.
* **Criterios de Aceptación:**

  1. **Panel Lateral Izquierdo (Navegación de la Aplicación):** Incluye únicamente los módulos estructurales con los atajos oficiales: Ventas (Alt+V), Inventario (Alt+S), Tesorería (Alt+C), Turnos (Alt+T), Contactos (Alt+F), Reportes (Alt+R) y Configuración (Alt+G). (Se descartan los atajos antiguos de Figma como Alt+P y Alt+A).
  2. **Panel Lateral Derecho (Operativa Dinámica del Día):** Muestra en tiempo real lo ganado en el turno actual, el saldo en Caja Efectivo, el total en Transferencias y accesos directos a: Historial de Ventas, Historial de Artículos Rápidos, Realizar Movimiento (Alt+M), Control de Cajas (Local / Externa) y Gestión de Turno. Se elimina "Estadísticas" del panel derecho por estar cubierto en Reportes del menú izquierdo.

# **2. Módulo 01.1 — Ventas (POS)**

Archivos fuente: [01.1 - Módulo de Ventas (POS).md](https://drive.google.com/file/d/19vPNzjHs9ThOhg8oY2CkJ-9-uIrB31Eq/view?usp=drivesdk) y [Borrador 'casos de uso'.md](https://drive.google.com/file/d/13MOAonjgqSAyL-VGSKhIcsDxWyefRn41/view?usp=drivesdk).

## **US-POS-00: Historia Principal del Punto de Venta**

* **Como** cajero/vendedor de mostrador,
* **quiero** operar una pantalla de ventas 100% manejable por teclado (F1-F10) para vender artículos catalogados, gestionar múltiples pestañas simultáneas, registrar ventas rápidas (F10), cobrar con pagos combinados, calcular vueltos y procesar anulaciones o reembolsos,
* **para** despachar clientes en segundos sin usar el mouse y mantener la trazabilidad exacta del stock y la caja.

## **US-POS-01: Venta de artículo catalogado por escáner EAN o buscador, edición de ítem y confirmación de venta**

* **Como** vendedor en el POS,
* **quiero** agregar productos catalogados al carrito escaneando su código de barras (o seleccionándolos desde el buscador), ajustar su cantidad, modificar su precio unitario o descuento (si tengo permiso), seleccionar cliente/comprobante y confirmar la venta,
* **para** cobrar artículos del inventario en segundos descontando automáticamente el stock y guardando su costo histórico.
* **Criterios de Aceptación:**
* Al escanear un código EAN válido en el input principal, el artículo se suma inmediatamente a ProductTable.tsx con el precio de la lista activa (Lista 1 por defecto); si ya existía en el carrito, incrementa su cantidad en 1.

  1. En cada fila de ProductTable.tsx, el vendedor puede ajustar la cantidad, quitar el ítem o editar su precio/descuento unitario (validando permisos del usuario activo).
  2. Antes de cerrar la operación, permite asociar opcionalmente un cliente y el tipo de comprobante.
  3. Al confirmar (POST /api/v1/ventas), ProcessSaleUseCase.java persiste ventas y detalle\_ventas con el snapshot inmutable costo\_unitario\_historico, actualiza ultima\_venta\_at y descuenta de forma atómica el stock\_actual mediante InventoryUpdateAdapter.java.

## **US-POS-02: Gestión de ventas simultáneas mediante pestañas (Tabs) y atajos F1-F10**

* **Como** vendedor en hora pico,
* **quiero** abrir, pausar y alternar entre múltiples pestañas de venta mediante atajos de teclado (F1 a F10),
* **para** atender a un nuevo cliente mientras otro busca dinero o decide su compra sin perder los productos ya escaneados.
* **Criterios de Aceptación:**

  1. POSContainer.tsx mantiene múltiples carritos independientes en pestañas numeradas.
  2. El vendedor puede crear una pestaña, cambiar de pestaña activa y finalizar la venta íntegramente con el teclado.
  3. Cada pestaña conserva sus propios ítems, lista de precios seleccionada, cliente vinculado y descuentos.

## **US-POS-03: Buscador global predictivo (máx. 10 resultados) y Árbol de Variantes por teclado**

* **Como** vendedor en el POS,
* **quiero** buscar productos por código, detalle, marca o familia visualizando hasta 10 resultados por página (SearchProductModal.tsx) y desplegar con un atajo de teclado un Árbol de Variantes cuando un producto tenga múltiples sabores del mismo precio (ej. Lays 90gr),
* **para** encontrar y seleccionar la variante exacta desde el teclado sin saturación visual.
* **Criterios de Aceptación:**

  1. El buscador filtra en tiempo real y limita la vista a un máximo de 10 artículos por página con paginación por teclado.
  2. Los productos con sabores/variantes agrupadas muestran un botón y atajo de "Árbol de Variantes" que despliega tarjetas visuales (cards) con el stock de cada sabor.
  3. Al elegir la variante con el teclado, se agrega al carrito el elemento específico para descontar el stock del sabor correcto.
  4. Las columnas visibles en el buscador del POS (por ejemplo, mostrar u ocultar p. Costo) son configurables mediante parámetros en el Módulo 01.7.

## **US-POS-04: Venta Rápida al vuelo (F10) y conciliación posterior en N productos o como "Venta Suelta"**

* **Como** vendedor o encargado de inventario,
* **quiero** presionar F10 para vender un artículo fuera de catálogo ingresando solo descripción y precio (QuickItemModal.tsx), dejando la transacción en espera con su saldo original (ej. $3.500) para cerrarla luego como "Venta Suelta" o imputarle el valor de 1 a N productos reales (ej. Caramelos $1.000 + Turrón $1.000 + Chicles $1.500),
* **para** no frenar la fila en el mostrador y luego descontar el stock e imputar el costo real de los productos entregados.
* **Criterios de Aceptación:**

  1. Al presionar F10, se abre el modal rápido con foco en Descripción y Precio, enviando es\_rapido: true en la venta.
  2. El ingreso impacta en la caja del turno actual y crea un registro en ventas\_rapidas\_pendientes con monto\_original = 3500.00, saldo\_pendiente = 3500.00 y estado = 'EN\_ESPERA'.
  3. En el Historial de Artículos Rápidos se muestra la columna Estado ('En espera', 'Conciliado', 'Venta Suelta') con un filtro rápido de 'Pendientes'. Al abrir la conciliación (QuickSaleReconciliationModal.tsx), la cabecera muestra el Monto Original, resalta el Resto ($0 en verde o exceso en rojo) y ofrece los botones finales 'Confirmar Conciliación' y 'Dejar como Venta Suelta'.
  4. Al llegar saldo\_pendiente a $0 (POST /api/v1/ventas/rapidas/{id}/conciliar), pasa a estado 'CONCILIADA', descuenta el stock\_actual de los N productos y guarda su costo histórico.

## **US-POS-05: Procesamiento de Pagos Combinados y confirmación de acreditación digital**

* **Como** vendedor,
* **quiero** desglosar el pago de una venta en múltiples métodos sucesivos (CombinedPaymentModal.tsx) y verificar en pantalla cuándo se acredita un pago electrónico (Transferencia/QR),
* **para** cobrar según la disponibilidad del cliente sin errores de arqueo ni entregas sin pago acreditado.
* **Criterios de Aceptación:**

  1. Al ingresar un pago parcial (ej. EFECTIVO: $1000 sobre un total de $1800), el modal resta ese importe y precarga el saldo pendiente ($800) para el siguiente método.
  2. No permite confirmar la venta hasta que la suma de pagos\[] cubra el total (salvo imputación a Cuenta Corriente).
  3. En pagos electrónicos, muestra la confirmación de acreditación y persiste cada tramo en pagos\_venta.
  4. En la pantalla principal del POS, la selección del método de pago principal utiliza Radio Buttons para agilizar el cobro en un clic/tecla, complementados por el botón 'Combinar Pagos' para desglosar en múltiples métodos.

## **US-POS-06: Selección de Lista de Precios (1 a 5) y Calculadora de Vuelto con botones rápidos**

* **Como** vendedor,
* **quiero** alternar entre las 5 listas de precios antes de cerrar la venta y visualizar el vuelto exacto al ingresar el monto recibido o pulsar botones rápidos de billetes (ChangeCalculator.tsx),
* **para** aplicar la tarifa correcta y entregar el cambio sin errores mentales.
* **Criterios de Aceptación:**

  1. Si hay más de una lista de precios activa (1 a 5), el vendedor puede alternar entre ellas desde la cabecera del POS recalculando los subtotales al instante (si solo hay una lista activa, el selector puede permanecer oculto); el botón 'Agregar Promoción' se conserva visible en la interfaz como acceso reservado para Fase 2.
  2. El modal de Cálculo de Vuelto muestra botones de acceso rápido con denominaciones de billetes configurables como parámetro en el Módulo 01.7 (para agregar billetes nuevos o quitar los que salgan de circulación) y calcula Vuelto = Monto Entregado - Total Efectivo, destacando el botón Confirmar separado de Cancelar.

## **US-POS-07: Anulación total de venta y Reembolso puntual de artículo (sin clave de supervisor)**

* **Como** vendedor en el POS,
* **quiero** anular un ticket completo o reembolsar uno o más artículos específicos (indicando la cantidad devuelta por línea) sin requerir clave de supervisor, ingresando un Motivo de Devolución obligatorio y eligiendo mediante un selector si las unidades vuelven o no al stock,
* **para** resolver devoluciones y reembolsos rápidamente en mostrador dejando constancia en el historial y evitando reingresar mercadería dañada o vencida.
* **Criterios de Aceptación:**

  1. Desde el Historial de Ventas (ReturnSaleModal.tsx), el vendedor puede usar el botón de anulación total de la venta o, al expandir el detalle de productos del ticket, accionar el botón 'Devolver' en una fila puntual para reembolsar cantidades parciales por artículo (detalle\_venta\_id).
* No solicita PIN de supervisor, pero registra obligatoriamente en devoluciones\_venta: user\_id, turno\_id, fecha\_hora, motivo\_devolucion\_config\_id (bajo cabecera 'MOTIVO\_DEVOLUCION') y monto\_devuelto.  
2. Incluye el selector "¿Reintegrar al stock?": solo si el usuario lo selecciona se suma la cantidad devuelta a productos.stock\_actual; si no lo selecciona, el stock no se modifica.  
3. Al confirmar (POST /api/v1/ventas/{id}/devolucion), registra automáticamente el egreso de efectivo en caja\_movimientos o el ABONO compensatorio en la Cuenta Corriente del cliente.

# **3. Módulo 01.2 — Tesorería (Caja y Movimientos)**

Archivo fuente: [01.2 - Módulo de Tesorería (Caja y Movimientos).md](https://drive.google.com/file/d/1iIlb9prJHlGRDNVDLPsfjrlWKb3Ss1Qs/view?usp=drivesdk).

## **US-TES-00: Historia Principal de Tesorería**

* **Como** responsable de caja o dueño del local,
* **quiero** acceder mediante Alt + C a un Dashboard de Tesorería que gestione la sesión de caja (caja\_sesiones), muestre en tiempo real los KPIs de efectivo y registre los movimientos manuales (caja\_movimientos),
* **para** mantener coherencia entre los billetes físicos en el cajón y los registros del software.

## **US-TES-01: Dashboard de Caja Actual en tiempo real y Tabla de Movimientos Diarios (Alt + C)**

* **Como** cajero o encargado de turno,
* **quiero** ingresar con Alt + C a TreasuryDashboard.tsx para visualizar los KPIs (Saldo Inicial, Total Ingresos, Total Egresos, Efectivo Teórico Esperado) y la tabla cronológica del turno,
* **para** conocer al instante cuánto efectivo teórico debe haber en el cajón.
* **Criterios de Aceptación:**

  1. useTreasury.ts calcula en tiempo real: Efectivo Teórico Esperado = Saldo Inicial + Total Ingresos (Ventas + Extras) - Total Egresos.
  2. La tabla muestra las ventas del POS agrupadas como resumen consolidado y detalla cada movimiento manual de caja\_movimientos.
  3. Incluye botones rápidos para \[ + Ingreso Extra ], \[ - Registrar Gasto ] y \[ Retiro a Caja Fuerte ].

## **US-TES-02: Registro de ingresos y egresos de caja validados contra saldo disponible (POST /api/v1/tesoreria/movimientos)**

* **Como** responsable de caja,
* **quiero** registrar ingresos o egresos vinculados al catálogo 'CAJA\_MOVIMIENTO' con su motivo, descripción y comprobante (referencia\_externa),
* **para** justificar cada entrada o salida de billetes que no provenga de una venta directa.
* **Criterios de Aceptación:**

  1. MovementModal.tsx cambia de color según sea Ingreso (Verde, es\_ingreso: true) o Egreso (Rojo, es\_ingreso: false).
  2. ConfigIntegrationAdapter.java valida que tipo\_movimiento\_config\_id pertenezca a 'CAJA\_MOVIMIENTO'.
  3. RegisterMovementUseCase.java impide registrar un egreso mayor al efectivo disponible en la caja\_sesion\_id activa.

## **US-TES-03: Ciclo de estados de la sesión de caja (ABIERTA, CERRADA, DESCUADRADA)**

* **Como** administrador,
* **quiero** que cada sesión en caja\_sesiones compare el saldo\_final\_teorico con el saldo\_final\_real contado al cierre y determine su estado ('ABIERTA', 'CERRADA', 'DESCUADRADA'),
* **para** auditar de inmediato cualquier turno que cierre con diferencias de dinero.
* **Criterios de Aceptación:**

  1. Si al cerrar la caja saldo\_final\_real difiere de saldo\_final\_teorico, el estado queda registrado como 'DESCUADRADA'.

# **4. Módulo 01.3 — Gestión de Turnos**

## **US-TES-04: Conciliación por Medio de Pago en el Dashboard y Cierre de Caja**

* **Como** responsable de caja o dueño del local,
* **quiero** visualizar en TreasuryDashboard.tsx y en el resumen de cierre los totales recaudados discriminados por cada medio de pago (Efectivo, Transferencia, QR/Billetera, Débito, Crédito y Fiado),
* **para** contrastar los cobros electrónicos contra el posnet y la billetera virtual del comercio antes de cerrar el turno.
* **Criterios de Aceptación:**

  1. El Dashboard de Tesorería muestra un desglose por cada metodo\_pago\_config\_id registrado en pagos\_venta durante la caja\_sesion\_id activa.
  2. Separa claramente el "Efectivo Físico en Cajón" (que se arquea contando billetes) de los "Medios Digitales y Cuenta Corriente" (que se concilian por acreditación).
  3. Permite al cajero marcar o confirmar la verificación de los totales digitales al momento del cierre.

## **US-TES-05: Registro del efectivo contado (ingreso manual directo o arqueo asistido opcional por billetes)**

* **Como** cajero al momento de realizar un arqueo parcial o cierre de caja,
* **quiero** poder elegir entre ingresar manualmente el monto total contado en efectivo o utilizar una calculadora opcional por denominación de billetes y monedas (ej. $10.000, $2.000, $1.000, $500, $200, $100),
* **para** agilizar el cierre cuando ya tengo el total contado o evitar errores de suma manual cuando prefiero contar por valor de billete.
* **Criterios de Aceptación:**

  1. El formulario de arqueo/cierre ofrece dos modalidades intercambiables: **Ingreso manual directo** (campo numérico único para escribir el saldo\_final\_real) y **Conteo asistido por billetes** (opcional, desplegable o pestaña).
  2. Si el cajero elige el conteo asistido, el sistema presenta las denominaciones vigentes ordenadas de mayor a menor, calcula en tiempo real Subtotal = Denominación \* Cantidad, completa automáticamente el saldo\_final\_real y guarda el desglose junto al cierre de la caja\_sesion\_id.
  3. Si el cajero elige el ingreso manual directo, puede confirmar el cierre escribiendo únicamente el importe total contado sin obligación de cargar el desglose por billetes.

## **US-TES-06: Anulación o reversión de movimientos manuales erróneos mediante contra-asiento**

* **Como** cajero o encargado de turno,
* **quiero** anular un movimiento manual de caja cargado por error (ej. monto o motivo equivocado en US-TES-02) ingresando un motivo de anulación obligatorio,
* **para** corregir el saldo teórico de la caja sin borrar físicamente el registro original y mantener la trazabilidad contable.
* **Criterios de Aceptación:**

  1. Ningún movimiento en caja\_movimientos puede eliminarse con DELETE físico.
  2. Al anular un movimiento dentro de la sesión 'ABIERTA', el sistema marca el movimiento original como anulado y genera automáticamente un contra-movimiento inverso (si era egreso, genera un ingreso por el mismo monto y viceversa) vinculado al original, registrando user\_id, fecha\_hora y motivo.
  3. Recalcula al instante el Efectivo Teórico Esperado en TreasuryDashboard.tsx.

## **US-TES-07: Historial de sesiones de caja y gestión de diferencias (DESCUADRADA)**

* **Como** dueño o administrador del kiosco,
* **quiero** consultar el historial de todas las sesiones de caja pasadas filtrando por fecha, usuario o estado ('CERRADA', 'DESCUADRADA'), visualizar el detalle completo de movimientos de cada sesión y registrar una nota de justificación o ajuste sobre sesiones descuadradas,
* **para** auditar sobrantes o faltantes de dinero y dar cierre administrativo a las diferencias detectadas.
* **Criterios de Aceptación:**

  1. La vista de historial lista cada caja\_sesion con turno asociado, cajero responsable, saldo\_inicial, saldo\_final\_teorico, saldo\_final\_real, diferencia (Real - Teórico) y estado.
  2. Permite filtrar directamente por estado = 'DESCUADRADA' y abrir el detalle cronológico de ventas resumidas, movimientos manuales y retiros a Caja Fuerte de esa sesión.
  3. El administrador puede registrar una observación de auditoría o marcar la diferencia como revisada/justificada dejando constancia de su user\_id y fecha.

Archivos fuente: [01.3 - Módulo de Gestión de Turnos.md](https://drive.google.com/file/d/1zoWab5v0k_Ea9QQJocg0xWMCzZzZizoi/view?usp=drivesdk) y [Borrador 'casos de uso'.md](https://drive.google.com/file/d/13MOAonjgqSAyL-VGSKhIcsDxWyefRn41/view?usp=drivesdk).

## **US-TUR-00: Historia Principal de Gestión de Turnos**

* **Como** operador o administrador del kiosco,
* **quiero** gestionar la apertura, cambio rápido y cierre de turnos (Alt + T) tipificados dinámicamente ('TIPO\_TURNO'), bloqueando el uso del POS y Tesorería cuando no exista un turno 'ABIERTO',
* **para** delimitar la responsabilidad comercial, horaria y financiera de cada empleado.

## **US-TUR-01: Apertura de turno con Fondo de Caja Inicial y bloqueo sin turno activo (POST /api/v1/turnos/abrir)**

* **Como** cajero entrante,
* **quiero** abrir mi turno en OpenShiftModal.tsx confirmando mi usuario, el tipo de turno, el fondo\_caja\_inicial y observaciones iniciales,
* **para** habilitar el punto de venta y crear la sesión de caja vinculada 1 a 1 en Tesorería.
* **Criterios de Aceptación:**

  1. ShiftContext.tsx bloquea las rutas operativas en React si no hay turno abierto, y AuthInterceptor.java rechaza con HTTP 403 Forbidden cualquier petición al POS sin turno 'ABIERTO'.
  2. Shift.java valida que un usuario no pueda abrir un turno si ya tiene otro abierto en la misma sucursal.
  3. GET /api/v1/turnos/actual retorna turno\_id, estado, usuario, tipo\_turno, horas\_transcurridas y caja\_sesion\_id.

## **US-TUR-02: Cambio Rápido de Turno (Fast Shift Change) con contraseña y conteo de horas**

* **Como** operador del kiosco en hora pico,
* **quiero** realizar un relevo de turno dinámico ingresando mi usuario (con contraseña/PIN opcional para agilizar el relevo en hora pico) sin cerrar la sesión ni las pestañas activas de la PC,
* **para** registrar el conteo exacto de horas trabajadas y el arqueo parcial sin frenar la atención en mostrador.
* **Criterios de Aceptación:**

  1. Permite seleccionar el operador entrante y, de forma opcional (según configuración o agilidad en mostrador), validar su contraseña/PIN en el acto.
  2. Registra la hora de salida del operador saliente, calcula sus horas trabajadas, realiza el arqueo rápido y asigna las nuevas operaciones al nuevo turno\_id.

## **US-TUR-03: Cierre de turno con Arqueo de Caja e Historial de Auditoría**

* **Como** cajero saliente o administrador,
* **quiero** cerrar el turno en CloseShiftModal.tsx declarando el efectivo físico (arqueo visible estándar; el Arqueo Ciego queda descartado de momento) antes de emitir el resumen, y consultar en ShiftHistoryPage.tsx los turnos históricos,
* **para** finalizar formalmente la sesión de caja y auditar horarios y diferencias (faltantes/sobrantes).
* **Criterios de Aceptación:**

  1. Al cerrar el turno, el sistema muestra el resumen del turno y solicita confirmar el conteo de efectivo físico (ingreso manual directo o calculadora opcional por billetes según US-TES-05).
  2. ShiftManagementUseCase.java invoca a TreasuryPort para cerrar la caja\_sesion vinculada en el Módulo 01.2.

## **US-TUR-04: Validación de pendientes operativos antes del cierre de turno**

* **Como** cajero saliente al iniciar el cierre en CloseShiftModal.tsx,
* **quiero** que el sistema verifique si quedaron pestañas de venta abiertas sin cobrar en el POS o Ventas Rápidas (F10) en estado 'EN\_ESPERA' sin conciliar,
* **para** evitar cerrar el turno con ventas inconclusas o artículos F10 sin resolver que distorsionen el arqueo y el stock.
* **Criterios de Aceptación:**

  1. Antes de habilitar la confirmación del cierre, el sistema detecta si existen pestañas activas con ítems en POSContainer.tsx o registros propios en ventas\_rapidas\_pendientes con estado = 'EN\_ESPERA'.
  2. Muestra una advertencia informativa con el listado de pendientes y acceso rápido para resolverlos, pero no bloquea el cierre del turno en caso de que el próximo turno continúe o finalice esas ventas.
  3. Muestra una advertencia informativa con el listado de pendientes y acceso rápido para resolverlos, pero no bloquea el cierre del turno en caso de que el próximo turno continúe o finalice esas ventas.

## **US-TUR-05: Cierre forzado de turno por el Dueño o Administrador (Contingencia)**

* **Como** dueño o administrador del kiosco,
* **quiero** poder forzar el cierre de un turno que quedó 'ABIERTO' por olvido de un empleado, corte de luz o emergencia, ingresando un motivo obligatorio y el conteo de caja encontrado,
* **para** destrabar la operación del local y permitir que el siguiente empleado abra su turno sin depender de la contraseña del operador ausente.
* **Criterios de Aceptación:**

  1. Esta acción está restringida exclusivamente a usuarios con rol Dueño/Administrador.
  2. Al ejecutar el cierre forzado, el sistema registra cierre\_forzado = true, el user\_id\_administrador que ejecutó el cierre, la fecha\_cierre y el motivo obligatorio, cerrando simultáneamente la caja\_sesion vinculada en el Módulo 01.2.
  3. El turno queda destacado con una etiqueta visual "Cierre Forzado" en ShiftHistoryPage.tsx para auditoría.

## **US-TUR-06: Resumen acumulado de horas trabajadas por empleado y tipo de turno**

* **Como** dueño del comercio,
* **quiero** consultar en ShiftHistoryPage.tsx un resumen de horas trabajadas filtrando por empleado y rango de fechas (semanal, quincenal o mensual), discriminado por tipo de turno ('MAÑANA', 'TARDE', 'NOCHE', 'FIN\_DE\_SEMANA'),
* **para** liquidar sueldos y horas extras de forma exacta sin tener que sumar planillas en papel.
* **Criterios de Aceptación:**

  1. Suma automáticamente las horas\_transcurridas de todos los turnos cerrados del empleado dentro del rango de fechas seleccionado.
  2. Muestra el total general de horas y el subtotal discriminado por cada tipo\_turno\_config\_id (útil cuando el turno noche o fin de semana tiene tarifa diferenciada).
  3. Permite exportar o copiar el resumen en formato tabla/CSV.

## **US-TUR-07: Emisión y reimpresión del Comprobante de Cierre de Turno**

* **Como** cajero saliente o administrador,
* **quiero** emitir al finalizar el cierre (y poder reimprimir o descargar luego desde ShiftHistoryPage.tsx) un comprobante resumen del turno con los totales recaudados por medio de pago, movimientos manuales, retiros a Caja Fuerte y resultado del arqueo,
* **para** dejar respaldo físico o digital del relevo entre empleados.
* **Criterios de Aceptación:**

  1. El comprobante incluye: Nro. de Turno, Empleado, Tipo de Turno, Fecha/Hora de apertura y cierre, Horas trabajadas, Fondo inicial, Totales por medio de pago, Movimientos manuales, Retiros a Caja Fuerte, Saldo Teórico, Saldo Real y Diferencia.
  2. Desde el historial de turnos (ShiftHistoryPage.tsx), cualquier turno cerrado permite accionar "Reimprimir / Ver Resumen" en formato ticket o PDF.

# **5. Módulo 01.4 — Inventario (Stock y Precios)**

Archivos fuente: [01.4 - Módulo de Inventario (Stock).md](https://drive.google.com/file/d/15sSlAyV_LToxhDeqH8deqqTrSAHS_cUT/view?usp=drivesdk) y [Borrador 'casos de uso'.md](https://drive.google.com/file/d/13MOAonjgqSAyL-VGSKhIcsDxWyefRn41/view?usp=drivesdk).

## **US-INV-00: Historia Principal de Inventario**

* **Como** encargado de inventario o administrador,
* **quiero** acceder mediante Alt + S a la tabla maestra de stock y al panel lateral (ProductDrawer) integrado con catálogos dinámicos, cálculo automático de las 5 listas de precios, alertas de stock crítico, actualizaciones masivas con redondeo y control de concurrencia,
* **para** administrar el catálogo como única fuente de verdad y proteger el margen de ganancia del local.

## **US-INV-01: Alta y edición de productos en ProductDrawer con catálogos dinámicos e imagen (Alt + S)**

* **Como** administrador de inventario,
* **quiero** dar de alta o editar productos en ProductDrawer.tsx vinculando Marca, Categoría, Unidad de Medida, IVA sugerido e imagen (imagen\_url),
* **para** tener los artículos normalizados y fácilmente identificables para la venta.
* **Criterios de Aceptación:**

  1. Los selectores de Marca, Categoría y Unidad consumen los registros activos de configuracion\_detalle mediante ConfigIntegrationAdapter.java.
  2. Al seleccionar una Categoría, precarga el IVA y rango de utilidad sugeridos en su atributo JSONB.
  3. Permite asociar una imagen (o muestra el badge de color de su categoría si no tiene foto) y valida que el código EAN sea único y el stock no sea negativo.
  4. En ProductDrawer.tsx, la sección Producto incluye imagen opcional y Árbol de Variantes; la sección Precio muestra la Lista 1 visible por defecto con las Listas 2 a 5 colapsables; la sección Stock incluye stock\_ideal, ubicacion y proveedor; y el panel incorpora una pestaña de Historial/Kardex junto con botones fijos de Guardar y Cancelar al pie.

## **US-INV-02: Semáforo de Stock Crítico y cálculo de reposición hacia Stock Ideal**

* **Como** encargado de compras,
* **quiero** definir un stock\_minimo y un stock\_ideal por producto y recibir alertas visuales tipo semáforo (StockAlerts.tsx) cuando stock\_actual <= stock\_minimo,
* **para** saber qué mercadería debo comprar y en qué cantidad (stock\_ideal - stock\_actual).
* **Criterios de Aceptación:**  
5. StockService.java clasifica el stock en Verde (> mínimo), Amarillo/Rojo Crítico (<= mínimo) y Sin Stock (== 0).  
6. Permite filtrar los productos en estado crítico y muestra en la cabecera el KPI de valorización total del stock (Suma de stock\_actual \* precio\_costo).  
7. La tabla principal de InventoryPage.tsx incluye checkboxes de selección múltiple para acciones masivas, filtro rápido de Stock Crítico y botones superiores de acceso directo a Ingreso de Mercadería (US-INV-07) y Ajuste/Merma (US-INV-08).

## **US-INV-03: Aumento masivo de precios por porcentaje (%), edición conjunta y opciones de redondeo**

* **Como** administrador o vendedor autorizado,
* **quiero** seleccionar múltiples productos (manualmente o filtrando por marca/categoría) para aplicarles un aumento porcentual o edición conjunta, eligiendo la dirección de redondeo (hacia arriba / hacia abajo) y la unidad (decena / centena),
* **para** actualizar listas enteras frente a la inflación obteniendo precios finales redondos que faciliten dar vuelto en efectivo.
* **Criterios de Aceptación:**  
8. BulkPriceUpdateModal.tsx permite seleccionar Dirección de redondeo (Arriba, Abajo, Más cercano, Sin redondeo) y Unidad (Decena $10, Cincuentena $50, Centena $100).

  1. Muestra una previsualización en vivo con Precio Actual y Precio Nuevo antes de confirmar.
  2. Actualiza todos los productos seleccionados en una transacción atómica, recalcula sus listas en productos\_precios y reinicia precio\_actualizado\_at.

## **US-INV-04: Auditoría de antigüedad de último cambio de precio y fecha de última venta**

* **Como** encargado de inventario,
* **quiero** visualizar en la grilla hace cuántos días (y en qué fecha) se modificó por última vez el precio de cada producto y cuándo fue su última venta (ultima\_venta\_at),
* **para** detectar precios desactualizados por la inflación o productos estancados sin rotación real.
* **Criterios de Aceptación:**  
9. Muestra la columna de antigüedad de precio en fecha y días (resaltando en alerta si supera el umbral de días configurado).

  1. Muestra la fecha y días desde la última venta confirmada, permitiendo filtrar artículos sin rotación en los últimos N días.

## **US-INV-05: Importación desde Excel y auditoría en historico\_precios**

* **Como** administrador,
* **quiero** importar planillas Excel de proveedores y registrar cada variación de costo en historico\_precios,
* **para** actualizar masivamente el catálogo y conservar el historial de evolución de precios de cada artículo.
* **Criterios de Aceptación:**

  1. El importador mapea EAN, Nombre, Costo y Categoría, creando o actualizando registros.
  2. Cada cambio de costo inserta una fila en historico\_precios con costo anterior, costo nuevo, usuario, motivo y fecha.

## **US-INV-06: Control de concurrencia atómica de stock en el POS sin frenar ventas de mostrador**

* **Como** vendedor operando múltiples pestañas o cajas simultáneas,
* **quiero** que el descuento de stock se ejecute de forma atómica en PostgreSQL al confirmar cada venta sin perder actualizaciones concurrentes,
* **para** mantener la exactitud del inventario sin bloquear jamás un cobro presencial en el mostrador.
* **Criterios de Aceptación:**  
3. Ejecuta UPDATE productos SET stock\_actual = stock\_actual - :cantidad, version = version + 1, ultima\_venta\_at = CURRENT\_TIMESTAMP WHERE id = :id AND company\_id = :companyId y usa @Version en JPA para ediciones de catálogo.  
4. En ventas presenciales (POS), si el stock resultante queda en <= 0, la venta se concreta igual y dispara una alerta de auditoría; en canales online (Marketplace/WhatsApp) se exige AND stock\_actual >= :cantidad.

## **US-INV-07: Ingreso ágil de mercadería por compra o remito de proveedor**

* **Como** encargado de inventario o dueño del kiosco,
* **quiero** contar con una pantalla o modal de "Ingreso de Mercadería" donde pueda escanear múltiples códigos de barras seguidos, indicar la cantidad recibida de cada producto y opcionalmente actualizar su precio\_costo en el acto,
* **para** cargar la reposición de un proveedor en segundos sin tener que abrir y editar cada artículo individualmente.
* **Criterios de Aceptación:**

  1. Permite seleccionar un proveedor (opcional), escanear o buscar artículos en secuencia e ingresar cantidad entrante y nuevo costo unitario (precargado con el costo actual).
  2. Al confirmar la carga, suma las cantidades a productos.stock\_actual de forma atómica, registra el movimiento en el historial de stock (Kardex) y, si cambió el precio\_costo, inserta la variación en historico\_precios y recalcula las 5 listas en productos\_precios.

## **US-INV-08: Ajustes manuales de stock y registro de mermas (rotura, vencimiento o conteo físico)**

* **Como** encargado de inventario o administrador,
* **quiero** registrar ajustes positivos o negativos de stock sobre un producto indicando obligatoriamente un motivo (Vencimiento, Rotura, Consumo Interno, Error de Conteo Físico),
* **para** mantener el stock teórico alineado con la góndola real sin afectar los ingresos ni egresos de la caja.
* **Criterios de Aceptación:**

  1. El formulario solicita cantidad ajustada (positiva o negativa), motivo desde configuracion\_detalle y observación opcional.
  2. Actualiza productos.stock\_actual de forma atómica y guarda el registro con user\_id, fecha\_hora y motivo sin generar movimientos financieros en Tesorería.

## **US-INV-09: Historial de movimientos por producto (Kardex de stock)**

* **Como** administrador o encargado de compras,
* **quiero** consultar desde el detalle de un producto la línea de tiempo cronológica de todas las entradas y salidas de su stock (Ventas POS, Conciliaciones F10, Ingresos de Mercadería, Devoluciones con reintegro y Ajustes/Mermas),
* **para** auditar exactamente por qué subió o bajó el stock de un artículo ante cualquier diferencia física.
* **Criterios de Aceptación:**

  1. La pestaña "Historial de Stock" dentro de ProductDrawer.tsx muestra fecha, tipo de operación, cantidad (+/-), saldo resultante, referencia (ej. Nro. de Venta o Remito) y usuario responsable.
  2. Permite filtrar el historial por rango de fechas y tipo de movimiento.

## **US-INV-10: Gestión del Árbol de Variantes (sabores/presentaciones) y Baja Lógica de productos**

* **Como** administrador de inventario,
* **quiero** agrupar múltiples sabores o presentaciones bajo un mismo producto padre (Árbol de Variantes) para que compartan precio y aparezcan en el selector rápido del POS (US-POS-03), así como desactivar o reactivar productos (visible = false/true),
* **para** mantener ordenado el catálogo de variantes sin perder el historial de ventas de artículos discontinuados.
* **Criterios de Aceptación:**

  1. Desde ProductDrawer.tsx se puede vincular un producto a un grupo/producto padre de variantes, manteniendo su propio codigo\_barras y stock\_actual individual por sabor.
  2. Permite activar la opción de sincronizar el precio entre todas las variantes del mismo árbol cuando se actualiza el precio de una de ellas.
  3. Al desactivar un producto (visible = false), deja de aparecer en el buscador del POS pero conserva intactos todos sus registros históricos en detalle\_ventas y historico\_precios.

## **US-INV-11: Generación de lista de pedido de reposición agrupada por proveedor**

* **Como** encargado de compras,
* **quiero** generar automáticamente una lista de reposición filtrando los productos en stock crítico (stock\_actual <= stock\_minimo) agrupados por proveedor\_id con la cantidad sugerida (stock\_ideal - stock\_actual),
* **para** copiar o enviar el pedido completo por WhatsApp al proveedor en un solo paso.
* **Criterios de Aceptación:**

  1. La vista de alertas agrupa los artículos críticos por su proveedor habitual, mostrando stock actual, stock ideal y cantidad sugerida a pedir (editable antes de exportar).
  2. Incluye un botón para copiar el texto formateado del pedido o abrirlo en WhatsApp Web hacia el contacto del proveedor.

# **6. Módulo 01.5 — Contactos (Clientes y Fiados)**

Archivo fuente: [01.5 - Módulo de Contactos (Clientes y Fiados).md](https://drive.google.com/file/d/1qzRR-rgBSh2VGQ5CWmHkY9VJMAFMFV-h/view?usp=drivesdk).

## **US-CLI-00: Historia Principal de Clientes y Cuentas Corrientes**

* **Como** comerciante o cajero,
* **quiero** acceder mediante Alt + F al directorio de clientes para administrar límites de crédito individuales, registrar cargos por ventas al fiado desde el POS, cobrar entregas a cuenta con impacto en la Caja Actual (01.2) y enviar recordatorios por WhatsApp,
* **para** fidelizar clientes controlando el riesgo de morosidad.

## **US-CLI-01: Alta de clientes con Límite de Crédito y Directorio con barra de progreso (POST /api/v1/clientes)**

* **Como** encargado del local,
* **quiero** dar de alta clientes con nombre, telefono (validado para WhatsApp), tipo\_cliente\_config\_id ('TIPO\_CLIENTE') y limite\_credito, visualizando en CustomersPage.tsx los saldos deudores en rojo y una barra de progreso hacia su límite,
* **para** monitorear el estado crediticio ('ESTADO\_CREDITO') de cada cliente.
* **Criterios de Aceptación:**  
5. El campo saldo\_actual en clientes opera como caché de lectura rápida pero se recalcula transaccionalmente desde cuenta\_corriente\_movimientos ('CARGO' y 'ABONO').

## **US-CLI-02: Control de crédito disponible en ventas al "Fiado" desde el POS (hasAvailableCredit)**

* **Como** vendedor en POSContainer.tsx,
* **quiero** que al seleccionar el método de pago "Fiado" sea obligatorio elegir un cliente y el dominio valide mediante Customer.hasAvailableCredit(amount) que el monto no supere su limite\_credito,
* **para** bloquear ventas a crédito que excedan el tope autorizado y registrar el 'CARGO' vinculado a sale\_id.
* **Criterios de Aceptación:**

  1. Si la deuda acumulada más la nueva venta supera limite\_credito o el cliente tiene estado 'Suspendido por morosidad', el backend rechaza la operación.

## **US-CLI-03: Cobro de deuda (ABONO) con impacto transaccional en Tesorería (POST /api/v1/clientes/{id}/pagos) y recordatorio por WhatsApp**

* **Como** cajero,
* **quiero** registrar entregas de dinero a cuenta en CustomerLedgerDrawer.tsx para que disminuyan la deuda del cliente e ingresen simultáneamente a la caja\_sesion\_id del turno actual, y enviar recordatorios de saldo con WhatsAppButton.tsx,
* **para** mantener sincronizados el libro mayor del cliente, la caja diaria y los avisos de cobro.
* **Criterios de Aceptación:**

  1. RegisterAccountPaymentUseCase.java se ejecuta con @Transactional, insertando el 'ABONO' en cuenta\_corriente\_movimientos e invocando a TreasuryPort para sumar el ingreso a la caja activa.
  2. WhatsAppButton.tsx genera el enlace wa.me/ con el mensaje pre-armado incluyendo nombre y saldo actual.

## **US-CLI-04: Edición de clientes y gestión manual del estado crediticio**

* **Como** administrador o encargado del local,
* **quiero** editar los datos de un cliente (teléfono, tipo de cliente, límite de crédito) y cambiar manualmente su estado entre 'Activo' y 'Suspendido por morosidad',
* **para** ajustar los topes de fiado según la confianza comercial y frenar o rehabilitar el crédito en cualquier momento.
* **Criterios de Aceptación:**

  1. Desde CustomersPage.tsx se puede abrir el formulario de edición para actualizar telefono, tipo\_cliente\_config\_id, limite\_credito y estado\_credito\_config\_id.
  2. Si un cliente pasa a 'Suspendido por morosidad', queda bloqueado de inmediato para nuevas ventas al fiado en el POS (US-CLI-02), aunque puede seguir registrando abonos para cancelar su deuda.

## **US-CLI-05: Detalle de productos en cada CARGO y emisión de recibo de ABONO**

* **Como** cajero o cliente consultando su cuenta corriente,
* **quiero** expandir cada movimiento de tipo 'CARGO' en CustomerLedgerDrawer.tsx para ver exactamente qué productos y cantidades se llevó en esa venta, y generar un recibo o mensaje de confirmación al registrar un 'ABONO',
* **para** evitar discusiones sobre consumos pasados y entregar un respaldo claro de cada pago a cuenta.
* **Criterios de Aceptación:**

  1. Al hacer clic en una fila de 'CARGO' vinculada a un sale\_id, se despliegan los ítems de detalle\_ventas (producto, cantidad, precio unitario y subtotal).
  2. Al confirmar un 'ABONO', el sistema permite imprimir un comprobante simple o abrir WhatsAppButton.tsx con el resumen del pago realizado y el nuevo saldo\_actual.

## **US-CLI-06: Directorio y ABM de Proveedores**

* **Como** encargado de compras o administrador,
* **quiero** administrar un padrón de proveedores (nombre/razón social, teléfono WhatsApp, CUIT opcional, marcas/rubros que abastece y días habituales de visita) dentro del módulo de Contactos,
* **para** vincularlos con el ingreso de mercadería (US-INV-07), los pagos a proveedores en caja (US-MOV-01) y los pedidos de reposición por WhatsApp (US-INV-11).
* **Criterios de Aceptación:**

  1. CustomersPage.tsx incorpora una pestaña o filtro separado para "Proveedores" junto a "Clientes".
  2. El alta y edición de proveedores valida el formato del teléfono para habilitar el envío directo de pedidos desde US-INV-11.

## **US-CLI-07: Registro de ajuste o recargo por mora en cuenta corriente (opcional)**

* **Como** dueño o administrador del kiosco,
* **quiero** poder aplicar un cargo manual por interés o actualización de saldo sobre la cuenta corriente de un cliente con deuda vencida, indicando el motivo y porcentaje/monto,
* **para** proteger el valor del dinero cuando una cuenta al fiado acumula varias semanas de atraso.
* **Criterios de Aceptación:**

  1. Solo un usuario con rol Dueño/Administrador puede registrar un movimiento de ajuste/recargo en cuenta\_corriente\_movimientos.
  2. El recargo queda visible en el libro mayor del cliente (CustomerLedgerDrawer.tsx) con fecha, concepto y usuario responsable, sin afectar el efectivo de la caja del día.

# **7. Módulo 01.6 — Reportes y Estadísticas (BI)**

Archivo fuente: [01.6 - Módulo de Reportes y Estadísticas.md](https://drive.google.com/file/d/1ot3Ik5wF8Q7E3jwApe8JY6YoIBLptYnv/view?usp=drivesdk).

## **US-REP-00: Historia Principal de Reportes y BI**

* **Como** dueño o administrador del comercio,
* **quiero** acceder a un Dashboard de Reportes que calcule la Ganancia Neta cruzando el precio de venta con el costo histórico vigente el día de la venta, junto con rankings de rotación/margen, valorización del inventario y gráficos interactivos,
* **para** evaluar la rentabilidad real del negocio sin distorsiones por subas posteriores de costos.

## **US-REP-01: KPIs generales con Costo Histórico de bajo costo computacional O(1) (GET /api/v1/reportes/kpis-generales)**

* **Como** dueño del local,
* **quiero** filtrar por rango de fechas (Hoy, Ayer, Esta Semana, Mes Actual, Personalizado) y consultar total\_ventas, costo\_mercaderia, ganancia\_bruta, margen\_promedio\_porcentaje, ticket\_promedio, cantidad\_operaciones, Capital en Stock y ventas\_por\_metodo,
* **para** auditar el resultado económico exacto de cada período de forma instantánea.
* **Criterios de Aceptación:**

  1. El cálculo de ganancia lee directamente el snapshot costo\_unitario\_historico guardado en detalle\_ventas: SUM((precio\_unitario\_aplicado - costo\_unitario\_historico) \* cantidad), sin ejecutar subconsultas pesadas contra historico\_precios.
  2. AnalyticsRepositoryAdapter.java utiliza consultas SQL nativas optimizadas o vistas materializadas de solo lectura.

## **US-REP-02: Gráficos de Ventas vs. Costos, Ventas por Categoría y Widget Top 10 Stock Crítico (SalesChart.tsx)**

* **Como** dueño del local,
* **quiero** visualizar gráficos de Ventas vs. Costos por día, Ventas por Categoría de Producto, el ranking de productos y la tabla "Top 10 Productos con Stock Crítico",
* **para** identificar qué categorías dejan mayor margen y priorizar las compras a proveedores.
* **Criterios de Aceptación:**

  1. Al modificar el filtro global de fechas en useAnalytics.ts, todos los gráficos de SalesChart.tsx y las tarjetas KpiCard.tsx se actualizan automáticamente.

# **8. Módulo 01.7 — Configuraciones y Parámetros**

## **US-REP-03: Reporte de Resultado Neto del Período (Ganancia Bruta menos Gastos y Mermas)**

* **Como** dueño del comercio,
* **quiero** visualizar un estado de resultados simplificado que tome la Ganancia Bruta del período (US-REP-01) y le reste los gastos operativos registrados en Tesorería (MOTIVO\_EGRESO, excluyendo retiros de socios y compras de mercadería) y el costo de las mermas de stock (US-INV-08),
* **para** conocer la Ganancia Neta Real que dejó el kiosco en la semana o el mes.
* **Criterios de Aceptación:**

  1. Desglosa en formato cascada o resumen: Ventas Netas (-) Costo Histórico de Mercadería (=) Ganancia Bruta (-) Gastos Operativos por categoría (-) Mermas (=) Ganancia Neta Real.
  2. Permite configurar en el Módulo 01.7 qué motivos de egreso de caja se consideran "Gasto Operativo" (ej. Servicios, Limpieza, Sueldos) y cuáles son movimientos de capital (ej. Retiro de Socio o Compra de Stock).

## **US-REP-04: Análisis de ventas por Franja Horaria, Tipo de Turno y Vendedor**

* **Como** dueño o administrador,
* **quiero** consultar gráficos de ventas y cantidad de tickets agrupados por hora del día, día de la semana, tipo de turno (MAÑANA, TARDE, NOCHE, FIN\_DE\_SEMANA) y vendedor,
* **para** identificar los horarios pico del negocio, optimizar turnos del personal y medir el rendimiento por operador.
* **Criterios de Aceptación:**

  1. Muestra un gráfico de barras o mapa de calor con las franjas horarias de mayor facturación y tráfico de clientes.
  2. Incluye una tabla comparativa por vendedor y tipo de turno con cantidad de operaciones, facturación total y ticket promedio.

## **US-REP-05: Panel de Auditoría de Excepciones (Devoluciones, Ventas Sueltas F10, Descuentos y Mermas)**

* **Como** dueño del kiosco,
* **quiero** disponer de un tablero de auditoría que concentre todas las anulaciones y reembolsos de artículos (US-POS-07), Ventas Rápidas cerradas como 'VENTA\_SUELTA' (US-POS-04), descuentos manuales y ajustes negativos de stock (US-INV-08) agrupados por vendedor y turno,
* **para** detectar rápidamente patrones anómalos o fugas de mercadería/dinero dado que las devoluciones operan sin clave de supervisor.
* **Criterios de Aceptación:**

  1. Lista los totales y el detalle clickeable de cada excepción con fecha, turno, usuario, motivo y monto/costo asociado.
  2. Permite filtrar por empleado y rango de fechas, destacando alertas cuando un indicador supera un umbral configurable.

## **US-REP-06: Reporte de Stock Inmovilizado (Sin Rotación) y Exportación de Reportes**

* **Como** dueño o encargado de compras,
* **quiero** consultar el listado de productos con stock positivo que no registraron ventas en los últimos N días (mostrando el capital inmovilizado = stock\_actual \* precio\_costo) y exportar cualquier reporte o ranking del módulo a Excel/CSV o PDF,
* **para** liquidar mercadería estancada con promociones y compartir la información con mi contador o analizarla externamente.
* **Criterios de Aceptación:**

  1. Permite ingresar el umbral de días sin venta (ej. 30 o 60 días) cruzando productos.stock\_actual > 0 y productos.ultima\_venta\_at, ordenando por mayor capital inmovilizado.
  2. Todos los tableros y tablas de DashboardPage.tsx incluyen un botón "Exportar" en formato CSV/Excel y PDF respetando los filtros de fecha activos.

Archivo fuente: [01.7 - Módulo de Configuraciones y Parámetros.md](https://drive.google.com/file/d/1CjshQO5DIx8l1WjT6VGv1OYw-X1j4VM7/view?usp=drivesdk).

## **US-CFG-00: Historia Principal de Configuraciones**

* **Como** administrador del sistema,
* **quiero** acceder mediante Alt + G a un gestor centralizado de catálogos dinámicos y parámetros críticos del sistema (system\_parameter: true),
* **para** adaptar las listas desplegables y reglas de negocio sin modificar el código fuente.

## **US-CFG-01: Administración de catálogos dinámicos unificados y atributos JSON (Alt + G)**

* **Como** administrador,
* **quiero** crear, editar y ocultar ítems en configuracion\_detalle bajo la estructura unificada de tipos y cabeceras (incluyendo atributos JSONB como color\_badge, requiere\_edad\_minima, iva\_default o utilidad\_sugerida),
* **para** que estén disponibles al instante en los selectores de todos los módulos.
* **Criterios de Aceptación:**

  1. Soporta el esquema unificado de 'CAJA\_MOVIMIENTO' con cabeceras 'MOTIVO\_INGRESO', 'MOTIVO\_EGRESO' y 'MOTIVO\_DEVOLUCION', además de 'PRODUCTO', 'TIPO\_TURNO', 'TIPO\_CLIENTE' y 'ESTADO\_CREDITO'.
  2. Permite definir subcategorías mediante la clave recursiva parent.

## **US-CFG-02: Panel de Parámetros de Sistema (system\_parameter: true) y Selector Dinámico (DynamicSelect.tsx)**

* **Como** administrador,
* **quiero** editar en un panel protegido los registros con system\_parameter: true (Nombre del Local, CUIT, SPREADSHEET\_ID de Google Sheets) y proveer los catálogos activos mediante GET /api/v1/configuraciones/catalogo/{type\_code},
* **para** resguardar los parámetros críticos y alimentar el componente DynamicSelect.tsx.
* **Criterios de Aceptación:**

  1. Los registros con system\_parameter: true no pueden borrarse desde el gestor estándar y refrescan la caché de useSettings.ts al actualizarse.
  2. Si una categoría tiene requiere\_edad\_minima: true en su JSON, el POS muestra una advertencia visual al escanear el artículo.

## **US-CFG-03: Alta rápida in-situ desde el componente DynamicSelect.tsx**

* **Como** usuario cargando un producto en Inventario o registrando un movimiento de caja,
* **quiero** poder crear una nueva opción (ej. una marca o categoría nueva) directamente desde un botón "+ Agregar" dentro del desplegable DynamicSelect.tsx sin abandonar el formulario actual,
* **para** no interrumpir la carga ni tener que navegar al módulo de Configuraciones (Alt + G) cada vez que aparece un valor nuevo.
* **Criterios de Aceptación:**

  1. Si el texto escrito en el buscador de DynamicSelect.tsx no coincide con ninguna opción existente y el usuario tiene permiso, muestra la acción "+ Crear '\[texto]'".
  2. Al confirmar, inserta el nuevo ítem en configuracion\_detalle bajo la cabecera correspondiente, refresca la caché de useSettings.ts y lo deja automáticamente seleccionado en el formulario activo.

## **US-CFG-04: Protección de integridad referencial (baja lógica) y ordenamiento de catálogos**

* **Como** administrador del sistema,
* **quiero** que ningún ítem de configuracion\_detalle en uso pueda eliminarse físicamente (aplicando siempre baja lógica visible = false) y poder definir el orden de aparición de las opciones en los desplegables,
* **para** conservar intactos los reportes históricos y ubicar primero las opciones más usadas en el mostrador (ej. Efectivo y MercadoPago).
* **Criterios de Aceptación:**

  1. Los registros referenciados en elementos, pagos\_venta, caja\_movimientos o devoluciones\_venta nunca se borran con DELETE físico; al desactivarlos pasan a visible = false y dejan de mostrarse en formularios nuevos.
  2. Permite asignar un peso u orden visual (guardado en attribute JSONB o columna orden) que respeta GET /api/v1/configuraciones/catalogo/{type\_code}.

## **US-CFG-05: Parametrización de reglas operativas del negocio (Listas de Precios, Redondeo, Arqueo y Alertas)**

* **Como** dueño o administrador del kiosco,
* **quiero** configurar desde el panel de parámetros los nombres de las 5 listas de precios (ej. Mostrador, Mayorista, Noche), la regla de redondeo por defecto, el umbral de días para alerta de precio desactualizado (US-INV-04), el comportamiento de pendientes al cerrar turno (US-TUR-04), las columnas visibles en el buscador del POS (ej. mostrar/ocultar p. Costo), las denominaciones de billetes rápidos mostradas en la calculadora de vuelto (cabecera 'BILLETES\_RAPIDOS' en configuracion\_detalle) y la personalización de atajos de teclado guardados bajo la jerarquía de 3 niveles (configuracion\_tipo = 'SISTEMA' -> configuracion\_cabecera = 'ATAJOS\_TECLADO' -> configuracion\_detalle con JSONB) con validación contra atajos duplicados,
* **para** adaptar el funcionamiento diario de PAUSA a la política propia de mi comercio sin tocar código.
* **Criterios de Aceptación:**

  1. Cada regla operativa se guarda como parámetro de sistema (system\_parameter: true) y se valida en formato tipado antes de persistir.
  2. Al modificar cualquier regla, useSettings.ts actualiza inmediatamente el comportamiento en POS, Inventario y Turnos sin necesidad de reiniciar el servidor.

## **US-CFG-06: Configuración de Impresión de Tickets y Conexión OAuth2 con Google Sheets**

* **Como** dueño del comercio,
* **quiero** configurar el formato de impresión de tickets (ancho 58mm/80mm, nombre comercial, dirección y pie de ticket) y vincular mi cuenta personal de Google indicando el SPREADSHEET\_ID con un botón "Probar Conexión",
* **para** emitir comprobantes prolijos y verificar que el Módulo 01.9 tiene permisos válidos de escritura antes de operar el local.
* **Criterios de Aceptación:**

  1. Permite elegir el formato de salida de tickets/resúmenes (térmico 58mm, térmico 80mm o PDF A4) y personalizar el encabezado y mensaje final.
  2. En la pestaña de integraciones, permite autenticar la cuenta personal de Google (OAuth2), cargar el SPREADSHEET\_ID y ejecutar "Probar Conexión" para confirmar en pantalla si la escritura en la planilla responde con éxito o devuelve error de permisos.

# **9. Módulo 01.8 — Realizar Movimiento Rápido**

Archivo fuente: [01.8 - Módulo Realizar Movimiento.md](https://drive.google.com/file/d/1env-BJZs8uavmX5O8Ztb536CVP-o2DiW/view?usp=drivesdk).

## **US-MOV-00: Historia Principal de Movimiento Rápido**

* **Como** cajero en el mostrador,
* **quiero** abrir mediante el atajo global Alt + M un modal superpuesto (QuickMovementModal.tsx) para registrar un ingreso o egreso de caja en segundos sin salir del POS,
* **para** pagar a un proveedor en mostrador o ingresar cambio sin perder los productos del carrito activo.

## **US-MOV-01: Modal global (Alt + M), validación en tiempo real y persistencia segura vía JWT (POST /api/v1/tesoreria/movimientos/rapido)**

* **Como** cajero,
* **quiero** elegir entre Ingreso (verde) y Egreso (rojo), indicar el destino (Caja local / Caja externa), ingresar un detalle libre y el monto, y recibir una alerta si un egreso supera el efectivo disponible del turno,
* **para** asentar el movimiento en caja\_movimientos sin riesgo de manipulación de sesión.
* **Criterios de Aceptación:**

  1. MovementFormSchema.ts impide montos menores o iguales a cero o detalle vacío, sin exigir un desplegable obligatorio de motivo para agilizar la carga en mostrador.
  2. El backend extrae user\_id y caja\_sesion\_id directamente desde el token JWT del operador logueado.
  3. ExecuteQuickMovementUseCase.java verifica en ShiftPort que el turno esté activo y lanza InsufficientFundsException.java si el egreso supera el efectivo teórico disponible.

## **US-MOV-02: Vinculación opcional con Proveedor y adjunto de comprobante en movimientos rápidos**

* **Como** cajero o encargado de turno pagando una factura en mostrador desde QuickMovementModal.tsx,
* **quiero** poder vincular opcionalmente el egreso a un proveedor del directorio (US-CLI-06) cuando el motivo sea 'PAGO\_PROVEEDOR' e ingresar el número de comprobante (referencia\_externa) o adjuntar una foto/PDF de la boleta (comprobante\_url),
* **para** que cada pago en efectivo a un repartidor quede respaldado visualmente y trazado en el historial de Tesorería y del proveedor.
* **Criterios de Aceptación:**

  1. Al seleccionar el motivo 'PAGO\_PROVEEDOR' en QuickMovementModal.tsx, se habilita un selector opcional de proveedor conectado al padrón de US-CLI-06.
  2. Permite cargar el campo referencia\_externa (ej. "FAC-C-00123") y adjuntar opcionalmente un archivo de imagen o PDF cuya URL se guarda en comprobante\_url.
  3. El comprobante adjunto y el proveedor asociado quedan visibles al consultar el movimiento en TreasuryDashboard.tsx (Módulo 01.2).

## **US-MOV-03: Retorno inmediato de foco al POS y emisión opcional de vale interno de caja**

* **Como** cajero en hora pico,
* **quiero** que al confirmar un movimiento en QuickMovementModal.tsx el modal se cierre devolviendo automáticamente el foco del teclado al buscador/escáner del POS (mostrando una notificación breve con el saldo actualizado), con la opción de imprimir un vale interno de respaldo,
* **para** retomar el cobro al cliente en el acto sin usar el mouse y contar con un comprobante físico cuando entrego dinero en mano (ej. adelanto o pago sin factura).
* **Criterios de Aceptación:**

  1. Al recibir respuesta exitosa de POST /api/v1/tesoreria/movimientos/rapido, el modal se cierra sin desmontar ni alterar las pestañas abiertas de POSContainer.tsx, devuelve el foco al input principal de código de barras y muestra un toast con el nuevo efectivo teórico disponible.
  2. Incluye un checkbox o botón opcional "Imprimir Vale Interno" que genera un comprobante simple (fecha, turno, usuario, motivo, monto, descripción y línea de firma) respetando el formato configurado en US-CFG-06.

# **10. Módulo 01.9 — Control de Caja (Local-Externa)**

Archivo fuente: [01.9 Módulo Control de Caja (Local-Externa).md](https://drive.google.com/file/d/1sT2GV60WlIyLI6JQRLB_w1D9sbAlNNbR/view?usp=drivesdk).

## **US-SAF-00: Historia Principal de Caja Fuerte y Sincronización Externa**

* **Como** propietario o administrador del kiosco,
* **quiero** registrar extracciones de efectivo hacia la "Caja Fuerte" (retiros\_caja\_fuerte) con confirmación en dos pasos, cola local tolerante a cortes de internet ('PENDIENTE\_SYNC') y sincronización con la cuenta personal de Google Sheets del comprador del sistema,
* **para** aislar el efectivo del cajón diario y auditar los retiros de capital a distancia.

## **US-SAF-01: Extracción segura en dos pasos y encolado local (POST /api/v1/tesoreria/caja-fuerte/retiro)**

* **Como** operador o supervisor,
* **quiero** declarar un retiro a Caja Fuerte en SafeBoxTransferModal.tsx con confirmación en dos pasos, validando que no supere el efectivo disponible en la caja actual y guardándolo localmente en estado 'PENDIENTE\_SYNC',
* **para** descontar el dinero del cajón al instante aunque no haya conexión a internet.
* **Criterios de Aceptación:**

  1. RegisterSafeBoxTransferUseCase.java resta el monto de la caja\_sesion\_id activa, inserta el retiro con sync\_status = 'PENDIENTE\_SYNC' y sync\_intentos = 0, y publica SafeBoxTransferCreatedEvent.
  2. En la vista de Caja Externa no se permite editar directamente ('Modificar') montos históricos; cualquier corrección se realiza mediante anulación por contra-asiento contable.

## **US-SAF-02: Sincronización con Cuenta Personal de Google Sheets, Semáforo de Auditoría y Reintento Manual**

* **Como** dueño del local,
* **quiero** que SafeBoxSyncScheduler.java sincronice en segundo plano los retiros pendientes hacia mi planilla personal de Google Sheets mediante OAuth2 (GoogleSheetsSyncAdapter.java), y visualizar en SyncAuditPage.tsx el semáforo de estados (Pendiente, Sincronizado, Error) con el botón "Forzar Sincronización",
* **para** auditar qué retiros ya subieron a la nube y reintentar manualmente envíos fallidos.
* **Criterios de Aceptación:**

## **US-SAF-03: Historial de retiros, saldo acumulado en Caja Fuerte y Rendición del Dueño**

* **Como** dueño o administrador del kiosco,
* **quiero** consultar en SyncAuditPage.tsx el historial de retiros filtrando por fecha, turno, usuario o estado de sincronización, visualizar el saldo acumulado actualmente dentro de la Caja Fuerte y registrar una "Rendición / Vaciado de Caja Fuerte" cuando paso a retirar el efectivo,
* **para** saber en todo momento cuánto dinero físico debe haber guardado en la Caja Fuerte antes de retirarlo y dejar el contador reiniciado tras cada rendición.
* **Criterios de Aceptación:**

  1. SyncAuditPage.tsx muestra un KPI destacado con el "Efectivo Acumulado en Caja Fuerte" calculado desde la última rendición registrada, junto con la tabla filtrable por rango de fechas, empleado y sync\_status.
  2. Solo un usuario con rol Dueño/Administrador puede registrar una "Rendición / Retiro de Dueño" indicando el monto retirado de la Caja Fuerte (parcial o total) y observaciones.
  3. La rendición descuenta el saldo acumulado en Caja Fuerte y se encola también para sincronizarse con la planilla personal de Google Sheets mediante el mismo flujo resiliente ('PENDIENTE\_SYNC').

## **US-SAF-04: Idempotencia en Google Sheets y alerta por expiración o revocación de credenciales OAuth2**

* **Como** dueño del comercio que audita el local a distancia,
* **quiero** que cada registro enviado por GoogleSheetsSyncAdapter.java incluya un identificador único (retiro\_id) que evite filas duplicadas ante cortes de red, y recibir una alerta visible en el sistema si el token OAuth2 de mi cuenta personal de Google expira o pierde permisos de escritura,
* **para** garantizar la integridad de mi planilla en la nube y re-vincular la cuenta rápidamente sin perder ningún retiro registrado localmente.
* **Criterios de Aceptación:**

  1. Antes de reintentar un envío que falló por timeout de red, el adaptador valida por retiro\_id (clave de idempotencia) que la fila no haya sido escrita previamente en el Google Sheet para impedir duplicaciones.
  2. Si Google devuelve error de autenticación o permisos (HTTP 401/403), SafeBoxSyncScheduler.java pausa los reintentos automáticos para no bloquear la cuota y activa una alerta persistente visible para el Dueño/Admin con enlace directo a la pestaña de reconexión OAuth2 en el Módulo 01.7 (US-CFG-06).
  3. Una vez re-autenticada la cuenta personal de Google, todos los registros encolados en estado 'PENDIENTE\_SYNC' o 'ERROR' se sincronizan ordenadamente sin pérdida de datos.
  4. Se conecta a la cuenta personal de Google del comprador mediante OAuth2 (refresh\_token local) y el SPREADSHEET\_ID guardado como parámetro de sistema en el Módulo 01.7.
  5. Al impactar en Google Sheets, cambia a sync\_status = 'SINCRONIZADO' y registra fecha\_sincronizacion; si supera el límite de intentos fallidos, pasa a 'ERROR'.

# **11. Base de Datos (03) y Roadmap MVP 1 (05)**

Archivos fuente: [Tablas de Producto.md](https://drive.google.com/file/d/1XRt4fmdPIGfSo0APdYgm2LLev5b2y1kx/view?usp=drivesdk), [Tablas de Configuración.md](https://drive.google.com/file/d/10XShyNOOEamAOksuf3mxcZRpOMG9ZWcj/view?usp=drivesdk) y [05.1 Roadmap MVP 1 - Ciclo de Vida del Producto.md](https://drive.google.com/file/d/1Nnq-lSnNPb4dnU16ciOfG1D3RGqQ1Zx0/view?usp=drivesdk).

## **US-DBP-01: Arquitectura Maestro-Instancia y Unificación de Llaves Primarias en BIGINT / Long**

* **Como** arquitecto del sistema (Spring Boot Hexagonal + PostgreSQL),
* **quiero** unificar todas las llaves primarias y foráneas en BIGINT (BIGSERIAL / Long) y separar la identidad global (elementos) de la instancia por sucursal (productos con version, precio\_actualizado\_at y ultima\_venta\_at) y de sus 5 listas (productos\_precios),
* **para** garantizar máxima velocidad de indexación B-Tree y reutilizar el Banco Global sin duplicados por local.
* **Criterios de Aceptación:**

  1. Aplica las restricciones unique\_prod\_company UNIQUE (elemento\_id, company\_id) y unique\_lista\_prod UNIQUE (producto\_id, nro\_lista), más el índice idx\_hist\_prod\_fecha ON historico\_precios(producto\_id, fecha\_cambio DESC).

## **US-DBC-01: Jerarquía de 3 niveles en Configuraciones, Índices y Datos Semilla**

* **Como** administrador que despliega un entorno nuevo,
* **quiero** contar con las tablas configuracion\_tipo, configuracion\_cabecera y configuracion\_detalle indexadas por código y cabecera (idx\_header\_code, idx\_detail\_header) y con datos semilla precargados,
* **para** operar los desplegables de todos los módulos sin demoras desde el primer inicio.
* **Criterios de Aceptación:**

  1. Filtra registros globales (company\_id IS NULL) y propios de la sucursal activa con visible = TRUE.

## **US-MVP-01: Contratos REST del Sprint 1 y Conexiones Cross-Module**

* **Como** usuario del MVP 1,
* **quiero** disponer de los endpoints POST /api/v1/products, GET /api/v1/products/search?q={query} y PATCH /api/v1/products/{id}/price integrados con Seguridad, Reportes y Tesorería,
* **para** ejecutar el ciclo de vida completo del producto desde el primer sprint.
* **Criterios de Aceptación:**

  1. Valida unicidad de EAN (HTTP 409 Conflict si existe), calcula las 5 listas de precios y registra el user\_id autenticado.

# **12. Apartado Final: Elementos Repetidos, Fusionados o Para Eliminar**

Tal como solicitaste, en esta sección final se listan todas las historias y notas que antes estaban repetidas en distintos puntos del documento (y que ahora fueron fusionadas en su sección correspondiente), así como los archivos residuales de Google Drive recomendados para eliminar:

## **12.1. User Stories de Borrador y Visión General fusionadas (evitando duplicación)**

Las historias del archivo [Borrador 'casos de uso'.md](https://drive.google.com/file/d/13MOAonjgqSAyL-VGSKhIcsDxWyefRn41/view?usp=drivesdk) y de [Proyecto Pausa - Visión General.md](https://drive.google.com/file/d/14DPD7neePGmvk8P3U0mKm--zKeQ6rP85/view?usp=drivesdk) que se repetían con los módulos específicos fueron unificadas dentro de cada módulo para no duplicarlas en el backlog:

* **Antigua US-BOR-01 (Ver fecha y días desde última modificación de precio)** y **Antigua US-BOR-05 (Ver fecha de última venta)**: Fusionadas en **US-INV-04** (Sección 5 — Módulo 01.4 Inventario).
* **Antigua US-BOR-02 (Aumento masivo de precios en % y edición conjunta)** y **Antigua US-BOR-03 (Opciones de redondeo decena/centena, arriba/abajo)**: Fusionadas en **US-INV-03** (Sección 5 — Módulo 01.4 Inventario).
* **Antigua US-BOR-04 (Botón y atajo de Árbol de Variantes por sabores)**: Fusionada en **US-POS-03** (Sección 2 — Módulo 01.1 Ventas POS).
* **Antigua US-BOR-06 (Vincular imagen al producto)**: Fusionada en **US-INV-01** (Sección 5 — Módulo 01.4 Inventario).
* **Antigua US-BOR-07 (Vincular app a cuenta de pago para ver acreditación)**: Fusionada en **US-POS-05** (Sección 2 — Módulo 01.1 Ventas POS).
* **Antigua US-BOR-08 (Cambio de turno dinámico con contraseña y conteo de horas)**: Fusionada en **US-TUR-02** (Sección 4 — Módulo 01.3 Gestión de Turnos).
* **Antigua US-VIS-02 (Retiro a Caja Fuerte con sync en Google Sheets)**: Fusionada en **US-SAF-01 y US-SAF-02** (Sección 10 — Módulo 01.9 Control de Caja).
* **Antigua US-VIS-03 (Gestión de Fiados y recordatorios de deuda)**: Fusionada en **US-CLI-02 y US-CLI-03** (Sección 6 — Módulo 01.5 Contactos y Fiados).

## **12.2. Historias que estaban sueltas al final del documento (antiguas Secciones 16 y 18) y códigos duplicados corregidos**

* **Código duplicado US-POS-05 (Conciliación de Venta Rápida F10 en N productos)**: Estaba al final en la Sección 16 chocando con el código US-POS-05 de la Calculadora de Vuelto; fue integrada con US-POS-02 bajo la nueva **US-POS-04** en la Sección 2.
* **Antiguas US-POS-06 (Anulación de venta) y US-POS-08 (Reembolso puntual de artículo)**: Estaban separadas entre las Secciones 16 y 18; fueron unificadas bajo la nueva **US-POS-07** en la Sección 2.
* **Antigua US-POS-07 (Venta estándar de artículo catalogado)**: Estaba al final en la Sección 18; fue reubicada como la primera historia operativa (**US-POS-01**) en la Sección 2.
* **Antigua US-INV-04 (Concurrencia de stock en el POS)**: Estaba suelta en la Sección 16; fue reubicada como **US-INV-06** dentro de la Sección 5 (Módulo 01.4 Inventario).

## **12.3. Notas obsoletas y Archivos en Google Drive listos para eliminar**

1. **Notas inconsistencias técnicas de la antigua Sección 15 (Ya resueltas — para eliminar del backlog de pendientes):**

   * La diferencia entre UUID y BIGINT, la foto de costo\_unitario\_historico en detalle\_ventas y la unificación del catálogo 'CAJA\_MOVIMIENTO' ya fueron aplicadas directamente en los 4 archivos .md actualizados ([01.1](https://drive.google.com/file/d/19vPNzjHs9ThOhg8oY2CkJ-9-uIrB31Eq/view?usp=drivesdk), [01.4](https://drive.google.com/file/d/15sSlAyV_LToxhDeqH8deqqTrSAHS_cUT/view?usp=drivesdk), [01.8](https://drive.google.com/file/d/1env-BJZs8uavmX5O8Ztb536CVP-o2DiW/view?usp=drivesdk) y [Tablas de Producto.md](https://drive.google.com/file/d/1XRt4fmdPIGfSo0APdYgm2LLev5b2y1kx/view?usp=drivesdk)).
2. **Archivos huérfanos en Google Drive recomendados para borrar:**

   * [01.6 - Módulo Realizar Movimiento.md](https://drive.google.com/file/d/1NwgjJZ5XbCXO96qEzD5t1cFbZXXePNzC/view?usp=drivesdk) (archivo viejo de 0 bytes en 01 - Modulos, reemplazado por 01.8).
   * [01.7 Módulo Control de Caja (Local-Externa).md](https://drive.google.com/file/d/1Ri0BsNsaYAR_rov0zb1_9QVnYTobyfiu/view?usp=drivesdk) (archivo viejo de 0 bytes en 01 - Modulos, reemplazado por 01.9).
   * [Tablas de Producto.md (copia Google Doc)](https://docs.google.com/document/d/1r-ZNxHD6ArE2G5BYl_h7RIQiJUngJtZJgFiozlWggAE/edit?usp=drivesdk&ouid=108616021776288765149) (copia en formato Google Doc en 03 - Base de datos, ya reemplazada por el archivo .md nativo).
* **quiero** ingresar con `Alt + C` a `TreasuryDashboard.tsx` para visualizar las tarjetas KPI de la sesión activa y la tabla cronológica de movimientos del turno,  
1.

