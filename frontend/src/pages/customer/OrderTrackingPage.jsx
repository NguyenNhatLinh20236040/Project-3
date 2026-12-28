import React, { useState, useEffect } from 'react';
import { useSearchParams } from 'react-router-dom';
import { reservationApi } from '../../api/reservationApi';
import {
  Search,
  AlertCircle,
} from 'lucide-react';

export default function OrderTrackingPage() {
  const [searchParams] = useSearchParams();
  const initialPhone = searchParams.get('phone') || searchParams.get('query') || '';

  const [searchTerm, setSearchTerm] = useState(initialPhone);
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (initialPhone) {
      handleSearchReservation(initialPhone);
    }
  }, [initialPhone]);

  const handleSearchReservation = async (phone) => {
    if (!phone.trim()) return;
    setLoading(true);
    setError('');
    setReservations([]);
    try {
      const data = await reservationApi.lookupByPhone(phone.trim());
      if (!data || data.length === 0) {
        setError(`Không tìm thấy lịch đặt bàn nào với số điện thoại: ${phone}`);
      } else {
        setReservations(data);
      }
    } catch (err) {
      setError(err.message || 'Lỗi khi tra cứu lịch đặt bàn');
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    const cleanTerm = searchTerm.trim();
    if (!cleanTerm) return;
    handleSearchReservation(cleanTerm);
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case 'PENDING':
        return <span className="px-2.5 py-1 rounded-full bg-amber-100 text-amber-800 font-bold text-xs">Chờ xác nhận</span>;
      case 'CONFIRMED':
        return <span className="px-2.5 py-1 rounded-full bg-blue-100 text-blue-800 font-bold text-xs">Đã xác nhận</span>;
      case 'COMPLETED':
        return <span className="px-2.5 py-1 rounded-full bg-emerald-100 text-emerald-800 font-bold text-xs">Hoàn tất</span>;
      case 'CANCELLED':
        return <span className="px-2.5 py-1 rounded-full bg-rose-100 text-rose-800 font-bold text-xs">Đã hủy</span>;
      default:
        return <span className="px-2.5 py-1 rounded-full bg-slate-100 text-slate-800 font-bold text-xs">{status}</span>;
    }
  };

  return (
    <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8 text-left">
      <div className="text-center max-w-xl mx-auto">
        <h1 className="font-display text-2xl sm:text-3xl font-bold text-slate-900">Tra Cứu Lịch Đặt Bàn</h1>
        <p className="text-xs sm:text-sm text-slate-500 mt-1">
          Nhập số điện thoại của quý khách để kiểm tra trạng thái xác nhận bàn từ nhà hàng
        </p>

        {/* Search input */}
        <form onSubmit={handleSubmit} className="mt-6 flex gap-2 max-w-md mx-auto">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" aria-hidden="true" />
            <input
              type="tel"
              required
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Nhập số điện thoại đặt bàn (VD: 0912345678)..."
              className="w-full min-h-11 pl-9 pr-3 py-2.5 text-xs bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-amber-500 focus:outline-hidden"
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="min-h-11 px-5 py-2.5 bg-amber-600 hover:bg-amber-700 text-white rounded-xl text-xs font-bold shadow-xs transition-colors disabled:opacity-50 cursor-pointer"
          >
            {loading ? 'Đang tra...' : 'Tra cứu'}
          </button>
        </form>
      </div>

      {error && (
        <div className="flex items-center gap-2 p-4 rounded-2xl bg-rose-50 border border-rose-200 text-rose-700 text-xs max-w-lg mx-auto">
          <AlertCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      {/* Reservation Results */}
      {reservations.length > 0 && (
        <div className="space-y-4">
          <h2 className="font-bold text-sm text-slate-900">Kết quả đặt bàn ({reservations.length} lịch hẹn):</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {reservations.map((res) => (
              <div key={res.id} className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs space-y-3">
                <div className="flex items-center justify-between">
                  <span className="font-semibold text-xs text-slate-900">{res.customerName}</span>
                  {getStatusBadge(res.status)}
                </div>

                <div className="text-xs space-y-1.5 text-slate-600">
                  <p><strong>Số điện thoại:</strong> {res.customerPhone}</p>
                  <p><strong>Thời gian hẹn:</strong> {new Date(res.reservationTime).toLocaleString('vi-VN')}</p>
                  <p><strong>Số lượng khách:</strong> {res.guestCount} người</p>
                  <p><strong>Bàn phục vụ:</strong> {res.tableNumber ? `${res.tableNumber} (${res.zone})` : 'Chờ nhà hàng sắp xếp'}</p>
                  {res.specialRequests && (
                    <p className="p-2 bg-slate-50 rounded-lg text-slate-500 italic">"{res.specialRequests}"</p>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
