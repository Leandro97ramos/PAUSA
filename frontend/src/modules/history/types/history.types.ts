export type HistoryScope = 'turno' | 'jornada' | 'historico';

export type HistoryTab = 'ventas' | 'movimientos' | 'jornadas';

export interface HistoryScopeState {
  scope: HistoryScope;
  desde: string; // YYYY-MM-DD
  hasta: string; // YYYY-MM-DD
  activeTurnoId: number | null;
  activeJornadaId: number | null;
}

export function toLocalStartOfDayIso(dateStr: string): string | undefined {
  if (!dateStr) return undefined;
  const parsed = new Date(`${dateStr}T00:00:00.000`);
  return Number.isNaN(parsed.getTime()) ? undefined : parsed.toISOString();
}

export function toLocalEndOfDayIso(dateStr: string): string | undefined {
  if (!dateStr) return undefined;
  const parsed = new Date(`${dateStr}T23:59:59.999`);
  return Number.isNaN(parsed.getTime()) ? undefined : parsed.toISOString();
}
