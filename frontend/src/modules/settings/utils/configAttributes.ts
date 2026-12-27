import { formatCurrencyARS } from '../../../shared/utils/formatters';
import { applyClientRounding } from '../../inventory/hooks/useInventory';
import type { RoundingDirection } from '../../inventory/types/inventory.types';
import type { ConfigItem } from '../types/config.types';

export const ROUNDING_DIRECTION_LABELS: Record<RoundingDirection, string> = {
  NINGUNO: 'Ninguno',
  ARRIBA: 'Hacia arriba',
  ABAJO: 'Hacia abajo',
  CERCANO: 'Más cercano',
};

export const CONFIG_TYPE_ORDER: string[] = [
  'PRODUCTO',
  'TESORERIA',
  'CAJA_MOVIMIENTO',
  'TURNOS',
  'CONTACTOS',
  'SISTEMA',
];

export const CONFIG_TYPE_LABELS: Record<string, string> = {
  PRODUCTO: 'Producto',
  TESORERIA: 'Tesorería',
  CAJA_MOVIMIENTO: 'Movimientos de Caja',
  TURNOS: 'Turnos',
  CONTACTOS: 'Contactos',
  SISTEMA: 'Sistema',
};

const PROTECTED_ITEMS: Record<string, Set<string>> = {
  METODOS_PAGO: new Set(['EFECTIVO', 'FIADO']),
  ESTADO_CREDITO: new Set(['ACTIVO', 'SUSPENDIDO']),
};

export function isProtectedConfigItem(headerCode: string, itemCode: string): boolean {
  const set = PROTECTED_ITEMS[headerCode.toUpperCase()];
  return Boolean(set && set.has(itemCode.toUpperCase()));
}

export interface TypedAttributeFormState {
  // ALICUOTAS_IVA
  porcentaje: string;
  // UNIDADES_REDONDEO
  direccion: RoundingDirection;
  multiplo: string;
  // BILLETES_RAPIDOS
  valor: string;
  // CATEGORIAS
  ivaDefault: string;
  utilidadSugerida: string;
  // METODOS_PAGO
  impactaCajaFisica: boolean;
  comision: string;
  // TIPO_TURNO
  horaInicio: string;
  orden: string;
}

export function createDefaultAttributeForm(headerCode: string): TypedAttributeFormState {
  return {
    porcentaje: headerCode === 'ALICUOTAS_IVA' ? '21' : '',
    direccion: 'ARRIBA',
    multiplo: '50',
    valor: '',
    ivaDefault: '',
    utilidadSugerida: '',
    impactaCajaFisica: false,
    comision: '0',
    horaInicio: '',
    orden: '',
  };
}

export function attributeFormFromItem(
  headerCode: string,
  item: ConfigItem
): TypedAttributeFormState {
  const base = createDefaultAttributeForm(headerCode);
  const attrs = item.atributos ?? {};

  switch (headerCode.toUpperCase()) {
    case 'ALICUOTAS_IVA':
      return {
        ...base,
        porcentaje: attrs.porcentaje != null ? String(attrs.porcentaje) : '',
      };
    case 'UNIDADES_REDONDEO': {
      const rawDir = String(attrs.direccion ?? 'NINGUNO').toUpperCase() as RoundingDirection;
      const validDir: RoundingDirection =
        rawDir in ROUNDING_DIRECTION_LABELS ? rawDir : 'NINGUNO';
      return {
        ...base,
        direccion: validDir,
        multiplo: validDir === 'NINGUNO' ? '1' : String(attrs.multiplo ?? 10),
      };
    }
    case 'BILLETES_RAPIDOS':
      return {
        ...base,
        valor: attrs.valor != null ? String(attrs.valor) : '',
      };
    case 'CATEGORIAS':
      return {
        ...base,
        ivaDefault: attrs.iva_default != null ? String(attrs.iva_default) : '',
        utilidadSugerida:
          attrs.utilidad_sugerida != null ? String(attrs.utilidad_sugerida) : '',
      };
    case 'METODOS_PAGO':
      return {
        ...base,
        impactaCajaFisica: Boolean(attrs.impacta_caja_fisica),
        comision: attrs.comision != null ? String(attrs.comision) : '0',
      };
    case 'TIPO_TURNO':
      return {
        ...base,
        horaInicio: attrs.hora_inicio != null ? String(attrs.hora_inicio) : '',
        orden: attrs.orden != null ? String(attrs.orden) : '',
      };
    default:
      return base;
  }
}

export function buildAttributesPayload(
  headerCode: string,
  form: TypedAttributeFormState,
  existingAttrs?: Record<string, unknown> | null
): { atributos: Record<string, unknown>; error?: string } {
  const base = existingAttrs ? { ...existingAttrs } : {};

  switch (headerCode.toUpperCase()) {
    case 'ALICUOTAS_IVA': {
      const num = Number(form.porcentaje);
      if (form.porcentaje.trim() === '' || !Number.isFinite(num) || num < 0 || num > 100) {
        return { atributos: base, error: 'El porcentaje de IVA debe estar entre 0 y 100.' };
      }
      return { atributos: { ...base, porcentaje: num } };
    }
    case 'UNIDADES_REDONDEO': {
      if (form.direccion === 'NINGUNO') {
        return { atributos: { ...base, direccion: 'NINGUNO', multiplo: 1 } };
      }
      const mult = Number(form.multiplo);
      if (
        form.multiplo.trim() === '' ||
        !Number.isInteger(mult) ||
        mult <= 0
      ) {
        return { atributos: base, error: 'El múltiplo debe ser un entero mayor a 0.' };
      }
      return { atributos: { ...base, direccion: form.direccion, multiplo: mult } };
    }
    case 'BILLETES_RAPIDOS': {
      const val = Number(form.valor);
      if (form.valor.trim() === '' || !Number.isInteger(val) || val <= 0) {
        return { atributos: base, error: 'El valor del billete debe ser un entero mayor a 0.' };
      }
      return { atributos: { ...base, valor: val } };
    }
    case 'CATEGORIAS': {
      const next = { ...base };
      if (form.ivaDefault.trim() !== '') {
        const iva = Number(form.ivaDefault);
        if (!Number.isFinite(iva) || iva < 0) {
          return { atributos: base, error: 'El IVA default debe ser un número mayor o igual a 0.' };
        }
        next.iva_default = iva;
      } else {
        delete next.iva_default;
      }
      if (form.utilidadSugerida.trim() !== '') {
        const util = Number(form.utilidadSugerida);
        if (!Number.isFinite(util) || util < 0) {
          return {
            atributos: base,
            error: 'La utilidad sugerida debe ser un número mayor o igual a 0.',
          };
        }
        next.utilidad_sugerida = util;
      } else {
        delete next.utilidad_sugerida;
      }
      return { atributos: next };
    }
    case 'METODOS_PAGO': {
      const com = form.comision.trim() === '' ? 0 : Number(form.comision);
      if (!Number.isFinite(com) || com < 0) {
        return { atributos: base, error: 'La comisión debe ser un número mayor o igual a 0.' };
      }
      return {
        atributos: {
          ...base,
          impacta_caja_fisica: form.impactaCajaFisica,
          comision: com,
        },
      };
    }
    case 'TIPO_TURNO': {
      const next = { ...base };
      if (form.horaInicio.trim() !== '') {
        if (!/^\d{1,2}:\d{2}$/.test(form.horaInicio.trim())) {
          return { atributos: base, error: 'La hora de inicio debe tener formato HH:mm (ej: 08:00).' };
        }
        next.hora_inicio = form.horaInicio.trim();
      } else {
        delete next.hora_inicio;
      }
      if (form.orden.trim() !== '') {
        const ord = Number(form.orden);
        if (!Number.isInteger(ord) || ord < 0) {
          return { atributos: base, error: 'El orden debe ser un entero mayor o igual a 0.' };
        }
        next.orden = ord;
      } else {
        delete next.orden;
      }
      return { atributos: next };
    }
    default:
      return { atributos: base };
  }
}

export function formatRoundingPreviewExample(
  direction: RoundingDirection,
  multiploRaw: string
): string {
  const sample = 1234;
  if (direction === 'NINGUNO') {
    return `Ejemplo: ${formatCurrencyARS(sample)} → ${formatCurrencyARS(sample)}`;
  }
  const mult = Number(multiploRaw);
  if (!Number.isInteger(mult) || mult <= 0) {
    return 'Ingresá un múltiplo entero mayor a 0';
  }
  const result = applyClientRounding(sample, direction, mult);
  return `Ejemplo: ${formatCurrencyARS(sample)} → ${formatCurrencyARS(result)}`;
}

export function extractRoundingRuleFromItem(item: ConfigItem): {
  direccion: RoundingDirection;
  multiplo: number;
} {
  const attrs = item.atributos ?? {};
  const rawDir = String(attrs.direccion ?? 'NINGUNO').toUpperCase() as RoundingDirection;
  const direccion: RoundingDirection =
    rawDir in ROUNDING_DIRECTION_LABELS ? rawDir : 'NINGUNO';
  if (direccion === 'NINGUNO') {
    return { direccion: 'NINGUNO', multiplo: 1 };
  }
  const parsed = Number(attrs.multiplo);
  return {
    direccion,
    multiplo: Number.isInteger(parsed) && parsed > 0 ? parsed : 10,
  };
}

export function formatConfigAttributeSummary(headerCode: string, item: ConfigItem): string {
  const attrs = item.atributos ?? {};
  switch (headerCode.toUpperCase()) {
    case 'ALICUOTAS_IVA':
      return attrs.porcentaje != null ? `${attrs.porcentaje}%` : '—';
    case 'UNIDADES_REDONDEO': {
      const { direccion, multiplo } = extractRoundingRuleFromItem(item);
      if (direccion === 'NINGUNO') return 'Sin redondeo';
      return `${ROUNDING_DIRECTION_LABELS[direccion]} · $${multiplo}`;
    }
    case 'BILLETES_RAPIDOS':
      return attrs.valor != null ? formatCurrencyARS(Number(attrs.valor)) : '—';
    case 'CATEGORIAS': {
      const parts: string[] = [];
      if (attrs.iva_default != null) parts.push(`IVA ${attrs.iva_default}%`);
      if (attrs.utilidad_sugerida != null) parts.push(`Utilidad ${attrs.utilidad_sugerida}%`);
      return parts.length > 0 ? parts.join(' · ') : '—';
    }
    case 'METODOS_PAGO': {
      const parts: string[] = [];
      parts.push(attrs.impacta_caja_fisica ? 'Impacta caja física' : 'No impacta caja');
      if (attrs.comision != null && Number(attrs.comision) > 0) {
        parts.push(`Comisión ${attrs.comision}%`);
      }
      return parts.join(' · ');
    }
    case 'TIPO_TURNO': {
      const parts: string[] = [];
      if (attrs.hora_inicio) parts.push(`Inicio ${attrs.hora_inicio}`);
      if (attrs.orden != null) parts.push(`Orden ${attrs.orden}`);
      return parts.length > 0 ? parts.join(' · ') : '—';
    }
    default:
      return item.descripcion || '—';
  }
}

export function hasTypedAttributes(headerCode: string): boolean {
  return [
    'ALICUOTAS_IVA',
    'UNIDADES_REDONDEO',
    'BILLETES_RAPIDOS',
    'CATEGORIAS',
    'METODOS_PAGO',
    'TIPO_TURNO',
  ].includes(headerCode.toUpperCase());
}
