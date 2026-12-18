import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { treasuryService } from '../services/treasuryService';
import type { RegisterMovementPayload } from '../types/treasury.types';

export function useCurrentCashQuery(enabled: boolean) {
  return useQuery({
    queryKey: ['treasury', 'current-cash'],
    queryFn: treasuryService.getCurrentCash,
    enabled,
    refetchInterval: 30_000,
  });
}

export function useTreasuryMutations() {
  const queryClient = useQueryClient();

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['treasury'] });
    void queryClient.invalidateQueries({ queryKey: ['shifts'] });
  };

  const registerMovement = useMutation({
    mutationFn: (payload: RegisterMovementPayload) => treasuryService.registerMovement(payload),
    onSuccess: invalidate,
  });

  const registerQuickMovement = useMutation({
    mutationFn: (payload: RegisterMovementPayload) =>
      treasuryService.registerQuickMovement(payload),
    onSuccess: invalidate,
  });

  return { registerMovement, registerQuickMovement };
}
