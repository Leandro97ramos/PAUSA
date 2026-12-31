import { useCallback, useEffect, useMemo, useState } from 'react';

export type UiDensityPreset = 'compact' | 'normal' | 'comfortable';
export type UiDensityMode = UiDensityPreset | 'custom';
export type UiDensity = UiDensityMode;

export const UI_DENSITY_STORAGE_KEY = 'pausa_ui_density';
const UI_SCALE_CHANGE_EVENT = 'pausa:ui-scale-change';

export const UI_SCALE_MIN_PX = 13;
export const UI_SCALE_MAX_PX = 20;
export const UI_SCALE_STEP_PX = 0.5;
export const UI_SCALE_BASE_PX = 16;
const UI_SCALE_SCHEMA_VERSION = 2;

export const DEFAULT_PRESET_SIZES: Record<UiDensityPreset, number> = {
  compact: 14,
  normal: 16,
  comfortable: 18,
};

export interface UiDensityOption {
  value: UiDensityPreset;
  label: string;
  shortLabel: string;
  fontSizePx: number;
  fontSize: string;
  description: string;
}

export interface UiScaleSettings {
  version?: number;
  mode: UiDensityMode;
  customSizePx: number;
  presetSizes: Record<UiDensityPreset, number>;
}

const PRESET_META: Array<{
  value: UiDensityPreset;
  label: string;
  shortLabel: string;
  description: string;
}> = [
  {
    value: 'compact',
    label: 'Compacto',
    shortLabel: 'S',
    description: 'Ideal para notebooks 1366×768',
  },
  {
    value: 'normal',
    label: 'Normal',
    shortLabel: 'M',
    description: 'Tamaño estándar legible',
  },
  {
    value: 'comfortable',
    label: 'Grande',
    shortLabel: 'L',
    description: 'Lectura amplia en mostrador',
  },
];

const VALID_PRESETS = new Set<UiDensityPreset>(['compact', 'normal', 'comfortable']);

export function clampScalePx(value: number): number {
  if (!Number.isFinite(value)) return DEFAULT_PRESET_SIZES.normal;
  const clamped = Math.min(UI_SCALE_MAX_PX, Math.max(UI_SCALE_MIN_PX, value));
  return Math.round(clamped / UI_SCALE_STEP_PX) * UI_SCALE_STEP_PX;
}

export function scalePxToPercent(fontSizePx: number): number {
  return Math.round((fontSizePx / UI_SCALE_BASE_PX) * 100);
}

export function resolveActiveFontSizePx(settings: UiScaleSettings): number {
  if (settings.mode === 'custom') {
    return clampScalePx(settings.customSizePx);
  }
  return clampScalePx(settings.presetSizes[settings.mode]);
}

function getDefaultSettings(): UiScaleSettings {
  return {
    version: UI_SCALE_SCHEMA_VERSION,
    mode: 'normal',
    customSizePx: DEFAULT_PRESET_SIZES.normal,
    presetSizes: { ...DEFAULT_PRESET_SIZES },
  };
}

export function readStoredUiScaleSettings(): UiScaleSettings {
  const defaults = getDefaultSettings();
  try {
    const raw = window.localStorage.getItem(UI_DENSITY_STORAGE_KEY);
    if (!raw) return defaults;

    // Compatibilidad con formato anterior ('compact' | 'normal' | 'comfortable')
    if (VALID_PRESETS.has(raw as UiDensityPreset)) {
      const mode = raw as UiDensityPreset;
      return {
        version: UI_SCALE_SCHEMA_VERSION,
        mode,
        customSizePx: DEFAULT_PRESET_SIZES[mode],
        presetSizes: { ...DEFAULT_PRESET_SIZES },
      };
    }

    const parsed = JSON.parse(raw) as Partial<UiScaleSettings>;
    const rawPresets: Partial<Record<UiDensityPreset, number>> = parsed.presetSizes ?? {};
    const isLegacyDefaultPresets =
      parsed.version !== UI_SCALE_SCHEMA_VERSION &&
      Number(rawPresets.compact) === 13.5 &&
      Number(rawPresets.normal) === 15 &&
      Number(rawPresets.comfortable) === 16;

    const presetSizes: Record<UiDensityPreset, number> = isLegacyDefaultPresets
      ? { ...DEFAULT_PRESET_SIZES }
      : {
          compact: clampScalePx(Number(rawPresets.compact ?? DEFAULT_PRESET_SIZES.compact)),
          normal: clampScalePx(Number(rawPresets.normal ?? DEFAULT_PRESET_SIZES.normal)),
          comfortable: clampScalePx(Number(rawPresets.comfortable ?? DEFAULT_PRESET_SIZES.comfortable)),
        };

    const mode: UiDensityMode =
      parsed.mode === 'custom' || (parsed.mode && VALID_PRESETS.has(parsed.mode))
        ? parsed.mode
        : 'normal';

    const customSizePx =
      isLegacyDefaultPresets && mode !== 'custom'
        ? presetSizes[mode]
        : clampScalePx(
            Number(parsed.customSizePx ?? (mode === 'custom' ? DEFAULT_PRESET_SIZES.normal : presetSizes[mode]))
          );

    return { version: UI_SCALE_SCHEMA_VERSION, mode, customSizePx, presetSizes };
  } catch {
    return defaults;
  }
}

export function applyUiScale(settings: UiScaleSettings): number {
  const fontSizePx = resolveActiveFontSizePx(settings);
  if (typeof document !== 'undefined') {
    document.documentElement.style.fontSize = `${fontSizePx}px`;
    document.documentElement.dataset.uiDensity = settings.mode;
    document.documentElement.dataset.uiScalePx = String(fontSizePx);
  }
  return fontSizePx;
}

function persistAndBroadcast(settings: UiScaleSettings): void {
  applyUiScale(settings);
  try {
    window.localStorage.setItem(UI_DENSITY_STORAGE_KEY, JSON.stringify(settings));
  } catch {
    // Ignorar errores de almacenamiento (ej. modo privado)
  }
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent<UiScaleSettings>(UI_SCALE_CHANGE_EVENT, { detail: settings }));
  }
}

export function initUiDensity(): UiDensityMode {
  const initial = readStoredUiScaleSettings();
  applyUiScale(initial);
  return initial.mode;
}

export function useUiDensity() {
  const [settings, setSettings] = useState<UiScaleSettings>(readStoredUiScaleSettings);

  useEffect(() => {
    applyUiScale(settings);
  }, [settings]);

  useEffect(() => {
    const handleCustomEvent = (e: Event) => {
      const next = (e as CustomEvent<UiScaleSettings>).detail;
      if (next) setSettings(next);
    };
    const handleStorage = (e: StorageEvent) => {
      if (e.key === UI_DENSITY_STORAGE_KEY) {
        setSettings(readStoredUiScaleSettings());
      }
    };
    window.addEventListener(UI_SCALE_CHANGE_EVENT, handleCustomEvent);
    window.addEventListener('storage', handleStorage);
    return () => {
      window.removeEventListener(UI_SCALE_CHANGE_EVENT, handleCustomEvent);
      window.removeEventListener('storage', handleStorage);
    };
  }, []);

  const updateSettings = useCallback((updater: (prev: UiScaleSettings) => UiScaleSettings) => {
    setSettings((prev) => {
      const next = { ...updater(prev), version: UI_SCALE_SCHEMA_VERSION };
      persistAndBroadcast(next);
      return next;
    });
  }, []);

  const setDensity = useCallback(
    (preset: UiDensityPreset) => {
      updateSettings((prev) => ({
        ...prev,
        mode: preset,
        customSizePx: prev.presetSizes[preset],
      }));
    },
    [updateSettings]
  );

  const setCustomSizePx = useCallback(
    (px: number) => {
      const clamped = clampScalePx(px);
      updateSettings((prev) => ({
        ...prev,
        mode: 'custom',
        customSizePx: clamped,
      }));
    },
    [updateSettings]
  );

  const stepSize = useCallback(
    (delta: number) => {
      updateSettings((prev) => {
        const current = resolveActiveFontSizePx(prev);
        return {
          ...prev,
          mode: 'custom',
          customSizePx: clampScalePx(current + delta),
        };
      });
    },
    [updateSettings]
  );

  const saveCurrentToPreset = useCallback(
    (preset: UiDensityPreset) => {
      updateSettings((prev) => {
        const activePx = resolveActiveFontSizePx(prev);
        return {
          version: UI_SCALE_SCHEMA_VERSION,
          mode: preset,
          customSizePx: activePx,
          presetSizes: {
            ...prev.presetSizes,
            [preset]: activePx,
          },
        };
      });
    },
    [updateSettings]
  );

  const resetScale = useCallback(() => {
    const defaults = getDefaultSettings();
    persistAndBroadcast(defaults);
    setSettings(defaults);
  }, []);

  const fontSizePx = resolveActiveFontSizePx(settings);
  const scalePercent = scalePxToPercent(fontSizePx);

  const options = useMemo<UiDensityOption[]>(
    () =>
      PRESET_META.map((meta) => {
        const px = settings.presetSizes[meta.value];
        return {
          ...meta,
          fontSizePx: px,
          fontSize: `${px}px`,
        };
      }),
    [settings.presetSizes]
  );

  return {
    density: settings.mode,
    fontSizePx,
    scalePercent,
    presetSizes: settings.presetSizes,
    options,
    setDensity,
    setCustomSizePx,
    stepSize,
    saveCurrentToPreset,
    resetScale,
  };
}
