import type { RoundingDirection } from '../../inventory/types/inventory.types';
import {
  formatRoundingPreviewExample,
  ROUNDING_DIRECTION_LABELS,
  type TypedAttributeFormState,
} from '../utils/configAttributes';

interface ConfigAttributeInputsProps {
  headerCode: string;
  value: TypedAttributeFormState;
  onChange: (next: TypedAttributeFormState) => void;
  compact?: boolean;
}

const ROUNDING_DIRECTIONS: RoundingDirection[] = ['NINGUNO', 'ARRIBA', 'ABAJO', 'CERCANO'];

/**
 * Campos tipados según la cabecera seleccionada (evita editar JSON crudo).
 */
export function ConfigAttributeInputs({
  headerCode,
  value,
  onChange,
  compact = false,
}: ConfigAttributeInputsProps) {
  const inputClass = compact
    ? 'rounded-md border border-slate-300 bg-white px-2 py-1 text-xs focus:border-emerald-500 focus:outline-none'
    : 'rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none';

  switch (headerCode.toUpperCase()) {
    case 'ALICUOTAS_IVA':
      return (
        <div className="flex items-center gap-2">
          <div className="w-36">
            {!compact && (
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                Porcentaje (%) *
              </label>
            )}
            <input
              type="number"
              step="0.5"
              min="0"
              max="100"
              required
              placeholder="Ej: 21"
              value={value.porcentaje}
              onChange={(e) => onChange({ ...value, porcentaje: e.target.value })}
              className={`w-full ${inputClass}`}
            />
          </div>
        </div>
      );

    case 'UNIDADES_REDONDEO': {
      const isNone = value.direccion === 'NINGUNO';
      const preview = formatRoundingPreviewExample(value.direccion, value.multiplo);
      return (
        <div className={compact ? 'space-y-1.5' : 'space-y-2'}>
          <div className="flex flex-wrap items-end gap-2">
            <div>
              {!compact && (
                <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                  Dirección *
                </label>
              )}
              <select
                value={value.direccion}
                onChange={(e) => {
                  const nextDir = e.target.value as RoundingDirection;
                  onChange({
                    ...value,
                    direccion: nextDir,
                    multiplo: nextDir === 'NINGUNO' ? '1' : value.multiplo === '1' ? '50' : value.multiplo,
                  });
                }}
                className={inputClass}
              >
                {ROUNDING_DIRECTIONS.map((dir) => (
                  <option key={dir} value={dir}>
                    {ROUNDING_DIRECTION_LABELS[dir]}
                  </option>
                ))}
              </select>
            </div>

            <div className="w-32">
              {!compact && (
                <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                  Múltiplo ($) *
                </label>
              )}
              <input
                type="number"
                step="1"
                min="1"
                required
                disabled={isNone}
                placeholder="Ej: 50"
                value={isNone ? '1' : value.multiplo}
                onChange={(e) => onChange({ ...value, multiplo: e.target.value })}
                className={`w-full disabled:bg-slate-100 disabled:text-slate-500 ${inputClass}`}
              />
            </div>
          </div>
          <p className="text-[11px] font-medium text-emerald-700">{preview}</p>
        </div>
      );
    }

    case 'BILLETES_RAPIDOS':
      return (
        <div className="w-40">
          {!compact && (
            <label className="mb-1 block text-[11px] font-semibold text-slate-600">
              Valor ($) *
            </label>
          )}
          <input
            type="number"
            step="1"
            min="1"
            required
            placeholder="Ej: 5000"
            value={value.valor}
            onChange={(e) => onChange({ ...value, valor: e.target.value })}
            className={`w-full ${inputClass}`}
          />
        </div>
      );

    case 'CATEGORIAS':
      return (
        <div className="flex flex-wrap items-end gap-2">
          <div className="w-32">
            {!compact && (
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                IVA default (%)
              </label>
            )}
            <input
              type="number"
              step="0.5"
              min="0"
              placeholder="Opcional"
              value={value.ivaDefault}
              onChange={(e) => onChange({ ...value, ivaDefault: e.target.value })}
              className={`w-full ${inputClass}`}
            />
          </div>
          <div className="w-36">
            {!compact && (
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                Utilidad sugerida (%)
              </label>
            )}
            <input
              type="number"
              step="0.5"
              min="0"
              placeholder="Opcional"
              value={value.utilidadSugerida}
              onChange={(e) => onChange({ ...value, utilidadSugerida: e.target.value })}
              className={`w-full ${inputClass}`}
            />
          </div>
        </div>
      );

    case 'METODOS_PAGO':
      return (
        <div className="flex flex-wrap items-center gap-3">
          <label className="flex cursor-pointer select-none items-center gap-1.5 text-xs font-medium text-slate-700">
            <input
              type="checkbox"
              checked={value.impactaCajaFisica}
              onChange={(e) => onChange({ ...value, impactaCajaFisica: e.target.checked })}
              className="rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
            />
            Impacta caja física
          </label>
          <div className="flex items-center gap-1.5">
            <label className="text-[11px] font-semibold text-slate-600">Comisión (%)</label>
            <input
              type="number"
              step="0.1"
              min="0"
              value={value.comision}
              onChange={(e) => onChange({ ...value, comision: e.target.value })}
              className={`w-24 ${inputClass}`}
            />
          </div>
        </div>
      );

    case 'TIPO_TURNO':
      return (
        <div className="flex flex-wrap items-end gap-2">
          <div className="w-32">
            {!compact && (
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                Hora inicio (HH:mm)
              </label>
            )}
            <input
              type="text"
              placeholder="Ej: 08:00"
              value={value.horaInicio}
              onChange={(e) => onChange({ ...value, horaInicio: e.target.value })}
              className={`w-full ${inputClass}`}
            />
          </div>
          <div className="w-24">
            {!compact && (
              <label className="mb-1 block text-[11px] font-semibold text-slate-600">
                Orden
              </label>
            )}
            <input
              type="number"
              min="0"
              step="1"
              placeholder="Ej: 1"
              value={value.orden}
              onChange={(e) => onChange({ ...value, orden: e.target.value })}
              className={`w-full ${inputClass}`}
            />
          </div>
        </div>
      );

    default:
      return null;
  }
}
