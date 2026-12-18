import { createContext, useContext, useState } from 'react';
import { useAuth } from './AuthContext';
import { useCurrentShiftQuery } from '../modules/shifts/hooks/useShifts';
import { useCurrentCashQuery } from '../modules/treasury/hooks/useTreasury';
import type { CurrentShiftResponse } from '../modules/shifts/types/shifts.types';
import type { CashDashboardResponse } from '../modules/treasury/types/treasury.types';

interface ShiftContextValue {
  currentShift: CurrentShiftResponse | null;
  cashDashboard: CashDashboardResponse | null;
  isShiftOpen: boolean;
  isLoadingShift: boolean;
  openShiftModalVisible: boolean;
  closeShiftModalVisible: boolean;
  quickSwitchModalVisible: boolean;
  quickMovementModalVisible: boolean;
  quickMovementDefaultIngreso: boolean;
  salesHistoryModalVisible: boolean;
  quickSalesTrayModalVisible: boolean;
  showOpenShiftModal: () => void;
  hideOpenShiftModal: () => void;
  showCloseShiftModal: () => void;
  hideCloseShiftModal: () => void;
  showQuickSwitchModal: () => void;
  hideQuickSwitchModal: () => void;
  showQuickMovementModal: (defaultEsIngreso?: boolean) => void;
  hideQuickMovementModal: () => void;
  showSalesHistoryModal: () => void;
  hideSalesHistoryModal: () => void;
  showQuickSalesTrayModal: () => void;
  hideQuickSalesTrayModal: () => void;
}

const ShiftContext = createContext<ShiftContextValue | undefined>(undefined);

export function ShiftProvider({ children }: { children: React.ReactNode }) {
  const { isAuthenticated } = useAuth();
  const shiftQuery = useCurrentShiftQuery(isAuthenticated);
  const isShiftOpen = Boolean(shiftQuery.data?.activo);
  const cashQuery = useCurrentCashQuery(isAuthenticated && isShiftOpen);

  const [openShiftModalVisible, setOpenShiftModalVisible] = useState(false);
  const [closeShiftModalVisible, setCloseShiftModalVisible] = useState(false);
  const [quickSwitchModalVisible, setQuickSwitchModalVisible] = useState(false);
  const [quickMovementModalVisible, setQuickMovementModalVisible] = useState(false);
  const [quickMovementDefaultIngreso, setQuickMovementDefaultIngreso] = useState(false);
  const [salesHistoryModalVisible, setSalesHistoryModalVisible] = useState(false);
  const [quickSalesTrayModalVisible, setQuickSalesTrayModalVisible] = useState(false);

  const showQuickMovementModal = (defaultEsIngreso = false) => {
    setQuickMovementDefaultIngreso(defaultEsIngreso);
    setQuickMovementModalVisible(true);
  };

  return (
    <ShiftContext.Provider
      value={{
        currentShift: shiftQuery.data ?? null,
        cashDashboard: isShiftOpen ? (cashQuery.data ?? null) : null,
        isShiftOpen,
        isLoadingShift: shiftQuery.isLoading,
        openShiftModalVisible,
        closeShiftModalVisible,
        quickSwitchModalVisible,
        quickMovementModalVisible,
        quickMovementDefaultIngreso,
        salesHistoryModalVisible,
        quickSalesTrayModalVisible,
        showOpenShiftModal: () => setOpenShiftModalVisible(true),
        hideOpenShiftModal: () => setOpenShiftModalVisible(false),
        showCloseShiftModal: () => setCloseShiftModalVisible(true),
        hideCloseShiftModal: () => setCloseShiftModalVisible(false),
        showQuickSwitchModal: () => setQuickSwitchModalVisible(true),
        hideQuickSwitchModal: () => setQuickSwitchModalVisible(false),
        showQuickMovementModal,
        hideQuickMovementModal: () => setQuickMovementModalVisible(false),
        showSalesHistoryModal: () => setSalesHistoryModalVisible(true),
        hideSalesHistoryModal: () => setSalesHistoryModalVisible(false),
        showQuickSalesTrayModal: () => setQuickSalesTrayModalVisible(true),
        hideQuickSalesTrayModal: () => setQuickSalesTrayModalVisible(false),
      }}
    >
      {children}
    </ShiftContext.Provider>
  );
}

export function useShift() {
  const ctx = useContext(ShiftContext);
  if (!ctx) {
    throw new Error('useShift debe utilizarse dentro de ShiftProvider');
  }
  return ctx;
}
