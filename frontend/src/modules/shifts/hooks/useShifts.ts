import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { shiftsService } from '../services/shiftsService';
import type {
  CloseShiftPayload,
  EndDayPayload,
  HandoverPayload,
  OpenShiftPayload,
  StartDayPayload,
} from '../types/shifts.types';

export function useCurrentShiftQuery(enabled = true) {
  return useQuery({
    queryKey: ['shifts', 'current'],
    queryFn: shiftsService.getCurrent,
    enabled,
    refetchInterval: 60_000,
  });
}

export function useCurrentDayQuery(enabled = true) {
  return useQuery({
    queryKey: ['shifts', 'current-day'],
    queryFn: shiftsService.getCurrentDay,
    enabled,
    refetchInterval: 60_000,
  });
}

export function useBusinessDaysQuery(enabled = true) {
  return useQuery({
    queryKey: ['shifts', 'business-days'],
    queryFn: () => shiftsService.listBusinessDays(),
    enabled,
  });
}

export function useShiftHistory(page: number, size = 15) {
  return useQuery({
    queryKey: ['shifts', 'history', page, size],
    queryFn: () => shiftsService.getHistory(page, size),
  });
}

export function useShiftMutations() {
  const queryClient = useQueryClient();

  const invalidateAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['shifts'] });
    void queryClient.invalidateQueries({ queryKey: ['treasury'] });
  };

  const startDay = useMutation({
    mutationFn: (payload: StartDayPayload) => shiftsService.startDay(payload),
    onSuccess: invalidateAll,
  });

  const handover = useMutation({
    mutationFn: (payload: HandoverPayload) => shiftsService.handover(payload),
    onSuccess: invalidateAll,
  });

  const endDay = useMutation({
    mutationFn: (payload: EndDayPayload) => shiftsService.endDay(payload),
    onSuccess: invalidateAll,
  });

  const openShift = useMutation({
    mutationFn: (payload: OpenShiftPayload) => shiftsService.openShift(payload),
    onSuccess: invalidateAll,
  });

  const closeShift = useMutation({
    mutationFn: (payload: CloseShiftPayload) => shiftsService.closeShift(payload),
    onSuccess: invalidateAll,
  });

  return { startDay, handover, endDay, openShift, closeShift };
}
