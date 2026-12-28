import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import type {
  DailySalesPointDto,
  PaymentMethodBreakdownDto,
  TopProductRankingDto,
} from '../types/reports.types';

const PIE_COLORS = ['#10b981', '#0f172a', '#f59e0b', '#3b82f6', '#ec4899', '#8b5cf6'];

export function SalesAndProfitChart({ data }: { data: DailySalesPointDto[] }) {
  if (data.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center rounded-lg border border-dashed border-slate-200 text-xs text-slate-500">
        Sin ventas confirmadas en el rango de fechas seleccionado.
      </div>
    );
  }

  return (
    <div className="h-72 w-full min-w-0">
      <ResponsiveContainer width="100%" height={288} minWidth={0}>
        <BarChart data={data} margin={{ top: 10, right: 12, left: 0, bottom: 0 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
          <XAxis dataKey="fecha" tick={{ fontSize: 11, fill: '#475569' }} />
          <YAxis
            tick={{ fontSize: 11, fill: '#475569' }}
            tickFormatter={(val: number) => `$${Math.round(val / 1000)}k`}
          />
          <Tooltip
            formatter={(value) => formatCurrencyARS(Number(value ?? 0))}
            contentStyle={{ borderRadius: '0.5rem', borderColor: '#cbd5e1', fontSize: '12px' }}
          />
          <Legend wrapperStyle={{ fontSize: '12px' }} />
          <Bar
            dataKey="ventas_netas"
            name="Ventas Netas"
            fill="#0f172a"
            radius={[4, 4, 0, 0]}
          />
          <Bar
            dataKey="costo_mercaderia"
            name="Costo Histórico"
            fill="#94a3b8"
            radius={[4, 4, 0, 0]}
          />
          <Bar
            dataKey="ganancia_bruta"
            name="Ganancia Bruta O(1)"
            fill="#10b981"
            radius={[4, 4, 0, 0]}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

export function PaymentMethodsChart({ data }: { data: PaymentMethodBreakdownDto[] }) {
  if (data.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center rounded-lg border border-dashed border-slate-200 text-xs text-slate-500">
        Sin cobros registrados en el período.
      </div>
    );
  }

  const chartData = data.map((item) => ({
    name: item.nombre,
    value: Number(item.total_recaudado),
    porcentaje: item.porcentaje,
    ops: item.cantidad_operaciones,
  }));

  return (
    <div className="grid min-w-0 grid-cols-1 items-center gap-4 sm:grid-cols-2 lg:grid-cols-1 xl:grid-cols-2">
      <div className="h-60 w-full min-w-0">
        <ResponsiveContainer width="100%" height={240} minWidth={0}>
          <PieChart>
            <Pie
              data={chartData}
              dataKey="value"
              nameKey="name"
              cx="50%"
              cy="50%"
              innerRadius={52}
              outerRadius={84}
              paddingAngle={3}
            >
              {chartData.map((entry, idx) => (
                <Cell key={entry.name} fill={PIE_COLORS[idx % PIE_COLORS.length]} />
              ))}
            </Pie>
            <Tooltip
              formatter={(value) => formatCurrencyARS(Number(value ?? 0))}
              contentStyle={{ borderRadius: '0.5rem', borderColor: '#cbd5e1', fontSize: '12px' }}
            />
          </PieChart>
        </ResponsiveContainer>
      </div>

      <ul className="min-w-0 space-y-2 text-xs">
        {data.map((m, idx) => (
          <li
            key={m.metodo_pago_config_id}
            className="flex min-w-0 items-center justify-between gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2"
          >
            <div className="flex min-w-0 items-center gap-2">
              <span
                className="h-3 w-3 shrink-0 rounded-full"
                style={{ backgroundColor: PIE_COLORS[idx % PIE_COLORS.length] }}
              />
              <div className="min-w-0">
                <p className="truncate font-bold text-slate-800">{m.nombre}</p>
                <span className="text-[11px] tabular-nums text-slate-500">
                  {m.cantidad_operaciones} op. · {m.porcentaje}%
                </span>
              </div>
            </div>
            <span className="shrink-0 whitespace-nowrap font-extrabold tabular-nums text-slate-900">
              {formatCurrencyARS(m.total_recaudado)}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}

export function TopProductsChart({ data }: { data: TopProductRankingDto[] }) {
  if (data.length === 0) {
    return (
      <div className="flex h-56 items-center justify-center rounded-lg border border-dashed border-slate-200 text-xs text-slate-500">
        Sin productos vendidos en el período.
      </div>
    );
  }

  const topSlice = data.slice(0, 7).map((p) => ({
    nombre: p.nombre.length > 16 ? `${p.nombre.slice(0, 16)}…` : p.nombre,
    ingresos_netos: Number(p.ingresos_netos),
    ganancia_bruta: Number(p.ganancia_bruta),
  }));

  return (
    <div className="h-64 w-full min-w-0">
      <ResponsiveContainer width="100%" height={256} minWidth={0}>
        <BarChart
          data={topSlice}
          layout="vertical"
          margin={{ top: 5, right: 16, left: 4, bottom: 5 }}
        >
          <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
          <XAxis
            type="number"
            tick={{ fontSize: 11, fill: '#475569' }}
            tickFormatter={(val: number) => `$${Math.round(val / 1000)}k`}
          />
          <YAxis
            type="category"
            dataKey="nombre"
            width={112}
            tick={{ fontSize: 11, fill: '#334155' }}
          />
          <Tooltip
            formatter={(value) => formatCurrencyARS(Number(value ?? 0))}
            contentStyle={{ borderRadius: '0.5rem', borderColor: '#cbd5e1', fontSize: '12px' }}
          />
          <Legend wrapperStyle={{ fontSize: '12px' }} />
          <Bar dataKey="ingresos_netos" name="Facturación" fill="#0f172a" radius={[0, 4, 4, 0]} />
          <Bar
            dataKey="ganancia_bruta"
            name="Ganancia Bruta"
            fill="#10b981"
            radius={[0, 4, 4, 0]}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}
