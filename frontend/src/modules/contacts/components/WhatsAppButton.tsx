import { MessageCircle } from 'lucide-react';
import { formatCurrencyARS } from '../../../shared/utils/formatters';

interface WhatsAppButtonProps {
  phone: string | null | undefined;
  nombre: string;
  saldoActual?: number;
  customMessage?: string;
  compact?: boolean;
  label?: string;
  disabled?: boolean;
  disabledTooltip?: string;
}

function normalizeWhatsAppPhone(raw: string): string {
  const digits = raw.replace(/\D/g, '');
  if (!digits) return '';
  // Si es un celular argentino de 10 dígitos sin código de país (ej. 2284123456), anteponer 549
  if (digits.length === 10 && !digits.startsWith('54')) {
    return `549${digits}`;
  }
  return digits;
}

export function WhatsAppButton({
  phone,
  nombre,
  saldoActual,
  customMessage,
  compact = false,
  label,
  disabled = false,
  disabledTooltip,
}: WhatsAppButtonProps) {
  const normalized = phone ? normalizeWhatsAppPhone(phone) : '';

  if (!normalized || disabled) {
    const tooltip = !normalized
      ? 'Sin teléfono registrado para WhatsApp'
      : disabledTooltip ?? 'Seleccioná al menos un producto para enviar';
    return (
      <span
        title={tooltip}
        aria-disabled="true"
        className="inline-flex shrink-0 cursor-not-allowed items-center gap-1.5 whitespace-nowrap rounded-lg border border-slate-200 bg-slate-100 px-2.5 py-1.5 text-xs font-medium text-slate-400"
      >
        <MessageCircle className="h-3.5 w-3.5" />
        {!compact && (label ?? 'Sin WhatsApp')}
      </span>
    );
  }

  const defaultMsg =
    saldoActual !== undefined && saldoActual > 0
      ? `Hola ${nombre}, te escribimos desde PAUSA. Te recordamos que tu saldo pendiente en cuenta corriente es de ${formatCurrencyARS(saldoActual)}. ¡Muchas gracias!`
      : `Hola ${nombre}, te escribimos desde PAUSA.`;

  const href = `https://wa.me/${normalized}?text=${encodeURIComponent(customMessage ?? defaultMsg)}`;

  return (
    <a
      href={href}
      target="_blank"
      rel="noopener noreferrer"
      title={`Enviar WhatsApp a ${nombre} (${phone})`}
      className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-emerald-300 bg-emerald-50 px-2.5 py-1.5 text-xs font-semibold text-emerald-800 transition hover:bg-emerald-100"
    >
      <MessageCircle className="h-3.5 w-3.5 text-emerald-600" />
      {!compact && (label ?? (saldoActual && saldoActual > 0 ? 'Recordar Saldo' : 'WhatsApp'))}
    </a>
  );
}
