import { useEffect, useState } from 'react';
import { Package } from 'lucide-react';

interface ProductThumbnailProps {
  src: string | null | undefined;
  alt: string;
  className?: string;
  iconClassName?: string;
}

/**
 * Miniatura segura para productos en POS:
 * - Usa object-contain para preservar el packaging completo de variantes.
 * - Muestra un placeholder limpio cuando falta la URL o falla la carga (sin ícono roto).
 */
export function ProductThumbnail({
  src,
  alt,
  className = 'h-10 w-10',
  iconClassName = 'h-5 w-5',
}: ProductThumbnailProps) {
  const [hasError, setHasError] = useState(false);

  useEffect(() => {
    setHasError(false);
  }, [src]);

  const cleanSrc = src?.trim();

  if (!cleanSrc || hasError) {
    return (
      <div
        aria-hidden="true"
        className={`flex shrink-0 items-center justify-center rounded-lg border border-slate-200 bg-slate-50 text-slate-400 ${className}`}
      >
        <Package className={iconClassName} />
      </div>
    );
  }

  return (
    <div
      className={`flex shrink-0 items-center justify-center overflow-hidden rounded-lg border border-slate-200 bg-white p-0.5 ${className}`}
    >
      <img
        src={cleanSrc}
        alt={alt}
        loading="lazy"
        decoding="async"
        referrerPolicy="no-referrer"
        onError={() => setHasError(true)}
        className="h-full w-full object-contain"
      />
    </div>
  );
}
