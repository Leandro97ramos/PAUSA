import { createContext, useContext, useState } from 'react';
import { useAuth } from './AuthContext';
import { useCurrentDayQuery, useCurrentShiftQuery } from '../modules/shifts/hooks/useShifts';
import { useCurrentCashQuery } from '../modules/treasury/hooks/useTreasury';
import type { CurrentDayResponse, CurrentShiftResponse } from '../modules/shifts/types/shifts.types';
import type { CashDashboardResponse } from '../modules/treasury/types/treasury.types';

interface ShiftContextValue {
  currentShift: CurrentShiftResponse | null;
  currentDay: CurrentDayResponse | null;
  cashDashboard: CashDashboardResponse | null;
  isShiftOpen: boolean;
  isDayOpen: boolean;
  isLoadingShift: boolean;
  openShiftModalVisible: boolean;
  closeShiftModalVisible: boolean;
  startDayModalVisible: boolean;
  handoverModalVisible: boolean;
  endDayModalVisible: boolean;
  quickSwitchModalVisible: boolean;
  quickMovementModalVisible: boolean;
  quickMovementDefaultIngreso: boolean;
  salesHistoryModalVisible: boolean;
  quickSalesTrayModalVisible: boolean;
  showOpenShiftModal: () => void;
  hideOpenShiftModal: () => void;
  showCloseShiftModal: () => void;
  hideCloseShiftModal: () => void;
  showStartDayModal: () => void;
  hideStartDayModal: () => void;
  showHandoverModal: () => void;
  hideHandoverModal: () => void;
  showEndDayModal: () => void;
  hideEndDayModal: () => void;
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
  const dayQuery = useCurrentDayQuery(isAuthenticated);
  const isShiftOpen = Boolean(shiftQuery.data?.activo);
  const isDayOpen = Boolean(dayQuery.data?.abierta);
  const cashQuery = useCurrentCashQuery(isAuthenticated && isShiftOpen);

  const [openShiftModalVisible, setOpenShiftModalVisible] = useState(false);
  const [closeShiftModalVisible, setCloseShiftModalVisible] = useState(false);
  const [startDayModalVisible, setStartDayModalVisible] = useState(false);
  const [handoverModalVisible, setHandoverModalVisible] = useState(false);
  const [endDayModalVisible, setEndDayModalVisible] = useState(false);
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
        currentDay: dayQuery.data ?? null,
        cashDashboard: isShiftOpen ? (cashQuery.data ?? null) : null,
        isShiftOpen,
        isDayOpen,
        isLoadingShift: shiftQuery.isLoading || dayQuery.isLoading,
        openShiftModalVisible,
        closeShiftModalVisible,
        startDayModalVisible,
        handoverModalVisible,
        endDayModalVisible,
        quickSwitchModalVisible,
        quickMovementModalVisible,
        quickMovementDefaultIngreso,
        salesHistoryModalVisible,
        quickSalesTrayModalVisible,
        showOpenShiftModal: () => setOpenShiftModalVisible(true),
        hideOpenShiftModal: () => setOpenShiftModalVisible(false),
        showCloseShiftModal: () => setCloseShiftModalVisible(true),
        hideCloseShiftModal: () => setCloseShiftModalVisible(false),
        showStartDayModal: () => setStartDayModalVisible(true),
        hideStartDayModal: () => setStartDayModalVisible(false),
        showHandoverModal: () => setHandoverModalVisible(true),
        hideHandoverModal: () => setHandoverModalVisible(false),
        showEndDayModal: () => setEndDayModalVisible(true),
        hideEndDayModal: () => setEndDayModalVisible(false),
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
