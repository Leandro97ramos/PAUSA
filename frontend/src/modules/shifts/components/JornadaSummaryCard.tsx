import { AlertTriangle } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import type { JornadaSummaryResponse } from '../types/shifts.types';

interface JornadaSummaryCardProps {
  summary: JornadaSummaryResponse;
}

export function JornadaSummaryCard({ summary }: JornadaSummaryCardProps) {
  const {
    jornada,
    abierta_por_nombre,
    cerrada_por_nombre,
    turnos,
    ventas_por_medio_pago,
    total_ingresos_caja,
    total_egresos_caja,
    total_retiros_caja_fuerte,
    diferencia_acumulada,
    advertencias,
  } = summary;

  const totalVentas = ventas_por_medio_pago.reduce((acc, m) => acc + Number(m.total ?? 0), 0);

  return (
    <div className="space-y-4 text-sm">
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs font-medium text-slate-500">Fondo Inicial</span>
          <p className="mt-0.5 text-xl font-bold tabular-nums text-slate-900">
            {formatCurrencyARS(jornada.fondo_inicial)}
          </p>
        </div>
        <div className="rounded-lg border border-emerald-200 bg-emerald-50/70 p-3">
          <span className="text-xs font-medium text-emerald-800">Total Ventas</span>
          <p className="mt-0.5 text-xl font-bold tabular-nums text-emerald-950">
            {formatCurrencyARS(totalVentas)}
          </p>
        </div>
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs font-medium text-slate-500">Saldo Final Real</span>
          <p className="mt-0.5 text-xl font-bold tabular-nums text-slate-900">
            {jornada.saldo_final_consolidado != null
              ? formatCurrencyARS(jornada.saldo_final_consolidado)
              : 'En curso'}
          </p>
        </div>
        <div className="rounded-lg border border-slate-200 bg-slate-50 p-3">
          <span className="text-xs font-medium text-slate-500">Diferencia Acum.</span>
          <p
            className={`mt-0.5 text-xl font-bold tabular-nums ${
              diferencia_acumulada === 0
                ? 'text-emerald-700'
                : diferencia_acumulada > 0
                  ? 'text-blue-700'
                  : 'text-rose-700'
            }`}
          >
            {formatCurrencyARS(diferencia_acumulada)}
          </p>
        </div>
      </div>

      <div className="flex flex-wrap gap-x-6 gap-y-1 text-xs text-slate-600">
        <span>
          Apertura: <strong>{new Date(jornada.fecha_apertura).toLocaleString('es-AR')}</strong> ({abierta_por_nombre})
        </span>
        {jornada.fecha_cierre && (
          <span>
            Cierre: <strong>{new Date(jornada.fecha_cierre).toLocaleString('es-AR')}</strong>
            {cerrada_por_nombre ? ` (${cerrada_por_nombre})` : ''}
          </span>
        )}
      </div>

      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        <div className="rounded-lg border border-slate-200 bg-white p-3">
          <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-600">
            Ventas por Medio de Pago
          </h4>
          {ventas_por_medio_pago.length === 0 ? (
            <p className="text-xs text-slate-500">Sin ventas registradas en esta jornada.</p>
          ) : (
            <ul className="space-y-1 text-xs">
              {ventas_por_medio_pago.map((pm) => (
                <li key={pm.codigo} className="flex items-center justify-between">
                  <span className="text-slate-700">{pm.nombre}</span>
                  <span className="font-semibold text-slate-900">{formatCurrencyARS(pm.total)}</span>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="rounded-lg border border-slate-200 bg-white p-3">
          <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-slate-600">
            Movimientos de Caja y Retiros
          </h4>
          <ul className="space-y-1 text-xs">
            <li className="flex items-center justify-between">
              <span className="text-slate-700">Ingresos manuales</span>
              <span className="font-semibold text-emerald-700">{formatCurrencyARS(total_ingresos_caja)}</span>
            </li>
            <li className="flex items-center justify-between">
              <span className="text-slate-700">Egresos manuales</span>
              <span className="font-semibold text-rose-700">{formatCurrencyARS(total_egresos_caja)}</span>
            </li>
            <li className="flex items-center justify-between">
              <span className="text-slate-700">Retiros a Caja Fuerte</span>
              <span className="font-semibold text-slate-900">{formatCurrencyARS(total_retiros_caja_fuerte)}</span>
            </li>
          </ul>
        </div>
      </div>

      <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
        <table className="min-w-full divide-y divide-slate-200 text-sm">
          <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
            <tr>
              <th className="px-3 py-2">#</th>
              <th className="px-3 py-2">Turno / Empleado</th>
              <th className="px-3 py-2">Horario</th>
              <th className="px-3 py-2 text-right">Inicial</th>
              <th className="px-3 py-2 text-right">Real</th>
              <th className="px-3 py-2 text-right">Diferencia</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {turnos.map((t) => (
              <tr key={t.turno_id}>
                <td className="px-3 py-2 font-mono font-semibold text-slate-700">#{t.turno_id}</td>
                <td className="px-3 py-2">
                  <span className="font-semibold text-slate-900">{t.tipo_turno}</span> · {t.empleado_nombre ?? t.usuario}
                </td>
                <td className="px-3 py-2 text-slate-600">
                  {new Date(t.fecha_apertura).toLocaleString('es-AR')}
                  {t.fecha_cierre ? ` → ${new Date(t.fecha_cierre).toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' })}` : ' (abierto)'}
                </td>
                <td className="px-3 py-2 text-right">
                  {t.saldo_inicial != null ? formatCurrencyARS(t.saldo_inicial) : '—'}
                </td>
                <td className="px-3 py-2 text-right">
                  {t.saldo_final_real != null ? formatCurrencyARS(t.saldo_final_real) : '—'}
                </td>
                <td
                  className={`px-3 py-2 text-right font-semibold ${
                    t.diferencia == null
                      ? 'text-slate-400'
                      : t.diferencia === 0
                        ? 'text-emerald-700'
                        : t.diferencia > 0
                          ? 'text-blue-700'
                          : 'text-rose-700'
                  }`}
                >
                  {t.diferencia != null ? formatCurrencyARS(t.diferencia) : '—'}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {advertencias.length > 0 && (
        <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
          <p className="mb-1 flex items-center gap-1 font-semibold">
            <AlertTriangle className="h-4 w-4 text-amber-600" />
            Alertas no bloqueantes (RN-TUR-05):
          </p>
          <ul className="list-inside list-disc space-y-0.5">
            {advertencias.map((w, i) => (
              <li key={i}>{w}</li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
