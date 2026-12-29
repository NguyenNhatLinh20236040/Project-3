import React, { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import BrandLogo from '../../components/common/BrandLogo';
import { workspaceHome } from '../../utils/workspaceHome';
import { Lock, User, AlertCircle, ShieldCheck, UserCheck, ArrowLeft, ChefHat, Eye, EyeOff, Loader2 } from 'lucide-react';

function resolveWorkspaceHome(role, fromPathname) {
  const allowed = { ROLE_ADMIN: ['/admin', '/pos', '/kitchen'], ROLE_STAFF: ['/pos', '/kitchen'] }[role] || [];
  return allowed.some((prefix) => fromPathname?.startsWith(prefix)) ? fromPathname : workspaceHome(role);
}

export default function LoginPage() {
  const { user, loading: authLoading, login } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const fromPathname = location.state?.from?.pathname;

  if (!authLoading && user) {
    return <Navigate to={resolveWorkspaceHome(user.role, fromPathname)} replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const loggedInUser = await login(username, password);
      navigate(resolveWorkspaceHome(loggedInUser.role, fromPathname), { replace: true });
    } catch (err) {
      setError(err.message || 'Đăng nhập không thành công');
    } finally {
      setSubmitting(false);
    }
  };

  const fillQuickAccount = (u, p) => {
    setUsername(u);
    setPassword(p);
    setError('');
  };

  return (
    <main className="min-h-dvh bg-gradient-to-br from-amber-50 via-[#fffbf2] to-slate-100 flex flex-col justify-center items-center px-4 py-10 relative overflow-hidden">
      {/* Subtle pattern & warm ambient glows */}
      <div
        className="pointer-events-none absolute inset-0 bg-[radial-gradient(#d97706_1px,transparent_1px)] [background-size:24px_24px] opacity-[0.07]"
        aria-hidden="true"
      />
      <div
        className="pointer-events-none absolute -top-24 -left-24 w-96 h-96 rounded-full bg-amber-300/30 blur-3xl"
        aria-hidden="true"
      />
      <div
        className="pointer-events-none absolute -bottom-24 -right-24 w-96 h-96 rounded-full bg-orange-200/35 blur-3xl"
        aria-hidden="true"
      />

      <div className="w-full max-w-md relative z-10 space-y-4">
        <div className="flex items-center justify-between">
          <Link
            to="/"
            className="inline-flex items-center gap-1.5 min-h-11 px-3.5 py-2 rounded-xl text-xs font-semibold text-slate-700 bg-white/85 hover:bg-white hover:text-amber-700 border border-amber-200/80 shadow-2xs focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden transition-all"
          >
            <ArrowLeft className="w-4 h-4" aria-hidden="true" />
            Về Trang Chủ
          </Link>
        </div>

        <div className="bg-white rounded-3xl shadow-2xl shadow-amber-950/10 overflow-hidden border border-amber-200/70">
          {/* Header */}
          <div className="px-6 py-5 bg-gradient-to-r from-slate-900 via-slate-800 to-slate-900 text-white border-b border-amber-500/20">
            <div className="flex items-center gap-3">
              <BrandLogo asLink={false} size="sm" showText={false} />
              <div>
                <h1 className="font-display font-bold text-lg text-amber-400 leading-tight">
                  Cổng Nội Bộ Golden Spoon
                </h1>
                <p className="text-[11px] text-slate-300 mt-0.5">
                  Dành cho Nhân viên Phục vụ (POS) & Quản lý Nhà hàng
                </p>
              </div>
            </div>
          </div>

          {/* Form Body */}
          <div className="p-6 space-y-5 text-left">
            {error && (
              <div
                role="alert"
                className="flex items-center gap-2 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-medium"
              >
                <AlertCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            {/* Quick 1-click accounts for Demo */}
            <div className="p-3.5 bg-amber-50/80 border border-amber-200/80 rounded-xl space-y-2.5">
              <span className="text-[11px] font-bold uppercase tracking-wider text-amber-900 block">
                Tài khoản Demo thử nghiệm nhanh:
              </span>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => fillQuickAccount('admin', '123456')}
                  className="min-h-11 flex items-center justify-center gap-1.5 py-2 px-2.5 bg-white border border-amber-300 hover:bg-amber-100/60 rounded-xl text-xs font-semibold text-amber-950 focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden transition-colors shadow-2xs cursor-pointer"
                >
                  <ShieldCheck className="w-4 h-4 text-purple-600 shrink-0" aria-hidden="true" />
                  Admin (Quản lý)
                </button>
                <button
                  type="button"
                  onClick={() => fillQuickAccount('staff', '123456')}
                  className="min-h-11 flex items-center justify-center gap-1.5 py-2 px-2.5 bg-white border border-amber-300 hover:bg-amber-100/60 rounded-xl text-xs font-semibold text-amber-950 focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden transition-colors shadow-2xs cursor-pointer"
                >
                  <UserCheck className="w-4 h-4 text-blue-600 shrink-0" aria-hidden="true" />
                  Nhân viên (POS)
                </button>
                <button
                  type="button"
                  onClick={() => fillQuickAccount('kitchen', '123456')}
                  className="min-h-11 flex items-center justify-center gap-1.5 py-2 px-2.5 bg-white border border-amber-300 hover:bg-amber-100/60 rounded-xl text-xs font-semibold text-amber-950 focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden transition-colors shadow-2xs cursor-pointer"
                >
                  <ChefHat className="w-4 h-4 text-amber-600 shrink-0" aria-hidden="true" />
                  Bếp
                </button>
              </div>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label htmlFor="login-username" className="block text-xs font-semibold text-slate-700 mb-1.5">
                  Tên đăng nhập
                </label>
                <div className="relative">
                  <User className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" aria-hidden="true" />
                  <input
                    id="login-username"
                    name="username"
                    type="text"
                    autoComplete="username"
                    required
                    value={username}
                    onChange={(e) => setUsername(e.target.value)}
                    placeholder="Nhập tài khoản nội bộ"
                    className="w-full min-h-11 pl-10 pr-3 py-2 text-sm text-slate-900 border border-slate-300 rounded-xl focus:ring-2 focus:ring-amber-500 focus:border-amber-500 focus:outline-hidden"
                  />
                </div>
              </div>

              <div>
                <label htmlFor="login-password" className="block text-xs font-semibold text-slate-700 mb-1.5">
                  Mật khẩu
                </label>
                <div className="relative">
                  <Lock className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" aria-hidden="true" />
                  <input
                    id="login-password"
                    name="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="••••••"
                    className="w-full min-h-11 pl-10 pr-11 py-2 text-sm text-slate-900 border border-slate-300 rounded-xl focus:ring-2 focus:ring-amber-500 focus:border-amber-500 focus:outline-hidden"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(!showPassword)}
                    aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    className="absolute right-1.5 top-1/2 -translate-y-1/2 min-w-9 min-h-9 p-2 text-slate-400 hover:text-slate-700 rounded-lg focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden flex items-center justify-center transition-colors"
                  >
                    {showPassword ? <EyeOff className="w-4 h-4" aria-hidden="true" /> : <Eye className="w-4 h-4" aria-hidden="true" />}
                  </button>
                </div>
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full min-h-11 py-2.5 bg-amber-600 hover:bg-amber-700 text-white font-semibold text-sm rounded-xl shadow-md shadow-amber-600/20 focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:ring-offset-2 focus-visible:outline-hidden transition-all disabled:opacity-50 cursor-pointer flex items-center justify-center gap-2"
              >
                {submitting ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" aria-hidden="true" />
                    <span>Đang xác thực...</span>
                  </>
                ) : (
                  <span>Đăng Nhập Hệ Thống</span>
                )}
              </button>
            </form>
          </div>
        </div>
      </div>
    </main>
  );
}
