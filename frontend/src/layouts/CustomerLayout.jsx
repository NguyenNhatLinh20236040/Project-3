import React from 'react';
import { Outlet } from 'react-router-dom';
import Navbar from '../components/Navbar';
import CartDrawer from '../components/CartDrawer';
import Footer from '../components/Footer';

export default function CustomerLayout() {
  return (
    <div className="min-h-dvh flex flex-col bg-slate-50 text-slate-900 font-sans selection:bg-amber-500 selection:text-white">
      <Navbar />

      <main className="flex-1">
        <Outlet />
      </main>

      <CartDrawer />
      <Footer />
    </div>
  );
}
