import { Loader2 } from 'lucide-react';

interface LazyLoadFooterProps {
  visibleCount: number;
  totalCount: number;
  hasMore: boolean;
  sentinelRef: (node: HTMLElement | null) => void;
  itemLabel?: string;
  onLoadMore?: () => void;
  className?: string;
}

export function LazyLoadFooter({
  visibleCount,
  totalCount,
  hasMore,
  sentinelRef,
  itemLabel = 'registros',
  onLoadMore,
  className = '',
}: LazyLoadFooterProps) {
  if (totalCount === 0) return null;

  return (
    <div
      className={`flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 bg-slate-50/70 px-4 py-2.5 text-xs text-slate-600 ${className}`}
    >
      <span className="tabular-nums">
        Mostrando <strong className="text-slate-800">{visibleCount}</strong> de{' '}
        <strong className="text-slate-800">{totalCount}</strong> {itemLabel}
      </span>

      {hasMore && (
        <div ref={sentinelRef} className="inline-flex items-center gap-2">
          <span className="inline-flex items-center gap-1.5 text-slate-500">
            <Loader2 className="h-3.5 w-3.5 animate-spin text-emerald-600" />
            Cargando más...
          </span>
          {onLoadMore && (
            <button
              type="button"
              onClick={onLoadMore}
              className="rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              Ver más
            </button>
          )}
        </div>
      )}
    </div>
  );
}
