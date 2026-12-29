import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { ShoppingBag, Lock } from 'lucide-react';
import BrandLogo from './common/BrandLogo';
import { workspaceHome } from '../utils/workspaceHome';

const CUSTOMER_LINKS = [
  { to: '/', label: 'Trang Chủ' },
  { to: '/menu', label: 'Thực Đơn' },
  { to: '/reservation', label: 'Đặt Bàn' },
  { to: '/tracking', label: 'Tra Cứu' },
];

export default function Navbar() {
  const { user } = useAuth();
  const { totalItemsCount, setIsDrawerOpen } = useCart();
  const location = useLocation();

  const isActive = (path) => location.pathname === path;

  return (
    <header className="sticky top-0 z-40 bg-white/95 backdrop-blur-md border-b border-slate-200 shadow-xs">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16 gap-3">
          {/* Logo */}
          <BrandLogo to="/" size="md" showText={true} subtitle="Ẩm Thực Việt Đương Đại" theme="light" />

          {/* Desktop Customer Navigation */}
          <nav aria-label="Điều hướng chính" className="hidden md:flex items-center gap-1">
            {CUSTOMER_LINKS.map((link) => {
              const active = isActive(link.to);
              return (
                <Link
                  key={link.to}
                  to={link.to}
                  aria-current={active ? 'page' : undefined}
                  className={`px-3.5 py-2 rounded-xl text-sm font-medium transition-colors focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden ${
                    active
                      ? 'text-amber-700 bg-amber-50 font-semibold'
                      : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100'
                  }`}
                >
                  {link.label}
                </Link>
              );
            })}
          </nav>

          {/* Right side actions: Cart & Subtle Staff Entry */}
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setIsDrawerOpen(true)}
              aria-label="Giỏ món"
              className="relative min-w-11 min-h-11 p-2.5 rounded-xl text-slate-700 hover:bg-amber-50 hover:text-amber-700 focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden active:scale-95 transition-all flex items-center justify-center cursor-pointer"
              title="Giỏ món"
            >
              <ShoppingBag className="w-5 h-5" aria-hidden="true" />
              {totalItemsCount > 0 && (
                <span className="absolute top-1 right-1 min-w-5 h-5 px-1 bg-amber-600 text-white text-[11px] font-bold rounded-full flex items-center justify-center ring-2 ring-white">
                  {totalItemsCount}
                </span>
              )}
            </button>

            <Link
              to={user ? workspaceHome(user.role) : '/login'}
              className="min-h-11 inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-slate-200 text-slate-600 hover:text-slate-900 hover:bg-slate-100 focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden text-xs font-medium transition-colors"
              title={user ? 'Vào không gian làm việc nội bộ' : 'Đăng nhập dành cho Nhân viên & Quản lý'}
            >
              <Lock className="w-3.5 h-3.5 text-slate-400" aria-hidden="true" />
              <span>Nội bộ</span>
            </Link>
          </div>
        </div>

        {/* Mobile Customer Navigation Row (< md) */}
        <nav
          aria-label="Điều hướng di động"
          className="flex md:hidden items-center justify-between gap-1 pb-2.5 pt-0.5 border-t border-slate-100"
        >
          {CUSTOMER_LINKS.map((link) => {
            const active = isActive(link.to);
            return (
              <Link
                key={link.to}
                to={link.to}
                aria-current={active ? 'page' : undefined}
                className={`flex-1 min-h-11 flex items-center justify-center px-2 py-2 rounded-xl text-xs font-semibold text-center transition-colors focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden ${
                  active
                    ? 'text-amber-700 bg-amber-50'
                    : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100'
                }`}
              >
                {link.label}
              </Link>
            );
          })}
        </nav>
      </div>
    </header>
  );
}
