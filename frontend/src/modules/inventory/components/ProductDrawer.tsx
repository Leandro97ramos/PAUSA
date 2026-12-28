import { useMemo, useState, type FormEvent } from 'react';
import { ChevronDown, ChevronUp, History, X } from 'lucide-react';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { useSuppliersQuery } from '../../contacts/hooks/useContacts';
import { CreatableConfigSelect } from '../../settings/components/CreatableConfigSelect';
import type { ConfigItem } from '../../settings/types/config.types';
import {
  extractRoundingRuleFromItem,
  ROUNDING_DIRECTION_LABELS,
} from '../../settings/utils/configAttributes';
import {
  computeClientMarginFromFinalPrice,
  computeClientPreviewPriceByMultiple,
  useCreateProduct,
  usePriceHistory,
  useUpdateProduct,
} from '../hooks/useInventory';
import type {
  ProductItem,
  RoundingDirection,
  RoundingUnit,
} from '../types/inventory.types';

interface ProductDrawerProps {
  product: ProductItem | null;
  onClose: () => void;
}

export function ProductDrawer({ product, onClose }: ProductDrawerProps) {
  const isEditing = Boolean(product);
  const [tab, setTab] = useState<'general' | 'history'>('general');
  const [showExtraLists, setShowExtraLists] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [codigoBarras, setCodigoBarras] = useState(product?.codigo_barras ?? '');
  const [nombre, setNombre] = useState(product?.nombre ?? '');
  const [descripcion, setDescripcion] = useState(product?.descripcion ?? '');
  const [imagenUrl, setImagenUrl] = useState(product?.imagen_url ?? '');
  const [marcaId, setMarcaId] = useState<number | null>(product?.marca_config_id ?? null);
  const [categoriaId, setCategoriaId] = useState<number | null>(
    product?.categoria_config_id ?? null
  );
  const [unidadId, setUnidadId] = useState<number | null>(product?.unidad_config_id ?? null);
  const [ivaId, setIvaId] = useState<number | null>(product?.iva_config_id ?? null);

  const [precioCosto, setPrecioCosto] = useState(String(product?.precio_costo ?? 0));
  const [selectedRoundingCode, setSelectedRoundingCode] = useState<string>('ARRIBA_DECENA');

  const { data: ivaCatalogue, isLoading: loadingIva } = useCatalogue('ALICUOTAS_IVA', false);
  const activeIvaItems = useMemo(() => ivaCatalogue?.items ?? [], [ivaCatalogue]);
  const isMissingActiveIva =
    ivaId !== null && !loadingIva && !activeIvaItems.some((item) => item.id === ivaId);
  const { data: allIvaCatalogue } = useCatalogue('ALICUOTAS_IVA', true, isMissingActiveIva);
  const legacyIvaItem = useMemo(
    () =>
      isMissingActiveIva
        ? (allIvaCatalogue?.items ?? []).find((item) => item.id === ivaId) ?? null
        : null,
    [isMissingActiveIva, allIvaCatalogue, ivaId]
  );

  const selectedIvaItem = useMemo(
    () => activeIvaItems.find((item) => item.id === ivaId) ?? legacyIvaItem,
    [activeIvaItems, ivaId, legacyIvaItem]
  );
  const selectedIvaPercentage = useMemo(() => {
    const raw = selectedIvaItem?.atributos?.porcentaje;
    if (raw == null) return null;
    const parsed = Number(raw);
    return Number.isFinite(parsed) ? parsed : null;
  }, [selectedIvaItem]);

  const { data: roundingCatalogue, isLoading: loadingRounding } = useCatalogue(
    'UNIDADES_REDONDEO',
    false
  );
  const roundingItems = useMemo(() => roundingCatalogue?.items ?? [], [roundingCatalogue]);

  const activeRoundingRule = useMemo((): {
    codigo: string;
    direccion: RoundingDirection;
    multiplo: number;
  } => {
    const found = roundingItems.find((item) => item.codigo === selectedRoundingCode);
    if (found) {
      const parsed = extractRoundingRuleFromItem(found);
      return { codigo: found.codigo, ...parsed };
    }
    if (selectedRoundingCode === 'NINGUNO') {
      return { codigo: 'NINGUNO', direccion: 'NINGUNO', multiplo: 1 };
    }
    return { codigo: selectedRoundingCode, direccion: 'ARRIBA', multiplo: 10 };
  }, [roundingItems, selectedRoundingCode]);

  const initialMargins = [1, 2, 3, 4, 5].map((nro) => {
    const found = product?.listas_precios.find((l) => l.nro_lista === nro);
    return found ? String(found.margen_utilidad) : nro === 1 ? '40' : '';
  });
  const [margins, setMargins] = useState<string[]>(initialMargins);
  const [manualFinalPrices, setManualFinalPrices] = useState<string[]>(() =>
    [1, 2, 3, 4, 5].map((nro) => {
      const found = product?.listas_precios.find((l) => l.nro_lista === nro);
      return found?.precio_final !== undefined && found?.precio_final !== null
        ? String(found.precio_final)
        : '';
    })
  );
  const [isManualFinalPrice, setIsManualFinalPrice] = useState<boolean[]>([
    false,
    false,
    false,
    false,
    false,
  ]);
  const [priceZeroCostWarning, setPriceZeroCostWarning] = useState<string | null>(null);

  const [stockActual, setStockActual] = useState(
    String(Math.round(Number(product?.stock_actual ?? 0)))
  );
  const [stockMinimo, setStockMinimo] = useState(
    String(Math.round(Number(product?.stock_minimo ?? 0)))
  );
  const [stockIdeal, setStockIdeal] = useState(
    String(Math.round(Number(product?.stock_ideal ?? 0)))
  );
  const [ubicacion, setUbicacion] = useState(product?.ubicacion ?? '');
  const [proveedorId, setProveedorId] = useState<number | null>(product?.proveedor_id ?? null);

  const { data: suppliers = [], isLoading: loadingSuppliers } = useSuppliersQuery();
  const createMutation = useCreateProduct();
  const updateMutation = useUpdateProduct();
  const { data: history = [] } = usePriceHistory(product?.id ?? null);

  const handleCostChange = (val: string) => {
    setPrecioCosto(val);
    setPriceZeroCostWarning(null);
    setIsManualFinalPrice([false, false, false, false, false]);
  };

  const handleMarginChange = (index: number, val: string) => {
    setPriceZeroCostWarning(null);
    setMargins((prev) => {
      const next = [...prev];
      next[index] = val;
      return next;
    });
    setIsManualFinalPrice((prev) => {
      const next = [...prev];
      next[index] = false;
      return next;
    });
  };

  const handleFinalPriceChange = (index: number, val: string) => {
    setManualFinalPrices((prev) => {
      const next = [...prev];
      next[index] = val;
      return next;
    });
    setIsManualFinalPrice((prev) => {
      const next = [...prev];
      next[index] = true;
      return next;
    });

    if (val.trim() === '') {
      setPriceZeroCostWarning(null);
      return;
    }

    const parsedCost = Number(precioCosto);
    if (!precioCosto.trim() || !Number.isFinite(parsedCost) || parsedCost <= 0) {
      setPriceZeroCostWarning(
        'Para calcular el margen de utilidad desde el precio final, primero ingresá un precio de costo mayor a $0.'
      );
      return;
    }

    setPriceZeroCostWarning(null);

    const parsedFinal = Number(val);
    if (!Number.isFinite(parsedFinal) || parsedFinal < 0) return;

    const inverseMargin = computeClientMarginFromFinalPrice(parsedCost, parsedFinal);
    if (inverseMargin !== null) {
      setMargins((prev) => {
        const next = [...prev];
        next[index] = String(inverseMargin);
        return next;
      });
    }
  };

  const handleCategoryChange = (id: number | null, item?: ConfigItem) => {
    setCategoriaId(id);
    if (!isEditing && item?.atributos) {
      const suggestedMargin = item.atributos['utilidad_sugerida'];
      if (typeof suggestedMargin === 'number') {
        handleMarginChange(0, String(suggestedMargin));
      }
      const ivaDefault = item.atributos['iva_default'];
      if (ivaDefault != null && ivaId === null) {
        const matchedIva = activeIvaItems.find(
          (iva) => Number(iva.atributos?.porcentaje) === Number(ivaDefault)
        );
        if (matchedIva) {
          setIvaId(matchedIva.id);
        }
      }
    }
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!marcaId || !categoriaId || !unidadId) {
      setError('Completá Marca, Categoría y Unidad de Medida.');
      return;
    }

    const costoNum = Number(precioCosto) || 0;
    for (let idx = 0; idx < 5; idx++) {
      if (isManualFinalPrice[idx] && manualFinalPrices[idx].trim() !== '' && costoNum <= 0) {
        setError(
          `Lista ${idx + 1}: el precio de costo debe ser mayor a $0 para calcular el margen desde el precio final.`
        );
        return;
      }
    }

    const listasPrecios = margins
      .map((m, idx) => ({
        nro: idx + 1,
        idx,
        rawMargin: m.trim(),
        manualFinal: isManualFinalPrice[idx],
        rawFinal: manualFinalPrices[idx].trim(),
      }))
      .filter((entry) => entry.nro === 1 || entry.rawMargin !== '' || entry.manualFinal)
      .map((entry) => {
        if (entry.manualFinal) {
          const finalValue = entry.rawFinal === '' ? 0 : Number(entry.rawFinal) || 0;
          if (costoNum <= 0) {
            return {
              nro_lista: entry.nro,
              margen_utilidad: 0,
            };
          }
          return {
            nro_lista: entry.nro,
            margen_utilidad: null,
            precio_final: finalValue,
          };
        }
        return {
          nro_lista: entry.nro,
          margen_utilidad: Number(entry.rawMargin) || 0,
        };
      });

    const identidad = {
      codigo_barras: codigoBarras.trim() || undefined,
      nombre: nombre.trim(),
      descripcion: descripcion.trim() || undefined,
      marca_config_id: marcaId,
      categoria_config_id: categoriaId,
      unidad_config_id: unidadId,
      imagen_url: imagenUrl.trim() || undefined,
    };
    const mappedClassicUnit: RoundingUnit | undefined =
      activeRoundingRule.direccion === 'NINGUNO'
        ? 'NINGUNA'
        : activeRoundingRule.multiplo === 10
          ? 'DECENA'
          : activeRoundingRule.multiplo === 100
            ? 'CENTENA'
            : undefined;
    const finanzas = {
      precio_costo: costoNum,
      iva_config_id: ivaId,
      redondeo: {
        direccion: activeRoundingRule.direccion,
        unidad: mappedClassicUnit,
        multiplo: activeRoundingRule.multiplo,
        codigo: activeRoundingRule.codigo,
      },
      listas_precios: listasPrecios,
    };
    const logistica = {
      stock_actual: Math.max(0, Math.round(Number(stockActual) || 0)),
      stock_minimo: Math.max(0, Math.round(Number(stockMinimo) || 0)),
      stock_ideal: Math.max(0, Math.round(Number(stockIdeal) || 0)),
      ubicacion: ubicacion.trim() || undefined,
      proveedor_id: proveedorId,
    };

    try {
      if (isEditing && product) {
        await updateMutation.mutateAsync({
          id: product.id,
          payload: {
            version: product.version,
            identidad,
            finanzas,
            logistica,
            motivo_cambio_precio: 'EDICION_MANUAL',
          },
        });
      } else {
        await createMutation.mutateAsync({
          identidad,
          finanzas,
          logistica,
        });
      }
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar el producto');
    }
  };

  const costoNum = Number(precioCosto) || 0;
  const lista1Computed = computeClientPreviewPriceByMultiple(
    costoNum,
    Number(margins[0]) || 0,
    activeRoundingRule.direccion,
    activeRoundingRule.multiplo
  );
  const lista1DisplayValue = isManualFinalPrice[0]
    ? manualFinalPrices[0]
    : String(lista1Computed);

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/50">
      <div className="flex h-[100dvh] w-full max-w-xl flex-col overflow-hidden bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="min-w-0">
            <h2 className="truncate text-lg font-bold text-slate-900">
              {isEditing ? `Editar: ${product?.nombre}` : 'Nuevo Producto'}
            </h2>
            {isEditing && (
              <span className="text-xs text-slate-500">Versión #{product?.version}</span>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1.5 text-slate-500 hover:bg-slate-100"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {isEditing && (
          <div className="flex shrink-0 overflow-x-auto border-b border-slate-200 px-4 sm:px-6">
            <button
              type="button"
              onClick={() => setTab('general')}
              className={`border-b-2 px-3 py-2.5 text-xs font-semibold ${
                tab === 'general'
                  ? 'border-emerald-600 text-emerald-700'
                  : 'border-transparent text-slate-500'
              }`}
            >
              Datos y Precios
            </button>
            <button
              type="button"
              onClick={() => setTab('history')}
              className={`inline-flex items-center gap-1.5 border-b-2 px-3 py-2.5 text-xs font-semibold ${
                tab === 'history'
                  ? 'border-emerald-600 text-emerald-700'
                  : 'border-transparent text-slate-500'
              }`}
            >
              <History className="h-3.5 w-3.5" />
              Historial de Precios ({history.length})
            </button>
          </div>
        )}

        {tab === 'history' ? (
          <div className="min-h-0 flex-1 overflow-y-auto p-4 sm:p-6">
            {history.length === 0 ? (
              <p className="text-sm text-slate-500">Sin cambios de precio registrados aún.</p>
            ) : (
              <div className="space-y-2.5">
                {history.map((h) => (
                  <div
                    key={h.id}
                    className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs"
                  >
                    <div className="flex justify-between font-semibold text-slate-800">
                      <span>{h.motivo ?? 'CAMBIO'}</span>
                      <span>{new Date(h.fecha_cambio).toLocaleString('es-AR')}</span>
                    </div>
                    <p className="mt-1 text-slate-600">
                      Costo: {formatCurrencyARS(h.precio_costo_anterior)} →{' '}
                      <strong>{formatCurrencyARS(h.precio_costo_nuevo)}</strong>
                    </p>
                    {h.precio_lista1_nuevo !== null && (
                      <p className="text-slate-600">
                        Lista 1: {formatCurrencyARS(h.precio_lista1_anterior ?? 0)} →{' '}
                        <strong>{formatCurrencyARS(h.precio_lista1_nuevo)}</strong>
                      </p>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col overflow-hidden">
            <div className="min-h-0 flex-1 space-y-6 overflow-y-auto p-4 sm:p-6">
              {error && (
                <div className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                  {error}
                </div>
              )}

              {/* Sección Producto */}
              <section className="space-y-3">
                <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                  Producto (Identidad)
                </h3>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">
                      Código de Barras (EAN){isEditing ? '' : ' (opcional)'}
                    </label>
                    <input
                      type="text"
                      value={codigoBarras}
                      onChange={(e) => setCodigoBarras(e.target.value)}
                      placeholder={isEditing ? undefined : 'Ej: 7790895000997 o vacío'}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                    {!isEditing && (
                      <p className="mt-1 text-[11px] text-slate-500">
                        Opcional: si lo dejás vacío se genera un código interno automático para este kiosco.
                      </p>
                    )}
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Nombre *</label>
                    <input
                      type="text"
                      required
                      value={nombre}
                      onChange={(e) => setNombre(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                  </div>
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <CreatableConfigSelect
                    headerCode="MARCAS"
                    valueMode="id"
                    label="Marca"
                    value={marcaId}
                    onChange={(id) => setMarcaId(id)}
                    required
                  />
                  <CreatableConfigSelect
                    headerCode="CATEGORIAS"
                    valueMode="id"
                    label="Categoría"
                    value={categoriaId}
                    onChange={handleCategoryChange}
                    required
                  />
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <CreatableConfigSelect
                    headerCode="UNIDADES_MEDIDA"
                    valueMode="id"
                    label="Unidad de Medida"
                    value={unidadId}
                    onChange={(id) => setUnidadId(id)}
                    required
                  />
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">
                      URL Imagen (opcional)
                    </label>
                    <input
                      type="url"
                      value={imagenUrl}
                      onChange={(e) => setImagenUrl(e.target.value)}
                      placeholder="https://..."
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                  </div>
                </div>
              </section>

              {/* Sección Precio */}
              <section className="space-y-3 border-t border-slate-200 pt-4">
                <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                  Precios (Costo con IVA incluido — RN-INV-01)
                </h3>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">
                      Precio Costo (IVA incluido) *
                    </label>
                    <input
                      type="number"
                      step={1}
                      min={0}
                      required
                      value={precioCosto}
                      onChange={(e) => handleCostChange(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">
                      Alícuota IVA (informativo)
                    </label>
                    <select
                      value={ivaId ?? ''}
                      disabled={loadingIva}
                      onChange={(e) => setIvaId(e.target.value ? Number(e.target.value) : null)}
                      className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none disabled:bg-slate-100"
                    >
                      <option value="">
                        {loadingIva ? 'Cargando alícuotas...' : 'Sin especificar'}
                      </option>
                      {legacyIvaItem && (
                        <option value={legacyIvaItem.id}>
                          {legacyIvaItem.nombre}
                          {legacyIvaItem.atributos?.porcentaje != null
                            ? ` (${legacyIvaItem.atributos.porcentaje}%)`
                            : ''}{' '}
                          — oculta
                        </option>
                      )}
                      {activeIvaItems.map((iva) => (
                        <option key={iva.id} value={iva.id}>
                          {iva.nombre}
                          {iva.atributos?.porcentaje != null
                            ? ` (${iva.atributos.porcentaje}%)`
                            : ''}
                        </option>
                      ))}
                    </select>
                    {selectedIvaPercentage !== null && (
                      <p className="mt-1 text-[11px] text-slate-500">
                        Alícuota seleccionada: <strong>{selectedIvaPercentage}%</strong> (costo ya
                        incluye IVA)
                      </p>
                    )}
                  </div>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-slate-700">
                    Unidad de Redondeo
                  </label>
                  <select
                    value={selectedRoundingCode}
                    disabled={loadingRounding}
                    onChange={(e) => setSelectedRoundingCode(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none disabled:bg-slate-100"
                  >
                    {loadingRounding ? (
                      <option value={selectedRoundingCode}>Cargando reglas de redondeo...</option>
                    ) : roundingItems.length === 0 ? (
                      <option value="NINGUNO">Sin Redondeo</option>
                    ) : (
                      roundingItems.map((rule) => {
                        const parsed = extractRoundingRuleFromItem(rule);
                        const detail =
                          parsed.direccion === 'NINGUNO'
                            ? 'sin redondeo'
                            : `${ROUNDING_DIRECTION_LABELS[parsed.direccion]} · $${parsed.multiplo}`;
                        return (
                          <option key={rule.id} value={rule.codigo}>
                            {rule.nombre} ({detail})
                          </option>
                        );
                      })
                    )}
                  </select>
                </div>

                {priceZeroCostWarning && (
                  <div className="rounded-lg border border-amber-300 bg-amber-50 px-3 py-2 text-xs font-medium text-amber-900">
                    {priceZeroCostWarning}
                  </div>
                )}

                {/* Lista 1 siempre visible */}
                <div className="rounded-lg border border-emerald-200 bg-emerald-50/50 p-3">
                  <div className="grid items-end gap-3 sm:grid-cols-2">
                    <div>
                      <label className="block text-xs font-semibold text-slate-700">
                        Lista 1 — Margen % *
                      </label>
                      <input
                        type="number"
                        step="0.01"
                        required={!isManualFinalPrice[0]}
                        value={margins[0]}
                        onChange={(e) => handleMarginChange(0, e.target.value)}
                        className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-semibold text-emerald-900">
                        Precio Final Lista 1 ($)
                      </label>
                      <input
                        type="number"
                        step={1}
                        min={0}
                        placeholder="0"
                        value={lista1DisplayValue}
                        onChange={(e) => handleFinalPriceChange(0, e.target.value)}
                        className="mt-1 w-full rounded-lg border border-emerald-400 bg-white px-3 py-1.5 text-sm font-bold text-emerald-900 focus:border-emerald-600 focus:outline-none"
                      />
                    </div>
                  </div>
                  <p className="mt-1.5 text-[11px] text-emerald-800/80">
                    Podés editar el <strong>Margen %</strong> o escribir el{' '}
                    <strong>Precio Final</strong> directamente para recalcular el margen automático.
                  </p>
                </div>

                <button
                  type="button"
                  onClick={() => setShowExtraLists((prev) => !prev)}
                  className="inline-flex items-center gap-1 text-xs font-semibold text-slate-600 hover:text-slate-900"
                >
                  {showExtraLists ? (
                    <>
                      <ChevronUp className="h-4 w-4" /> Ocultar Listas 2 a 5
                    </>
                  ) : (
                    <>
                      <ChevronDown className="h-4 w-4" /> Configurar Listas 2 a 5
                    </>
                  )}
                </button>

                {showExtraLists && (
                  <div className="grid gap-2.5 sm:grid-cols-2">
                    {[2, 3, 4, 5].map((nro) => {
                      const idx = nro - 1;
                      const m = margins[idx];
                      const computed =
                        m.trim() !== ''
                          ? computeClientPreviewPriceByMultiple(
                              costoNum,
                              Number(m) || 0,
                              activeRoundingRule.direccion,
                              activeRoundingRule.multiplo
                            )
                          : null;
                      const displayFinal = isManualFinalPrice[idx]
                        ? manualFinalPrices[idx]
                        : computed !== null
                          ? String(computed)
                          : '';
                      return (
                        <div key={nro} className="rounded-lg border border-slate-200 p-2.5">
                          <span className="block text-xs font-semibold text-slate-700">
                            Lista {nro}
                          </span>
                          <div className="mt-1.5 grid grid-cols-2 gap-2">
                            <div>
                              <label className="block text-[10px] text-slate-500">Margen %</label>
                              <input
                                type="number"
                                step="0.01"
                                placeholder="Opcional"
                                value={m}
                                onChange={(e) => handleMarginChange(idx, e.target.value)}
                                className="w-full rounded border border-slate-300 px-2 py-1 text-xs"
                              />
                            </div>
                            <div>
                              <label className="block text-[10px] text-slate-500">
                                Precio Final
                              </label>
                              <input
                                type="number"
                                step="0.01"
                                min="0"
                                placeholder="Opcional"
                                value={displayFinal}
                                onChange={(e) => handleFinalPriceChange(idx, e.target.value)}
                                className="w-full rounded border border-slate-300 px-2 py-1 text-xs font-semibold text-slate-800"
                              />
                            </div>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>

              {/* Sección Stock */}
              <section className="space-y-3 border-t border-slate-200 pt-4">
                <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500">
                  Stock y Ubicación
                </h3>
                <div className="grid gap-3 sm:grid-cols-3">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Stock Actual</label>
                    <input
                      type="number"
                      step={1}
                      min={0}
                      value={stockActual}
                      onChange={(e) => setStockActual(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Stock Mínimo</label>
                    <input
                      type="number"
                      step={1}
                      min={0}
                      value={stockMinimo}
                      onChange={(e) => setStockMinimo(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Stock Ideal</label>
                    <input
                      type="number"
                      step={1}
                      min={0}
                      value={stockIdeal}
                      onChange={(e) => setStockIdeal(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                </div>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">
                      Proveedor Habitual
                    </label>
                    <select
                      value={proveedorId ?? ''}
                      disabled={loadingSuppliers}
                      onChange={(e) =>
                        setProveedorId(e.target.value ? Number(e.target.value) : null)
                      }
                      className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none disabled:bg-slate-100"
                    >
                      <option value="">
                        {loadingSuppliers ? 'Cargando proveedores...' : 'Sin proveedor asignado'}
                      </option>
                      {suppliers.map((sup) => (
                        <option key={sup.id} value={sup.id}>
                          {sup.nombre}
                        </option>
                      ))}
                    </select>
                  </div>
                  <CreatableConfigSelect
                    headerCode="UBICACIONES"
                    valueMode="name"
                    label="Ubicación"
                    value={ubicacion || null}
                    onChange={(val) => setUbicacion(val ?? '')}
                    placeholder="Sin ubicación asignada"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700">Descripción</label>
                  <textarea
                    rows={2}
                    value={descripcion}
                    onChange={(e) => setDescripcion(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </section>
            </div>

            <footer className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:px-6 sm:py-3.5">
              <button
                type="button"
                onClick={onClose}
                className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                Cancelar
              </button>
              <button
                type="submit"
                disabled={createMutation.isPending || updateMutation.isPending}
                className="rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
              >
                {createMutation.isPending || updateMutation.isPending ? 'Guardando...' : 'Guardar'}
              </button>
            </footer>
          </form>
        )}
      </div>
    </div>
  );
}
