import { useCallback, useEffect, useMemo, useRef, useState } from 'react';

export interface UseLazyLoadListOptions {
  batchSize?: number;
  resetKey?: unknown;
  root?: Element | null;
  rootMargin?: string;
}

export interface UseLazyLoadListResult<T> {
  visibleItems: T[];
  visibleCount: number;
  totalCount: number;
  hasMore: boolean;
  remainingCount: number;
  sentinelRef: (node: HTMLElement | null) => void;
  loadMore: () => void;
}

export function useLazyLoadList<T>(
  items: readonly T[],
  options: UseLazyLoadListOptions = {}
): UseLazyLoadListResult<T> {
  const { batchSize = 25, resetKey, root = null, rootMargin = '200px' } = options;
  const safeBatchSize = Math.max(1, batchSize);
  const [visibleCount, setVisibleCount] = useState<number>(safeBatchSize);
  const [sentinelNode, setSentinelNode] = useState<HTMLElement | null>(null);
  const lastResetKeyRef = useRef<unknown>(resetKey);

  useEffect(() => {
    if (!Object.is(lastResetKeyRef.current, resetKey)) {
      lastResetKeyRef.current = resetKey;
      setVisibleCount(safeBatchSize);
    }
  }, [resetKey, safeBatchSize]);

  const totalCount = items.length;
  const effectiveVisibleCount = Math.min(visibleCount, totalCount);
  const hasMore = effectiveVisibleCount < totalCount;
  const remainingCount = Math.max(0, totalCount - effectiveVisibleCount);

  const loadMore = useCallback(() => {
    setVisibleCount((prev) => {
      const next = Math.min(prev + safeBatchSize, totalCount);
      return next === prev ? prev : next;
    });
  }, [safeBatchSize, totalCount]);

  const sentinelRef = useCallback((node: HTMLElement | null) => {
    setSentinelNode(node);
  }, []);

  useEffect(() => {
    if (!hasMore || !sentinelNode) return;
    if (typeof IntersectionObserver === 'undefined') {
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) {
          loadMore();
        }
      },
      { root, rootMargin }
    );

    observer.observe(sentinelNode);
    return () => observer.disconnect();
  }, [hasMore, sentinelNode, root, rootMargin, loadMore, effectiveVisibleCount]);

  const visibleItems = useMemo(
    () => items.slice(0, effectiveVisibleCount),
    [items, effectiveVisibleCount]
  );

  return {
    visibleItems,
    visibleCount: effectiveVisibleCount,
    totalCount,
    hasMore,
    remainingCount,
    sentinelRef,
    loadMore,
  };
}
