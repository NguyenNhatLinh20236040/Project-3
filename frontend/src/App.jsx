import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { CartProvider } from './context/CartContext';
import { ToastProvider } from './context/ToastContext';

// Layouts & Auth Guard
import CustomerLayout from './layouts/CustomerLayout';
import WorkspaceLayout from './layouts/WorkspaceLayout';
import ProtectedRoute from './components/auth/ProtectedRoute';
import LoginPage from './pages/auth/LoginPage';

// Customer Pages
import CustomerHome from './pages/customer/CustomerHome';
import MenuPage from './pages/customer/MenuPage';
import ReservationPage from './pages/customer/ReservationPage';
import OrderTrackingPage from './pages/customer/OrderTrackingPage';

// POS & Shared Operations Pages
import TableMapPage from './pages/pos/TableMapPage';
import OrderPosPage from './pages/pos/OrderPosPage';
import ReservationManagement from './pages/admin/ReservationManagement';
import KitchenPage from './pages/kitchen/KitchenPage';

// Admin-only Pages
import AdminDashboard from './pages/admin/AdminDashboard';
import MenuManagement from './pages/admin/MenuManagement';
import TableManagement from './pages/admin/TableManagement';
import OrderHistory from './pages/admin/OrderHistory';
import UserManagement from './pages/admin/UserManagement';

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <CartProvider>
          <ToastProvider>
            <Routes>
            {/* 1. Public Customer Portal */}
            <Route element={<CustomerLayout />}>
              <Route path="/" element={<CustomerHome />} />
              <Route path="/menu" element={<MenuPage />} />
              <Route path="/reservation" element={<ReservationPage />} />
              <Route path="/tracking" element={<OrderTrackingPage />} />
            </Route>

            {/* 2. Internal Login Page */}
            <Route path="/login" element={<LoginPage />} />

            {/* 3. Internal Workspace (Kitchen for all, POS for Staff + Admin, Management for Admin) */}
            <Route
              element={
                <ProtectedRoute allowedRoles={['ROLE_STAFF', 'ROLE_ADMIN', 'ROLE_KITCHEN']}>
                  <WorkspaceLayout />
                </ProtectedRoute>
              }
            >
              {/* Staff + Admin POS & Reservations */}
              <Route element={<ProtectedRoute allowedRoles={['ROLE_STAFF', 'ROLE_ADMIN']} />}>
                <Route path="/pos/tables" element={<TableMapPage />} />
                <Route path="/pos/order" element={<OrderPosPage />} />
                <Route path="/pos/reservations" element={<ReservationManagement />} />
                <Route path="/admin/reservations" element={<Navigate to="/pos/reservations" replace />} />
              </Route>

              {/* Kitchen + Staff + Admin */}
              <Route path="/kitchen" element={<KitchenPage />} />

              {/* Admin-only Back-office */}
              <Route element={<ProtectedRoute allowedRoles={['ROLE_ADMIN']} />}>
                <Route path="/admin/dashboard" element={<AdminDashboard />} />
                <Route path="/admin/menu" element={<MenuManagement />} />
                <Route path="/admin/tables" element={<TableManagement />} />
                <Route path="/admin/orders" element={<OrderHistory />} />
                <Route path="/admin/users" element={<UserManagement />} />
              </Route>
            </Route>

            {/* Catch all */}
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </ToastProvider>
      </CartProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}
