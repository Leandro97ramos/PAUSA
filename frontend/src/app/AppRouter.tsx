import { Navigate, Route, Routes } from 'react-router-dom';
import { AppLayout } from './AppLayout';
import { useAuth } from './AuthContext';
import { LoginPage } from './LoginPage';
import { ShiftProvider } from './ShiftContext';
import { InventoryPage } from '../modules/inventory/pages/InventoryPage';
import { POSContainer } from '../modules/pos/pages/POSContainer';
import { ConfigManagerPage } from '../modules/settings/pages/ConfigManagerPage';
import { ShiftHistoryPage } from '../modules/shifts/pages/ShiftHistoryPage';
import { TreasuryDashboard } from '../modules/treasury/pages/TreasuryDashboard';
import { ModulePlaceholderPage } from '../shared/components/ModulePlaceholderPage';

function ProtectedShell() {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-100 text-sm text-slate-600">
        Verificando sesión...
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  return (
    <ShiftProvider>
      <AppLayout />
    </ShiftProvider>
  );
}

export function AppRouter() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<ProtectedShell />}>
        <Route index element={<Navigate to="/pos" replace />} />
        <Route path="/pos" element={<POSContainer />} />
        <Route path="/inventory" element={<InventoryPage />} />
        <Route path="/treasury" element={<TreasuryDashboard />} />
        <Route path="/shifts" element={<ShiftHistoryPage />} />
        <Route
          path="/contacts"
          element={
            <ModulePlaceholderPage
              title="Contactos y Fiados"
              shortcut="Alt+F"
              description="Proveedores, clientes y cuentas corrientes (Sprint 4)."
            />
          }
        />
        <Route
          path="/reports"
          element={
            <ModulePlaceholderPage
              title="Reportes y BI"
              shortcut="Alt+R"
              description="Ganancia bruta O(1) y valorización de stock (Sprint 4)."
            />
          }
        />
        <Route path="/settings" element={<ConfigManagerPage />} />
      </Route>
    </Routes>
  );
}
