import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Barcode,
  CheckCircle2,
  Clock,
  Gift,
  Plus,
  Search,
  Split,
  X,
  Zap,
} from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useCustomersQuery } from '../../contacts/hooks/useContacts';
import { ChangeCalculator } from '../components/ChangeCalculator';
import { CombinedPaymentModal } from '../components/CombinedPaymentModal';
import { ProductTable } from '../components/ProductTable';
import { QuickItemModal } from '../components/QuickItemModal';
import { SearchProductModal } from '../components/SearchProductModal';
import { resolvePriceForList, usePosMutations } from '../hooks/usePos';
import { posService } from '../services/posService';
import type { PosCatalogProduct, PosTabState } from '../types/pos.types';

function createEmptyTab(index: number, defaultPaymentId: number | null): PosTabState {
  return {
    id: `tab-${Date.now()}-${index}`,
    label: `Venta ${index}`,
    nroLista: 1,
    clienteIdInput: '',
    nroComprobante: '',
    selectedMetodoPagoId: defaultPaymentId,
    cashTenderedInput: '',
    items: [],
  };
}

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

  const [tabs, setTabs] = useState<PosTabState[]>(() => [createEmptyTab(1, null)]);
  const [activeTabId, setActiveTabId] = useState<string>(() => tabs[0].id);
  const [tabCounter, setTabCounter] = useState<number>(1);
  const [barcodeInput, setBarcodeInput] = useState<string>('');

  const [searchModalOpen, setSearchModalOpen] = useState(false);
  const [quickItemModalOpen, setQuickItemModalOpen] = useState(false);
  const [combinedModalOpen, setCombinedModalOpen] = useState(false);

  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [lastConfirmation, setLastConfirmation] = useState<{
    saleId: number;
    total: number;
    vuelto: number;
    alerts: string[];
  } | null>(null);

  // Set default payment method on tabs without one once METODOS_PAGO loads
  useEffect(() => {
    if (!defaultCashMethod) return;
    setTabs((prev) =>
      prev.map((t) =>
        t.selectedMetodoPagoId == null
          ? { ...t, selectedMetodoPagoId: defaultCashMethod.id }
          : t
      )
    );
  }, [defaultCashMethod]);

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

  const activeTab = useMemo(
    () => tabs.find((t) => t.id === activeTabId) ?? tabs[0],
    [tabs, activeTabId]
  );

  const updateActiveTab = useCallback(
    (updater: (tab: PosTabState) => PosTabState) => {
      setTabs((prev) => prev.map((t) => (t.id === activeTab.id ? updater(t) : t)));
    },
    [activeTab.id]
  );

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

  const handleBarcodeSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const code = barcodeInput.trim();
    if (!code) return;
    setErrorMsg(null);

    try {
      const res = await posService.searchCatalogProducts({ q: code, page: 0, size: 10 });
      const exact = res.items.find(
        (p) => p.codigo_barras.toLowerCase() === code.toLowerCase()
      );
      if (exact) {
        addCatalogProduct(exact);
        setBarcodeInput('');
      } else if (res.items.length === 1) {
        addCatalogProduct(res.items[0]);
        setBarcodeInput('');
      } else {
        setSearchModalOpen(true);
      }
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al buscar código EAN');
    }
  };

  const handleAddNewTab = useCallback(() => {
    const nextNum = tabCounter + 1;
    const newTab = createEmptyTab(nextNum, defaultCashMethod?.id ?? null);
    setTabCounter(nextNum);
    setTabs((prev) => [...prev, newTab]);
    setActiveTabId(newTab.id);
  }, [tabCounter, defaultCashMethod]);

  const handleCloseTab = (tabId: string) => {
    if (tabs.length <= 1) {
      updateActiveTab((t) => ({
        ...t,
        items: [],
        cashTenderedInput: '',
        clienteIdInput: '',
        nroComprobante: '',
      }));
      return;
    }
    const remaining = tabs.filter((t) => t.id !== tabId);
    setTabs(remaining);
    if (activeTabId === tabId) {
      setActiveTabId(remaining[remaining.length - 1].id);
    }
  };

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

      updateActiveTab((tab) => ({
        ...tab,
        items: [],
        cashTenderedInput: '',
        nroComprobante: '',
      }));
      focusScanner();
    },
    [activeTab, createSale, updateActiveTab, focusScanner]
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
      setErrorMsg('RN-POS-04: Para cobrar en Cuenta Corriente (Fiado) debés indicar el ID del cliente.');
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
      <div className="rounded-xl border border-slate-200 bg-white p-12 text-center shadow-sm">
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
    <div className="space-y-4">
      {/* Barra de Pestañas Simultáneas + Atajos F1-F10 */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
        <div className="flex flex-wrap items-center gap-1.5">
          {tabs.map((tab) => {
            const isCurrent = tab.id === activeTab.id;
            return (
              <div
                key={tab.id}
                className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-bold transition ${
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
            className="inline-flex items-center gap-1 rounded-lg border border-dashed border-slate-400 px-2.5 py-1.5 text-xs font-semibold text-slate-600 hover:bg-white"
          >
            <Plus className="h-3.5 w-3.5" />
            Pestaña (F1)
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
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
            disabled
            title="Reservado para Fase 2"
            className="inline-flex cursor-not-allowed items-center gap-1 rounded-lg border border-slate-200 bg-slate-100 px-3 py-1.5 font-semibold text-slate-400"
          >
            <Gift className="h-3.5 w-3.5" />
            Agregar Promoción (Fase 2)
          </button>
        </div>
      </div>

      {/* Notificaciones de última venta y alertas no bloqueantes de stock (RN-POS-01) */}
      {lastConfirmation && (
        <div className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-950">
          <div className="space-y-1">
            <p className="flex items-center gap-2 font-bold">
              <CheckCircle2 className="h-4 w-4 text-emerald-600" />
              Venta #{lastConfirmation.saleId} confirmada por{' '}
              {formatCurrencyARS(lastConfirmation.total)}
              {lastConfirmation.vuelto > 0 && (
                <span className="rounded bg-emerald-600 px-2 py-0.5 text-xs text-white">
                  Vuelto: {formatCurrencyARS(lastConfirmation.vuelto)}
                </span>
              )}
            </p>
            {lastConfirmation.alerts.map((alert, idx) => (
              <p key={idx} className="flex items-center gap-1.5 text-xs text-amber-800">
                <AlertTriangle className="h-3.5 w-3.5 text-amber-600" />
                {alert}
              </p>
            ))}
          </div>
          <button
            type="button"
            onClick={() => setLastConfirmation(null)}
            className="text-xs font-semibold text-emerald-700 hover:underline"
          >
            Ocultar
          </button>
        </div>
      )}

      {errorMsg && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-800">
          {errorMsg}
        </div>
      )}

      {/* Barra de Escáner EAN + Acciones Rápidas F2 / F10 */}
      <div className="flex flex-wrap gap-2 rounded-xl border border-slate-200 bg-white p-3 shadow-sm">
        <form onSubmit={handleBarcodeSubmit} className="relative flex flex-1 gap-2">
          <Barcode className="pointer-events-none absolute left-3 top-2.5 h-5 w-5 text-slate-400" />
          <input
            ref={scannerInputRef}
            type="text"
            value={barcodeInput}
            onChange={(e) => setBarcodeInput(e.target.value)}
            placeholder="Escanear código de barras EAN y presionar Enter..."
            className="w-full rounded-lg border border-slate-300 py-2 pl-10 pr-3 text-sm font-medium focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
          />
          <button
            type="submit"
            className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-bold text-white hover:bg-slate-800"
          >
            Agregar
          </button>
        </form>

        <button
          type="button"
          onClick={() => setSearchModalOpen(true)}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-slate-700 hover:bg-slate-50"
        >
          <Search className="h-4 w-4 text-emerald-600" />
          Buscar (F2)
        </button>

        <button
          type="button"
          onClick={() => setQuickItemModalOpen(true)}
          className="inline-flex items-center gap-1.5 rounded-lg border border-amber-300 bg-amber-50 px-3.5 py-2 text-xs font-bold text-amber-900 hover:bg-amber-100"
        >
          <Zap className="h-4 w-4 text-amber-600" />
          Artículo Rápido (F10)
        </button>
      </div>

      {/* Tabla del Carrito Activo */}
      <ProductTable
        items={activeTab.items}
        onUpdateQuantity={(key, qty) =>
          updateActiveTab((t) => ({
            ...t,
            items: t.items.map((i) => (i.lineKey === key ? { ...i, cantidad: qty } : i)),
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

      {/* Panel Inferior de Cobro: Radio Buttons + Combinar Pagos + Calculadora de Vuelto */}
      <div className="grid gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm lg:grid-cols-3">
        <div className="space-y-3 lg:col-span-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-600">
              Método de Pago
            </span>
            <button
              type="button"
              disabled={activeTab.items.length === 0}
              onClick={() => setCombinedModalOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs font-bold text-slate-800 hover:bg-slate-100 disabled:opacity-40"
            >
              <Split className="h-3.5 w-3.5 text-emerald-600" />
              Combinar Pagos (F8)
            </button>
          </div>

          <div className="flex flex-wrap gap-2">
            {paymentMethods.map((method) => {
              const checked = activeTab.selectedMetodoPagoId === method.id;
              return (
                <label
                  key={method.id}
                  className={`inline-flex cursor-pointer items-center gap-2 rounded-lg border px-3.5 py-2 text-xs font-bold transition ${
                    checked
                      ? 'border-emerald-600 bg-emerald-50 text-emerald-950 ring-1 ring-emerald-600'
                      : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  <input
                    type="radio"
                    name={`payment-method-${activeTab.id}`}
                    checked={checked}
                    onChange={() =>
                      updateActiveTab((t) => ({ ...t, selectedMetodoPagoId: method.id }))
                    }
                    className="text-emerald-600 focus:ring-emerald-500"
                  />
                  {method.nombre}
                </label>
              );
            })}
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                Cliente {selectedMethod?.codigo === 'FIADO' ? '(Obligatorio RN-POS-04) *' : '(Opcional)'}
              </label>
              <select
                value={activeTab.clienteIdInput}
                onChange={(e) =>
                  updateActiveTab((t) => ({ ...t, clienteIdInput: e.target.value }))
                }
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs focus:border-emerald-500 focus:outline-none"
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
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                Nro. Comprobante / Ticket (Opcional)
              </label>
              <input
                type="text"
                value={activeTab.nroComprobante}
                onChange={(e) =>
                  updateActiveTab((t) => ({ ...t, nroComprobante: e.target.value }))
                }
                placeholder="Ej: T-0001"
                className="w-full rounded-lg border border-slate-300 px-3 py-1.5 text-xs"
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

        {/* Resumen Total y Botón Confirmar Venta */}
        <div className="flex flex-col justify-between rounded-xl bg-slate-900 p-5 text-white">
          <div>
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
              Total a Cobrar ({activeTab.items.length} ítem/s)
            </span>
            <p className="mt-1 text-3xl font-extrabold tracking-tight text-white">
              {formatCurrencyARS(saleTotal)}
            </p>
            <p className="mt-1 text-xs text-slate-400">
              Lista {activeTab.nroLista} · Medio: {selectedMethod?.nombre ?? '—'}
            </p>
          </div>

          <button
            type="button"
            disabled={activeTab.items.length === 0 || createSale.isPending}
            onClick={() => void handleSinglePaymentCheckout()}
            className="mt-6 w-full rounded-xl bg-emerald-500 py-3.5 text-base font-extrabold text-slate-950 shadow-lg transition hover:bg-emerald-400 disabled:cursor-not-allowed disabled:opacity-40"
          >
            {createSale.isPending ? 'Procesando...' : 'COBRAR VENTA (F9)'}
          </button>
        </div>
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
        onAddQuickItem={(descripcion, precioUnitario, cantidad) => {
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
                cantidad,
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
