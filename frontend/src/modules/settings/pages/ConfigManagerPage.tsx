import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Check,
  ExternalLink,
  Eye,
  EyeOff,
  FolderPlus,
  Loader2,
  Lock,
  Pencil,
  Plus,
  Search,
  Settings2,
  ShieldAlert,
  Truck,
  X,
} from 'lucide-react';
import { useAuth } from '../../../app/AuthContext';
import { LazyLoadFooter } from '../../../shared/components/LazyLoadFooter';
import { FeatureGate } from '../../../shared/components/subscription/FeatureGate';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useLazyLoadList } from '../../../shared/hooks/useLazyLoadList';
import {
  useCatalogue,
  useConfigHeaders,
  useConfigTypes,
  useCreateConfigHeader,
  useCreateConfigItem,
  useSystemParameters,
  useToggleConfigVisibility,
  useUpdateConfigItem,
} from '../../../shared/hooks/useSettings';
import { ConfigAttributeInputs } from '../components/ConfigAttributeInputs';
import { EmployeesManager } from '../components/EmployeesManager';
import { MyPlanPanel } from '../components/MyPlanPanel';
import type { ConfigHeader, ConfigItem } from '../types/config.types';
import {
  attributeFormFromItem,
  buildAttributesPayload,
  CONFIG_TYPE_LABELS,
  CONFIG_TYPE_ORDER,
  createDefaultAttributeForm,
  formatConfigAttributeSummary,
  hasTypedAttributes,
  isProtectedConfigItem,
  type TypedAttributeFormState,
} from '../utils/configAttributes';

export function ConfigManagerPage() {
  const { user } = useAuth();
  const isAdmin = user?.rol === 'ADMIN';
  const [searchParams] = useSearchParams();
  const initialTab = searchParams.get('tab');

  const [selectedHeader, setSelectedHeader] = useState(
    initialTab === 'MI_PLAN' ? 'MI_PLAN' : 'CATEGORIAS'
  );

  useEffect(() => {
    const tab = searchParams.get('tab');
    if (tab === 'MI_PLAN') {
      setSelectedHeader('MI_PLAN');
    }
  }, [searchParams]);
  const [includeHidden, setIncludeHidden] = useState(true);
  const [itemSearch, setItemSearch] = useState('');
  const debouncedItemSearch = useDebouncedValue(itemSearch, 200);

  // Form alta de ítem
  const [newName, setNewName] = useState('');
  const [newDescription, setNewDescription] = useState('');
  const [newAttrForm, setNewAttrForm] = useState<TypedAttributeFormState>(() =>
    createDefaultAttributeForm('CATEGORIAS')
  );

  // Form alta manual de cabecera (ADMIN)
  const [showNewHeaderForm, setShowNewHeaderForm] = useState(false);
  const [newHeaderTipoId, setNewHeaderTipoId] = useState<number | ''>('');
  const [newHeaderName, setNewHeaderName] = useState('');
  const [newHeaderCode, setNewHeaderCode] = useState('');

  // Edición inline de ítem
  const [editingItemId, setEditingItemId] = useState<number | null>(null);
  const [editItemName, setEditItemName] = useState('');
  const [editItemDescription, setEditItemDescription] = useState('');
  const [editAttrForm, setEditAttrForm] = useState<TypedAttributeFormState>(() =>
    createDefaultAttributeForm('CATEGORIAS')
  );

  // Edición de parámetros de sistema
  const [editingParam, setEditingParam] = useState<ConfigItem | null>(null);
  const [paramJsonText, setParamJsonText] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);

  const isSystemSection = selectedHeader === 'PARAMETROS_SISTEMA';
  const isEmployeesSection = selectedHeader === 'EMPLEADOS';
  const isMyPlanSection = selectedHeader === 'MI_PLAN';

  const { data: configTypes = [] } = useConfigTypes();
  const { data: headers = [] } = useConfigHeaders();
  const { data: catalogue, isLoading } = useCatalogue(
    selectedHeader,
    includeHidden,
    !isSystemSection && !isEmployeesSection && !isMyPlanSection
  );
  const { data: systemParams = [] } = useSystemParameters();

  const createHeaderMutation = useCreateConfigHeader();
  const createMutation = useCreateConfigItem(selectedHeader);
  const toggleVisibility = useToggleConfigVisibility(selectedHeader);
  const updateMutation = useUpdateConfigItem(selectedHeader);

  const selectedHeaderObj = headers.find((h) => h.codigo === selectedHeader);
  const isTypedHeader = hasTypedAttributes(selectedHeader);

  const catalogueItems = useMemo(() => catalogue?.items ?? [], [catalogue]);
  const normalizeText = (text: string) =>
    text
      .trim()
      .toLowerCase()
      .normalize('NFD')
      .replace(/\p{M}+/gu, '');

  const normalizedItemSearch = normalizeText(debouncedItemSearch);
  const isWaitingItemSearch = normalizeText(itemSearch) !== normalizedItemSearch;

  const filteredCatalogueItems = useMemo(() => {
    if (!normalizedItemSearch) return catalogueItems;
    return catalogueItems.filter(
      (item) =>
        normalizeText(item.nombre).includes(normalizedItemSearch) ||
        normalizeText(item.codigo).includes(normalizedItemSearch) ||
        normalizeText(item.descripcion ?? '').includes(normalizedItemSearch)
    );
  }, [catalogueItems, normalizedItemSearch]);

  const {
    visibleItems: visibleCatalogueItems,
    visibleCount: visibleCatalogueCount,
    totalCount: totalCatalogueCount,
    hasMore: hasMoreCatalogueItems,
    sentinelRef: catalogueSentinelRef,
    loadMore: loadMoreCatalogueItems,
  } = useLazyLoadList(filteredCatalogueItems, {
    batchSize: 25,
    resetKey: `${selectedHeader}|${includeHidden}|${normalizedItemSearch}`,
  });

  // Agrupar cabeceras por configuracion_tipo (tipoNombre)
  const groupedHeaders = useMemo(() => {
    const groups = new Map<string, ConfigHeader[]>();
    for (const h of headers) {
      const groupKey = h.tipoNombre || 'OTROS';
      const list = groups.get(groupKey) ?? [];
      list.push(h);
      groups.set(groupKey, list);
    }

    const orderedKeys = [
      ...CONFIG_TYPE_ORDER.filter((k) => groups.has(k)),
      ...Array.from(groups.keys()).filter((k) => !CONFIG_TYPE_ORDER.includes(k)),
    ];

    return orderedKeys.map((key) => ({
      typeCode: key,
      typeLabel: CONFIG_TYPE_LABELS[key] ?? key,
      items: groups.get(key) ?? [],
    }));
  }, [headers]);

  const handleSelectHeader = (codigo: string) => {
    setSelectedHeader(codigo);
    setEditingItemId(null);
    setEditingParam(null);
    setFeedback(null);
    setNewName('');
    setNewDescription('');
    setNewAttrForm(createDefaultAttributeForm(codigo));
    setItemSearch('');
  };

  const handleCreateHeader = async (e: FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!newHeaderTipoId || !newHeaderName.trim()) return;
    try {
      const created = await createHeaderMutation.mutateAsync({
        tipoId: Number(newHeaderTipoId),
        nombre: newHeaderName.trim(),
        codigo: newHeaderCode.trim() || undefined,
      });
      setNewHeaderName('');
      setNewHeaderCode('');
      setShowNewHeaderForm(false);
      handleSelectHeader(created.codigo);
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'Error al crear cabecera');
    }
  };

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!newName.trim()) return;

    const { atributos, error: attrError } = buildAttributesPayload(
      selectedHeader,
      newAttrForm
    );
    if (attrError) {
      setFeedback(attrError);
      return;
    }

    try {
      await createMutation.mutateAsync({
        nombre: newName.trim(),
        descripcion: newDescription.trim() || undefined,
        atributos,
      });
      setNewName('');
      setNewDescription('');
      setNewAttrForm(createDefaultAttributeForm(selectedHeader));
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'Error al crear ítem');
    }
  };

  const startEditItem = (item: ConfigItem) => {
    setFeedback(null);
    setEditingItemId(item.id);
    setEditItemName(item.nombre);
    setEditItemDescription(item.descripcion ?? '');
    setEditAttrForm(attributeFormFromItem(selectedHeader, item));
  };

  const cancelEditItem = () => {
    setEditingItemId(null);
    setEditItemName('');
    setEditItemDescription('');
  };

  const handleSaveItem = async (item: ConfigItem) => {
    setFeedback(null);
    const trimmedName = editItemName.trim();
    if (!trimmedName) {
      setFeedback('El nombre no puede estar vacío.');
      return;
    }

    const { atributos, error: attrError } = buildAttributesPayload(
      selectedHeader,
      editAttrForm,
      item.atributos
    );
    if (attrError) {
      setFeedback(attrError);
      return;
    }

    try {
      await updateMutation.mutateAsync({
        id: item.id,
        payload: {
          nombre: trimmedName,
          descripcion: editItemDescription.trim() || undefined,
          atributos: isTypedHeader ? atributos : undefined,
        },
      });
      cancelEditItem();
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'Error al actualizar ítem');
    }
  };

  const handleSaveSystemParam = async (e: FormEvent) => {
    e.preventDefault();
    if (!editingParam) return;
    setFeedback(null);
    try {
      const parsed = paramJsonText.trim()
        ? (JSON.parse(paramJsonText) as Record<string, unknown>)
        : {};
      await updateMutation.mutateAsync({
        id: editingParam.id,
        payload: {
          nombre: editingParam.nombre,
          descripcion: editingParam.descripcion ?? undefined,
          atributos: parsed,
        },
      });
      setEditingParam(null);
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'JSON inválido o error al guardar');
    }
  };

  return (
    <div className="min-w-0 space-y-5">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Settings2 className="h-6 w-6 shrink-0 text-emerald-700" />
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Configuración y Catálogos</h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+G
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Motor de configuraciones de 3 niveles (Módulo 01.7). Baja lógica obligatoria (RN-GEN-02).
          </p>
        </div>

        <Link
          to="/contacts?tab=suppliers"
          className="inline-flex shrink-0 items-center gap-1.5 self-start whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:border-emerald-300 hover:bg-emerald-50 hover:text-emerald-800 sm:self-auto"
        >
          <Truck className="h-4 w-4 shrink-0 text-emerald-700" />
          Administrar Proveedores
          <ExternalLink className="h-3.5 w-3.5 shrink-0 text-slate-400" />
        </Link>
      </header>

      {feedback && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-700">
          {feedback}
        </div>
      )}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-3 lg:gap-6">
        {/* Selector compacto de cabecera para móvil / tablet (< lg) */}
        <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-3.5 shadow-sm lg:hidden">
          <div className="flex items-center justify-between gap-2">
            <label
              htmlFor="config-header-mobile-select"
              className="text-xs font-bold uppercase tracking-wider text-slate-700"
            >
              Catálogo / Sección
            </label>
            {isAdmin && (
              <button
                type="button"
                onClick={() => {
                  setShowNewHeaderForm((prev) => !prev);
                  setFeedback(null);
                  if (!newHeaderTipoId && configTypes.length > 0) {
                    const firstCat = configTypes.find((t) => t.esCatalogo) ?? configTypes[0];
                    setNewHeaderTipoId(firstCat.id);
                  }
                }}
                className="inline-flex shrink-0 items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
              >
                <FolderPlus className="h-3.5 w-3.5" />
                Nueva
              </button>
            )}
          </div>

          <select
            id="config-header-mobile-select"
            value={selectedHeader}
            onChange={(e) => handleSelectHeader(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-semibold text-slate-800 focus:border-emerald-500 focus:outline-none"
          >
            {groupedHeaders.map((group) => (
              <optgroup key={group.typeCode} label={group.typeLabel}>
                {group.items.map((h) => (
                  <option key={h.id} value={h.codigo}>
                    {h.nombre}
                    {!h.esCatalogo ? ' (Admin)' : ''}
                  </option>
                ))}
                {group.typeCode === 'TURNOS' && isAdmin && (
                  <option value="EMPLEADOS">Empleados (Admin)</option>
                )}
              </optgroup>
            ))}
            <optgroup label="Suscripción">
              <option value="MI_PLAN">Mi Plan y Suscripción</option>
            </optgroup>
          </select>

          {isAdmin && showNewHeaderForm && (
            <form
              onSubmit={handleCreateHeader}
              className="space-y-2 rounded-lg border border-emerald-200 bg-emerald-50/40 p-3"
            >
              <p className="text-xs font-bold uppercase tracking-wide text-emerald-800">
                Nueva cabecera (ADMIN)
              </p>
              <select
                required
                value={newHeaderTipoId}
                onChange={(e) =>
                  setNewHeaderTipoId(e.target.value ? Number(e.target.value) : '')
                }
                className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-sm focus:border-emerald-500 focus:outline-none"
              >
                <option value="">Seleccionar tipo...</option>
                {configTypes.map((t) => (
                  <option key={t.id} value={t.id}>
                    {CONFIG_TYPE_LABELS[t.nombre] ?? t.nombre} ({t.nombre})
                  </option>
                ))}
              </select>
              <input
                type="text"
                required
                value={newHeaderName}
                onChange={(e) => setNewHeaderName(e.target.value)}
                placeholder="Nombre (ej. Sectores)"
                className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-sm focus:border-emerald-500 focus:outline-none"
              />
              <input
                type="text"
                value={newHeaderCode}
                onChange={(e) => setNewHeaderCode(e.target.value)}
                placeholder="Código opcional (UPPER_SNAKE)"
                className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 font-mono text-sm focus:border-emerald-500 focus:outline-none"
              />
              <div className="flex flex-wrap justify-end gap-1.5">
                <button
                  type="button"
                  onClick={() => setShowNewHeaderForm(false)}
                  className="rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-600"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  disabled={createHeaderMutation.isPending}
                  className="rounded-md bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                >
                  {createHeaderMutation.isPending ? 'Creando...' : 'Crear'}
                </button>
              </div>
            </form>
          )}
        </div>

        {/* Panel lateral agrupado por configuracion_tipo (>= lg) */}
        <aside className="hidden space-y-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm lg:block">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700">
              Catálogos por Grupo
            </h2>
            {isAdmin && (
              <button
                type="button"
                onClick={() => {
                  setShowNewHeaderForm((prev) => !prev);
                  setFeedback(null);
                  if (!newHeaderTipoId && configTypes.length > 0) {
                    const firstCat = configTypes.find((t) => t.esCatalogo) ?? configTypes[0];
                    setNewHeaderTipoId(firstCat.id);
                  }
                }}
                className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
              >
                <FolderPlus className="h-3.5 w-3.5" />
                Nueva
              </button>
            )}
          </div>

          {isAdmin && showNewHeaderForm && (
            <form
              onSubmit={handleCreateHeader}
              className="space-y-2 rounded-lg border border-emerald-200 bg-emerald-50/40 p-3"
            >
              <p className="text-xs font-bold uppercase tracking-wide text-emerald-800">
                Nueva cabecera (ADMIN)
              </p>
              <select
                required
                value={newHeaderTipoId}
                onChange={(e) =>
                  setNewHeaderTipoId(e.target.value ? Number(e.target.value) : '')
                }
                className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-sm focus:border-emerald-500 focus:outline-none"
              >
                <option value="">Seleccionar tipo...</option>
                {configTypes.map((t) => (
                  <option key={t.id} value={t.id}>
                    {CONFIG_TYPE_LABELS[t.nombre] ?? t.nombre} ({t.nombre})
                  </option>
                ))}
              </select>
              <input
                type="text"
                required
                value={newHeaderName}
                onChange={(e) => setNewHeaderName(e.target.value)}
                placeholder="Nombre (ej. Sectores)"
                className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-sm focus:border-emerald-500 focus:outline-none"
              />
              <input
                type="text"
                value={newHeaderCode}
                onChange={(e) => setNewHeaderCode(e.target.value)}
                placeholder="Código opcional (UPPER_SNAKE)"
                className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 font-mono text-sm focus:border-emerald-500 focus:outline-none"
              />
              <div className="flex justify-end gap-1.5">
                <button
                  type="button"
                  onClick={() => setShowNewHeaderForm(false)}
                  className="rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-600"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  disabled={createHeaderMutation.isPending}
                  className="rounded-md bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                >
                  {createHeaderMutation.isPending ? 'Creando...' : 'Crear'}
                </button>
              </div>
            </form>
          )}

          <div className="space-y-4">
            {groupedHeaders.map((group) => (
              <div key={group.typeCode} className="space-y-1">
                <p className="px-2 text-xs font-bold uppercase tracking-wider text-slate-400">
                  {group.typeLabel}
                </p>
                {group.items.map((h) => (
                  <button
                    key={h.id}
                    type="button"
                    onClick={() => handleSelectHeader(h.codigo)}
                    className={`flex w-full items-center justify-between gap-2 rounded-lg px-3 py-2 text-left text-sm transition ${
                      selectedHeader === h.codigo
                        ? 'bg-emerald-50 font-semibold text-emerald-800'
                        : 'text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <span className="truncate">{h.nombre}</span>
                    {!h.esCatalogo && (
                      <span className="shrink-0 rounded bg-amber-100 px-1.5 py-0.5 text-xs font-semibold text-amber-800">
                        Admin
                      </span>
                    )}
                  </button>
                ))}
                {group.typeCode === 'TURNOS' && isAdmin && (
                  <button
                    type="button"
                    onClick={() => handleSelectHeader('EMPLEADOS')}
                    className={`flex w-full items-center justify-between gap-2 rounded-lg px-3 py-2 text-left text-sm transition ${
                      isEmployeesSection
                        ? 'bg-emerald-50 font-semibold text-emerald-800'
                        : 'text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <span className="truncate">Empleados</span>
                    <span className="shrink-0 rounded bg-amber-100 px-1.5 py-0.5 text-xs font-semibold text-amber-800">
                      Admin
                    </span>
                  </button>
                )}
              </div>
            ))}
          </div>

          <div className="border-t border-slate-100 pt-3 space-y-2">
            <p className="px-2 text-xs font-bold uppercase tracking-wider text-slate-400">
              Suscripción
            </p>
            <button
              type="button"
              onClick={() => handleSelectHeader('MI_PLAN')}
              className={`flex w-full items-center justify-between gap-2 rounded-lg px-3 py-2 text-left text-sm transition ${
                isMyPlanSection
                  ? 'bg-emerald-50 font-semibold text-emerald-800'
                  : 'text-slate-700 hover:bg-slate-50'
              }`}
            >
              <span className="truncate">Mi Plan y Suscripción</span>
            </button>
          </div>

          <div className="border-t border-slate-100 pt-3">
            <p className="mb-1.5 px-2 text-xs font-bold uppercase tracking-wider text-slate-400">
              Accesos directos
            </p>
            <Link
              to="/contacts?tab=suppliers"
              className="flex w-full items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm font-medium text-slate-700 transition hover:border-emerald-300 hover:bg-emerald-50 hover:text-emerald-800"
            >
              <span className="inline-flex items-center gap-2">
                <Truck className="h-4 w-4 text-emerald-700" />
                Proveedores
              </span>
              <ExternalLink className="h-3.5 w-3.5 text-slate-400" />
            </Link>
            <p className="mt-1 px-2 text-xs text-slate-500">
              Se administran en Contactos sin duplicar el CRUD.
            </p>
          </div>
        </aside>

        {/* Panel derecho: Empleados, Parámetros de Sistema o Catálogo */}
        <section className="min-w-0 space-y-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5 lg:col-span-2">
          {isMyPlanSection ? (
            <MyPlanPanel />
          ) : isEmployeesSection && isAdmin ? (
            <EmployeesManager />
          ) : isSystemSection ? (
            <>
              <div className="mb-2 flex items-center gap-2 text-amber-800">
                <ShieldAlert className="h-5 w-5 shrink-0" />
                <p className="text-sm font-medium">
                  Parámetros protegidos (<code>system_parameter = true</code>): solo editables por
                  ADMIN, sin baja física ni lógica (RN-CFG-02).
                </p>
              </div>

              <div className="space-y-3">
                {systemParams.map((param) => (
                  <div
                    key={param.id}
                    className="flex flex-wrap items-center justify-between gap-4 rounded-lg border border-slate-200 p-4"
                  >
                    <div className="min-w-0 flex-1">
                      <p className="font-semibold text-slate-900">{param.nombre}</p>
                      <p className="font-mono text-xs text-slate-500">{param.codigo}</p>
                      <pre className="mt-1 overflow-x-auto whitespace-pre-wrap break-all rounded bg-slate-50 px-2 py-1 text-xs text-slate-700">
                        {JSON.stringify(param.atributos ?? {})}
                      </pre>
                    </div>
                    {isAdmin &&
                      (param.codigo === 'SAFE_BOX_SPREADSHEET_ID' ? (
                        <FeatureGate feature="caja_fuerte_sheets" variant="inline">
                          <button
                            type="button"
                            onClick={() => {
                              setEditingParam(param);
                              setParamJsonText(JSON.stringify(param.atributos ?? {}, null, 2));
                            }}
                            className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                          >
                            Editar JSON
                          </button>
                        </FeatureGate>
                      ) : (
                        <button
                          type="button"
                          onClick={() => {
                            setEditingParam(param);
                            setParamJsonText(JSON.stringify(param.atributos ?? {}, null, 2));
                          }}
                          className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          Editar JSON
                        </button>
                      ))}
                  </div>
                ))}
              </div>

              {editingParam && (
                <form
                  onSubmit={handleSaveSystemParam}
                  className="mt-4 space-y-3 rounded-lg border border-emerald-200 bg-emerald-50/40 p-4"
                >
                  <p className="text-sm font-semibold text-slate-900">
                    Editando: {editingParam.nombre}
                  </p>
                  <textarea
                    rows={4}
                    value={paramJsonText}
                    onChange={(e) => setParamJsonText(e.target.value)}
                    className="w-full rounded-lg border border-slate-300 p-2.5 font-mono text-xs focus:border-emerald-500 focus:outline-none"
                  />
                  <div className="flex justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => setEditingParam(null)}
                      className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700"
                    >
                      Cancelar
                    </button>
                    <button
                      type="submit"
                      className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                    >
                      Guardar Parámetro
                    </button>
                  </div>
                </form>
              )}
            </>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-base font-bold text-slate-900">
                    {selectedHeaderObj?.nombre ?? selectedHeader}
                  </h2>
                  <p className="font-mono text-xs text-slate-400">
                    {selectedHeader}
                    {selectedHeaderObj?.tipoNombre ? ` · ${selectedHeaderObj.tipoNombre}` : ''}
                  </p>
                </div>
                <label className="flex cursor-pointer items-center gap-2 text-xs text-slate-600">
                  <input
                    type="checkbox"
                    checked={includeHidden}
                    onChange={(e) => setIncludeHidden(e.target.checked)}
                  />
                  Mostrar desactivados
                </label>
              </div>

              {selectedHeader === 'UNIDADES_REDONDEO' && (
                <p className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-600">
                  Cambiar o desactivar una regla de redondeo solo aplica a cálculos nuevos o
                  ediciones explícitas; no recalcula precios ya guardados.
                </p>
              )}

              {/* Formulario de alta tipado */}
              <form
                onSubmit={handleCreate}
                className="space-y-3 rounded-lg border border-slate-200 bg-slate-50/70 p-3.5"
              >
                <div className="flex flex-wrap items-end gap-2.5">
                  <div className="w-full min-w-[180px] sm:w-auto sm:flex-1">
                    <label className="mb-1 block text-xs font-semibold text-slate-600">
                      Nombre *
                    </label>
                    <input
                      type="text"
                      value={newName}
                      onChange={(e) => setNewName(e.target.value)}
                      placeholder="Nombre del nuevo ítem..."
                      required
                      className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                    />
                  </div>

                  {!isTypedHeader && (
                    <div className="w-full min-w-[180px] sm:w-auto sm:flex-1">
                      <label className="mb-1 block text-xs font-semibold text-slate-600">
                        Descripción (opcional)
                      </label>
                      <input
                        type="text"
                        value={newDescription}
                        onChange={(e) => setNewDescription(e.target.value)}
                        placeholder="Descripción opcional"
                        className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                      />
                    </div>
                  )}

                  <button
                    type="submit"
                    disabled={createMutation.isPending}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                  >
                    <Plus className="h-4 w-4" />
                    Agregar
                  </button>
                </div>

                {isTypedHeader && (
                  <ConfigAttributeInputs
                    headerCode={selectedHeader}
                    value={newAttrForm}
                    onChange={setNewAttrForm}
                  />
                )}
              </form>

              {/* Buscador de ítems del catálogo */}
              {catalogueItems.length > 0 && (
                <div className="relative max-w-md">
                  <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                  <input
                    type="text"
                    value={itemSearch}
                    onChange={(e) => setItemSearch(e.target.value)}
                    placeholder="Buscar ítem por nombre, código o descripción..."
                    className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-9 text-sm focus:border-emerald-500 focus:outline-none"
                  />
                  {isWaitingItemSearch && (
                    <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
                  )}
                </div>
              )}

              {isLoading ? (
                <div className="divide-y divide-slate-100 rounded-lg border border-slate-200 p-4" aria-label="Cargando catálogo">
                  {Array.from({ length: 5 }).map((_, i) => (
                    <div key={i} className="flex animate-pulse items-center justify-between gap-4 py-2.5">
                      <div className="h-4 w-40 rounded bg-slate-200" />
                      <div className="h-4 w-28 rounded bg-slate-100" />
                      <div className="h-4 w-32 rounded bg-slate-100" />
                      <div className="h-6 w-24 rounded-md bg-slate-100" />
                    </div>
                  ))}
                </div>
              ) : catalogueItems.length === 0 ? (
                <p className="rounded-lg border border-dashed border-slate-200 p-6 text-center text-sm text-slate-500">
                  Todavía no hay ítems cargados en este catálogo.
                </p>
              ) : filteredCatalogueItems.length === 0 ? (
                <p className="rounded-lg border border-dashed border-slate-200 p-6 text-center text-sm text-slate-500">
                  Sin coincidencias para "{itemSearch.trim()}".
                </p>
              ) : (
                <div className="w-full overflow-x-auto rounded-lg border border-slate-200">
                  <table className="min-w-[560px] w-full text-left text-sm">
                    <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-2.5 py-2">Nombre</th>
                        <th className="whitespace-nowrap px-2.5 py-2">Código</th>
                        <th className="px-2.5 py-2">
                          {isTypedHeader ? 'Configuración' : 'Descripción'}
                        </th>
                        <th className="whitespace-nowrap px-2.5 py-2 text-right">Acciones</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {visibleCatalogueItems.map((item) => {
                        const isEditingRow = editingItemId === item.id;
                        const isProtected = isProtectedConfigItem(selectedHeader, item.codigo);
                        const isGlobal = item.companyId == null;
                        const canEdit = !item.systemParameter && (!isGlobal || isAdmin);
                        const canToggleVisibility = canEdit && !isProtected;

                        return (
                          <tr key={item.id} className={!item.visible ? 'opacity-55' : ''}>
                            <td className="px-2.5 py-2.5 font-medium text-slate-900">
                              {isEditingRow ? (
                                <input
                                  type="text"
                                  value={editItemName}
                                  onChange={(e) => setEditItemName(e.target.value)}
                                  autoFocus
                                  onKeyDown={(e) => {
                                    if (e.key === 'Enter') {
                                      e.preventDefault();
                                      void handleSaveItem(item);
                                    } else if (e.key === 'Escape') {
                                      cancelEditItem();
                                    }
                                  }}
                                  className="w-full rounded-md border border-emerald-400 px-2 py-1 text-sm focus:border-emerald-600 focus:outline-none"
                                />
                              ) : (
                                <div className="flex flex-wrap items-center gap-1.5">
                                  <span>{item.nombre}</span>
                                  {isProtected && (
                                    <span
                                      title="Ítem crítico protegido: no se puede cambiar código ni desactivar"
                                      className="inline-flex items-center gap-0.5 rounded-full bg-amber-50 px-1.5 py-0.5 text-xs font-semibold text-amber-800"
                                    >
                                      <Lock className="h-2.5 w-2.5" />
                                      Protegido
                                    </span>
                                  )}
                                </div>
                              )}
                            </td>
                            <td className="whitespace-nowrap px-2.5 py-2.5 font-mono text-xs text-slate-500">
                              {item.codigo}
                            </td>
                            <td className="px-2.5 py-2.5 text-sm text-slate-600">
                              {isEditingRow ? (
                                isTypedHeader ? (
                                  <ConfigAttributeInputs
                                    headerCode={selectedHeader}
                                    value={editAttrForm}
                                    onChange={setEditAttrForm}
                                    compact
                                  />
                                ) : (
                                  <input
                                    type="text"
                                    value={editItemDescription}
                                    onChange={(e) => setEditItemDescription(e.target.value)}
                                    placeholder="Descripción opcional"
                                    className="w-full rounded-md border border-slate-300 px-2 py-1 text-sm focus:border-emerald-500 focus:outline-none"
                                  />
                                )
                              ) : (
                                <span>{formatConfigAttributeSummary(selectedHeader, item)}</span>
                              )}
                            </td>
                            <td className="whitespace-nowrap px-2.5 py-2.5 text-right">
                              <div className="inline-flex items-center justify-end gap-1.5">
                                {isEditingRow ? (
                                  <>
                                    <button
                                      type="button"
                                      disabled={updateMutation.isPending}
                                      onClick={() => void handleSaveItem(item)}
                                      title="Guardar cambios"
                                      className="inline-flex items-center gap-1 rounded-md bg-emerald-600 px-2 py-1 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                                    >
                                      <Check className="h-3.5 w-3.5" />
                                      Guardar
                                    </button>
                                    <button
                                      type="button"
                                      onClick={cancelEditItem}
                                      title="Cancelar edición"
                                      className="inline-flex items-center rounded-md border border-slate-300 bg-white px-2 py-1 text-xs font-medium text-slate-600 hover:bg-slate-50"
                                    >
                                      <X className="h-3.5 w-3.5" />
                                    </button>
                                  </>
                                ) : (
                                  <>
                                    {canEdit && (
                                      <button
                                        type="button"
                                        onClick={() => startEditItem(item)}
                                        title="Editar ítem"
                                        className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                                      >
                                        <Pencil className="h-3.5 w-3.5 text-slate-500" />
                                        Editar
                                      </button>
                                    )}
                                    <button
                                      type="button"
                                      disabled={!canToggleVisibility}
                                      title={
                                        isProtected
                                          ? 'Ítem crítico protegido (no se puede desactivar)'
                                          : !canEdit
                                            ? 'Solo ADMIN puede modificar ítems globales'
                                            : item.visible
                                              ? 'Desactivar (baja lógica)'
                                              : 'Reactivar'
                                      }
                                      onClick={() => {
                                        if (!canToggleVisibility) return;
                                        setFeedback(null);
                                        toggleVisibility.mutate(
                                          { id: item.id, visible: !item.visible },
                                          {
                                            onError: (err) =>
                                              setFeedback(
                                                err instanceof Error
                                                  ? err.message
                                                  : 'Error al cambiar estado'
                                              ),
                                          }
                                        );
                                      }}
                                      className={`inline-flex items-center gap-1 rounded-md px-2.5 py-1 text-xs font-medium disabled:cursor-not-allowed disabled:opacity-50 ${
                                        item.visible
                                          ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                                          : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                                      }`}
                                    >
                                      {item.visible ? (
                                        <>
                                          <Eye className="h-3.5 w-3.5" /> Activo
                                        </>
                                      ) : (
                                        <>
                                          <EyeOff className="h-3.5 w-3.5" /> Oculto
                                        </>
                                      )}
                                    </button>
                                  </>
                                )}
                              </div>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                  <LazyLoadFooter
                    visibleCount={visibleCatalogueCount}
                    totalCount={totalCatalogueCount}
                    hasMore={hasMoreCatalogueItems}
                    sentinelRef={catalogueSentinelRef}
                    onLoadMore={loadMoreCatalogueItems}
                    itemLabel="ítems"
                  />
                </div>
              )}
            </>
          )}
        </section>
      </div>
    </div>
  );
}
