import type { ConfigItem } from '../../settings/types/config.types';

/**
 * Sugiere el tipo de turno más acorde a la hora actual leyendo `hora_inicio` (HH:mm) y `orden`
 * desde `attribute` en `configuracion_detalle` (TIPO_TURNO).
 */
export function suggestShiftTypeId(items: ConfigItem[], now: Date = new Date()): number | null {
  if (!items || items.length === 0) return null;

  const active = items.filter((i) => i.visible !== false);
  if (active.length === 0) return null;

  const currentMinutes = now.getHours() * 60 + now.getMinutes();

  const parsed = active
    .map((item) => {
      const rawHora = typeof item.atributos?.hora_inicio === 'string' ? item.atributos.hora_inicio : '';
      const match = /^(\d{1,2}):(\d{2})$/.exec(rawHora.trim());
      const minutes = match ? Number(match[1]) * 60 + Number(match[2]) : null;
      const orden = Number(item.atributos?.orden ?? 999);
      return { id: item.id, minutes, orden: Number.isFinite(orden) ? orden : 999 };
    })
    .filter((x) => x.minutes !== null) as { id: number; minutes: number; orden: number }[];

  if (parsed.length === 0) {
    return active[0].id;
  }

  parsed.sort((a, b) => a.minutes - b.minutes || a.orden - b.orden);
  let chosen = parsed[parsed.length - 1];
  for (const p of parsed) {
    if (p.minutes <= currentMinutes) {
      chosen = p;
    }
  }
  return chosen.id;
}
