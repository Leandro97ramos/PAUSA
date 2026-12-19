import { useState, type FormEvent } from 'react';
import { ChevronDown, ChevronUp, History, X } from 'lucide-react';
import { DynamicSelect } from '../../../shared/components/DynamicSelect';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import type { ConfigItem } from '../../settings/types/config.types';
import {
  computeClientPreviewPrice,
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
  const [roundingDir, setRoundingDir] = useState<RoundingDirection>('ARRIBA');
  const [roundingUnit, setRoundingUnit] = useState<RoundingUnit>('DECENA');

  const initialMargins = [1, 2, 3, 4, 5].map((nro) => {
    const found = product?.listas_precios.find((l) => l.nro_lista === nro);
    return found ? String(found.margen_utilidad) : nro === 1 ? '40' : '';
  });
  const [margins, setMargins] = useState<string[]>(initialMargins);

  const [stockActual, setStockActual] = useState(String(product?.stock_actual ?? 0));
  const [stockMinimo, setStockMinimo] = useState(String(product?.stock_minimo ?? 0));
  const [stockIdeal, setStockIdeal] = useState(String(product?.stock_ideal ?? 0));
  const [ubicacion, setUbicacion] = useState(product?.ubicacion ?? '');

  const createMutation = useCreateProduct();
  const updateMutation = useUpdateProduct();
  const { data: history = [] } = usePriceHistory(product?.id ?? null);

  const handleCategoryChange = (id: number | null, item?: ConfigItem) => {
    setCategoriaId(id);
    if (!isEditing && item?.atributos) {
      const suggestedMargin = item.atributos['utilidad_sugerida'];
      if (typeof suggestedMargin === 'number') {
        setMargins((prev) => [String(suggestedMargin), ...prev.slice(1)]);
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
    const listasPrecios = margins
      .map((m, idx) => ({ nro: idx + 1, raw: m.trim() }))
      .filter((entry) => entry.nro === 1 || entry.raw !== '')
      .map((entry) => ({
        nro_lista: entry.nro,
        margen_utilidad: Number(entry.raw) || 0,
      }));

    const identidad = {
      codigo_barras: codigoBarras.trim(),
      nombre: nombre.trim(),
      descripcion: descripcion.trim() || undefined,
      marca_config_id: marcaId,
      categoria_config_id: categoriaId,
      unidad_config_id: unidadId,
      imagen_url: imagenUrl.trim() || undefined,
    };
    const finanzas = {
      precio_costo: costoNum,
      iva_config_id: ivaId,
      redondeo: {
        direccion: roundingDir,
        unidad: roundingDir === 'NINGUNO' ? ('NINGUNA' as RoundingUnit) : roundingUnit,
      },
      listas_precios: listasPrecios,
    };
    const logistica = {
      stock_actual: Number(stockActual) || 0,
      stock_minimo: Number(stockMinimo) || 0,
      stock_ideal: Number(stockIdeal) || 0,
      ubicacion: ubicacion.trim() || undefined,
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
  const lista1Preview = computeClientPreviewPrice(
    costoNum,
    Number(margins[0]) || 0,
    roundingDir,
    roundingUnit
  );

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/50">
      <div className="flex h-full w-full max-w-xl flex-col bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div>
            <h2 className="text-lg font-bold text-slate-900">
              {isEditing ? `Editar: ${product?.nombre}` : 'Nuevo Producto'}
            </h2>
            {isEditing && (
              <span className="text-xs text-slate-500">Versión #{product?.version}</span>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {isEditing && (
          <div className="flex border-b border-slate-200 px-6">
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
          <div className="flex-1 overflow-y-auto p-6">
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
          <form onSubmit={handleSubmit} className="flex flex-1 flex-col overflow-hidden">
            <div className="flex-1 space-y-6 overflow-y-auto p-6">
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
                      Código de Barras (EAN) *
                    </label>
                    <input
                      type="text"
                      required
                      value={codigoBarras}
                      onChange={(e) => setCodigoBarras(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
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
                  <DynamicSelect
                    headerCode="MARCAS"
                    label="Marca"
                    value={marcaId}
                    onChange={(id) => setMarcaId(id)}
                    required
                  />
                  <DynamicSelect
                    headerCode="CATEGORIAS"
                    label="Categoría"
                    value={categoriaId}
                    onChange={handleCategoryChange}
                    required
                  />
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <DynamicSelect
                    headerCode="UNIDADES_MEDIDA"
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
                      step="0.01"
                      min="0"
                      required
                      value={precioCosto}
                      onChange={(e) => setPrecioCosto(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                  </div>
                  <DynamicSelect
                    headerCode="ALICUOTAS_IVA"
                    label="Alícuota IVA (informativo)"
                    value={ivaId}
                    onChange={(id) => setIvaId(id)}
                    allowQuickAdd={false}
                  />
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Redondeo</label>
                    <select
                      value={roundingDir}
                      onChange={(e) => setRoundingDir(e.target.value as RoundingDirection)}
                      className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                    >
                      <option value="ARRIBA">Hacia Arriba</option>
                      <option value="ABAJO">Hacia Abajo</option>
                      <option value="NINGUNO">Sin Redondeo</option>
                    </select>
                  </div>
                  {roundingDir !== 'NINGUNO' && (
                    <div>
                      <label className="block text-xs font-semibold text-slate-700">Unidad</label>
                      <select
                        value={roundingUnit}
                        onChange={(e) => setRoundingUnit(e.target.value as RoundingUnit)}
                        className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                      >
                        <option value="DECENA">Decena ($10)</option>
                        <option value="CENTENA">Centena ($100)</option>
                      </select>
                    </div>
                  )}
                </div>

                {/* Lista 1 siempre visible */}
                <div className="rounded-lg border border-emerald-200 bg-emerald-50/50 p-3">
                  <div className="grid items-center gap-3 sm:grid-cols-2">
                    <div>
                      <label className="block text-xs font-semibold text-slate-700">
                        Lista 1 — Margen % *
                      </label>
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        required
                        value={margins[0]}
                        onChange={(e) => {
                          const next = [...margins];
                          next[0] = e.target.value;
                          setMargins(next);
                        }}
                        className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                      />
                    </div>
                    <div className="text-right">
                      <span className="block text-xs text-slate-500">Precio Final Lista 1</span>
                      <span className="text-lg font-bold text-emerald-800">
                        {formatCurrencyARS(lista1Preview)}
                      </span>
                    </div>
                  </div>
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
                      const m = margins[nro - 1];
                      const preview =
                        m.trim() !== ''
                          ? computeClientPreviewPrice(
                              costoNum,
                              Number(m) || 0,
                              roundingDir,
                              roundingUnit
                            )
                          : null;
                      return (
                        <div key={nro} className="rounded-lg border border-slate-200 p-2.5">
                          <label className="block text-xs font-semibold text-slate-700">
                            Lista {nro} — Margen %
                          </label>
                          <div className="mt-1 flex items-center justify-between gap-2">
                            <input
                              type="number"
                              step="0.01"
                              min="0"
                              placeholder="Opcional"
                              value={m}
                              onChange={(e) => {
                                const next = [...margins];
                                next[nro - 1] = e.target.value;
                                setMargins(next);
                              }}
                              className="w-24 rounded border border-slate-300 px-2 py-1 text-xs"
                            />
                            <span className="text-xs font-semibold text-slate-700">
                              {preview !== null ? formatCurrencyARS(preview) : '—'}
                            </span>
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
                      step="0.01"
                      min="0"
                      value={stockActual}
                      onChange={(e) => setStockActual(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Stock Mínimo</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={stockMinimo}
                      onChange={(e) => setStockMinimo(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700">Stock Ideal</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={stockIdeal}
                      onChange={(e) => setStockIdeal(e.target.value)}
                      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700">
                    Ubicación (ej. Heladera 1)
                  </label>
                  <input
                    type="text"
                    value={ubicacion}
                    onChange={(e) => setUbicacion(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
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

            <footer className="flex justify-end gap-2 border-t border-slate-200 bg-slate-50 px-6 py-3.5">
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
