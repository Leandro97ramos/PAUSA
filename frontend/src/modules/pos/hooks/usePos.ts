import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useCatalogue } from '../../../shared/hooks/useSettings';
import { posService } from '../services/posService';
import type {
  CreateReturnPayload,
  CreateSalePayload,
  PosCatalogProduct,
  ReconcileQuickSalePayload,
} from '../types/pos.types';

export function resolvePriceForList(product: PosCatalogProduct, nroLista: number): number {
  const match = product.listas_precios?.find((l) => l.nro_lista === nroLista);
  if (match && Number.isFinite(Number(match.precio_final))) {
    return Number(match.precio_final);
  }
  return Number(product.precio_lista_1) || 0;
}

export function useShowPosCostColumn(): boolean {
  const { data } = useCatalogue('PARAMETROS_SISTEMA', true);
  const param = data?.items.find((i) => i.codigo === 'POS_SHOW_COST_COLUMN');
  return Boolean(param?.atributos?.enabled);
}

export function usePosProductSearch(
  params: {
    q?: string;
    categoriaId?: number | null;
    marcaId?: number | null;
    page?: number;
    size?: number;
  },
  enabled = true
) {
  return useQuery({
    queryKey: ['pos', 'catalog', params],
    queryFn: () => posService.searchCatalogProducts(params),
    enabled,
  });
}

export function useSalesHistoryQuery(
  params: { soloTurnoActual?: boolean; estado?: string; page?: number },
  enabled = true
) {
  return useQuery({
    queryKey: ['sales', 'history', params],
    queryFn: () => posService.listSales(params),
    enabled,
  });
}

export function useSaleDetailQuery(saleId: number | null) {
  return useQuery({
    queryKey: ['sales', 'detail', saleId],
    queryFn: () => posService.getSaleDetail(saleId!),
    enabled: saleId != null,
  });
}

export function useQuickSalesQuery(estado: string, enabled = true) {
  return useQuery({
    queryKey: ['sales', 'quick', estado],
    queryFn: () => posService.listQuickSales(estado),
    enabled,
  });
}

export function usePosMutations() {
  const queryClient = useQueryClient();

  const invalidatePosEcosystem = () => {
    void queryClient.invalidateQueries({ queryKey: ['sales'] });
    void queryClient.invalidateQueries({ queryKey: ['treasury'] });
    void queryClient.invalidateQueries({ queryKey: ['shifts'] });
    void queryClient.invalidateQueries({ queryKey: ['inventory'] });
    void queryClient.invalidateQueries({ queryKey: ['pos', 'catalog'] });
    void queryClient.invalidateQueries({ queryKey: ['contacts'] });
  };

  const createSale = useMutation({
    mutationFn: (payload: CreateSalePayload) => posService.createSale(payload),
    onSuccess: invalidatePosEcosystem,
  });

  const reconcileQuickSale = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: ReconcileQuickSalePayload }) =>
      posService.reconcileQuickSale(id, payload),
    onSuccess: invalidatePosEcosystem,
  });

  const registerReturn = useMutation({
    mutationFn: ({ saleId, payload }: { saleId: number; payload: CreateReturnPayload }) =>
      posService.registerReturn(saleId, payload),
    onSuccess: invalidatePosEcosystem,
  });

  return { createSale, reconcileQuickSale, registerReturn };
}
