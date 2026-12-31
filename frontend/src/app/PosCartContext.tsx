import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { PosTabState } from '../modules/pos/types/pos.types';
import { useAuth } from './AuthContext';

export const POS_CART_STORAGE_PREFIX = 'pausa_pos_cart_';

interface PersistedPosCartState {
  tabs: PosTabState[];
  activeTabId: string;
  tabCounter: number;
}

interface PosCartContextValue {
  tabs: PosTabState[];
  activeTabId: string;
  activeTab: PosTabState;
  tabCounter: number;
  setTabs: React.Dispatch<React.SetStateAction<PosTabState[]>>;
  setActiveTabId: React.Dispatch<React.SetStateAction<string>>;
  updateActiveTab: (updater: (tab: PosTabState) => PosTabState) => void;
  addNewTab: (defaultPaymentId: number | null) => void;
  closeTab: (tabId: string) => void;
  clearActiveTab: (defaultPaymentId?: number | null) => void;
}

function createEmptyTab(index: number, defaultPaymentId: number | null): PosTabState {
  return {
    id: `tab-${Date.now()}-${index}`,
    label: `Venta ${index}`,
    nroLista: 1,
    clienteIdInput: '',
    nroComprobante: '',
    selectedMetodoPagoId: defaultPaymentId,
    cashTenderedInput: '',
    items: [],
  };
}

function isValidTab(value: unknown): value is PosTabState {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<PosTabState>;
  return (
    typeof candidate.id === 'string' &&
    typeof candidate.label === 'string' &&
    typeof candidate.nroLista === 'number' &&
    typeof candidate.clienteIdInput === 'string' &&
    typeof candidate.nroComprobante === 'string' &&
    (candidate.selectedMetodoPagoId === null || typeof candidate.selectedMetodoPagoId === 'number') &&
    typeof candidate.cashTenderedInput === 'string' &&
    Array.isArray(candidate.items)
  );
}

function loadInitialCartState(storageKey: string): PersistedPosCartState {
  try {
    const raw = window.sessionStorage.getItem(storageKey);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<PersistedPosCartState>;
      if (Array.isArray(parsed.tabs) && parsed.tabs.length > 0 && parsed.tabs.every(isValidTab)) {
        const activeExists = parsed.tabs.some((t) => t.id === parsed.activeTabId);
        const tabCounter =
          typeof parsed.tabCounter === 'number' && Number.isFinite(parsed.tabCounter) && parsed.tabCounter >= 1
            ? parsed.tabCounter
            : parsed.tabs.length;
        return {
          tabs: parsed.tabs,
          activeTabId: activeExists && parsed.activeTabId ? parsed.activeTabId : parsed.tabs[0].id,
          tabCounter,
        };
      }
    }
  } catch {
    // Ignorar errores de sessionStorage o JSON inválido
  }
  const initialTab = createEmptyTab(1, null);
  return {
    tabs: [initialTab],
    activeTabId: initialTab.id,
    tabCounter: 1,
  };
}

export function clearAllPosCartStorage(): void {
  try {
    const keysToRemove: string[] = [];
    for (let i = 0; i < window.sessionStorage.length; i += 1) {
      const key = window.sessionStorage.key(i);
      if (key && key.startsWith(POS_CART_STORAGE_PREFIX)) {
        keysToRemove.push(key);
      }
    }
    for (const key of keysToRemove) {
      window.sessionStorage.removeItem(key);
    }
  } catch {
    // Ignorar si sessionStorage no está disponible
  }
}

const PosCartContext = createContext<PosCartContextValue | undefined>(undefined);

export function PosCartProvider({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const companyId = user?.company_id ?? 'default';
  const storageKey = `${POS_CART_STORAGE_PREFIX}${companyId}`;

  const [initialState] = useState<PersistedPosCartState>(() => loadInitialCartState(storageKey));
  const [tabs, setTabs] = useState<PosTabState[]>(initialState.tabs);
  const [activeTabId, setActiveTabId] = useState<string>(initialState.activeTabId);
  const [tabCounter, setTabCounter] = useState<number>(initialState.tabCounter);

  useEffect(() => {
    try {
      const payload: PersistedPosCartState = { tabs, activeTabId, tabCounter };
      window.sessionStorage.setItem(storageKey, JSON.stringify(payload));
    } catch {
      // Ignorar errores de cuota o acceso a sessionStorage
    }
  }, [storageKey, tabs, activeTabId, tabCounter]);

  const activeTab = useMemo(
    () => tabs.find((t) => t.id === activeTabId) ?? tabs[0],
    [tabs, activeTabId]
  );

  const updateActiveTab = useCallback(
    (updater: (tab: PosTabState) => PosTabState) => {
      setTabs((prev) => prev.map((t) => (t.id === activeTab.id ? updater(t) : t)));
    },
    [activeTab.id]
  );

  const addNewTab = useCallback(
    (defaultPaymentId: number | null) => {
      const nextNum = tabCounter + 1;
      const newTab = createEmptyTab(nextNum, defaultPaymentId);
      setTabCounter(nextNum);
      setTabs((prev) => [...prev, newTab]);
      setActiveTabId(newTab.id);
    },
    [tabCounter]
  );

  const closeTab = useCallback(
    (tabId: string) => {
      if (tabs.length <= 1) {
        setTabs((prev) =>
          prev.map((t) =>
            t.id === tabId
              ? {
                  ...t,
                  nroLista: 1,
                  items: [],
                  cashTenderedInput: '',
                  clienteIdInput: '',
                  nroComprobante: '',
                }
              : t
          )
        );
        return;
      }
      const remaining = tabs.filter((t) => t.id !== tabId);
      setTabs(remaining);
      if (activeTabId === tabId) {
        setActiveTabId(remaining[remaining.length - 1].id);
      }
    },
    [tabs, activeTabId]
  );

  const clearActiveTab = useCallback(
    (defaultPaymentId?: number | null) => {
      setTabs((prev) =>
        prev.map((t) =>
          t.id === activeTab.id
            ? {
                ...t,
                nroLista: 1,
                items: [],
                cashTenderedInput: '',
                clienteIdInput: '',
                nroComprobante: '',
                selectedMetodoPagoId: defaultPaymentId ?? t.selectedMetodoPagoId,
              }
            : t
        )
      );
    },
    [activeTab.id]
  );

  const value = useMemo<PosCartContextValue>(
    () => ({
      tabs,
      activeTabId,
      activeTab,
      tabCounter,
      setTabs,
      setActiveTabId,
      updateActiveTab,
      addNewTab,
      closeTab,
      clearActiveTab,
    }),
    [tabs, activeTabId, activeTab, tabCounter, updateActiveTab, addNewTab, closeTab, clearActiveTab]
  );

  return <PosCartContext.Provider value={value}>{children}</PosCartContext.Provider>;
}

export function usePosCart(): PosCartContextValue {
  const ctx = useContext(PosCartContext);
  if (!ctx) {
    throw new Error('usePosCart debe utilizarse dentro de PosCartProvider');
  }
  return ctx;
}
