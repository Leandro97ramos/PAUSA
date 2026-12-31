import { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { Lock, LogIn, User } from 'lucide-react';
import { useAuth } from './AuthContext';

export function LoginPage() {
  const { isAuthenticated, user, login } = useAuth();
  const navigate = useNavigate();

  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to={user?.rol === 'SUPER_ADMIN' ? '/super-admin' : '/pos'} replace />;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setSubmitting(true);

    try {
      const loggedUser = await login(username, password);
      navigate(loggedUser.rol === 'SUPER_ADMIN' ? '/super-admin' : '/pos', { replace: true });
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al iniciar sesión');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-900 p-4">
      <div className="w-full max-w-md rounded-2xl border border-slate-800 bg-white p-8 shadow-2xl">
        <div className="mb-6 text-center">
          <span className="inline-block rounded-xl bg-emerald-600 px-3 py-1 text-xs font-bold uppercase tracking-widest text-white">
            PAUSA
          </span>
          <h1 className="mt-3 text-2xl font-bold text-slate-900">Ingreso al Sistema</h1>
          <p className="mt-1 text-sm text-slate-500">
            Gestión de Kiosco · POS, Inventario y Tesorería
          </p>
        </div>

        {errorMsg && (
          <div className="mb-4 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
            {errorMsg}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Usuario</label>
            <div className="relative">
              <User className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                required
                autoFocus
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="admin"
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Contraseña</label>
            <div className="relative">
              <Lock className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-1 focus:ring-emerald-500"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="inline-flex w-full items-center justify-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
          >
            <LogIn className="h-4 w-4" />
            {submitting ? 'Ingresando...' : 'Iniciar Sesión'}
          </button>
        </form>

        <p className="mt-5 text-center text-xs text-slate-400">
          Entorno dev inicial: usuario <code className="font-mono text-slate-600">admin</code> /
          clave <code className="font-mono text-slate-600">admin123</code>
        </p>
      </div>
    </div>
  );
}
