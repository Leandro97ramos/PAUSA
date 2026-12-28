import { useEffect, useRef, useState } from 'react';
import { Minus, Plus, RotateCcw, SlidersHorizontal } from 'lucide-react';
import {
  scalePxToPercent,
  UI_SCALE_MAX_PX,
  UI_SCALE_MIN_PX,
  UI_SCALE_STEP_PX,
  useUiDensity,
} from '../hooks/useUiDensity';

export function UiScaleControl() {
  const {
    density,
    fontSizePx,
    scalePercent,
    options,
    setDensity,
    setCustomSizePx,
    stepSize,
    saveCurrentToPreset,
    resetScale,
  } = useUiDensity();

  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (!open) return;
    const handleClickOutside = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const handleEscape = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    window.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      window.removeEventListener('keydown', handleEscape);
    };
  }, [open]);

  const isCustom = density === 'custom';

  return (
    <div ref={containerRef} className="relative inline-flex items-center">
      <div
        role="group"
        aria-label="Escala de interfaz"
        className="inline-flex items-center rounded-lg border border-slate-200 bg-slate-100 p-0.5"
      >
        {options.map((opt) => {
          const active = density === opt.value;
          return (
            <button
              key={opt.value}
              type="button"
              onClick={() => setDensity(opt.value)}
              title={`${opt.label} (${scalePxToPercent(opt.fontSizePx)}% · ${opt.fontSizePx}px) — ${opt.description}`}
              aria-label={`Talle ${opt.label}`}
              aria-pressed={active}
              className={`rounded-md px-2 py-0.5 text-[11px] font-bold transition-colors ${
                active
                  ? 'bg-white text-slate-900 shadow-sm'
                  : 'text-slate-500 hover:text-slate-800'
              }`}
            >
              {opt.shortLabel}
            </button>
          );
        })}

        <button
          type="button"
          onClick={() => setOpen((prev) => !prev)}
          title={`Ajustar escala (${scalePercent}% · ${fontSizePx}px)`}
          aria-label="Ajuste fino de escala"
          aria-expanded={open}
          className={`ml-0.5 inline-flex items-center gap-1 rounded-md px-1.5 py-0.5 text-[11px] font-bold transition-colors ${
            open || isCustom
              ? 'bg-emerald-600 text-white shadow-sm'
              : 'text-slate-500 hover:bg-white/70 hover:text-slate-900'
          }`}
        >
          <SlidersHorizontal className="h-3 w-3 shrink-0" />
          {isCustom && <span className="tabular-nums">{scalePercent}%</span>}
        </button>
      </div>

      {open && (
        <div
          role="dialog"
          aria-label="Configurar escala de pantalla"
          className="absolute right-0 top-full z-50 mt-2 w-72 max-w-[calc(100vw-1.5rem)] rounded-xl border border-slate-200 bg-white p-3.5 shadow-xl"
        >
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-xs font-bold text-slate-900">Escala de Pantalla</p>
              <p className="text-[11px] tabular-nums text-slate-500">
                {scalePercent}% · {fontSizePx.toFixed(1).replace(/\.0$/, '')}px base
              </p>
            </div>
            {isCustom && (
              <span className="rounded-full bg-emerald-100 px-2 py-0.5 text-[10px] font-bold text-emerald-800">
                Personalizado
              </span>
            )}
          </div>

          <div className="mt-3 flex items-center gap-2">
            <button
              type="button"
              disabled={fontSizePx <= UI_SCALE_MIN_PX}
              onClick={() => stepSize(-UI_SCALE_STEP_PX)}
              aria-label="Reducir escala"
              className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg border border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100 disabled:opacity-40"
            >
              <Minus className="h-3.5 w-3.5" />
            </button>

            <input
              type="range"
              min={UI_SCALE_MIN_PX}
              max={UI_SCALE_MAX_PX}
              step={UI_SCALE_STEP_PX}
              value={fontSizePx}
              onChange={(e) => setCustomSizePx(Number(e.target.value))}
              aria-label="Control deslizante de escala"
              className="h-1.5 min-w-0 flex-1 cursor-pointer accent-emerald-600"
            />

            <button
              type="button"
              disabled={fontSizePx >= UI_SCALE_MAX_PX}
              onClick={() => stepSize(UI_SCALE_STEP_PX)}
              aria-label="Aumentar escala"
              className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg border border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100 disabled:opacity-40"
            >
              <Plus className="h-3.5 w-3.5" />
            </button>
          </div>

          <div className="mt-1 flex justify-between text-[10px] tabular-nums text-slate-400">
            <span>{scalePxToPercent(UI_SCALE_MIN_PX)}% ({UI_SCALE_MIN_PX}px)</span>
            <span>{scalePxToPercent(UI_SCALE_MAX_PX)}% ({UI_SCALE_MAX_PX}px)</span>
          </div>

          <div className="mt-3 border-t border-slate-100 pt-2.5">
            <p className="mb-1.5 text-[10px] font-semibold uppercase tracking-wide text-slate-500">
              Guardar tamaño actual en:
            </p>
            <div className="grid grid-cols-3 gap-1.5">
              {options.map((opt) => (
                <button
                  key={opt.value}
                  type="button"
                  onClick={() => saveCurrentToPreset(opt.value)}
                  className="rounded-lg border border-slate-200 bg-slate-50 px-2 py-1 text-[11px] font-semibold text-slate-700 hover:border-emerald-300 hover:bg-emerald-50 hover:text-emerald-800"
                >
                  {opt.shortLabel} ({scalePxToPercent(opt.fontSizePx)}%)
                </button>
              ))}
            </div>
          </div>

          <div className="mt-2.5 flex justify-end border-t border-slate-100 pt-2">
            <button
              type="button"
              onClick={resetScale}
              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-semibold text-slate-600 hover:bg-slate-100 hover:text-slate-900"
            >
              <RotateCcw className="h-3 w-3" />
              Restablecer
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
