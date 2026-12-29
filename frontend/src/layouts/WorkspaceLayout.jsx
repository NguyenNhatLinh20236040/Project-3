import React, { useState, useEffect } from 'react';
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import BrandLogo from '../components/common/BrandLogo';
import { workspaceHome } from '../utils/workspaceHome';
import {
  Grid,
  Utensils,
  Calendar,
  LayoutDashboard,
  BookOpen,
  Layers,
  FileText,
  ExternalLink,
  LogOut,
  ShieldCheck,
  UserCheck,
  ChefHat,
  UsersRound,
  Menu,
  X,
} from 'lucide-react';

const POS_NAV_ITEMS = [
  { to: '/pos/tables', label: 'Sơ Đồ Bàn', icon: Grid },
  { to: '/pos/order', label: 'Gọi Món & Thu Ngân', icon: Utensils },
  { to: '/pos/reservations', label: 'Lịch Đặt Bàn', icon: Calendar },
];

const KITCHEN_NAV_ITEM = { to: '/kitchen', label: 'Màn Hình Bếp', icon: ChefHat };

const ADMIN_NAV_ITEMS = [
  { to: '/admin/dashboard', label: 'Dashboard Thống Kê', icon: LayoutDashboard },
  { to: '/admin/menu', label: 'Quản Lý Thực Đơn', icon: BookOpen },
  { to: '/admin/tables', label: 'Cấu Hình Bàn Ăn', icon: Layers },
  { to: '/admin/orders', label: 'Lịch Sử Hóa Đơn', icon: FileText },
  { to: '/admin/users', label: 'Tài Khoản Nhân Viên', icon: UsersRound },
];

export default function WorkspaceLayout() {
  const { user, logout, isAdmin } = useAuth();
  const isKitchen = user?.role === 'ROLE_KITCHEN';
  const operationItems = isKitchen ? [KITCHEN_NAV_ITEM] : [...POS_NAV_ITEMS, KITCHEN_NAV_ITEM];
  const subtitle = isAdmin ? 'Quản Trị & POS' : isKitchen ? 'Bếp' : 'POS Vận Hành';
  const location = useLocation();
  const navigate = useNavigate();
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);
  const [isConfirmLogoutOpen, setIsConfirmLogoutOpen] = useState(false);

  const homePath = workspaceHome(user?.role);

  useEffect(() => {
    if (!isMobileSidebarOpen && !isConfirmLogoutOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        setIsMobileSidebarOpen(false);
        setIsConfirmLogoutOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isMobileSidebarOpen, isConfirmLogoutOpen]);

  const isItemActive = (path) => location.pathname === path;

  return (
    <div className="min-h-dvh flex flex-col lg:flex-row bg-slate-100 text-slate-900 font-sans selection:bg-amber-500 selection:text-white">
      {/* Mobile / Tablet Backdrop */}
      {isMobileSidebarOpen && (
        <div
          className="lg:hidden fixed inset-0 z-40 bg-slate-950/60 backdrop-blur-xs"
          onClick={() => setIsMobileSidebarOpen(false)}
          aria-hidden="true"
        />
      )}

      {/* Single Responsive Sidebar: Slide-over on <lg, Fixed on lg+ */}
      <aside
        className={`fixed inset-y-0 left-0 z-50 w-72 max-w-[85vw] lg:z-30 lg:w-64 bg-slate-900 text-slate-300 border-r border-slate-800 flex flex-col transition-transform duration-200 motion-reduce:transition-none ${
          isMobileSidebarOpen
            ? 'translate-x-0 visible shadow-2xl'
            : '-translate-x-full invisible lg:translate-x-0 lg:visible'
        }`}
      >
        {/* Brand Header */}
        <div className="h-16 px-5 flex items-center justify-between border-b border-slate-800 shrink-0">
          <BrandLogo
            to={homePath}
            size="sm"
            showText={true}
            subtitle={subtitle}
            theme="dark"
          />
          <button
            type="button"
            onClick={() => setIsMobileSidebarOpen(false)}
            aria-label="Đóng menu vận hành"
            className="lg:hidden min-w-11 min-h-11 p-2 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 focus-visible:ring-2 focus-visible:ring-amber-400 focus-visible:outline-hidden flex items-center justify-center cursor-pointer"
          >
            <X className="w-5 h-5" aria-hidden="true" />
          </button>
        </div>

        {/* Navigation Groups */}
        <nav aria-label="Điều hướng nội bộ" className="flex-1 px-3 py-5 space-y-6 overflow-y-auto">
          <div>
            <p className="px-3 mb-2 text-[11px] font-bold uppercase tracking-wider text-slate-400">
              {isKitchen ? 'Nhà Bếp' : 'Vận Hành Ca (POS)'}
            </p>
            <div className="space-y-1">
              {operationItems.map((item) => {
                const Icon = item.icon;
                const active = isItemActive(item.to);
                return (
                  <Link
                    key={item.to}
                    to={item.to}
                    onClick={() => setIsMobileSidebarOpen(false)}
                    aria-current={active ? 'page' : undefined}
                    className={`min-h-11 flex items-center gap-3 px-3 py-2.5 rounded-xl text-sm font-medium transition-colors focus-visible:ring-2 focus-visible:ring-amber-400 focus-visible:outline-hidden ${
                      active
                        ? 'bg-amber-500/15 text-amber-300 font-semibold border border-amber-500/30'
                        : 'text-slate-300 hover:text-white hover:bg-slate-800/80'
                    }`}
                  >
                    <Icon
                      className={`w-4 h-4 shrink-0 ${active ? 'text-amber-400' : 'text-slate-400'}`}
                      aria-hidden="true"
                    />
                    <span>{item.label}</span>
                  </Link>
                );
              })}
            </div>
          </div>

          {isAdmin && (
            <div>
              <p className="px-3 mb-2 text-[11px] font-bold uppercase tracking-wider text-slate-400">
                Quản Trị Nhà Hàng
              </p>
              <div className="space-y-1">
                {ADMIN_NAV_ITEMS.map((item) => {
                  const Icon = item.icon;
                  const active = isItemActive(item.to);
                  return (
                    <Link
                      key={item.to}
                      to={item.to}
                      onClick={() => setIsMobileSidebarOpen(false)}
                      aria-current={active ? 'page' : undefined}
                      className={`min-h-11 flex items-center gap-3 px-3 py-2.5 rounded-xl text-sm font-medium transition-colors focus-visible:ring-2 focus-visible:ring-purple-400 focus-visible:outline-hidden ${
                        active
                          ? 'bg-purple-500/20 text-purple-200 font-semibold border border-purple-400/30'
                          : 'text-slate-300 hover:text-white hover:bg-slate-800/80'
                      }`}
                    >
                      <Icon
                        className={`w-4 h-4 shrink-0 ${active ? 'text-purple-300' : 'text-slate-400'}`}
                        aria-hidden="true"
                      />
                      <span>{item.label}</span>
                    </Link>
                  );
                })}
              </div>
            </div>
          )}
        </nav>

        {/* Bottom: Customer Preview Link & User Session */}
        <div className="p-3 border-t border-slate-800 space-y-2.5 shrink-0">
          <Link
            to="/"
            onClick={() => setIsMobileSidebarOpen(false)}
            className="min-h-11 flex items-center justify-between px-3 py-2 rounded-xl text-xs font-medium text-slate-300 hover:text-white hover:bg-slate-800 focus-visible:ring-2 focus-visible:ring-amber-400 focus-visible:outline-hidden transition-colors"
          >
            <span>Về Trang Chủ</span>
            <ExternalLink className="w-3.5 h-3.5 text-slate-400" aria-hidden="true" />
          </Link>

          {user && (
            <div className="flex items-center justify-between gap-2 p-2.5 rounded-xl bg-slate-800/70 border border-slate-700/70">
              <div className="min-w-0 text-left">
                <p className="text-xs font-semibold text-white truncate">{user.fullName}</p>
                <span className="mt-0.5 inline-flex items-center gap-1 text-[11px] font-medium text-slate-300">
                  {isAdmin ? (
                    <>
                      <ShieldCheck className="w-3.5 h-3.5 text-purple-400 shrink-0" aria-hidden="true" />
                      Quản lý (Admin)
                    </>
                  ) : isKitchen ? (
                    <>
                      <ChefHat className="w-3.5 h-3.5 text-amber-400 shrink-0" aria-hidden="true" />
                      Nhân viên bếp
                    </>
                  ) : (
                    <>
                      <UserCheck className="w-3.5 h-3.5 text-blue-400 shrink-0" aria-hidden="true" />
                      Nhân viên POS
                    </>
                  )}
                </span>
              </div>

              <button
                type="button"
                onClick={() => setIsConfirmLogoutOpen(true)}
                aria-label="Đăng xuất"
                title="Đăng xuất"
                className="min-w-11 min-h-11 p-2.5 rounded-xl text-slate-300 hover:text-rose-300 hover:bg-rose-500/15 focus-visible:ring-2 focus-visible:ring-rose-400 focus-visible:outline-hidden transition-colors flex items-center justify-center shrink-0 cursor-pointer"
              >
                <LogOut className="w-4 h-4" aria-hidden="true" />
              </button>
            </div>
          )}
        </div>
      </aside>

      {/* Mobile / Tablet Top Header (< lg) */}
      <header className="lg:hidden sticky top-0 z-30 h-16 px-4 bg-slate-900 text-white border-b border-slate-800 flex items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setIsMobileSidebarOpen(true)}
            aria-expanded={isMobileSidebarOpen}
            aria-label="Mở menu vận hành"
            className="min-w-11 min-h-11 p-2.5 rounded-xl text-slate-200 hover:text-white hover:bg-slate-800 focus-visible:ring-2 focus-visible:ring-amber-400 focus-visible:outline-hidden flex items-center justify-center cursor-pointer"
          >
            <Menu className="w-5 h-5" aria-hidden="true" />
          </button>
          <BrandLogo
            to={homePath}
            size="sm"
            showText={true}
            subtitle={subtitle}
            theme="dark"
          />
        </div>

        <button
          type="button"
          onClick={() => setIsConfirmLogoutOpen(true)}
          aria-label="Đăng xuất"
          title="Đăng xuất"
          className="min-w-11 min-h-11 p-2.5 rounded-xl text-slate-300 hover:text-rose-300 hover:bg-rose-500/15 focus-visible:ring-2 focus-visible:ring-rose-400 focus-visible:outline-hidden flex items-center justify-center cursor-pointer"
        >
          <LogOut className="w-4 h-4" aria-hidden="true" />
        </button>
      </header>

      {/* Workspace Main Content */}
      <div className="flex-1 lg:pl-64 flex flex-col min-w-0">
        <main className="flex-1 min-w-0">
          <Outlet />
        </main>
      </div>

      {/* Logout Confirmation Modal */}
      {isConfirmLogoutOpen && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/65 backdrop-blur-xs animate-in fade-in"
        >
          <div className="bg-white rounded-2xl shadow-2xl w-full max-w-sm overflow-hidden border border-slate-200 p-5 space-y-4 text-left">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-rose-100 text-rose-600 flex items-center justify-center shrink-0">
                <LogOut className="w-5 h-5" aria-hidden="true" />
              </div>
              <div>
                <h3 className="font-bold text-sm text-slate-900">Đăng xuất tài khoản?</h3>
                <p className="text-xs text-slate-500 mt-0.5">Bạn có chắc chắn muốn kết thúc phiên làm việc?</p>
              </div>
            </div>

            <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
              <button
                type="button"
                onClick={() => setIsConfirmLogoutOpen(false)}
                className="px-3.5 py-2 rounded-xl border border-slate-300 text-slate-700 text-xs font-semibold hover:bg-slate-50 transition-colors"
              >
                Ở lại làm việc
              </button>
              <button
                type="button"
                onClick={() => {
                  setIsConfirmLogoutOpen(false);
                  logout();
                  navigate('/', { replace: true });
                }}
                className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold shadow-xs transition-colors"
              >
                Xác nhận đăng xuất
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
