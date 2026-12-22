import { apiGet } from '../../../shared/services/apiClient';
import type {
  PaymentMethodBreakdownDto,
  ReportsFilterParams,
  SalesSummaryResponse,
  StockValuationResponse,
  TopProductRankingDto,
} from '../types/reports.types';

function buildDateFilterQuery(params: ReportsFilterParams): string {
  const qs = new URLSearchParams();
  if (params.desde) qs.set('desde', params.desde);
  if (params.hasta) qs.set('hasta', params.hasta);
  if (params.turnoId) qs.set('turnoId', String(params.turnoId));
  if (params.userId) qs.set('userId', String(params.userId));
  if (params.limite) qs.set('limite', String(params.limite));
  return qs.toString();
}

export const reportsService = {
  getSalesSummary: (params: ReportsFilterParams) => {
    const qs = buildDateFilterQuery(params);
    return apiGet<SalesSummaryResponse>(
      qs ? `/api/v1/reportes/resumen?${qs}` : '/api/v1/reportes/resumen'
    );
  },

  getStockValuation: () =>
    apiGet<StockValuationResponse>('/api/v1/reportes/valorizacion-stock'),

  getTopProducts: (params: ReportsFilterParams) => {
    const qs = buildDateFilterQuery({ ...params, limite: params.limite ?? 10 });
    return apiGet<TopProductRankingDto[]>(
      qs ? `/api/v1/reportes/ranking-productos?${qs}` : '/api/v1/reportes/ranking-productos'
    );
  },

  getPaymentMethods: (params: ReportsFilterParams) => {
    const qs = buildDateFilterQuery(params);
    return apiGet<PaymentMethodBreakdownDto[]>(
      qs ? `/api/v1/reportes/medios-pago?${qs}` : '/api/v1/reportes/medios-pago'
    );
  },
};
