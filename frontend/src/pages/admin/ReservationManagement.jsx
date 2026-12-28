import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { reservationApi } from '../../api/reservationApi';
import { tableApi } from '../../api/tableApi';
import { useToast } from '../../context/ToastContext';
import {
  Calendar,
  CheckCircle,
  XCircle,
  Clock,
  Phone,
  Filter,
  RefreshCw,
  Utensils,
  UserCheck,
  Search,
  Users,
} from 'lucide-react';

export default function ReservationManagement() {
  const [reservations, setReservations] = useState([]);
  const [tables, setTables] = useState([]);
  const [selectedStatus, setSelectedStatus] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [cancelingRes, setCancelingRes] = useState(null);
  const { showToast } = useToast();

  useEffect(() => {
    loadReservations();
    tableApi.getTables().then(setTables).catch(console.error);
  }, []);

  const loadReservations = async () => {
    setLoading(true);
    try {
      const data = await reservationApi.getReservations(null);
      setReservations(data || []);
    } catch (err) {
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleUpdateStatus = async (id, status, tableId = null) => {
    try {
      await reservationApi.updateStatus(id, status, tableId);
      await loadReservations();
      showToast('Cập nhật trạng thái đặt bàn thành công!', 'success');
    } catch (err) {
      showToast('Cập nhật trạng thái thất bại: ' + err.message, 'error');
    }
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case 'PENDING':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-amber-100 text-amber-800 border border-amber-200 font-bold text-[11px] whitespace-nowrap">
            <span className="w-1.5 h-1.5 rounded-full bg-amber-500 shrink-0" />
            Chờ xác nhận
          </span>
        );
      case 'CONFIRMED':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-blue-100 text-blue-800 border border-blue-200 font-bold text-[11px] whitespace-nowrap">
            <span className="w-1.5 h-1.5 rounded-full bg-blue-500 shrink-0" />
            Đã duyệt
          </span>
        );
      case 'COMPLETED':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-emerald-100 text-emerald-800 border border-emerald-200 font-bold text-[11px] whitespace-nowrap">
            <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 shrink-0" />
            Đã đón khách
          </span>
        );
      case 'CANCELLED':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-rose-100 text-rose-800 border border-rose-200 font-bold text-[11px] whitespace-nowrap">
            <span className="w-1.5 h-1.5 rounded-full bg-rose-500 shrink-0" />
            Đã hủy
          </span>
        );
      default:
        return status;
    }
  };

  const formatDateTime = (isoStr) => {
    if (!isoStr) return { time: '--:--', date: '--/--/----' };
    const d = new Date(isoStr);
    return {
      time: d.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' }),
      date: d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' }),
    };
  };

  const countByStatus = (st) =>
    st === 'ALL' ? reservations.length : reservations.filter((r) => r.status === st).length;

  const filteredReservations = reservations.filter((r) => {
    const matchStatus = selectedStatus === 'ALL' || r.status === selectedStatus;
    if (!matchStatus) return false;
    if (!searchQuery.trim()) return true;
    const q = searchQuery.trim().toLowerCase();
    return (
      r.customerName?.toLowerCase().includes(q) ||
      r.customerPhone?.toLowerCase().includes(q) ||
      r.tableNumber?.toLowerCase().includes(q) ||
      `res-${r.id}`.includes(q)
    );
  });

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6 text-left">
      {/* Title & Actions */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-200 pb-5">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-amber-100 text-amber-700 flex items-center justify-center shrink-0">
              <Calendar className="w-5 h-5" aria-hidden="true" />
            </div>
            Quản Lý Lịch Đặt Bàn
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Duyệt yêu cầu đặt bàn của khách hàng, phân phối bàn ăn và theo dõi giờ đón khách
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative">
            <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" aria-hidden="true" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Tìm tên khách, SĐT, số bàn..."
              className="min-h-10 pl-8 pr-3 py-1.5 text-xs bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-amber-500 focus:outline-hidden w-56 shadow-2xs"
            />
          </div>

          <button
            type="button"
            onClick={loadReservations}
            className="min-h-10 px-3.5 py-1.5 rounded-xl bg-white border border-slate-300 hover:bg-slate-50 text-slate-700 transition-colors inline-flex items-center gap-1.5 text-xs font-semibold shadow-2xs cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin text-amber-600' : ''}`} aria-hidden="true" />
            <span>Làm mới</span>
          </button>
        </div>
      </div>

      {/* Filter Tabs */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        {[
          { key: 'ALL', label: 'Tất cả đơn', icon: Filter },
          { key: 'PENDING', label: 'Chờ duyệt', icon: Clock },
          { key: 'CONFIRMED', label: 'Đã duyệt', icon: CheckCircle },
          { key: 'COMPLETED', label: 'Đã đón khách', icon: UserCheck },
          { key: 'CANCELLED', label: 'Đã hủy', icon: XCircle },
        ].map(({ key: st, label, icon: Icon }) => {
          const active = selectedStatus === st;
          const count = countByStatus(st);
          return (
            <button
              key={st}
              type="button"
              onClick={() => setSelectedStatus(st)}
              className={`min-h-10 px-3.5 py-1.5 rounded-xl text-xs font-bold inline-flex items-center gap-2 whitespace-nowrap transition-all focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden cursor-pointer ${
                active
                  ? 'bg-slate-900 text-white shadow-sm'
                  : 'bg-white text-slate-600 border border-slate-200 hover:bg-slate-50 hover:text-slate-900'
              }`}
            >
              <Icon className={`w-3.5 h-3.5 shrink-0 ${active ? 'text-amber-400' : 'text-slate-400'}`} aria-hidden="true" />
              <span>{label}</span>
              <span
                className={`px-1.5 py-0.5 rounded-md text-[10px] font-extrabold tabular-nums ${
                  active ? 'bg-amber-500 text-slate-950' : 'bg-slate-100 text-slate-600'
                }`}
              >
                {count}
              </span>
            </button>
          );
        })}
      </div>

      {/* Reservations Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50/90 text-slate-600 font-bold border-b border-slate-200">
              <tr>
                <th className="py-3.5 px-4 whitespace-nowrap">Mã đơn</th>
                <th className="py-3.5 px-4 whitespace-nowrap">Khách hàng</th>
                <th className="py-3.5 px-4 whitespace-nowrap">Thời gian hẹn</th>
                <th className="py-3.5 px-4 whitespace-nowrap">Số khách</th>
                <th className="py-3.5 px-4 whitespace-nowrap">Bàn sắp xếp</th>
                <th className="py-3.5 px-4 whitespace-nowrap">Trạng thái</th>
                <th className="py-3.5 px-4">Ghi chú yêu cầu</th>
                <th className="py-3.5 px-4 text-right whitespace-nowrap">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan="8" className="p-8 text-center text-slate-400">
                    Đang tải lịch đặt bàn...
                  </td>
                </tr>
              ) : filteredReservations.length === 0 ? (
                <tr>
                  <td colSpan="8" className="p-8 text-center text-slate-400">
                    Không có đơn đặt bàn nào phù hợp
                  </td>
                </tr>
              ) : (
                filteredReservations.map((res) => {
                  const { time, date } = formatDateTime(res.reservationTime);
                  return (
                    <tr key={res.id} className="hover:bg-amber-50/30 transition-colors">
                      <td className="py-3.5 px-4 whitespace-nowrap">
                        <span className="px-2 py-1 rounded-md bg-slate-100 font-mono font-bold text-slate-700 text-[11px]">
                          RES-{res.id}
                        </span>
                      </td>

                      <td className="py-3.5 px-4 whitespace-nowrap">
                        <p className="font-bold text-slate-900 text-xs">{res.customerName}</p>
                        <p className="text-[11px] text-slate-500 inline-flex items-center gap-1 mt-0.5 tabular-nums">
                          <Phone className="w-3 h-3 text-slate-400 shrink-0" aria-hidden="true" />
                          {res.customerPhone}
                        </p>
                      </td>

                      <td className="py-3.5 px-4 whitespace-nowrap tabular-nums">
                        <p className="font-bold text-slate-900 text-xs">{time}</p>
                        <p className="text-[11px] text-slate-500 mt-0.5">{date}</p>
                      </td>

                      <td className="py-3.5 px-4 whitespace-nowrap">
                        <span className="inline-flex items-center gap-1 font-semibold text-slate-700">
                          <Users className="w-3.5 h-3.5 text-slate-400 shrink-0" aria-hidden="true" />
                          {res.guestCount} người
                        </span>
                      </td>

                      <td className="py-3.5 px-4 whitespace-nowrap">
                        {res.tableNumber ? (
                          <div>
                            <p className="font-bold text-slate-900">{res.tableNumber}</p>
                            <p className="text-[11px] text-slate-500">{res.zone}</p>
                          </div>
                        ) : (
                          <select
                            onChange={(e) => {
                              if (e.target.value) {
                                handleUpdateStatus(res.id, 'CONFIRMED', Number(e.target.value));
                              }
                            }}
                            className="px-2.5 py-1.5 text-[11px] border border-amber-300 rounded-lg bg-amber-50 text-amber-900 font-semibold focus:ring-2 focus:ring-amber-500 focus:outline-hidden cursor-pointer"
                            defaultValue=""
                          >
                            <option value="" disabled>
                              -- Chọn xếp bàn --
                            </option>
                            {tables.map((t) => (
                              <option key={t.id} value={t.id}>
                                {t.tableNumber} ({t.zone}) - {t.capacity} chỗ
                              </option>
                            ))}
                          </select>
                        )}
                      </td>

                      <td className="py-3.5 px-4 whitespace-nowrap">{getStatusBadge(res.status)}</td>

                      <td className="py-3.5 px-4 text-slate-500 italic max-w-[240px]">
                        <p className="line-clamp-2" title={res.specialRequests || ''}>
                          {res.specialRequests || '--'}
                        </p>
                      </td>

                      <td className="py-3.5 px-4 text-right whitespace-nowrap">
                        <div className="inline-flex items-center justify-end gap-1.5">
                          {res.status === 'PENDING' && (
                            <button
                              type="button"
                              onClick={() => handleUpdateStatus(res.id, 'CONFIRMED', res.tableId)}
                              className="inline-flex items-center justify-center gap-1 px-3 py-1.5 bg-blue-600 hover:bg-blue-700 text-white rounded-lg font-bold text-[11px] shadow-2xs whitespace-nowrap transition-colors cursor-pointer"
                            >
                              <CheckCircle className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                              <span>Duyệt</span>
                            </button>
                          )}
                          {res.status === 'CONFIRMED' && (
                            <button
                              type="button"
                              onClick={() => handleUpdateStatus(res.id, 'COMPLETED', res.tableId)}
                              className="inline-flex items-center justify-center gap-1 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-700 text-white rounded-lg font-bold text-[11px] shadow-2xs whitespace-nowrap transition-colors cursor-pointer"
                            >
                              <UserCheck className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                              <span>Đã đến</span>
                            </button>
                          )}
                          {res.tableId && (res.status === 'CONFIRMED' || res.status === 'COMPLETED') && (
                            <Link
                              to={`/pos/order?tableId=${res.tableId}`}
                              className="inline-flex items-center justify-center gap-1 px-3 py-1.5 bg-amber-600 hover:bg-amber-700 text-white rounded-lg font-bold text-[11px] shadow-2xs whitespace-nowrap transition-colors"
                              title="Mở màn hình gọi món cho bàn này"
                            >
                              <Utensils className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                              <span>Mở POS</span>
                            </Link>
                          )}
                          {res.status !== 'CANCELLED' && res.status !== 'COMPLETED' && (
                            <button
                              type="button"
                              onClick={() => setCancelingRes(res)}
                              className="p-1.5 text-slate-400 hover:text-rose-600 hover:bg-rose-50 rounded-lg transition-colors cursor-pointer shrink-0"
                              title="Hủy đơn đặt bàn"
                              aria-label={`Hủy đơn đặt bàn của ${res.customerName}`}
                            >
                              <XCircle className="w-4 h-4" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Cancel Reservation Confirmation Modal */}
      {cancelingRes && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-xs animate-in fade-in"
        >
          <div className="bg-white rounded-2xl shadow-2xl w-full max-w-sm overflow-hidden border border-slate-200 p-5 space-y-4 text-left">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-rose-100 text-rose-600 flex items-center justify-center shrink-0">
                <XCircle className="w-5 h-5" aria-hidden="true" />
              </div>
              <div>
                <h3 className="font-bold text-sm text-slate-900">Xác nhận hủy đặt bàn?</h3>
                <p className="text-xs text-slate-500 mt-0.5">
                  Bạn có chắc muốn hủy đơn đặt bàn <strong>RES-{cancelingRes.id}</strong> của khách hàng{' '}
                  <strong>{cancelingRes.customerName}</strong>?
                </p>
              </div>
            </div>

            <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
              <button
                type="button"
                onClick={() => setCancelingRes(null)}
                className="px-3.5 py-1.5 rounded-xl border border-slate-300 text-slate-700 text-xs font-semibold hover:bg-slate-50 transition-colors cursor-pointer"
              >
                Không, giữ lại
              </button>
              <button
                type="button"
                onClick={() => {
                  handleUpdateStatus(cancelingRes.id, 'CANCELLED', cancelingRes.tableId);
                  setCancelingRes(null);
                }}
                className="px-4 py-1.5 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold shadow-xs transition-colors cursor-pointer"
              >
                Xác nhận hủy
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
