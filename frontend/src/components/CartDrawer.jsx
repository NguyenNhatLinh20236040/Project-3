import React, { useState, useEffect } from 'react';
import { useCart } from '../context/CartContext';
import { orderApi } from '../api/orderApi';
import { tableApi } from '../api/tableApi';
import { 
  X, 
  Trash2, 
  Plus, 
  Minus, 
  ShoppingBag, 
  CheckCircle2, 
  Utensils, 
  Send,
  AlertCircle
} from 'lucide-react';

export default function CartDrawer() {
  const { 
    items, 
    updateQuantity, 
    removeFromCart, 
    clearCart, 
    totalAmount, 
    totalItemsCount,
    isDrawerOpen, 
    setIsDrawerOpen 
  } = useCart();

  // shortcut: takeaway is hidden, bring the choice back once POS has a screen for orders without a table
  const orderType = 'DINE_IN';
  const [tables, setTables] = useState([]);
  const [selectedTableId, setSelectedTableId] = useState('');
  const [confirmOccupiedTable, setConfirmOccupiedTable] = useState(false);
  const [customerName, setCustomerName] = useState('');
  const [customerPhone, setCustomerPhone] = useState('');
  const [orderNote, setOrderNote] = useState('');
  const [loading, setLoading] = useState(false);
  const [successOrder, setSuccessOrder] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (isDrawerOpen) {
      tableApi.getTables()
        .then((res) => {
          const list = res || [];
          setTables(list);
          const qrParam =
            new URLSearchParams(window.location.search).get('table') ||
            sessionStorage.getItem('qrTable');
          if (qrParam) {
            const normalized = qrParam.trim().toUpperCase();
            const matched = list.find(
              (t) =>
                t.status !== 'RESERVED' &&
                (String(t.tableNumber).toUpperCase() === normalized || String(t.id) === normalized)
            );
            if (matched) {
              setSelectedTableId(String(matched.id));
            }
          }
        })
        .catch((err) => console.error('Failed to load tables', err));
    }
  }, [isDrawerOpen]);

  useEffect(() => {
    if (!isDrawerOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') handleClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isDrawerOpen]);

  if (!isDrawerOpen) return null;

  const selectedTable = tables.find((t) => String(t.id) === String(selectedTableId));
  const isSelectedOccupied = selectedTable?.status === 'OCCUPIED';

  const handleCheckout = async (e) => {
    e.preventDefault();
    if (items.length === 0) return;
    if (orderType === 'DINE_IN') {
      if (!selectedTableId) {
        setError('Vui lòng chọn số bàn bạn đang ngồi trước khi gửi đơn');
        return;
      }
      if (selectedTable?.status === 'RESERVED') {
        setError('Bàn này đã được khách đặt trước, vui lòng chọn bàn khác');
        return;
      }
      if (isSelectedOccupied && !confirmOccupiedTable) {
        setError('Bàn đang có khách. Vui lòng tích xác nhận bạn đang ngồi tại bàn này để gọi thêm món');
        return;
      }
    }
    if (!customerName.trim() || !customerPhone.trim()) {
      setError('Vui lòng nhập Họ tên và Số điện thoại nhận món');
      return;
    }
    setError('');
    setLoading(true);

    try {
      const payload = {
        tableId: orderType === 'DINE_IN' ? Number(selectedTableId) : null,
        orderType,
        note: `Khách: ${customerName.trim()} (${customerPhone.trim()})`,
        serverName: 'Đặt món trực tuyến',
        items: items.map((i) => ({
          menuItemId: i.id,
          quantity: i.quantity,
          note: orderNote.trim(),
        })),
      };

      const res = await orderApi.createCustomerOrder(payload);
      setSuccessOrder({ ...res, total: totalAmount });
      clearCart();
      setOrderNote('');
    } catch (err) {
      setError(err.message || 'Gửi đơn hàng thất bại');
    } finally {
      setLoading(false);
    }
  };

  const handleClose = () => {
    setIsDrawerOpen(false);
    setSuccessOrder(null);
    setError('');
  };

  return (
    <div className="fixed inset-0 z-50 overflow-hidden bg-slate-900/50 backdrop-blur-xs animate-in fade-in">
      <div className="absolute inset-y-0 right-0 max-w-full flex pl-10">
        <div className="w-screen max-w-md bg-white shadow-2xl flex flex-col">
          {/* Header */}
          <div className="px-6 py-4 bg-slate-900 text-white flex items-center justify-between">
            <div className="flex items-center gap-2">
              <ShoppingBag className="w-5 h-5 text-amber-400" />
              <h3 className="font-bold text-base">Giỏ Món Của Bạn</h3>
              <span className="text-xs px-2 py-0.5 rounded-full bg-amber-500/20 text-amber-400 font-semibold">
                {totalItemsCount} món
              </span>
            </div>
            <button
              onClick={handleClose}
              className="p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
            >
              <X className="w-5 h-5" />
            </button>
          </div>

          {/* Success Screen */}
          {successOrder ? (
            <div className="flex-1 p-6 flex flex-col items-center justify-center text-center space-y-4">
              <div className="w-16 h-16 rounded-full bg-emerald-100 text-emerald-600 flex items-center justify-center animate-bounce">
                <CheckCircle2 className="w-10 h-10" />
              </div>
              <h4 className="text-xl font-bold text-slate-900">Đặt Món Thành Công!</h4>
              <p className="text-xs text-slate-600 max-w-xs leading-relaxed">
                Yêu cầu gọi món của quý khách đã được ghi nhận. Nhân viên phục vụ sẽ đến bàn để xác nhận lại thực đơn, xin quý khách vui lòng đợi trong giây lát!
              </p>
              <div className="w-full max-w-xs p-3.5 bg-amber-50/70 border border-amber-200 rounded-xl text-xs text-slate-700 space-y-1.5">
                {successOrder.tableNumber && (
                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">Bàn phục vụ:</span>
                    <strong className="text-slate-900">{successOrder.tableNumber} ({successOrder.zone})</strong>
                  </div>
                )}
                <div className="flex items-center justify-between">
                  <span className="text-slate-500">Tổng giá trị tạm tính:</span>
                  <strong className="text-amber-700">{successOrder.total.toLocaleString('vi-VN')} đ</strong>
                </div>
              </div>
              <div className="flex flex-col w-full gap-2 pt-2">
                <button
                  onClick={handleClose}
                  className="w-full py-2.5 bg-amber-600 hover:bg-amber-700 text-white rounded-xl text-xs font-semibold shadow-md transition-colors cursor-pointer"
                >
                  Tiếp Tục Xem Thực Đơn
                </button>
              </div>
            </div>
          ) : (
            <>
              {/* Items List */}
              <div className="flex-1 overflow-y-auto p-6 space-y-4">
                {error && (
                  <div className="flex items-center gap-2 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs">
                    <AlertCircle className="w-4 h-4 shrink-0" />
                    <span>{error}</span>
                  </div>
                )}

                {items.length === 0 ? (
                  <div className="h-full flex flex-col items-center justify-center text-center text-slate-400 space-y-3">
                    <Utensils className="w-12 h-12 text-slate-300" />
                    <p className="text-sm font-medium">Giỏ món đang trống</p>
                    <p className="text-xs">Hãy chọn những món ăn ngon trong thực đơn nhé!</p>
                  </div>
                ) : (
                  items.map((item) => (
                    <div
                      key={item.id}
                      className="flex gap-3 p-3 bg-slate-50 rounded-xl border border-slate-200/60"
                    >
                      <img
                        src={item.imageUrl || '/images/menu/goi-cuon-tom-thit.jpg'}
                        alt={item.name}
                        loading="lazy"
                        onError={(e) => {
                          e.currentTarget.onerror = null;
                          e.currentTarget.src = '/images/menu/goi-cuon-tom-thit.jpg';
                        }}
                        className="w-16 h-16 rounded-lg object-cover shrink-0"
                      />
                      <div className="flex-1 min-w-0">
                        <h4 className="text-xs font-bold text-slate-900 truncate">{item.name}</h4>
                        <p className="text-xs font-semibold text-amber-600 mt-0.5">
                          {Number(item.price).toLocaleString('vi-VN')} đ
                        </p>
                        
                        <div className="flex items-center justify-between mt-2">
                          <div className="flex items-center gap-1.5 bg-white rounded-lg border border-slate-200 p-0.5">
                            <button
                              type="button"
                              onClick={() => updateQuantity(item.id, item.quantity - 1)}
                              aria-label="Giảm số lượng"
                              className="min-w-7 min-h-7 flex items-center justify-center text-slate-500 hover:text-slate-900 hover:bg-slate-100 rounded-md transition-colors cursor-pointer"
                            >
                              <Minus className="w-3.5 h-3.5" />
                            </button>
                            <span className="text-xs font-bold text-slate-800 w-5 text-center tabular-nums">
                              {item.quantity}
                            </span>
                            <button
                              type="button"
                              onClick={() => updateQuantity(item.id, item.quantity + 1)}
                              aria-label="Tăng số lượng"
                              className="min-w-7 min-h-7 flex items-center justify-center text-slate-500 hover:text-slate-900 hover:bg-slate-100 rounded-md transition-colors cursor-pointer"
                            >
                              <Plus className="w-3.5 h-3.5" />
                            </button>
                          </div>

                          <button
                            type="button"
                            onClick={() => removeFromCart(item.id)}
                            className="min-w-7 min-h-7 flex items-center justify-center text-slate-400 hover:text-rose-600 rounded-md transition-colors cursor-pointer"
                            title="Xóa món"
                            aria-label={`Xóa món ${item.name}`}
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        </div>
                      </div>
                    </div>
                  ))
                )}
              </div>

              {/* Order form & Checkout button */}
              {items.length > 0 && (
                <div className="p-6 bg-slate-50 border-t border-slate-200 space-y-4">
                  {/* Form fields */}
                  <div className="space-y-2">
                    {orderType === 'DINE_IN' && (
                      <div>
                        <label className="block text-[11px] font-semibold text-slate-600 mb-0.5">
                          Chọn số bàn của bạn: <span className="text-rose-500">*</span>
                        </label>
                        <select
                          value={selectedTableId}
                          onChange={(e) => {
                            setSelectedTableId(e.target.value);
                            setConfirmOccupiedTable(false);
                            setError('');
                          }}
                          className="w-full px-3 py-1.5 text-xs bg-white border border-slate-300 rounded-lg focus:ring-2 focus:ring-amber-500 focus:outline-hidden"
                        >
                          <option value="">-- Vui lòng chọn số bàn đang ngồi --</option>
                          {tables.map((t) => (
                            <option key={t.id} value={t.id} disabled={t.status === 'RESERVED'}>
                              {t.tableNumber} ({t.zone} - {t.capacity} chỗ){' '}
                              {t.status === 'AVAILABLE'
                                ? '• Bàn trống'
                                : t.status === 'RESERVED'
                                ? '• (Đã đặt trước)'
                                : '• Đang phục vụ (Gọi thêm món)'}
                            </option>
                          ))}
                        </select>

                        {isSelectedOccupied && (
                          <label className="mt-2 flex items-start gap-2 p-2.5 rounded-lg bg-amber-50 border border-amber-300 text-[11px] text-amber-900 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={confirmOccupiedTable}
                              onChange={(e) => {
                                setConfirmOccupiedTable(e.target.checked);
                                setError('');
                              }}
                              className="mt-0.5 rounded border-amber-400 text-amber-600 focus:ring-amber-500"
                            />
                            <span>
                              Bàn <strong>{selectedTable.tableNumber}</strong> hiện đang có khách dùng bữa. Tôi xác nhận đang ngồi tại bàn này và muốn gọi thêm món.
                            </span>
                          </label>
                        )}
                      </div>
                    )}

                    <div className="grid grid-cols-2 gap-2">
                      <div>
                        <input
                          type="text"
                          required
                          maxLength={100}
                          placeholder="Họ tên của bạn *"
                          value={customerName}
                          onChange={(e) => setCustomerName(e.target.value)}
                          className="w-full px-3 py-1.5 text-xs bg-white border border-slate-300 rounded-lg focus:ring-2 focus:ring-amber-500 focus:outline-hidden"
                        />
                      </div>
                      <div>
                        <input
                          type="tel"
                          required
                          maxLength={20}
                          placeholder="Số điện thoại *"
                          value={customerPhone}
                          onChange={(e) => setCustomerPhone(e.target.value)}
                          className="w-full px-3 py-1.5 text-xs bg-white border border-slate-300 rounded-lg focus:ring-2 focus:ring-amber-500 focus:outline-hidden"
                        />
                      </div>
                    </div>

                    <input
                      type="text"
                      maxLength={255}
                      placeholder="Ghi chú món (VD: ít đường, không cay...)"
                      value={orderNote}
                      onChange={(e) => setOrderNote(e.target.value)}
                      className="w-full px-3 py-1.5 text-xs bg-white border border-slate-300 rounded-lg focus:ring-2 focus:ring-amber-500 focus:outline-hidden"
                    />
                  </div>

                  {/* Total & Submit */}
                  <div className="pt-2 border-t border-slate-200">
                    <div className="flex items-center justify-between text-xs text-slate-600 mb-1">
                      <span>Tạm tính:</span>
                      <span className="font-semibold">{totalAmount.toLocaleString('vi-VN')} đ</span>
                    </div>
                    <div className="flex items-center justify-between text-sm font-bold text-slate-900 mb-3">
                      <span>Tổng thanh toán:</span>
                      <span className="text-amber-600 text-base">{totalAmount.toLocaleString('vi-VN')} đ</span>
                    </div>

                    <button
                      onClick={handleCheckout}
                      disabled={loading || items.length === 0}
                      className="w-full py-2.5 bg-amber-600 hover:bg-amber-700 text-white rounded-xl text-xs font-bold shadow-md shadow-amber-600/20 flex items-center justify-center gap-2 transition-all disabled:opacity-50"
                    >
                      <Send className="w-3.5 h-3.5" />
                      {loading ? 'Đang gửi đơn...' : 'Xác Nhận Gọi Món'}
                    </button>
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
