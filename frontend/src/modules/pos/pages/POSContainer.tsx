import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  ChevronUp,
  Clock,
  Gift,
  Plus,
  Search,
  Split,
  Trash2,
  X,
  Zap,
} from 'lucide-react';
import { usePosCart } from '../../../app/PosCartContext';
import { useShift } from '../../../app/ShiftContext';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { MODAL_CLOSED_EVENT } from '../../../shared/services/subscriptionApi';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useCustomersQuery } from '../../contacts/hooks/useContacts';
import { ChangeCalculator } from '../components/ChangeCalculator';
import { CombinedPaymentModal } from '../components/CombinedPaymentModal';
import { PosProductAutocomplete } from '../components/PosProductAutocomplete';
import { ProductTable } from '../components/ProductTable';
import { QuickItemModal } from '../components/QuickItemModal';
import { SearchProductModal } from '../components/SearchProductModal';
import { resolvePriceForList, usePosMutations } from '../hooks/usePos';
import type { PosCatalogProduct } from '../types/pos.types';

export function POSContainer() {
  const {
    isShiftOpen,
    showOpenShiftModal,
    showSalesHistoryModal,
    showQuickSalesTrayModal,
    quickMovementModalVisible,
    salesHistoryModalVisible,
    quickSalesTrayModalVisible,
  } = useShift();

  const { data: paymentCatalogue } = useCatalogue('METODOS_PAGO', false);
  const { data: customersList = [] } = useCustomersQuery({}, isShiftOpen);
  const paymentMethods = paymentCatalogue?.items ?? [];
  const defaultCashMethod = useMemo(
    () => paymentMethods.find((m) => m.codigo === 'EFECTIVO') ?? paymentMethods[0] ?? null,
    [paymentMethods]
  );

  const { createSale } = usePosMutations();
  const scannerInputRef = useRef<HTMLInputElement | null>(null);
  const checkoutBarRef = useRef<HTMLDivElement | null>(null);
  const customerSelectRef = useRef<HTMLSelectElement | null>(null);

  const {
    tabs,
    activeTabId,
    activeTab,
    setTabs,
    setActiveTabId,
    updateActiveTab,
    addNewTab,
    closeTab,
    clearActiveTab,
  } = usePosCart();

  const [searchModalOpen, setSearchModalOpen] = useState(false);
  const [quickItemModalOpen, setQuickItemModalOpen] = useState(false);
  const [combinedModalOpen, setCombinedModalOpen] = useState(false);
  const [paymentOptionsOpen, setPaymentOptionsOpen] = useState(false);

  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [lastConfirmation, setLastConfirmation] = useState<{
    saleId: number;
    total: number;
    vuelto: number;
    alerts: string[];
  } | null>(null);

  // Set default payment method on tabs without a valid one once METODOS_PAGO loads
  useEffect(() => {
    if (!defaultCashMethod || paymentMethods.length === 0) return;
    setTabs((prev) =>
      prev.some(
        (t) =>
          t.selectedMetodoPagoId == null ||
          !paymentMethods.some((m) => m.id === t.selectedMetodoPagoId)
      )
        ? prev.map((t) =>
            t.selectedMetodoPagoId == null ||
            !paymentMethods.some((m) => m.id === t.selectedMetodoPagoId)
              ? { ...t, selectedMetodoPagoId: defaultCashMethod.id }
              : t
          )
        : prev
    );
  }, [defaultCashMethod, paymentMethods, setTabs]);

  const anyModalOpen =
    searchModalOpen ||
    quickItemModalOpen ||
    combinedModalOpen ||
    quickMovementModalVisible ||
    salesHistoryModalVisible ||
    quickSalesTrayModalVisible;

  const focusScanner = useCallback(() => {
    window.setTimeout(() => {
      scannerInputRef.current?.focus();
    }, 30);
  }, []);

  // Restaurar foco al input EAN cada vez que se cierra cualquier modal (AGENTS.md §4)
  useEffect(() => {
    if (!anyModalOpen && isShiftOpen) {
      focusScanner();
    }
  }, [anyModalOpen, isShiftOpen, activeTabId, focusScanner]);

  useEffect(() => {
    const handleGlobalModalClosed = () => {
      if (!anyModalOpen && isShiftOpen) {
        focusScanner();
      }
    };
    window.addEventListener(MODAL_CLOSED_EVENT, handleGlobalModalClosed);
    return () => window.removeEventListener(MODAL_CLOSED_EVENT, handleGlobalModalClosed);
  }, [anyModalOpen, isShiftOpen, focusScanner]);

  // Cerrar panel desplegable de cobro al hacer clic afuera o presionar Escape
  useEffect(() => {
    if (!paymentOptionsOpen) return;

    const handleClickOutside = (e: MouseEvent) => {
      if (checkoutBarRef.current && !checkoutBarRef.current.contains(e.target as Node)) {
        setPaymentOptionsOpen(false);
      }
    };

    const handleEscape = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        setPaymentOptionsOpen(false);
        focusScanner();
      }
    };

    document.addEventListener('mousedown', handleClickOutside);
    window.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      window.removeEventListener('keydown', handleEscape);
    };
  }, [paymentOptionsOpen, focusScanner]);

  const addCatalogProduct = useCallback(
    (product: PosCatalogProduct) => {
      setErrorMsg(null);
      updateActiveTab((tab) => {
        const unitPrice = resolvePriceForList(product, tab.nroLista);
        const existingIdx = tab.items.findIndex(
          (i) => !i.es_rapido && i.producto_id === product.id
        );
        if (existingIdx >= 0) {
          const nextItems = [...tab.items];
          nextItems[existingIdx] = {
            ...nextItems[existingIdx],
            cantidad: nextItems[existingIdx].cantidad + 1,
          };
          return { ...tab, items: nextItems };
        }
        return {
          ...tab,
          items: [
            ...tab.items,
            {
              lineKey: `prod-${product.id}-${Date.now()}`,
              producto_id: product.id,
              codigo_barras: product.codigo_barras,
              nombre: product.nombre,
              imagen_url: product.imagen_url,
              es_rapido: false,
              nro_lista: tab.nroLista,
              cantidad: 1,
              precio_unitario: unitPrice,
              descuento: 0,
              listas_precios: product.listas_precios,
            },
          ],
        };
      });
    },
    [updateActiveTab]
  );

  const handleAddNewTab = useCallback(() => {
    addNewTab(defaultCashMethod?.id ?? null);
  }, [addNewTab, defaultCashMethod]);

  const handleCloseTab = (tabId: string) => {
    closeTab(tabId);
  };

  const handleClearCart = () => {
    setErrorMsg(null);
    clearActiveTab(defaultCashMethod?.id ?? null);
    focusScanner();
  };

  const hasCartContent =
    activeTab.items.length > 0 ||
    Boolean(activeTab.clienteIdInput) ||
    Boolean(activeTab.nroComprobante) ||
    Boolean(activeTab.cashTenderedInput);

  const handleListChange = (nextList: number) => {
    updateActiveTab((tab) => ({
      ...tab,
      nroLista: nextList,
      items: tab.items.map((item) => {
        if (item.es_rapido || !item.listas_precios) return item;
        const found = item.listas_precios.find((l) => l.nro_lista === nextList);
        return {
          ...item,
          nro_lista: nextList,
          precio_unitario: found ? Number(found.precio_final) : item.precio_unitario,
        };
      }),
    }));
  };

  const saleTotal = useMemo(() => {
    const raw = activeTab.items.reduce(
      (acc, i) => acc + Math.max(0, i.cantidad * i.precio_unitario - i.descuento),
      0
    );
    return Math.round(raw * 100) / 100;
  }, [activeTab.items]);

  const selectedMethod = useMemo(
    () => paymentMethods.find((m) => m.id === activeTab.selectedMetodoPagoId) ?? null,
    [paymentMethods, activeTab.selectedMetodoPagoId]
  );

  const executeSale = useCallback(
    async (pagos: Array<{ metodo_pago_config_id: number; monto: number }>) => {
      setErrorMsg(null);
      if (activeTab.items.length === 0) {
        setErrorMsg('Agregá al menos un producto antes de confirmar la venta.');
        return;
      }

      const parsedClientId = activeTab.clienteIdInput.trim()
        ? Number(activeTab.clienteIdInput)
        : null;

      const res = await createSale.mutateAsync({
        cliente_id: parsedClientId,
        nro_comprobante: activeTab.nroComprobante.trim() || undefined,
        nro_lista: activeTab.nroLista,
        items: activeTab.items.map((i) => ({
          producto_id: i.es_rapido ? null : i.producto_id,
          descripcion: i.es_rapido ? i.nombre : undefined,
          es_rapido: i.es_rapido,
          nro_lista: i.nro_lista,
          cantidad: i.cantidad,
          precio_unitario: i.precio_unitario,
          descuento: i.descuento,
        })),
        pagos,
      });

      setLastConfirmation({
        saleId: res.venta.id,
        total: res.venta.total,
        vuelto: res.vuelto,
        alerts: res.alertas_stock,
      });
      setCombinedModalOpen(false);
      setPaymentOptionsOpen(false);

      clearActiveTab(defaultCashMethod?.id ?? null);
      focusScanner();
    },
    [activeTab, createSale, clearActiveTab, defaultCashMethod, focusScanner]
  );

  const handleSinglePaymentCheckout = useCallback(async () => {
    setErrorMsg(null);
    if (!selectedMethod) {
      setErrorMsg('Seleccioná un método de pago.');
      return;
    }
    if (activeTab.items.length === 0) {
      setErrorMsg('El carrito está vacío.');
      return;
    }
    if (selectedMethod.codigo === 'FIADO' && !activeTab.clienteIdInput.trim()) {
      setErrorMsg('RN-POS-04: Para cobrar en Cuenta Corriente (Fiado) debés seleccionar un cliente.');
      setPaymentOptionsOpen(true);
      window.setTimeout(() => {
        customerSelectRef.current?.focus();
      }, 40);
      return;
    }

    let amountToSend = saleTotal;
    if (selectedMethod.codigo === 'EFECTIVO' && activeTab.cashTenderedInput.trim() !== '') {
      amountToSend = Number(activeTab.cashTenderedInput) || 0;
    }

    try {
      await executeSale([
        {
          metodo_pago_config_id: selectedMethod.id,
          monto: amountToSend,
        },
      ]);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al confirmar la venta');
    }
  }, [selectedMethod, activeTab, saleTotal, executeSale]);

  // Atajos F1..F10 operativos en el mostrador
  useEffect(() => {
    if (!isShiftOpen || anyModalOpen) return;

    const handlePosKeys = (e: KeyboardEvent) => {
      switch (e.key) {
        case 'F1':
          e.preventDefault();
          handleAddNewTab();
          break;
        case 'F2':
          e.preventDefault();
          setSearchModalOpen(true);
          break;
        case 'F3':
          e.preventDefault();
          if (tabs.length > 1) {
            const idx = tabs.findIndex((t) => t.id === activeTab.id);
            setActiveTabId(tabs[(idx + 1) % tabs.length].id);
          }
          break;
        case 'F4':
          e.preventDefault();
          handleListChange((activeTab.nroLista % 5) + 1);
          break;
        case 'F6':
          e.preventDefault();
          showSalesHistoryModal();
          break;
        case 'F7':
          e.preventDefault();
          showQuickSalesTrayModal();
          break;
        case 'F8':
          e.preventDefault();
          if (activeTab.items.length > 0) setCombinedModalOpen(true);
          break;
        case 'F9':
          e.preventDefault();
          void handleSinglePaymentCheckout();
          break;
        case 'F10':
          e.preventDefault();
          setQuickItemModalOpen(true);
          break;
      }
    };

    window.addEventListener('keydown', handlePosKeys);
    return () => window.removeEventListener('keydown', handlePosKeys);
  }, [
    isShiftOpen,
    anyModalOpen,
    tabs,
    activeTab,
    handleAddNewTab,
    showSalesHistoryModal,
    showQuickSalesTrayModal,
    handleSinglePaymentCheckout,
  ]);

  if (!isShiftOpen) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-6 text-center shadow-sm sm:p-10">
        <Clock className="mx-auto h-12 w-12 text-amber-500" />
        <h1 className="mt-4 text-xl font-bold text-slate-900">
          Punto de Venta Bloqueado — Sin Turno Abierto
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Según RN-TUR-01, debés iniciar un turno para habilitar el mostrador y la sesión de caja.
        </p>
        <button
          type="button"
          onClick={showOpenShiftModal}
          className="mt-6 rounded-lg bg-emerald-600 px-6 py-2.5 text-sm font-bold text-white hover:bg-emerald-700"
        >
          Abrir Turno Ahora
        </button>
      </div>
    );
  }

  return (
    <div className="flex min-w-0 flex-col gap-3 lg:min-h-0 lg:flex-1">
      {/* Barra de Pestañas Simultáneas + Atajos F1-F10 */}
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-2">
        <div className="flex flex-wrap items-center gap-1.5">
          {tabs.map((tab) => {
            const isCurrent = tab.id === activeTab.id;
            return (
              <div
                key={tab.id}
                className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-sm font-bold transition ${
                  isCurrent
                    ? 'border-emerald-600 bg-emerald-600 text-white shadow-sm'
                    : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                <button type="button" onClick={() => setActiveTabId(tab.id)}>
                  {tab.label} ({tab.items.length})
                </button>
                <button
                  type="button"
                  onClick={() => handleCloseTab(tab.id)}
                  title="Cerrar / limpiar pestaña"
                  className="rounded p-0.5 opacity-75 hover:opacity-100"
                >
                  <X className="h-3 w-3" />
                </button>
              </div>
            );
          })}
          <button
            type="button"
            onClick={handleAddNewTab}
            className="inline-flex items-center gap-1 rounded-lg border border-dashed border-slate-400 px-2.5 py-1.5 text-sm font-semibold text-slate-600 hover:bg-white"
          >
            <Plus className="h-3.5 w-3.5" />
            Pestaña (F1)
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-sm">
          <label className="font-semibold text-slate-600">Lista (F4):</label>
          <select
            value={activeTab.nroLista}
            onChange={(e) => handleListChange(Number(e.target.value))}
            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 font-bold text-slate-900"
          >
            {[1, 2, 3, 4, 5].map((n) => (
              <option key={n} value={n}>
                Lista {n}
              </option>
            ))}
          </select>

          <button
            type="button"
            disabled={!hasCartContent}
            onClick={handleClearCart}
            title="Vaciar / Limpiar carrito actual"
            className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1.5 font-semibold text-rose-700 transition hover:bg-rose-100 disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Vaciar carrito
          </button>

          <button
            type="button"
            disabled
            title="Reservado para Fase 2"
            className="hidden cursor-not-allowed items-center gap-1 rounded-lg border border-slate-200 bg-slate-100 px-3 py-1.5 font-semibold text-slate-400 md:inline-flex"
          >
            <Gift className="h-3.5 w-3.5" />
            Agregar Promoción (Fase 2)
          </button>
        </div>
      </div>

      {/* Notificaciones de última venta y alertas no bloqueantes de stock (RN-POS-01) */}
      {lastConfirmation && (
        <div className="flex shrink-0 flex-wrap items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-base text-emerald-950">
          <div className="space-y-1">
            <p className="flex items-center gap-2 font-bold">
              <CheckCircle2 className="h-4 w-4 text-emerald-600" />
              Venta #{lastConfirmation.saleId} confirmada por{' '}
              {formatCurrencyARS(lastConfirmation.total)}
              {lastConfirmation.vuelto > 0 && (
                <span className="rounded bg-emerald-600 px-2 py-0.5 text-sm text-white">
                  Vuelto: {formatCurrencyARS(lastConfirmation.vuelto)}
                </span>
              )}
            </p>
            {lastConfirmation.alerts.map((alert, idx) => (
              <p key={idx} className="flex items-center gap-1.5 text-sm text-amber-800">
                <AlertTriangle className="h-3.5 w-3.5 text-amber-600" />
                {alert}
              </p>
            ))}
          </div>
          <button
            type="button"
            onClick={() => setLastConfirmation(null)}
            className="text-sm font-semibold text-emerald-700 hover:underline"
          >
            Ocultar
          </button>
        </div>
      )}

      {errorMsg && (
        <div className="shrink-0 rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-sm text-rose-800">
          {errorMsg}
        </div>
      )}

      {/* Barra híbrida de Escáner EAN + Autocompletado por nombre + Acciones Rápidas F2 / F10 */}
      <div className="flex shrink-0 flex-col gap-2 rounded-xl border border-slate-200 bg-white p-2.5 shadow-sm sm:flex-row sm:flex-wrap sm:items-center">
        <PosProductAutocomplete
          inputRef={scannerInputRef}
          activeList={activeTab.nroLista}
          onSelectProduct={addCatalogProduct}
          onOpenFullSearch={() => setSearchModalOpen(true)}
          onError={setErrorMsg}
        />

        <div className="grid grid-cols-2 gap-2 sm:flex sm:shrink-0">
          <button
            type="button"
            onClick={() => setSearchModalOpen(true)}
            className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2.5 text-sm font-bold text-slate-700 hover:bg-slate-50"
          >
            <Search className="h-4 w-4 shrink-0 text-emerald-600" />
            Buscar (F2)
          </button>

          <button
            type="button"
            onClick={() => setQuickItemModalOpen(true)}
            className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-amber-300 bg-amber-50 px-3.5 py-2.5 text-sm font-bold text-amber-900 hover:bg-amber-100"
          >
            <Zap className="h-4 w-4 shrink-0 text-amber-600" />
            Artículo Rápido (F10)
          </button>
        </div>
      </div>

      {/* Tabla del Carrito Activo */}
      <ProductTable
        items={activeTab.items}
        onUpdateQuantity={(key, qty) =>
          updateActiveTab((t) => ({
            ...t,
            items: t.items.map((i) =>
              i.lineKey === key ? { ...i, cantidad: i.es_rapido ? 1 : Math.max(1, Math.round(qty)) } : i
            ),
          }))
        }
        onUpdateUnitPrice={(key, price) =>
          updateActiveTab((t) => ({
            ...t,
            items: t.items.map((i) => (i.lineKey === key ? { ...i, precio_unitario: price } : i)),
          }))
        }
        onUpdateDiscount={(key, discount) =>
          updateActiveTab((t) => ({
            ...t,
            items: t.items.map((i) => (i.lineKey === key ? { ...i, descuento: discount } : i)),
          }))
        }
        onRemoveItem={(key) =>
          updateActiveTab((t) => ({
            ...t,
            items: t.items.filter((i) => i.lineKey !== key),
          }))
        }
      />

      {/* Footer Único de Cobro con Pestaña Superior y Expansión Suave */}
      <div
        ref={checkoutBarRef}
        className="relative z-20 flex shrink-0 flex-col gap-2.5 rounded-xl border border-slate-200 bg-white px-3 pb-2.5 pt-3 shadow-sm lg:flex-row lg:items-center lg:gap-3 lg:px-3.5 lg:pb-3 lg:pt-3.5"
      >
        {/* Pestaña única centrada en el borde superior del footer */}
        <button
          type="button"
          aria-expanded={paymentOptionsOpen}
          aria-label={paymentOptionsOpen ? 'Contraer opciones de cobro' : 'Expandir vuelto y opciones de cobro'}
          title={paymentOptionsOpen ? 'Contraer opciones de cobro' : 'Vuelto, cliente y comprobante'}
          onClick={() => {
            setPaymentOptionsOpen((prev) => {
              const next = !prev;
              if (!next) focusScanner();
              return next;
            });
          }}
          className={`absolute -top-3.5 left-1/2 z-30 inline-flex h-6 w-12 -translate-x-1/2 cursor-pointer items-center justify-center rounded-full border bg-white shadow-sm transition-colors hover:bg-slate-50 focus:outline-none focus:ring-2 focus:ring-emerald-400 ${
            selectedMethod?.codigo === 'FIADO' && !activeTab.clienteIdInput.trim()
              ? 'border-amber-400 text-amber-700'
              : paymentOptionsOpen
                ? 'border-emerald-500 text-emerald-700'
                : 'border-slate-300 text-slate-500'
          }`}
        >
          <ChevronUp
            className={`h-4 w-4 transition-transform duration-300 ease-out ${
              paymentOptionsOpen ? 'rotate-180' : 'rotate-0'
            }`}
          />
        </button>

        <div className="min-w-0 flex-1">
          <div className="space-y-1.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-bold uppercase tracking-wider text-slate-600">
                Método de Pago
              </span>

              <button
                type="button"
                disabled={activeTab.items.length === 0}
                onClick={() => setCombinedModalOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-slate-50 px-2.5 py-1 text-xs font-bold text-slate-800 hover:bg-slate-100 disabled:opacity-40"
              >
                <Split className="h-3.5 w-3.5 text-emerald-600" />
                Combinar Pagos (F8)
              </button>
            </div>

            <div className="flex flex-wrap gap-1.5">
              {paymentMethods.map((method) => {
                const checked = activeTab.selectedMetodoPagoId === method.id;
                return (
                  <label
                    key={method.id}
                    className={`inline-flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-1.5 text-sm font-bold transition ${
                      checked
                        ? 'border-emerald-600 bg-emerald-50 text-emerald-950 ring-1 ring-emerald-600'
                        : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <input
                      type="radio"
                      name={`payment-method-${activeTab.id}`}
                      checked={checked}
                      onChange={() => {
                        updateActiveTab((t) => ({ ...t, selectedMetodoPagoId: method.id }));
                        if (method.codigo === 'FIADO' && !activeTab.clienteIdInput.trim()) {
                          setPaymentOptionsOpen(true);
                          window.setTimeout(() => {
                            customerSelectRef.current?.focus();
                          }, 40);
                        }
                      }}
                      className="text-emerald-600 focus:ring-emerald-500"
                    />
                    {method.nombre}
                  </label>
                );
              })}
            </div>
          </div>

          {/* Sección expandible integrada con animación CSS suave (0fr -> 1fr) */}
          <div
            aria-hidden={!paymentOptionsOpen}
            className={`grid transition-all duration-300 ease-out ${
              paymentOptionsOpen ? 'mt-3 grid-rows-[1fr] opacity-100' : 'mt-0 grid-rows-[0fr] opacity-0'
            }`}
          >
            <div className="overflow-hidden">
              <div className="space-y-3 border-t border-slate-100 pt-3">
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-600">
                      Cliente {selectedMethod?.codigo === 'FIADO' ? '(Obligatorio RN-POS-04) *' : '(Opcional)'}
                    </label>
                    <select
                      ref={customerSelectRef}
                      tabIndex={paymentOptionsOpen ? 0 : -1}
                      value={activeTab.clienteIdInput}
                      onChange={(e) => {
                        setErrorMsg(null);
                        updateActiveTab((t) => ({ ...t, clienteIdInput: e.target.value }));
                      }}
                      className={`w-full rounded-lg border bg-white px-3 py-2 text-sm focus:outline-none ${
                        selectedMethod?.codigo === 'FIADO' && !activeTab.clienteIdInput.trim()
                          ? 'border-amber-400 bg-amber-50/40 ring-1 ring-amber-400 focus:border-amber-500'
                          : 'border-slate-300 focus:border-emerald-500'
                      }`}
                    >
                      <option value="">Consumidor Final (Sin cuenta corriente)</option>
                      {customersList.map((c) => (
                        <option key={c.id} value={String(c.id)}>
                          #{c.id} {c.nombre} —{' '}
                          {c.credito_activo
                            ? `Disp: ${formatCurrencyARS(c.credito_disponible)}`
                            : 'SUSPENDIDO'}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-600">
                      Nro. Comprobante / Ticket (Opcional)
                    </label>
                    <input
                      type="text"
                      tabIndex={paymentOptionsOpen ? 0 : -1}
                      value={activeTab.nroComprobante}
                      onChange={(e) =>
                        updateActiveTab((t) => ({ ...t, nroComprobante: e.target.value }))
                      }
                      placeholder="Ej: T-0001"
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                  </div>
                </div>

                {selectedMethod?.codigo === 'EFECTIVO' && saleTotal > 0 && (
                  <ChangeCalculator
                    cashDue={saleTotal}
                    cashTenderedInput={activeTab.cashTenderedInput}
                    onCashTenderedChange={(val) =>
                      updateActiveTab((t) => ({ ...t, cashTenderedInput: val }))
                    }
                  />
                )}
              </div>
            </div>
          </div>
        </div>

        {/* Bloque TOTAL A COBRAR convertido en un único Gran Botón */}
        <button
          type="button"
          disabled={activeTab.items.length === 0 || createSale.isPending}
          onClick={() => void handleSinglePaymentCheckout()}
          aria-label={`Confirmar venta por ${formatCurrencyARS(saleTotal)} con ${selectedMethod?.nombre ?? 'sin método de pago'} (F9)`}
          className={`group flex shrink-0 cursor-pointer flex-col self-stretch rounded-xl bg-slate-900 px-4 text-left text-white shadow-lg ring-1 ring-slate-800 transition-all hover:bg-slate-800/95 hover:ring-emerald-400/70 focus:outline-none focus:ring-2 focus:ring-emerald-400 focus:ring-offset-2 active:scale-[0.99] disabled:cursor-not-allowed disabled:opacity-50 disabled:hover:bg-slate-900 disabled:hover:ring-slate-800 disabled:active:scale-100 lg:w-64 xl:w-72 ${
            paymentOptionsOpen ? 'justify-between py-4' : 'justify-center py-2.5'
          }`}
        >
          <div className="min-w-0">
            <span className="block truncate text-xs font-semibold uppercase tracking-wider text-slate-400">
              Total a Cobrar ({activeTab.items.length} ítem/s)
            </span>
            <p className="mt-0.5 truncate text-2xl font-extrabold tabular-nums leading-tight tracking-tight text-white sm:text-3xl">
              {formatCurrencyARS(saleTotal)}
            </p>
            <p className="mt-0.5 flex items-center justify-between gap-2 text-xs text-slate-400">
              <span className="truncate">
                Lista {activeTab.nroLista} · Medio: {selectedMethod?.nombre ?? '—'}
              </span>
              {!paymentOptionsOpen && (
                <span className="shrink-0 font-bold text-emerald-400">
                  {createSale.isPending ? 'Procesando...' : 'F9'}
                </span>
              )}
            </p>
          </div>

          {paymentOptionsOpen && (
            <div className="mt-4 w-full rounded-xl bg-emerald-500 py-2.5 text-center text-sm font-extrabold uppercase tracking-wide text-slate-950 shadow-lg transition-colors group-hover:bg-emerald-400 group-disabled:bg-slate-700 group-disabled:text-slate-300 sm:text-base">
              {createSale.isPending ? 'Procesando...' : 'COBRAR VENTA (F9)'}
            </div>
          )}
        </button>
      </div>

      {/* Modales del POS */}
      <SearchProductModal
        isOpen={searchModalOpen}
        activeList={activeTab.nroLista}
        onSelectProduct={addCatalogProduct}
        onClose={() => setSearchModalOpen(false)}
      />

      <QuickItemModal
        isOpen={quickItemModalOpen}
        onAddQuickItem={(descripcion, precioUnitario) => {
          updateActiveTab((tab) => ({
            ...tab,
            items: [
              ...tab.items,
              {
                lineKey: `quick-${Date.now()}`,
                producto_id: null,
                nombre: descripcion,
                es_rapido: true,
                nro_lista: tab.nroLista,
                cantidad: 1,
                precio_unitario: precioUnitario,
                descuento: 0,
              },
            ],
          }));
        }}
        onClose={() => setQuickItemModalOpen(false)}
      />

      <CombinedPaymentModal
        isOpen={combinedModalOpen}
        saleTotal={saleTotal}
        clienteId={activeTab.clienteIdInput.trim() ? Number(activeTab.clienteIdInput) : null}
        onClienteIdChange={(val) =>
          updateActiveTab((t) => ({ ...t, clienteIdInput: val }))
        }
        isSubmitting={createSale.isPending}
        onConfirm={executeSale}
        onClose={() => setCombinedModalOpen(false)}
      />
    </div>
  );
}
