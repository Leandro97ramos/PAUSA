import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { configService } from '../../modules/settings/services/configService';
import type {
  CreateConfigHeaderPayload,
  CreateConfigItemPayload,
  UpdateConfigItemPayload,
} from '../../modules/settings/types/config.types';

export function useConfigTypes() {
  return useQuery({
    queryKey: ['config', 'types'],
    queryFn: configService.getTypes,
    staleTime: 5 * 60_000,
  });
}

export function useConfigHeaders() {
  return useQuery({
    queryKey: ['config', 'headers'],
    queryFn: configService.getHeaders,
    staleTime: 5 * 60_000,
  });
}

export function useCreateConfigHeader() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (payload: CreateConfigHeaderPayload) => configService.createHeader(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['config', 'headers'] });
    },
  });
}

export function useCatalogue(
  headerCode: string,
  includeHidden = false,
  enabled = true
) {
  return useQuery({
    queryKey: ['config', 'catalogue', headerCode, includeHidden],
    queryFn: () => configService.getCatalogue(headerCode, includeHidden),
    enabled: Boolean(headerCode) && enabled,
    staleTime: 2 * 60_000,
  });
}

export const useSettings = useCatalogue;

export function useSystemParameters() {
  return useQuery({
    queryKey: ['config', 'system-parameters'],
    queryFn: configService.getSystemParameters,
    staleTime: 2 * 60_000,
  });
}

export function useCreateConfigItem(headerCode: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (payload: CreateConfigItemPayload) =>
      configService.createItem(headerCode, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['config', 'catalogue', headerCode] });
    },
  });
}

export function useUpdateConfigItem(headerCode?: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateConfigItemPayload }) =>
      configService.updateItem(id, payload),
    onSuccess: () => {
      if (headerCode) {
        queryClient.invalidateQueries({ queryKey: ['config', 'catalogue', headerCode] });
      }
      queryClient.invalidateQueries({ queryKey: ['config', 'system-parameters'] });
    },
  });
}

export function useToggleConfigVisibility(headerCode: string) {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, visible }: { id: number; visible: boolean }) =>
      configService.setVisibility(id, visible),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['config', 'catalogue', headerCode] });
    },
  });
}
