import type { ReactNode } from 'react';

interface KpiCardProps {
  title: string;
  value: string;
  subtitle?: string;
  icon: ReactNode;
  tone?: 'default' | 'emerald' | 'dark' | 'amber';
}

export function KpiCard({ title, value, subtitle, icon, tone = 'default' }: KpiCardProps) {
  const toneClasses: Record<NonNullable<KpiCardProps['tone']>, string> = {
    default: 'border-slate-200 bg-white text-slate-900',
    emerald: 'border-emerald-200 bg-emerald-50/60 text-emerald-950',
    dark: 'border-slate-900 bg-slate-900 text-white',
    amber: 'border-amber-200 bg-amber-50/60 text-amber-950',
  };

  const labelClasses: Record<NonNullable<KpiCardProps['tone']>, string> = {
    default: 'text-slate-500',
    emerald: 'text-emerald-700',
    dark: 'text-slate-300',
    amber: 'text-amber-700',
  };

  return (
    <div className={`min-w-0 rounded-xl border p-4 shadow-sm ${toneClasses[tone]}`}>
      <div className="flex items-center justify-between gap-2">
        <span className={`text-sm font-semibold uppercase tracking-wider ${labelClasses[tone]}`}>
          {title}
        </span>
        <span className="shrink-0">{icon}</span>
      </div>
      <p className="mt-1.5 text-2xl font-extrabold tabular-nums tracking-tight sm:text-3xl">{value}</p>
      {subtitle && <p className={`mt-1 text-xs ${labelClasses[tone]}`}>{subtitle}</p>}
    </div>
  );
}
