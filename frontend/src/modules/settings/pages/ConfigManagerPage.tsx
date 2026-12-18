import { useState, type FormEvent } from 'react';
import { Eye, EyeOff, Plus, Settings2, ShieldAlert } from 'lucide-react';
import {
  useCatalogue,
  useConfigHeaders,
  useCreateConfigItem,
  useSystemParameters,
  useToggleConfigVisibility,
  useUpdateConfigItem,
} from '../../../shared/hooks/useSettings';
import type { ConfigItem } from '../types/config.types';

export function ConfigManagerPage() {
  const [activeTab, setActiveTab] = useState<'catalogues' | 'system'>('catalogues');
  const [selectedHeader, setSelectedHeader] = useState('CATEGORIAS');
  const [includeHidden, setIncludeHidden] = useState(true);
  const [newName, setNewName] = useState('');
  const [newDescription, setNewDescription] = useState('');
  const [editingParam, setEditingParam] = useState<ConfigItem | null>(null);
  const [paramJsonText, setParamJsonText] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);

  const { data: headers = [] } = useConfigHeaders();
  const { data: catalogue, isLoading } = useCatalogue(selectedHeader, includeHidden);
  const { data: systemParams = [] } = useSystemParameters();

  const createMutation = useCreateConfigItem(selectedHeader);
  const toggleVisibility = useToggleConfigVisibility(selectedHeader);
  const updateMutation = useUpdateConfigItem(selectedHeader);

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!newName.trim()) return;
    try {
      await createMutation.mutateAsync({
        nombre: newName.trim(),
        descripcion: newDescription.trim() || undefined,
      });
      setNewName('');
      setNewDescription('');
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'Error al crear ítem');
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
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-200 pb-4">
        <div>
          <div className="flex items-center gap-3">
            <Settings2 className="h-6 w-6 text-emerald-700" />
            <h1 className="text-2xl font-bold text-slate-900">Configuración y Catálogos</h1>
            <span className="rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+G
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Motor de configuraciones de 3 niveles (Módulo 01.7). Baja lógica obligatoria (RN-GEN-02).
          </p>
        </div>

        <div className="flex rounded-lg border border-slate-200 bg-white p-1">
          <button
            type="button"
            onClick={() => setActiveTab('catalogues')}
            className={`rounded-md px-3 py-1.5 text-xs font-semibold ${
              activeTab === 'catalogues'
                ? 'bg-slate-900 text-white'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Catálogos Dinámicos
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('system')}
            className={`rounded-md px-3 py-1.5 text-xs font-semibold ${
              activeTab === 'system'
                ? 'bg-slate-900 text-white'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Parámetros de Sistema
          </button>
        </div>
      </header>

      {feedback && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm text-rose-700">
          {feedback}
        </div>
      )}

      {activeTab === 'catalogues' ? (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-700">
              Catálogos
            </h2>
            <div className="space-y-1">
              {headers
                .filter((h) => h.codigo !== 'PARAMETROS_SISTEMA')
                .map((h) => (
                  <button
                    key={h.id}
                    type="button"
                    onClick={() => setSelectedHeader(h.codigo)}
                    className={`flex w-full items-center justify-between rounded-lg px-3 py-2 text-left text-sm ${
                      selectedHeader === h.codigo
                        ? 'bg-emerald-50 font-semibold text-emerald-800'
                        : 'text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <span>{h.nombre}</span>
                    <span className="text-[10px] text-slate-400">{h.tipo}</span>
                  </button>
                ))}
            </div>
          </div>

          <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-2">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">
                Ítems de {selectedHeader}
              </h2>
              <label className="flex items-center gap-2 text-xs text-slate-600">
                <input
                  type="checkbox"
                  checked={includeHidden}
                  onChange={(e) => setIncludeHidden(e.target.checked)}
                />
                Mostrar desactivados
              </label>
            </div>

            <form onSubmit={handleCreate} className="flex flex-wrap gap-2">
              <input
                type="text"
                value={newName}
                onChange={(e) => setNewName(e.target.value)}
                placeholder="Nombre del nuevo ítem..."
                required
                className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
              <input
                type="text"
                value={newDescription}
                onChange={(e) => setNewDescription(e.target.value)}
                placeholder="Descripción opcional"
                className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
              />
              <button
                type="submit"
                disabled={createMutation.isPending}
                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
              >
                <Plus className="h-4 w-4" />
                Agregar
              </button>
            </form>

            {isLoading ? (
              <p className="text-sm text-slate-500">Cargando catálogo...</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-200 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="py-2">Nombre</th>
                      <th className="py-2">Código</th>
                      <th className="py-2">Atributos</th>
                      <th className="py-2 text-right">Estado</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {(catalogue?.items ?? []).map((item) => (
                      <tr key={item.id} className={!item.visible ? 'opacity-50' : ''}>
                        <td className="py-2.5 font-medium text-slate-900">{item.nombre}</td>
                        <td className="py-2.5 font-mono text-xs text-slate-500">{item.codigo}</td>
                        <td className="py-2.5 font-mono text-xs text-slate-500">
                          {item.atributos ? JSON.stringify(item.atributos) : '—'}
                        </td>
                        <td className="py-2.5 text-right">
                          <button
                            type="button"
                            onClick={() =>
                              toggleVisibility.mutate({ id: item.id, visible: !item.visible })
                            }
                            className={`inline-flex items-center gap-1 rounded-md px-2.5 py-1 text-xs font-medium ${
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
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="mb-4 flex items-center gap-2 text-amber-800">
            <ShieldAlert className="h-5 w-5" />
            <p className="text-sm font-medium">
              Parámetros protegidos (`system_parameter = true`): solo editables por ADMIN, sin baja física ni lógica (RN-CFG-02).
            </p>
          </div>

          <div className="space-y-3">
            {systemParams.map((param) => (
              <div
                key={param.id}
                className="flex flex-wrap items-center justify-between gap-4 rounded-lg border border-slate-200 p-4"
              >
                <div>
                  <p className="font-semibold text-slate-900">{param.nombre}</p>
                  <p className="font-mono text-xs text-slate-500">{param.codigo}</p>
                  <pre className="mt-1 rounded bg-slate-50 px-2 py-1 text-xs text-slate-700">
                    {JSON.stringify(param.atributos ?? {})}
                  </pre>
                </div>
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
        </div>
      )}
    </div>
  );
}
