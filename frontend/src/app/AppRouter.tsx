import { Navigate, Route, Routes } from 'react-router-dom';
import { AppLayout } from './AppLayout';
import { useAuth } from './AuthContext';
import { LoginPage } from './LoginPage';
import { PosCartProvider } from './PosCartContext';
import { ShiftProvider } from './ShiftContext';
import { ContactsPage } from '../modules/contacts/pages/ContactsPage';
import { HistoryPage } from '../modules/history/pages/HistoryPage';
import { InventoryPage } from '../modules/inventory/pages/InventoryPage';
import { POSContainer } from '../modules/pos/pages/POSContainer';
import { ReportsDashboardPage } from '../modules/reports/pages/ReportsDashboardPage';
import { ConfigManagerPage } from '../modules/settings/pages/ConfigManagerPage';
import { ShiftHistoryPage } from '../modules/shifts/pages/ShiftHistoryPage';
import { TreasuryDashboard } from '../modules/treasury/pages/TreasuryDashboard';
import { SuperAdminPage } from '../pages/superadmin/SuperAdminPage';

function SuperAdminRoute() {
  const { isAuthenticated, isLoading, user } = useAuth();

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

  if (user?.rol !== 'SUPER_ADMIN') {
    return <Navigate to="/pos" replace />;
  }

  return <SuperAdminPage />;
}

function ProtectedShell() {
  const { isAuthenticated, isLoading, user } = useAuth();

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

  if (user?.rol === 'SUPER_ADMIN') {
    return <Navigate to="/super-admin" replace />;
  }

  return (
    <ShiftProvider>
      <PosCartProvider key={user?.company_id ?? 'anon'}>
        <AppLayout />
      </PosCartProvider>
    </ShiftProvider>
  );
}

export function AppRouter() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/super-admin" element={<SuperAdminRoute />} />

      <Route element={<ProtectedShell />}>
        <Route index element={<Navigate to="/pos" replace />} />
        <Route path="/pos" element={<POSContainer />} />
        <Route path="/inventory" element={<InventoryPage />} />
        <Route path="/treasury" element={<TreasuryDashboard />} />
        <Route path="/shifts" element={<ShiftHistoryPage />} />
        <Route path="/historial" element={<HistoryPage />} />
        <Route path="/contacts" element={<ContactsPage />} />
        <Route path="/reports" element={<ReportsDashboardPage />} />
        <Route path="/settings" element={<ConfigManagerPage />} />
      </Route>
    </Routes>
  );
}
