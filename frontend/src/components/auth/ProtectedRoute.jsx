import React from 'react';
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

export default function ProtectedRoute({ allowedRoles, children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="min-h-dvh flex items-center justify-center bg-slate-50 text-slate-500 text-sm font-medium">
        Đang kiểm tra quyền truy cập...
      </div>
    );
  }

  if (!user) {
    const isExplicitLogout = sessionStorage.getItem('justLoggedOut') === '1';
    return <Navigate to={isExplicitLogout ? '/' : '/login'} state={isExplicitLogout ? undefined : { from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    const fallback = user.role === 'ROLE_STAFF' ? '/pos/tables' : '/';
    return <Navigate to={fallback} replace />;
  }

  return children || <Outlet />;
}
