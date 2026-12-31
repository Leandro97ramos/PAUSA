import { useEffect, useMemo, useState } from 'react';
import { Clock, Loader2, Search } from 'lucide-react';
import { useDebouncedValue } from '../../../shared/hooks/useDebouncedValue';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import {
  useHistoryEmployeesQuery,
  useHistoryMovementsQuery,
} from '../hooks/useHistoryQueries';
import type { HistoryScopeState } from '../types/history.types';
import { toLocalEndOfDayIso, toLocalStartOfDayIso } from '../types/history.types';

type MovementTypeFilter = 'TODOS' | 'INGRESO' | 'EGRESO' | 'RETIRO_CAJA_FUERTE';

interface MovementsHistoryTabProps {
  scopeState: HistoryScopeState;
  resetVersion: number;
}

export function MovementsHistoryTab({ scopeState, resetVersion }: MovementsHistoryTabProps) {
  const [tipo, setTipo] = useState<MovementTypeFilter>('TODOS');
  const [incluirRetiros, setIncluirRetiros] = useState(true);
  const [destino, setDestino] = useState('');
  const [motivoId, setMotivoId] = useState('');
  const [empleadoId, setEmpleadoId] = useState('');
  const [searchText, setSearchText] = useState('');
  const debouncedSearchText = useDebouncedValue(searchText, 200);
  const [page, setPage] = useState(0);

  const { data: destinosCatalogue } = useCatalogue('DESTINOS_CAJA', false);
  const { data: motivosIngresoCatalogue } = useCatalogue('MOTIVO_INGRESO', false);
  const { data: motivosEgresoCatalogue } = useCatalogue('MOTIVO_EGRESO', false);
  const { data: employees = [] } = useHistoryEmployeesQuery();

  const destinos = destinosCatalogue?.items ?? [];
  const motivoOptions = useMemo(() => {
    const ing = motivosIngresoCatalogue?.items ?? [];
    const egr = motivosEgresoCatalogue?.items ?? [];
    if (tipo === 'INGRESO') return ing;
    if (tipo === 'EGRESO') return egr;
    if (tipo === 'RETIRO_CAJA_FUERTE') return [];
    return [...ing, ...egr];
  }, [tipo, motivosIngresoCatalogue, motivosEgresoCatalogue]);

  useEffect(() => {
    setTipo('TODOS');
    setIncluirRetiros(true);
    setDestino('');
    setMotivoId('');
    setEmpleadoId('');
    setSearchText('');
    setPage(0);
  }, [resetVersion]);

  useEffect(() => {
    setPage(0);
  }, [scopeState.scope, scopeState.desde, scopeState.hasta, scopeState.activeTurnoId, scopeState.activeJornadaId]);

  const missingOpenScope =
    (scopeState.scope === 'turno' && scopeState.activeTurnoId == null) ||
    (scopeState.scope === 'jornada' && scopeState.activeJornadaId == null);

  const { data, isLoading, isFetching, isError, error } = useHistoryMovementsQuery(
    {
      turnoId: scopeState.scope === 'turno' ? (scopeState.activeTurnoId ?? undefined) : undefined,
      jornadaId: scopeState.scope === 'jornada' ? (scopeState.activeJornadaId ?? undefined) : undefined,
      desde: scopeState.scope === 'historico' ? toLocalStartOfDayIso(scopeState.desde) : undefined,
      hasta: scopeState.scope === 'historico' ? toLocalEndOfDayIso(scopeState.hasta) : undefined,
      tipo,
      incluirRetiros: tipo === 'TODOS' ? incluirRetiros : undefined,
      destino: destino || undefined,
      tipoMovimientoConfigId: motivoId ? Number(motivoId) : undefined,
      empleadoId: empleadoId ? Number(empleadoId) : undefined,
      q: debouncedSearchText.trim() || undefined,
      page,
      size: 20,
    },
    !missingOpenScope
  );
  const isWaitingSearch = searchText.trim() !== debouncedSearchText.trim() || isFetching;

  if (missingOpenScope) {
    return (
      <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-10 text-center">
        <Clock className="mx-auto h-9 w-9 text-amber-600" />
        <h3 className="mt-3 text-base font-bold text-amber-950">
          {scopeState.scope === 'turno'
            ? 'No hay un turno abierto en este momento'
            : 'No hay una jornada comercial abierta en este momento'}
        </h3>
        <p className="mt-1 text-sm text-amber-800">
          Cambiá el alcance a <strong>Histórico</strong> para consultar movimientos anteriores.
        </p>
      </div>
    );
  }

  const items = data?.items ?? [];
  const totalPages = data?.totalPages ?? 0;

  return (
    <div className="min-w-0 space-y-4">
      {/* Filtros de Movimientos */}
      <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-3.5 shadow-sm sm:p-4">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-5">
          <select
            value={tipo}
            onChange={(e) => {
              setTipo(e.target.value as MovementTypeFilter);
              setMotivoId('');
              setPage(0);
            }}
            aria-label="Tipo de movimiento"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
          >
            <option value="TODOS">Todos los tipos</option>
            <option value="INGRESO">Ingresos</option>
            <option value="EGRESO">Egresos</option>
            <option value="RETIRO_CAJA_FUERTE">Retiros Caja Fuerte</option>
          </select>

          <select
            value={destino}
            onChange={(e) => {
              setDestino(e.target.value);
              setPage(0);
            }}
            aria-label="Destino de caja"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
          >
            <option value="">Todos los destinos</option>
            {destinos.map((d) => (
              <option key={d.id} value={d.nombre}>
                {d.nombre}
              </option>
            ))}
          </select>

          <select
            value={motivoId}
            disabled={tipo === 'RETIRO_CAJA_FUERTE'}
            onChange={(e) => {
              setMotivoId(e.target.value);
              setPage(0);
            }}
            aria-label="Motivo catalogado"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none disabled:bg-slate-100 disabled:text-slate-400"
          >
            <option value="">Todos los motivos</option>
            {motivoOptions.map((m) => (
              <option key={m.id} value={m.id}>
                {m.nombre}
              </option>
            ))}
          </select>

          <select
            value={empleadoId}
            onChange={(e) => {
              setEmpleadoId(e.target.value);
              setPage(0);
            }}
            aria-label="Empleado operador"
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
          >
            <option value="">Todos los empleados</option>
            {employees.map((emp) => (
              <option key={emp.id} value={emp.id}>
                {emp.nombre}
              </option>
            ))}
          </select>

          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={searchText}
              onChange={(e) => {
                setSearchText(e.target.value);
                setPage(0);
              }}
              placeholder="Descripción o referencia..."
              className="w-full rounded-lg border border-slate-300 bg-white py-2 pl-9 pr-9 text-sm focus:border-emerald-500 focus:outline-none"
            />
            {isWaitingSearch && (
              <Loader2 className="pointer-events-none absolute right-3 top-2.5 h-4 w-4 animate-spin text-slate-400" />
            )}
          </div>
        </div>

        {tipo === 'TODOS' && (
          <label className="inline-flex cursor-pointer items-center gap-2 text-sm font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={incluirRetiros}
              onChange={(e) => {
                setIncluirRetiros(e.target.checked);
                setPage(0);
              }}
              className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
            />
            Incluir Retiros a Caja Fuerte
          </label>
        )}
      </div>

      {/* Barra resumen */}
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <div className="min-w-0 rounded-xl border border-emerald-200 bg-emerald-50/70 px-5 py-3">
          <span className="text-sm font-semibold uppercase text-emerald-800">Total Ingresos</span>
          <p className="mt-0.5 text-2xl font-extrabold tabular-nums text-emerald-900">
            +{formatCurrencyARS(data?.total_ingresos ?? 0)}
          </p>
        </div>

        <div className="min-w-0 rounded-xl border border-rose-200 bg-rose-50/70 px-5 py-3">
          <span className="text-sm font-semibold uppercase text-rose-800">Total Egresos</span>
          <p className="mt-0.5 text-2xl font-extrabold tabular-nums text-rose-900">
            -{formatCurrencyARS(data?.total_egresos ?? 0)}
          </p>
          {(data?.total_retiros_caja_fuerte ?? 0) > 0 && (
            <span className="text-xs font-medium tabular-nums text-rose-700">
              Incluye retiros a Caja Fuerte: {formatCurrencyARS(data?.total_retiros_caja_fuerte ?? 0)}
            </span>
          )}
        </div>

        <div className="min-w-0 rounded-xl border border-slate-900 bg-slate-900 px-5 py-3 text-white">
          <span className="text-sm font-semibold uppercase text-slate-300">Saldo Neto</span>
          <p className="mt-0.5 text-2xl font-extrabold tabular-nums">
            {formatCurrencyARS(data?.saldo_neto ?? 0)}
          </p>
          <span className="text-xs text-slate-400">
            {data?.totalElements ?? 0} movimiento(s)
          </span>
        </div>
      </div>

      {/* Tabla */}
      <div className="w-full overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
        {isLoading ? (
          <div className="divide-y divide-slate-100 p-4" aria-label="Cargando movimientos">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="flex animate-pulse items-center justify-between gap-4 py-3">
                <div className="h-4 w-28 rounded bg-slate-200" />
                <div className="h-5 w-20 rounded-full bg-slate-100" />
                <div className="h-4 w-24 rounded bg-slate-100" />
                <div className="h-4 w-40 rounded bg-slate-200" />
                <div className="h-4 w-20 rounded bg-slate-200" />
              </div>
            ))}
          </div>
        ) : isError ? (
          <div className="p-8 text-center text-sm text-rose-600">
            {error instanceof Error ? error.message : 'Error al cargar movimientos'}
          </div>
        ) : (
          <table className="min-w-[760px] w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
              <tr>
                <th className="whitespace-nowrap px-4 py-3">Fecha / Hora</th>
                <th className="whitespace-nowrap px-4 py-3">Tipo</th>
                <th className="whitespace-nowrap px-4 py-3">Destino</th>
                <th className="whitespace-nowrap px-4 py-3">Motivo</th>
                <th className="px-4 py-3">Descripción</th>
                <th className="whitespace-nowrap px-4 py-3">Empleado</th>
                <th className="whitespace-nowrap px-4 py-3 text-right">Monto</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {items.map((m) => (
                <tr key={`${m.origen}-${m.id}`} className="hover:bg-slate-50/70">
                  <td className="whitespace-nowrap px-4 py-3 text-sm tabular-nums text-slate-600">
                    {new Date(m.fecha_movimiento).toLocaleString('es-AR')}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3">
                    {m.tipo === 'INGRESO' ? (
                      <span className="inline-flex rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">
                        INGRESO
                      </span>
                    ) : m.tipo === 'EGRESO' ? (
                      <span className="inline-flex rounded-full bg-rose-100 px-2.5 py-0.5 text-xs font-bold text-rose-800">
                        EGRESO
                      </span>
                    ) : (
                      <span className="inline-flex rounded-full bg-slate-200 px-2.5 py-0.5 text-xs font-bold text-slate-800">
                        CAJA FUERTE
                      </span>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm font-semibold text-slate-700">
                    {m.destino ?? '—'}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm text-slate-600">
                    {m.tipo_movimiento_nombre ?? '—'}
                  </td>
                  <td className="min-w-[180px] px-4 py-3 text-sm">
                    <p className="font-medium text-slate-900">{m.descripcion}</p>
                    {m.referencia_externa && (
                      <p className="font-mono text-xs text-slate-500">
                        Ref: {m.referencia_externa}
                      </p>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm text-slate-700">
                    {m.empleado_nombre ?? `Usuario #${m.user_id}`}
                  </td>
                  <td
                    className={`whitespace-nowrap px-4 py-3 text-right text-base font-bold tabular-nums ${
                      m.tipo === 'INGRESO'
                        ? 'text-emerald-700'
                        : m.tipo === 'EGRESO'
                          ? 'text-rose-700'
                          : 'text-slate-800'
                    }`}
                  >
                    {m.tipo === 'INGRESO' ? '+' : '-'}
                    {formatCurrencyARS(m.monto)}
                  </td>
                </tr>
              ))}
              {items.length === 0 && (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                    No se encontraron movimientos para los filtros seleccionados.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        )}
      </div>

      {totalPages > 1 && (
        <div className="flex flex-wrap items-center justify-between gap-2 text-sm text-slate-600">
          <span>
            Página {page + 1} de {totalPages} ({data?.totalElements ?? 0} movimientos)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-medium hover:bg-slate-50 disabled:opacity-40"
            >
              Anterior
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-medium hover:bg-slate-50 disabled:opacity-40"
            >
              Siguiente
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
