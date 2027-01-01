import { useState } from 'react';
import {
  AlertCircle,
  ArrowDownCircle,
  ArrowUpCircle,
  CheckCircle2,
  Clock,
  Cloud,
  CloudOff,
  Landmark,
  Lock,
  Play,
  RefreshCw,
  Square,
  Vault,
} from 'lucide-react';
import { useShift } from '../../../app/ShiftContext';
import { FeatureGate } from '../../../shared/components/subscription/FeatureGate';
import { useSubscription } from '../../../shared/hooks/useSubscription';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { SafeBoxTransferModal } from '../components/SafeBoxTransferModal';
import { useSafeBoxWithdrawalsQuery, useTreasuryMutations } from '../hooks/useTreasury';
import type { SafeBoxSyncStatus } from '../types/treasury.types';

function SyncStatusBadge({ status }: { status: SafeBoxSyncStatus }) {
  switch (status) {
    case 'SINCRONIZADO':
      return (
        <span className="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">
          <CheckCircle2 className="h-3 w-3" />
          SINCRONIZADO
        </span>
      );
    case 'ERROR':
      return (
        <span className="inline-flex items-center gap-1 rounded-full bg-rose-100 px-2.5 py-0.5 text-xs font-bold text-rose-800">
          <AlertCircle className="h-3 w-3" />
          ERROR
        </span>
      );
    default:
      return (
        <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-bold text-amber-800">
          <Clock className="h-3 w-3" />
          PENDIENTE_SYNC
        </span>
      );
  }
}

export function TreasuryDashboard() {
  const {
    isShiftOpen,
    cashDashboard,
    showOpenShiftModal,
    showCloseShiftModal,
    showQuickMovementModal,
  } = useShift();

  const [safeBoxModalOpen, setSafeBoxModalOpen] = useState(false);
  const [syncFilter, setSyncFilter] = useState<string>('TODOS');
  const [syncFeedback, setSyncFeedback] = useState<string | null>(null);

  const { hasFeature, isLoading: isSubLoading, subscription } = useSubscription();
  const sheetsEnabled = hasFeature('caja_fuerte_sheets');
  const sheetsDisabled = !isSubLoading && Boolean(subscription) && !sheetsEnabled;

  const safeBoxQuery = useSafeBoxWithdrawalsQuery({ syncStatus: syncFilter });
  const { retrySafeBoxWithdrawal, forceSafeBoxSync } = useTreasuryMutations();

  const safeBoxData = safeBoxQuery.data;

  const handleForceSync = async () => {
    setSyncFeedback(null);
    try {
      const res = await forceSafeBoxSync.mutateAsync();
      setSyncFeedback(res.mensaje);
    } catch (err) {
      setSyncFeedback(err instanceof Error ? err.message : 'Error al sincronizar cola');
    }
  };

  const handleRetryItem = async (retiroId: number) => {
    setSyncFeedback(null);
    try {
      const res = await retrySafeBoxWithdrawal.mutateAsync(retiroId);
      setSyncFeedback(res.mensaje ?? `Retiro #${retiroId}: ${res.sync_status}`);
    } catch (err) {
      setSyncFeedback(err instanceof Error ? err.message : 'Error al reintentar retiro');
    }
  };

  return (
    <div className="min-w-0 space-y-5">
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Tesorería y Caja Fuerte</h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+C
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Control de efectivo físico, ingresos/egresos, arqueo en vivo y extracciones a Caja Fuerte
            con sync a Google Sheets (Módulos 01.2, 01.8 y 01.9).
          </p>
        </div>

        {isShiftOpen && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => showQuickMovementModal(true)}
              className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-emerald-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              <ArrowUpCircle className="h-4 w-4 shrink-0" />+ Ingreso
            </button>
            <button
              type="button"
              onClick={() => showQuickMovementModal(false)}
              className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-rose-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-rose-700"
            >
              <ArrowDownCircle className="h-4 w-4 shrink-0" />- Egreso
            </button>
            <button
              type="button"
              onClick={() => setSafeBoxModalOpen(true)}
              className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-slate-900 px-3.5 py-2 text-sm font-semibold text-white hover:bg-slate-800"
            >
              <Vault className="h-4 w-4 shrink-0 text-emerald-400" />
              Retiro a Caja Fuerte
            </button>
            <button
              type="button"
              onClick={showCloseShiftModal}
              className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              <Square className="h-4 w-4 shrink-0" />
              Arqueo / Cerrar
            </button>
          </div>
        )}
      </header>

      {!isShiftOpen ? (
        <div className="rounded-xl border border-slate-200 bg-white p-6 text-center shadow-sm sm:p-10">
          <Clock className="mx-auto h-10 w-10 text-slate-400" />
          <h2 className="mt-3 text-lg font-bold text-slate-900">No hay una sesión de caja abierta</h2>
          <p className="mt-1 text-sm text-slate-500">
            Iniciá un turno para abrir automáticamente su sesión de caja 1:1 y registrar movimientos
            o extracciones a Caja Fuerte.
          </p>
          <button
            type="button"
            onClick={showOpenShiftModal}
            className="mt-5 inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700"
          >
            <Play className="h-4 w-4" />
            Abrir Turno y Caja
          </button>
        </div>
      ) : (
        <>
          {/* KPIs en Vivo */}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
            <div className="min-w-0 rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
              <span className="text-sm font-semibold uppercase text-slate-500">Saldo Inicial</span>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-slate-900">
                {formatCurrencyARS(cashDashboard?.saldo_inicial ?? 0)}
              </p>
              <span className="text-xs tabular-nums text-slate-500">
                Transferencias turno: {formatCurrencyARS(cashDashboard?.ventas_transferencia ?? 0)}
              </span>
            </div>

            <div className="min-w-0 rounded-xl border border-emerald-200 bg-emerald-50/50 p-4 shadow-sm">
              <span className="text-sm font-semibold uppercase text-emerald-700">
                Total Ingresos Efectivo
              </span>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-emerald-900">
                +{formatCurrencyARS(cashDashboard?.total_ingresos ?? 0)}
              </p>
              <span className="text-xs tabular-nums text-emerald-700">
                Ventas {formatCurrencyARS(cashDashboard?.ventas_efectivo ?? 0)} · Abonos CC{' '}
                {formatCurrencyARS(cashDashboard?.abonos_fiados_efectivo ?? 0)}
              </span>
            </div>

            <div className="min-w-0 rounded-xl border border-rose-200 bg-rose-50/50 p-4 shadow-sm">
              <span className="text-sm font-semibold uppercase text-rose-700">
                Total Egresos Efectivo
              </span>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-rose-900">
                -{formatCurrencyARS(cashDashboard?.total_egresos ?? 0)}
              </p>
              <span className="text-xs tabular-nums text-rose-700">
                Egresos {formatCurrencyARS(cashDashboard?.egresos_manuales ?? 0)} · Caja Fuerte{' '}
                {formatCurrencyARS(cashDashboard?.retiros_caja_fuerte ?? 0)}
              </span>
            </div>

            <div className="min-w-0 rounded-xl border border-slate-900 bg-slate-900 p-4 text-white shadow-sm">
              <div className="flex items-center justify-between gap-2">
                <span className="text-sm font-semibold uppercase text-slate-300">
                  Efectivo Teórico
                </span>
                <Landmark className="h-4 w-4 shrink-0 text-emerald-400" />
              </div>
              <p className="mt-1 text-2xl font-extrabold tabular-nums text-white">
                {formatCurrencyARS(cashDashboard?.efectivo_teorico ?? 0)}
              </p>
              <span className="text-xs text-slate-400">Esperado en cajón (RN-CAJ-01)</span>
            </div>
          </div>

          {/* Tabla Cronológica de Movimientos Manuales del Turno */}
          <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
            <div className="border-b border-slate-200 px-4 py-3.5 sm:px-5">
              <h2 className="text-sm font-bold text-slate-800">
                Movimientos Manuales del Turno (#{cashDashboard?.caja_sesion_id})
              </h2>
            </div>

            <div className="w-full overflow-x-auto">
              <table className="min-w-[680px] w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
                  <tr>
                    <th className="whitespace-nowrap px-4 py-3">Hora</th>
                    <th className="whitespace-nowrap px-4 py-3">Tipo</th>
                    <th className="whitespace-nowrap px-4 py-3">Destino</th>
                    <th className="px-4 py-3">Detalle / Motivo</th>
                    <th className="whitespace-nowrap px-4 py-3">Referencia</th>
                    <th className="whitespace-nowrap px-4 py-3 text-right">Monto</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {(cashDashboard?.movimientos ?? []).map((m) => (
                    <tr key={m.id} className="hover:bg-slate-50/70">
                      <td className="whitespace-nowrap px-4 py-3 font-mono text-sm tabular-nums text-slate-500">
                        {new Date(m.fecha_movimiento).toLocaleTimeString('es-AR')}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-bold ${
                            m.es_ingreso
                              ? 'bg-emerald-100 text-emerald-800'
                              : 'bg-rose-100 text-rose-800'
                          }`}
                        >
                          {m.es_ingreso ? 'INGRESO' : 'EGRESO'}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-sm font-semibold text-slate-700">{m.destino}</td>
                      <td className="min-w-[180px] px-4 py-3">
                        <p className="font-medium text-slate-900">{m.descripcion}</p>
                        {m.tipo_movimiento_nombre && (
                          <p className="text-xs text-slate-500">{m.tipo_movimiento_nombre}</p>
                        )}
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 font-mono text-sm text-slate-500">
                        {m.referencia_externa ?? '—'}
                      </td>
                      <td
                        className={`whitespace-nowrap px-4 py-3 text-right text-base font-bold tabular-nums ${
                          m.es_ingreso ? 'text-emerald-700' : 'text-rose-700'
                        }`}
                      >
                        {m.es_ingreso ? '+' : '-'}
                        {formatCurrencyARS(m.monto)}
                      </td>
                    </tr>
                  ))}
                  {(cashDashboard?.movimientos.length ?? 0) === 0 && (
                    <tr>
                      <td colSpan={6} className="px-4 py-8 text-center text-slate-500">
                        Aún no se registraron movimientos manuales en este turno. Presioná{' '}
                        <kbd className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs">
                          Alt+M
                        </kbd>{' '}
                        para cargar uno rápido.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}

      {/* Panel de Caja Fuerte y Auditoría de Sincronización Google Sheets (Módulo 01.9) */}
      <section className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-col gap-3 border-b border-slate-200 bg-slate-50 px-4 py-3.5 sm:flex-row sm:items-center sm:justify-between sm:px-5 sm:py-4">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <Vault className="h-5 w-5 shrink-0 text-slate-800" />
              <h2 className="text-base font-bold text-slate-900">
                Caja Fuerte y Sincronización con Google Sheets
              </h2>
              {sheetsEnabled && (
                safeBoxData?.google_sheets_configurado ? (
                  <span className="inline-flex shrink-0 items-center gap-1 whitespace-nowrap rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">
                    <Cloud className="h-3 w-3" />
                    OAuth2 Activo
                  </span>
                ) : (
                  <span className="inline-flex shrink-0 items-center gap-1 whitespace-nowrap rounded-full bg-slate-200 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                    <CloudOff className="h-3 w-3" />
                    Cola Local (OAuth2 pendiente en .env)
                  </span>
                )
              )}
            </div>
            <p className="mt-0.5 text-xs tabular-nums text-slate-500">
              Total acumulado en Caja Fuerte:{' '}
              <strong className="text-slate-900">
                {formatCurrencyARS(safeBoxData?.total_acumulado ?? 0)}
              </strong>{' '}
              · Pendientes: <strong>{safeBoxData?.pendientes_sync ?? 0}</strong> · Errores:{' '}
              <strong className="text-rose-700">{safeBoxData?.errores_sync ?? 0}</strong>
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <select
              value={syncFilter}
              onChange={(e) => setSyncFilter(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-semibold text-slate-700"
            >
              <option value="TODOS">Todos los estados</option>
              <option value="PENDIENTE_SYNC">PENDIENTE_SYNC</option>
              <option value="SINCRONIZADO">SINCRONIZADO</option>
              <option value="ERROR">ERROR</option>
            </select>

            {sheetsEnabled && (
              <button
                type="button"
                disabled={forceSafeBoxSync.isPending}
                onClick={() => void handleForceSync()}
                className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-bold text-slate-800 hover:bg-slate-100 disabled:opacity-50"
              >
                <RefreshCw
                  className={`h-3.5 w-3.5 shrink-0 text-emerald-600 ${
                    forceSafeBoxSync.isPending ? 'animate-spin' : ''
                  }`}
                />
                Forzar Sincronización
              </button>
            )}
          </div>
        </div>

        {sheetsDisabled && (
          <div className="border-b border-slate-200 p-4">
            <FeatureGate feature="caja_fuerte_sheets" variant="banner" />
          </div>
        )}

        {syncFeedback && (
          <div className="border-b border-slate-200 bg-emerald-50/70 px-4 py-2.5 text-xs font-medium text-emerald-900 sm:px-5">
            {syncFeedback}
          </div>
        )}

        <div className="w-full overflow-x-auto">
          <table className="min-w-[700px] w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wider text-slate-600">
              <tr>
                <th className="whitespace-nowrap px-4 py-3">ID Retiro</th>
                <th className="whitespace-nowrap px-4 py-3">Fecha / Sesión</th>
                <th className="px-4 py-3">Observaciones</th>
                <th className="whitespace-nowrap px-4 py-3">Estado Sync</th>
                <th className="whitespace-nowrap px-4 py-3 text-right">Monto</th>
                <th className="whitespace-nowrap px-4 py-3 text-right">Acción</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {(safeBoxData?.retiros ?? []).map((r) => (
                <tr key={r.retiro_id} className="hover:bg-slate-50/70">
                  <td className="whitespace-nowrap px-4 py-3 font-mono text-sm font-bold text-slate-700">
                    #{r.retiro_id}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-sm tabular-nums text-slate-600">
                    <p>{new Date(r.fecha_retiro).toLocaleString('es-AR')}</p>
                    <span className="text-xs text-slate-400">
                      Caja #{r.caja_sesion_id} · Intentos: {r.sync_intentos}
                    </span>
                  </td>
                  <td className="min-w-[160px] px-4 py-3 text-sm text-slate-700">{r.observaciones ?? '—'}</td>
                  <td className="whitespace-nowrap px-4 py-3">
                    <SyncStatusBadge status={r.sync_status} />
                    {r.fecha_sincronizacion && (
                      <span className="mt-0.5 block text-xs tabular-nums text-slate-400">
                        {new Date(r.fecha_sincronizacion).toLocaleString('es-AR')}
                      </span>
                    )}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right text-base font-extrabold tabular-nums text-slate-900">
                    {formatCurrencyARS(r.monto)}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right">
                    {r.sync_status !== 'SINCRONIZADO' ? (
                      sheetsEnabled ? (
                        <button
                          type="button"
                          disabled={retrySafeBoxWithdrawal.isPending}
                          onClick={() => void handleRetryItem(r.retiro_id)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-sm font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-50"
                        >
                          <RefreshCw className="h-3 w-3 text-emerald-600" />
                          Reintentar
                        </button>
                      ) : (
                        <span
                          className="inline-flex items-center gap-1 rounded-md border border-slate-200 bg-slate-50 px-2 py-1 text-xs font-medium text-slate-400"
                          title="Sincronización con Google Sheets deshabilitada en tu plan"
                        >
                          <Lock className="h-3 w-3" />
                          Sync deshabilitada
                        </span>
                      )
                    ) : (
                      <span className="text-xs text-slate-400">OK</span>
                    )}
                  </td>
                </tr>
              ))}

              {!safeBoxQuery.isLoading && (safeBoxData?.retiros.length ?? 0) === 0 && (
                <tr>
                  <td colSpan={6} className="px-4 py-8 text-center text-xs text-slate-500">
                    No hay retiros a Caja Fuerte registrados con el filtro seleccionado.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      <SafeBoxTransferModal
        isOpen={safeBoxModalOpen}
        onClose={() => setSafeBoxModalOpen(false)}
      />
    </div>
  );
}
