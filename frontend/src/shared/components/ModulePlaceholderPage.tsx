import { Activity, AlertCircle, CheckCircle2, RefreshCw } from 'lucide-react';
import { useHealthCheck } from '../hooks/useHealthCheck';

interface ModulePlaceholderPageProps {
  title: string;
  shortcut: string;
  description: string;
}

export function ModulePlaceholderPage({
  title,
  shortcut,
  description,
}: ModulePlaceholderPageProps) {
  const { data, isLoading, isError, error, refetch, isFetching } = useHealthCheck();

  return (
    <div className="space-y-6">
      <header className="flex items-center justify-between border-b border-slate-200 pb-4">
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
            <span className="rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              {shortcut}
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">{description}</p>
        </div>
      </header>

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Activity className="h-5 w-5 text-slate-700" />
            <h2 className="text-base font-semibold text-slate-900">
              Estado de Conectividad Backend (GET /api/v1/health)
            </h2>
          </div>
          <button
            type="button"
            onClick={() => refetch()}
            disabled={isFetching}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${isFetching ? 'animate-spin' : ''}`} />
            Verificar
          </button>
        </div>

        <div className="mt-4">
          {isLoading && (
            <p className="text-sm text-slate-500">Consultando servidor Spring Boot...</p>
          )}

          {isError && (
            <div className="flex items-start gap-2.5 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" />
              <div>
                <p className="font-semibold">Sin conexión con el backend</p>
                <p className="text-xs text-rose-700">
                  {error instanceof Error ? error.message : 'Error desconocido'}
                </p>
              </div>
            </div>
          )}

          {data && (
            <div className="flex items-start gap-2.5 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-900">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
              <div className="grid w-full grid-cols-2 gap-2 sm:grid-cols-4">
                <div>
                  <span className="block text-xs text-emerald-700">Estado</span>
                  <span className="font-semibold">{data.status}</span>
                </div>
                <div>
                  <span className="block text-xs text-emerald-700">Servicio</span>
                  <span className="font-semibold">{data.service}</span>
                </div>
                <div>
                  <span className="block text-xs text-emerald-700">Versión</span>
                  <span className="font-semibold">{data.version}</span>
                </div>
                <div>
                  <span className="block text-xs text-emerald-700">Timestamp</span>
                  <span className="font-mono text-xs">
                    {new Date(data.timestamp).toLocaleTimeString('es-AR')}
                  </span>
                </div>
              </div>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
