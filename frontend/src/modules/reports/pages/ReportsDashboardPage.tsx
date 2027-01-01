import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  BarChart3,
  Boxes,
  DollarSign,
  Lock,
  TrendingUp,
} from 'lucide-react';
import { useAuth } from '../../../app/AuthContext';
import { FeatureGate } from '../../../shared/components/subscription/FeatureGate';
import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { KpiCard } from '../components/KpiCard';
import {
  PaymentMethodsChart,
  SalesAndProfitChart,
  TopProductsChart,
} from '../components/SalesCharts';
import {
  useOperatorsForReportsQuery,
  useSalesSummaryQuery,
  useStockValuationQuery,
  useTopProductsQuery,
} from '../hooks/useAnalytics';

function toIsoDateInput(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function computePresetRange(daysBack: number): { desde: string; hasta: string } {
  const end = new Date();
  const start = new Date();
  start.setDate(end.getDate() - daysBack);
  return {
    desde: toIsoDateInput(start),
    hasta: toIsoDateInput(end),
  };
}

export function ReportsDashboardPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const isAdmin = user?.rol === 'ADMIN';

  // RN-REP-02: Protección clara en UX si el operador no tiene rol ADMIN
  if (!isAdmin) {
    return (
      <div className="mx-auto max-w-xl rounded-2xl border border-slate-200 bg-white p-6 text-center shadow-sm sm:p-10">
        <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-rose-100 text-rose-700">
          <Lock className="h-7 w-7" />
        </div>
        <h1 className="mt-4 text-xl font-bold text-slate-900">
          Acceso Restringido — Exclusivo Administrador
        </h1>
        <p className="mt-2 text-sm text-slate-600">
          Según la regla de negocio <strong>RN-REP-02</strong>, los reportes de ganancia bruta real
          y valorización de inventario están reservados para usuarios con rol <code>ADMIN</code>.
        </p>
        <button
          type="button"
          onClick={() => navigate('/pos')}
          className="mt-6 rounded-lg bg-emerald-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-emerald-700"
        >
          Volver al Punto de Venta (Alt+V)
        </button>
      </div>
    );
  }

  return (
    <FeatureGate feature="reportes_bi">
      <ReportsDashboardContent />
    </FeatureGate>
  );
}

function ReportsDashboardContent() {
  const navigate = useNavigate();

  const initialRange = useMemo(() => computePresetRange(29), []);
  const [desde, setDesde] = useState(initialRange.desde);
  const [hasta, setHasta] = useState(initialRange.hasta);
  const [selectedUserId, setSelectedUserId] = useState<string>('');
  const [turnoIdInput, setTurnoIdInput] = useState<string>('');

  const filterParams = useMemo(
    () => ({
      desde: desde || undefined,
      hasta: hasta || undefined,
      userId: selectedUserId ? Number(selectedUserId) : null,
      turnoId: turnoIdInput.trim() ? Number(turnoIdInput) : null,
      limite: 10,
    }),
    [desde, hasta, selectedUserId, turnoIdInput]
  );

  const summaryQuery = useSalesSummaryQuery(filterParams, true);
  const stockQuery = useStockValuationQuery(true);
  const topProductsQuery = useTopProductsQuery(filterParams, true);
  const operatorsQuery = useOperatorsForReportsQuery(true);

  const kpis = summaryQuery.data?.kpis;
  const stock = stockQuery.data;
  const topProducts = topProductsQuery.data ?? [];

  const applyPreset = (daysBack: number) => {
    const next = computePresetRange(daysBack);
    setDesde(next.desde);
    setHasta(next.hasta);
  };

  const applyCurrentMonth = () => {
    const now = new Date();
    const first = new Date(now.getFullYear(), now.getMonth(), 1);
    setDesde(toIsoDateInput(first));
    setHasta(toIsoDateInput(now));
  };

  return (
    <div className="min-w-0 space-y-5">
      {/* Cabecera */}
      <header className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">
              Reportes e Inteligencia de Negocio
            </h1>
            <span className="shrink-0 rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
              Alt+R
            </span>
            <span className="shrink-0 rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-bold text-emerald-800">
              ADMIN · O(1) Costo Histórico
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">
            Rentabilidad real calculada sobre el snapshot <code>costo_unitario_historico</code>{' '}
            (RN-REP-01), desglose de cobros y valorización de stock.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => applyPreset(0)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Hoy
          </button>
          <button
            type="button"
            onClick={() => applyPreset(6)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            7 días
          </button>
          <button
            type="button"
            onClick={applyCurrentMonth}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Este Mes
          </button>
          <button
            type="button"
            onClick={() => applyPreset(29)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            30 días
          </button>
        </div>
      </header>

      {/* Barra de Filtros Globales */}
      <div className="grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <label className="mb-1 block text-sm font-semibold text-slate-600">Fecha Desde</label>
          <input
            type="date"
            value={desde}
            onChange={(e) => setDesde(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium focus:border-emerald-500 focus:outline-none"
          />
        </div>

        <div>
          <label className="mb-1 block text-sm font-semibold text-slate-600">Fecha Hasta</label>
          <input
            type="date"
            value={hasta}
            onChange={(e) => setHasta(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium focus:border-emerald-500 focus:outline-none"
          />
        </div>

        <div>
          <label className="mb-1 block text-sm font-semibold text-slate-600">
            Operador / Vendedor
          </label>
          <select
            value={selectedUserId}
            onChange={(e) => setSelectedUserId(e.target.value)}
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium focus:border-emerald-500 focus:outline-none"
          >
            <option value="">Todos los operadores</option>
            {(operatorsQuery.data ?? []).map((op) => (
              <option key={op.id} value={String(op.id)}>
                {op.nombre} (@{op.username})
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="mb-1 block text-sm font-semibold text-slate-600">
            ID Turno (Opcional)
          </label>
          <input
            type="number"
            min="1"
            value={turnoIdInput}
            onChange={(e) => setTurnoIdInput(e.target.value)}
            placeholder="Todos los turnos"
            className="w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium focus:border-emerald-500 focus:outline-none"
          />
        </div>
      </div>

      {/* KPIs Principales */}
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <KpiCard
          title="Ventas Netas"
          value={formatCurrencyARS(kpis?.total_ventas_netas ?? 0)}
          subtitle={`${kpis?.cantidad_operaciones ?? 0} tickets · Prom: ${formatCurrencyARS(
            kpis?.ticket_promedio ?? 0
          )}`}
          icon={<DollarSign className="h-4 w-4 text-slate-400" />}
          tone="default"
        />

        <KpiCard
          title="Ganancia Bruta Real O(1)"
          value={formatCurrencyARS(kpis?.ganancia_bruta ?? 0)}
          subtitle={`Margen real: ${kpis?.margen_promedio_porcentaje ?? 0}% · Costo: ${formatCurrencyARS(
            kpis?.costo_mercaderia ?? 0
          )}`}
          icon={<TrendingUp className="h-4 w-4 text-emerald-600" />}
          tone="emerald"
        />

        <KpiCard
          title="Capital en Stock (Costo)"
          value={formatCurrencyARS(stock?.capital_a_costo ?? 0)}
          subtitle={`A Precio Lista 1: ${formatCurrencyARS(stock?.valor_venta_lista_1 ?? 0)}`}
          icon={<Boxes className="h-4 w-4 text-emerald-400" />}
          tone="dark"
        />

        <KpiCard
          title="Alertas de Inventario"
          value={`${stock?.productos_criticos_total ?? 0} críticos`}
          subtitle={`Bajo: ${stock?.productos_stock_bajo ?? 0} · En cero: ${
            stock?.productos_sin_stock ?? 0
          } · Negativo: ${stock?.productos_stock_negativo ?? 0}`}
          icon={<AlertTriangle className="h-4 w-4 text-amber-600" />}
          tone="amber"
        />
      </div>

      {/* Gráficos Recharts: Serie Diaria + Medios de Pago */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-5">
        <section className="min-w-0 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5 lg:col-span-3">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
            <div className="min-w-0">
              <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <BarChart3 className="h-4 w-4 shrink-0 text-emerald-600" />
                Ventas Netas vs. Costo Histórico y Ganancia por Día
              </h2>
              <p className="text-xs text-slate-500">
                Inmune a subas posteriores de costos de reposición (RN-REP-01).
              </p>
            </div>
          </div>
          <SalesAndProfitChart data={summaryQuery.data?.serie_diaria ?? []} />
        </section>

        <section className="min-w-0 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5 lg:col-span-2">
          <div className="mb-4">
            <h2 className="text-sm font-bold text-slate-900">Desglose por Medio de Pago</h2>
            <p className="text-xs text-slate-500">
              Participación sobre las ventas confirmadas del período.
            </p>
          </div>
          <PaymentMethodsChart data={summaryQuery.data?.medios_pago ?? []} />
        </section>
      </div>

      {/* Ranking Top Productos + Stock Crítico */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <section className="min-w-0 space-y-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5">
          <div>
            <h2 className="text-sm font-bold text-slate-900">
              Top Productos Más Vendidos y Rentabilidad
            </h2>
            <p className="text-xs text-slate-500">
              Incluye ventas directas por escáner e imputaciones de ventas rápidas F10.
            </p>
          </div>

          <TopProductsChart data={topProducts} />

          <div className="w-full overflow-x-auto">
            <table className="min-w-[460px] w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                <tr>
                  <th className="px-3 py-2">Producto</th>
                  <th className="whitespace-nowrap px-3 py-2 text-right">Unid.</th>
                  <th className="whitespace-nowrap px-3 py-2 text-right">Facturado</th>
                  <th className="whitespace-nowrap px-3 py-2 text-right">Ganancia</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {topProducts.map((p) => (
                  <tr key={p.producto_id} className="hover:bg-slate-50">
                    <td className="min-w-[140px] px-3 py-2">
                      <p className="font-bold text-slate-900">{p.nombre}</p>
                      <span className="text-xs text-slate-500">{p.categoria_nombre}</span>
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-right font-mono font-semibold tabular-nums text-slate-700">
                      {Number(p.unidades_vendidas)}
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-right text-base font-semibold tabular-nums text-slate-800">
                      {formatCurrencyARS(p.ingresos_netos)}
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-right text-base font-extrabold tabular-nums text-emerald-700">
                      {formatCurrencyARS(p.ganancia_bruta)}{' '}
                      <span className="text-xs font-normal text-slate-500">
                        ({p.margen_porcentaje}%)
                      </span>
                    </td>
                  </tr>
                ))}
                {!topProductsQuery.isLoading && topProducts.length === 0 && (
                  <tr>
                    <td colSpan={4} className="px-3 py-6 text-center text-slate-500">
                      Sin ventas de productos catalogados en el período.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </section>

        <section className="min-w-0 space-y-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5">
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
            <div className="min-w-0">
              <h2 className="text-sm font-bold text-slate-900">
                Top 10 Productos con Stock Crítico o Negativo
              </h2>
              <p className="text-xs tabular-nums text-slate-500">
                Total activos: {stock?.total_productos_activos ?? 0} · Ganancia potencial en
                góndola: {formatCurrencyARS(stock?.ganancia_potencial_stock ?? 0)}
              </p>
            </div>
            <button
              type="button"
              onClick={() => navigate('/inventory')}
              className="shrink-0 self-start whitespace-nowrap rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 sm:self-auto"
            >
              Ir a Inventario
            </button>
          </div>

          <div className="w-full overflow-x-auto">
            <table className="min-w-[460px] w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold uppercase text-slate-600">
                <tr>
                  <th className="px-3 py-2">EAN / Producto</th>
                  <th className="whitespace-nowrap px-3 py-2 text-right">Stock Actual</th>
                  <th className="whitespace-nowrap px-3 py-2 text-right">Mín / Ideal</th>
                  <th className="whitespace-nowrap px-3 py-2 text-right">Costo Unit.</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {(stock?.top_stock_critico ?? []).map((item) => (
                  <tr key={item.producto_id} className="hover:bg-slate-50">
                    <td className="min-w-[140px] px-3 py-2">
                      <p className="font-bold text-slate-900">{item.nombre}</p>
                      <span className="font-mono text-xs text-slate-500">
                        {item.codigo_barras}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-right">
                      <span
                        className={`rounded-full px-2 py-0.5 font-mono text-xs font-bold tabular-nums ${
                          item.stock_actual < 0
                            ? 'bg-rose-100 text-rose-800'
                            : item.stock_actual === 0
                              ? 'bg-amber-100 text-amber-900'
                              : 'bg-amber-50 text-amber-800'
                        }`}
                      >
                        {Number(item.stock_actual)}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-right font-mono tabular-nums text-slate-600">
                      {Number(item.stock_minimo)} / {Number(item.stock_ideal)}
                    </td>
                    <td className="whitespace-nowrap px-3 py-2 text-right text-base font-semibold tabular-nums text-slate-800">
                      {formatCurrencyARS(item.precio_costo)}
                    </td>
                  </tr>
                ))}
                {!stockQuery.isLoading && (stock?.top_stock_critico.length ?? 0) === 0 && (
                  <tr>
                    <td colSpan={4} className="px-3 py-8 text-center text-emerald-700">
                      ¡Excelente! Ningún producto activo se encuentra en nivel de stock crítico.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </section>
      </div>
    </div>
  );
}
