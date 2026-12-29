import React, { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { tableApi } from '../../api/tableApi';
import { orderApi } from '../../api/orderApi';
import MoveTableModal from '../../components/MoveTableModal';
import { useToast } from '../../context/ToastContext';
import {
  Grid,
  Users,
  Plus,
  RefreshCw,
  DollarSign,
  ArrowRightLeft,
  FileText,
  Utensils,
  MapPin,
} from 'lucide-react';

export default function TableMapPage() {
  const [tables, setTables] = useState([]);
  const [selectedZone, setSelectedZone] = useState('ALL');
  const [selectedStatusFilter, setSelectedStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [pickedTable, setSelectedTable] = useState(null);
  const selectedTable = tables.find((t) => t.id === pickedTable?.id) || pickedTable; // follows the 10 second refresh
  const shownTableId = useRef(null);
  const [activeOrder, setActiveOrder] = useState(null);
  const [loadingOrder, setLoadingOrder] = useState(false);
  const [movingOrder, setMovingOrder] = useState(null); // the bill in the move dialog, unaffected by refreshes behind it

  const navigate = useNavigate();
  const { showToast } = useToast();
  const detailPanelRef = useRef(null);

  useEffect(() => {
    loadTables();
    const interval = setInterval(() => {
      // Pause polling when browser tab is inactive to save battery and network
      if (!document.hidden) {
        refreshAll();
      }
    }, 10000);
    return () => clearInterval(interval);
  }, []);

  const loadTables = async () => {
    try {
      const data = await tableApi.getTables();
      setTables(data || []);
      return data;
    } catch (err) {
      console.error('Failed to load tables', err);
    } finally {
      setLoading(false);
    }
  };

  const zones = ['ALL', ...new Set(tables.map((t) => t.zone))];
  const filteredTables = tables.filter((t) => {
    const matchZone = selectedZone === 'ALL' || t.zone === selectedZone;
    const matchStatus = selectedStatusFilter === 'ALL' || t.status === selectedStatusFilter;
    return matchZone && matchStatus;
  });

  const availableCount = tables.filter((t) => t.status === 'AVAILABLE').length;
  const occupiedCount = tables.filter((t) => t.status === 'OCCUPIED').length;
  const reservedCount = tables.filter((t) => t.status === 'RESERVED').length;

  const toggleStatusFilter = (status) => {
    setSelectedStatusFilter((prev) => (prev === status ? 'ALL' : status));
  };

  const loadShownOrder = async () => {
    const tableId = shownTableId.current;
    let order = null;
    try {
      order = await orderApi.getActiveOrderByTable(tableId);
    } catch (err) {
      if (err.status !== 404) return; // 404: no unpaid bill on this table
    }
    if (tableId === shownTableId.current) setActiveOrder(order); // a slow reply for a table picked earlier is dropped
  };

  const refreshAll = async () => {
    const fresh = await loadTables();
    const shown = fresh?.find((t) => t.id === shownTableId.current);
    if (shown?.status === 'OCCUPIED') loadShownOrder();
    else if (shown) setActiveOrder(null);
  };

  const handleTableClick = async (table) => {
    shownTableId.current = table.id;
    setSelectedTable(table);
    setActiveOrder(null);

    // On mobile / tablet screens (< 1024px), smoothly scroll to the detail panel
    if (window.innerWidth < 1024 && detailPanelRef.current) {
      detailPanelRef.current.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }

    if (table.status === 'OCCUPIED') {
      setLoadingOrder(true);
      await loadShownOrder();
      if (shownTableId.current === table.id) setLoadingOrder(false);
    } else {
      setLoadingOrder(false);
    }
  };

  const handleOpenNewOrder = (table) => {
    navigate(`/pos/order?tableId=${table.id}`);
  };

  const handleGoToCheckout = (table, orderId) => {
    navigate(`/pos/order?tableId=${table.id}&orderId=${orderId}`);
  };

  const handleMove = async (target) => {
    let moved;
    let fresh;
    try {
      moved = await orderApi.moveOrder(movingOrder.id, movingOrder.tableId, target.id);
    } finally {
      fresh = await loadTables();
    }
    const old = fresh?.find((t) => t.id === movingOrder.tableId);
    const leftBehind = old?.status === 'OCCUPIED' ? ` ${old.tableNumber} còn món đã trả tiền chưa ra, hãy nhắc bếp bàn mới.` : '';
    showToast(
      `Đã chuyển ${movingOrder.tableNumber} sang ${target.tableNumber}. Mời khách quét lại mã QR ở bàn mới.${leftBehind}`,
      'success',
      leftBehind ? 12000 : 6000
    );
    shownTableId.current = target.id;
    setSelectedTable({ ...target, status: 'OCCUPIED' });
    setActiveOrder(moved);
  };

  const closeMove = () => {
    setMovingOrder(null);
    refreshAll(); // after a refusal the bill on this table may be gone
  };

  const handleUpdateStatus = async (tableId, newStatus) => {
    try {
      await tableApi.updateStatus(tableId, newStatus);
      loadTables();
      if (selectedTable && selectedTable.id === tableId) {
        setSelectedTable({ ...selectedTable, status: newStatus });
      }
      showToast(`Đã chuyển trạng thái ${selectedTable?.tableNumber || 'bàn'} thành công!`, 'success');
    } catch (err) {
      showToast('Cập nhật trạng thái thất bại: ' + err.message, 'error');
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6 text-left">
      {/* Header & Stats bar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-200 pb-5">
        <div>
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-amber-100 text-amber-700 flex items-center justify-center shrink-0">
              <Grid className="w-5 h-5" aria-hidden="true" />
            </div>
            <h1 className="text-2xl font-bold text-slate-900">Sơ Đồ Bàn Trực Quan</h1>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            Quản lý sơ đồ bàn, tình trạng phục vụ và mở đơn gọi món tại bàn
          </p>
        </div>

        {/* Interactive Legend / Quick Status Filters */}
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => toggleStatusFilter('AVAILABLE')}
            title="Bấm để lọc bàn trống"
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold transition-all cursor-pointer whitespace-nowrap ${
              selectedStatusFilter === 'AVAILABLE'
                ? 'bg-emerald-600 border-emerald-600 text-white shadow-xs'
                : 'bg-emerald-50 border-emerald-200 text-emerald-800 hover:bg-emerald-100/70'
            }`}
          >
            <span
              className={`w-2 h-2 rounded-full ${
                selectedStatusFilter === 'AVAILABLE' ? 'bg-white' : 'bg-emerald-500'
              }`}
            />
            Trống: <strong>{availableCount}</strong>
          </button>

          <button
            type="button"
            onClick={() => toggleStatusFilter('OCCUPIED')}
            title="Bấm để lọc bàn đang có khách"
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold transition-all cursor-pointer whitespace-nowrap ${
              selectedStatusFilter === 'OCCUPIED'
                ? 'bg-rose-600 border-rose-600 text-white shadow-xs'
                : 'bg-rose-50 border-rose-200 text-rose-800 hover:bg-rose-100/70'
            }`}
          >
            <span
              className={`w-2 h-2 rounded-full ${
                selectedStatusFilter === 'OCCUPIED' ? 'bg-white' : 'bg-rose-500'
              }`}
            />
            Có khách: <strong>{occupiedCount}</strong>
          </button>

          <button
            type="button"
            onClick={() => toggleStatusFilter('RESERVED')}
            title="Bấm để lọc bàn đã đặt trước"
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold transition-all cursor-pointer whitespace-nowrap ${
              selectedStatusFilter === 'RESERVED'
                ? 'bg-amber-600 border-amber-600 text-white shadow-xs'
                : 'bg-amber-50 border-amber-200 text-amber-800 hover:bg-amber-100/70'
            }`}
          >
            <span
              className={`w-2 h-2 rounded-full ${
                selectedStatusFilter === 'RESERVED' ? 'bg-white' : 'bg-amber-500'
              }`}
            />
            Đã đặt: <strong>{reservedCount}</strong>
          </button>

          <button
            type="button"
            onClick={loadTables}
            className="p-2 rounded-xl bg-white border border-slate-300 hover:bg-slate-50 text-slate-600 transition-colors cursor-pointer"
            title="Làm mới sơ đồ"
            aria-label="Làm mới sơ đồ"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin text-amber-600' : ''}`} />
          </button>
        </div>
      </div>

      {/* Zone filter tabs */}
      <div className="flex items-center justify-between gap-2 flex-wrap">
        <div className="flex items-center gap-2 overflow-x-auto pb-1">
          {zones.map((zone) => {
            const active = selectedZone === zone;
            return (
              <button
                key={zone}
                type="button"
                onClick={() => setSelectedZone(zone)}
                className={`min-h-10 px-4 py-2 rounded-xl text-xs font-bold whitespace-nowrap transition-all cursor-pointer ${
                  active
                    ? 'bg-slate-900 text-white shadow-sm'
                    : 'bg-white text-slate-600 border border-slate-200 hover:bg-slate-50 hover:text-slate-900'
                }`}
              >
                {zone === 'ALL' ? 'Tất Cả Khu Vực' : zone}
              </button>
            );
          })}
        </div>

        {selectedStatusFilter !== 'ALL' && (
          <button
            type="button"
            onClick={() => setSelectedStatusFilter('ALL')}
            className="text-xs font-semibold text-amber-700 hover:text-amber-800 underline cursor-pointer"
          >
            Bỏ lọc trạng thái ({filteredTables.length} bàn)
          </button>
        )}
      </div>

      {/* Main layout: Table Grid & Detail Sidepanel */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Table Grid (2 cols) */}
        <div className="lg:col-span-2">
          {loading ? (
            <div className="py-20 text-center text-slate-400">Đang tải sơ đồ bàn...</div>
          ) : filteredTables.length === 0 ? (
            <div className="py-16 bg-white rounded-3xl border border-slate-200 text-center text-slate-400 text-xs">
              Không có bàn nào khớp với bộ lọc hiện tại
            </div>
          ) : (
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-4">
              {filteredTables.map((table) => {
                const isSelected = selectedTable?.id === table.id;
                let statusBg = 'bg-emerald-50/90 border-emerald-300 text-emerald-950 hover:border-emerald-500';
                let badge = (
                  <span className="inline-flex items-center gap-1 text-[10px] font-bold text-emerald-800 bg-emerald-100 border border-emerald-200 px-2 py-0.5 rounded-full whitespace-nowrap shrink-0">
                    <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
                    Trống
                  </span>
                );

                if (table.status === 'OCCUPIED') {
                  statusBg = 'bg-rose-50/90 border-rose-300 text-rose-950 hover:border-rose-500';
                  badge = (
                    <span className="inline-flex items-center gap-1 text-[10px] font-bold text-rose-800 bg-rose-100 border border-rose-200 px-2 py-0.5 rounded-full whitespace-nowrap shrink-0">
                      <span className="w-1.5 h-1.5 rounded-full bg-rose-500 animate-pulse" />
                      Có Khách
                    </span>
                  );
                } else if (table.status === 'RESERVED') {
                  statusBg = 'bg-amber-50/90 border-amber-300 text-amber-950 hover:border-amber-500';
                  badge = (
                    <span className="inline-flex items-center gap-1 text-[10px] font-bold text-amber-800 bg-amber-100 border border-amber-200 px-2 py-0.5 rounded-full whitespace-nowrap shrink-0">
                      <span className="w-1.5 h-1.5 rounded-full bg-amber-500" />
                      Đã Đặt
                    </span>
                  );
                }

                return (
                  <button
                    key={table.id}
                    type="button"
                    onClick={() => handleTableClick(table)}
                    className={`p-4 rounded-2xl border-2 transition-all flex flex-col justify-between text-left h-36 cursor-pointer ${statusBg} ${
                      isSelected ? 'ring-3 ring-slate-900 shadow-lg scale-[1.02]' : 'shadow-2xs'
                    }`}
                  >
                    <div>
                      <div className="flex items-center justify-between gap-1.5">
                        <span className="font-extrabold text-base whitespace-nowrap">{table.tableNumber}</span>
                        {badge}
                      </div>
                      <p className="text-[11px] text-slate-600 mt-1.5 inline-flex items-center gap-1 font-medium">
                        <Users className="w-3.5 h-3.5 text-slate-400 shrink-0" aria-hidden="true" />
                        <span>{table.capacity} chỗ ngồi</span>
                      </p>
                    </div>

                    <div className="pt-2 border-t border-slate-200/70 flex items-center gap-1 text-[11px] text-slate-600 font-medium">
                      <MapPin className="w-3 h-3 text-slate-400 shrink-0" aria-hidden="true" />
                      <span className="truncate" title={table.zone}>
                        {table.zone}
                      </span>
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Selected Table Detail Panel */}
        <div ref={detailPanelRef} className="bg-white rounded-3xl border border-slate-200 p-6 shadow-sm space-y-5 h-fit">
          <h3 className="font-bold text-sm text-slate-900 uppercase tracking-wider flex items-center gap-2 border-b border-slate-100 pb-3">
            <FileText className="w-4 h-4 text-amber-600" aria-hidden="true" />
            Chi Tiết Bàn Ăn
          </h3>

          {selectedTable ? (
            <div className="space-y-4 text-xs">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <h4 className="text-xl font-extrabold text-slate-900">{selectedTable.tableNumber}</h4>
                  <p className="text-slate-500 mt-0.5">
                    {selectedTable.zone} • {selectedTable.capacity} người
                  </p>
                </div>
                <div>
                  {selectedTable.status === 'AVAILABLE' && (
                    <span className="inline-flex items-center px-2.5 py-1 rounded-full bg-emerald-100 text-emerald-800 font-bold whitespace-nowrap">
                      Trống
                    </span>
                  )}
                  {selectedTable.status === 'OCCUPIED' && (
                    <span className="inline-flex items-center px-2.5 py-1 rounded-full bg-rose-100 text-rose-800 font-bold whitespace-nowrap">
                      Có khách
                    </span>
                  )}
                  {selectedTable.status === 'RESERVED' && (
                    <span className="inline-flex items-center px-2.5 py-1 rounded-full bg-amber-100 text-amber-800 font-bold whitespace-nowrap">
                      Đã đặt trước
                    </span>
                  )}
                </div>
              </div>

              {/* Status switcher */}
              <div className="p-3 bg-slate-50 rounded-xl space-y-2 border border-slate-100">
                <span className="text-[11px] font-semibold text-slate-600 block">Đổi trạng thái nhanh:</span>
                <div className="grid grid-cols-3 gap-1.5">
                  <button
                    type="button"
                    onClick={() => handleUpdateStatus(selectedTable.id, 'AVAILABLE')}
                    className={`py-1.5 px-2 rounded-lg border text-[11px] font-bold transition-colors cursor-pointer whitespace-nowrap ${
                      selectedTable.status === 'AVAILABLE'
                        ? 'bg-emerald-600 border-emerald-600 text-white shadow-2xs'
                        : 'bg-white border-emerald-300 text-emerald-800 hover:bg-emerald-50'
                    }`}
                  >
                    Bàn Trống
                  </button>
                  <button
                    type="button"
                    onClick={() => handleUpdateStatus(selectedTable.id, 'OCCUPIED')}
                    className={`py-1.5 px-2 rounded-lg border text-[11px] font-bold transition-colors cursor-pointer whitespace-nowrap ${
                      selectedTable.status === 'OCCUPIED'
                        ? 'bg-rose-600 border-rose-600 text-white shadow-2xs'
                        : 'bg-white border-rose-300 text-rose-800 hover:bg-rose-50'
                    }`}
                  >
                    Có Khách
                  </button>
                  <button
                    type="button"
                    onClick={() => handleUpdateStatus(selectedTable.id, 'RESERVED')}
                    className={`py-1.5 px-2 rounded-lg border text-[11px] font-bold transition-colors cursor-pointer whitespace-nowrap ${
                      selectedTable.status === 'RESERVED'
                        ? 'bg-amber-600 border-amber-600 text-white shadow-2xs'
                        : 'bg-white border-amber-300 text-amber-800 hover:bg-amber-50'
                    }`}
                  >
                    Đã Đặt
                  </button>
                </div>
              </div>

              {/* Active Order info if occupied */}
              {selectedTable.status === 'OCCUPIED' && (
                <div className="space-y-3 pt-2 border-t border-slate-100">
                  <h5 className="font-bold text-slate-800 flex items-center justify-between">
                    <span>Đơn Hàng Hiện Tại</span>
                    {activeOrder && (
                      <span className="font-mono text-amber-700 font-semibold">{activeOrder.orderNumber}</span>
                    )}
                  </h5>

                  {loadingOrder ? (
                    <p className="text-slate-400">Đang tải đơn hàng...</p>
                  ) : activeOrder ? (
                    <div className="space-y-2">
                      <div className="max-h-40 overflow-y-auto divide-y divide-slate-100 border border-slate-100 rounded-xl">
                        {activeOrder.items?.map((item) => (
                          <div key={item.id} className="p-2.5 flex items-center justify-between text-[11px]">
                            <span>
                              {item.menuItemName} <strong className="text-amber-700">x{item.quantity}</strong>
                            </span>
                            <span className="font-semibold tabular-nums">
                              {Number(item.subtotal).toLocaleString('vi-VN')} đ
                            </span>
                          </div>
                        ))}
                      </div>

                      <div className="flex items-center justify-between text-xs font-bold pt-1">
                        <span>Tổng tiền:</span>
                        <span className="text-amber-600 text-sm tabular-nums">
                          {Number(activeOrder.finalAmount).toLocaleString('vi-VN')} đ
                        </span>
                      </div>

                      <div className="grid grid-cols-2 gap-2 pt-2">
                        <button
                          type="button"
                          onClick={() => handleOpenNewOrder(selectedTable)}
                          className="py-2 px-3 bg-amber-50 border border-amber-300 hover:bg-amber-100 text-amber-900 font-bold rounded-xl text-xs transition-colors flex items-center justify-center gap-1 cursor-pointer whitespace-nowrap"
                        >
                          <Plus className="w-3.5 h-3.5" /> Thêm Món
                        </button>
                        <button
                          type="button"
                          onClick={() => handleGoToCheckout(selectedTable, activeOrder.id)}
                          className="py-2 px-3 bg-emerald-600 hover:bg-emerald-700 text-white font-bold rounded-xl text-xs shadow-md shadow-emerald-600/20 transition-colors flex items-center justify-center gap-1 cursor-pointer whitespace-nowrap"
                        >
                          <DollarSign className="w-3.5 h-3.5" /> Thanh Toán
                        </button>
                        <button
                          type="button"
                          onClick={() => setMovingOrder(activeOrder)}
                          className="col-span-2 min-h-11 px-3 bg-white border border-slate-300 hover:bg-slate-50 text-slate-800 font-bold rounded-xl text-xs transition-colors flex items-center justify-center gap-1 cursor-pointer whitespace-nowrap"
                        >
                          <ArrowRightLeft className="w-3.5 h-3.5" aria-hidden="true" /> Đổi Bàn
                        </button>
                      </div>
                    </div>
                  ) : (
                    <div className="text-center py-3 text-slate-400">
                      <p>Chưa có món ăn trong đơn</p>
                      <button
                        type="button"
                        onClick={() => handleOpenNewOrder(selectedTable)}
                        className="mt-2 py-2 px-3.5 bg-amber-600 hover:bg-amber-700 text-white rounded-xl font-bold text-xs cursor-pointer"
                      >
                        Tạo Đơn Gọi Món
                      </button>
                    </div>
                  )}
                </div>
              )}

              {/* Action if available or reserved */}
              {(selectedTable.status === 'AVAILABLE' || selectedTable.status === 'RESERVED') && (
                <div className="pt-2">
                  <button
                    type="button"
                    onClick={() => handleOpenNewOrder(selectedTable)}
                    className="w-full py-2.5 bg-amber-600 hover:bg-amber-700 text-white font-bold rounded-xl text-xs shadow-md shadow-amber-600/20 flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
                  >
                    <Utensils className="w-4 h-4" />
                    {selectedTable.status === 'RESERVED'
                      ? 'Khách Đến Nhận Bàn & Gọi Món (POS)'
                      : 'Mở Bàn & Gọi Món (POS)'}
                  </button>
                </div>
              )}
            </div>
          ) : (
            <div className="py-12 text-center text-slate-400 space-y-2">
              <Grid className="w-10 h-10 mx-auto text-slate-300" />
              <p className="text-xs">Chọn một bàn trên sơ đồ để xem thông tin chi tiết hoặc mở đơn</p>
            </div>
          )}
        </div>
      </div>

      {movingOrder && (
        <MoveTableModal order={movingOrder} onMove={handleMove} onClose={closeMove} />
      )}
    </div>
  );
}
