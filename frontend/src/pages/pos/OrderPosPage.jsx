import React, { useState, useEffect, useRef } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import { menuApi } from '../../api/menuApi';
import { tableApi } from '../../api/tableApi';
import { orderApi } from '../../api/orderApi';
import VietQrModal from '../../components/VietQrModal';
import CancelItemModal from '../../components/CancelItemModal';
import BrandLogo from '../../components/common/BrandLogo';
import { useToast } from '../../context/ToastContext';
import { ITEM_STATUS } from '../../utils/itemStatus';
import { 
  Search, 
  Plus, 
  Minus, 
  Trash2, 
  CreditCard, 
  Banknote, 
  QrCode, 
  CheckCircle, 
  Printer, 
  Clock, 
  Utensils, 
  Percent, 
  Send,
  AlertCircle
} from 'lucide-react';

const REFRESH_MS = 5000;

const isUnserved = (item) => item.status !== 'SERVED';

export default function OrderPosPage() {
  const [searchParams] = useSearchParams();
  const initialTableId = searchParams.get('tableId');
  const initialOrderId = searchParams.get('orderId');

  const navigate = useNavigate();
  const { showToast } = useToast();

  const [categories, setCategories] = useState([]);
  const [menuItems, setMenuItems] = useState([]);
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [keyword, setKeyword] = useState('');
  
  const [tables, setTables] = useState([]);
  const [currentTableId, setCurrentTableId] = useState(initialTableId || '');
  const [pendingTableId, setPendingTableId] = useState(null);
  const shownTableId = useRef(null);
  const lastBillLoad = useRef(0); // a reply that is not the newest one is out of date
  const [currentOrder, setCurrentOrder] = useState(null);
  const [cartItems, setCartItems] = useState([]); // new dishes only; sent dishes live in currentOrder.items
  const [goneBillId, setGoneBillId] = useState(null); // a bill that was on screen and is no longer open on this table
  const [cancelingItem, setCancelingItem] = useState(null);
  const [discountPercent, setDiscountPercent] = useState(0);

  const [isQrModalOpen, setIsQrModalOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [changingItem, setChangingItem] = useState(false); // from a dish change until the new bill is on screen
  const [tableKept, setTableKept] = useState(null); // after payment: is the table still taken? null until known
  const [paymentSuccess, setPaymentSuccess] = useState(false);
  const [paidOrderInfo, setPaidOrderInfo] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    loadCategoriesAndMenu();
    loadTables();
  }, []);

  useEffect(() => {
    shownTableId.current = currentTableId;
    if (currentTableId) {
      loadActiveOrder(currentTableId);
    }
  }, [currentTableId]);

  // Show dishes the kitchen has finished or sold out. Paused while an action is open: the amount on the QR must not move.
  const billId = currentOrder?.id;
  const refreshPaused = loading || changingItem || isQrModalOpen || paymentSuccess || Boolean(cancelingItem);
  useEffect(() => {
    if (!currentTableId || refreshPaused) return;
    const timer = setInterval(() => {
      if (document.hidden) return;
      loadActiveOrder(currentTableId, billId, true);
      loadCategoriesAndMenu();
    }, REFRESH_MS);
    return () => clearInterval(timer);
  }, [currentTableId, billId, refreshPaused]);

  const loadCategoriesAndMenu = async () => {
    try {
      const [cats, items] = await Promise.all([
        menuApi.getCategories(),
        menuApi.getMenuItems(),
      ]);
      setCategories(cats || []);
      setSelectedCategory((id) => (cats?.some((c) => c.id === id) ? id : null)); // it may have been deleted
      setMenuItems(items || []);
    } catch (err) {
      console.error('Failed to load menu', err);
    }
  };

  const loadTables = async () => {
    try {
      const res = await tableApi.getTables();
      setTables(res || []);
      if (!currentTableId && res && res.length > 0) {
        setCurrentTableId(res[0].id);
      }
    } catch (err) {
      console.error('Failed to load tables', err);
    }
  };

  // billId: the bill on screen, whose discount is kept only if the server returns that same bill
  const loadActiveOrder = async (tableId, billId, silent = false) => {
    const request = ++lastBillLoad.current;
    let order = null;
    try {
      order = await orderApi.getActiveOrderByTable(tableId, silent ? { timeout: 4000 } : undefined);
    } catch (err) {
      if (err.status !== 404) { // 404: no unpaid bill on this table
        if (!silent) setError('Không tải được hóa đơn của bàn: ' + err.message);
        return;
      }
    }
    // The cashier has moved to another table, or something newer happened meanwhile
    if (shownTableId.current !== tableId || request !== lastBillLoad.current) return;
    setCurrentOrder(order);
    if (order?.id !== billId) setDiscountPercent(0);
    if (billId && order?.id !== billId) setGoneBillId(billId);
    else setGoneBillId((gone) => (order?.id === gone ? null : gone)); // it came back
  };

  const switchTable = (tableId) => {
    setCurrentTableId(tableId);
    setCurrentOrder(null);
    setGoneBillId(null);
    setCartItems([]);
    setDiscountPercent(0);
    setError('');
  };

  const handleAddItem = (dish) => {
    setCartItems((prev) =>
      prev.some((i) => i.menuItemId === dish.id)
        ? prev.map((i) => (i.menuItemId === dish.id ? { ...i, quantity: i.quantity + 1 } : i))
        : [...prev, { menuItemId: dish.id, name: dish.name, price: Number(dish.price), quantity: 1, note: '' }]
    );
  };

  const handleUpdateQuantity = (menuItemId, delta) => {
    setCartItems((prev) =>
      prev
        .map((i) => (i.menuItemId === menuItemId ? { ...i, quantity: i.quantity + delta } : i))
        .filter((i) => i.quantity > 0)
    );
  };

  const handleChangeNote = (menuItemId, note) => {
    setCartItems((prev) => prev.map((i) => (i.menuItemId === menuItemId ? { ...i, note } : i)));
  };

  const handleRemoveItem = (menuItemId) => {
    setCartItems((prev) => prev.filter((i) => i.menuItemId !== menuItemId));
  };

  const sentItems = currentOrder?.items || [];
  const unservedItems = sentItems.filter(isUnserved);
  const newItemCount = cartItems.reduce((sum, i) => sum + i.quantity, 0);
  const canPay = currentOrder && newItemCount === 0 && !loading && !changingItem;
  const subtotal =
    Number(currentOrder?.totalAmount || 0) + cartItems.reduce((sum, i) => sum + i.price * i.quantity, 0);
  const discountAmount = (subtotal * discountPercent) / 100;
  const finalAmount = subtotal - discountAmount;

  // Send / Save order to Kitchen
  const handleSaveOrder = async () => {
    if (cartItems.length === 0) return;
    lastBillLoad.current++;
    setLoading(true);
    setError('');

    try {
      // The server adds these dishes to the table's open bill, or opens a new one
      const savedOrder = await orderApi.createOrder({
        tableId: Number(currentTableId),
        openOrderId: currentOrder?.id,
        orderType: 'DINE_IN',
        items: cartItems.map(({ menuItemId, quantity, note }) => ({ menuItemId, quantity, note })),
      });
      setCurrentOrder(savedOrder);
      if (currentOrder && currentOrder.id !== savedOrder.id) setDiscountPercent(0);
      setCartItems([]);
      loadTables();
      showToast('Đã lưu đơn và gửi món mới xuống bếp!', 'success');
    } catch (err) {
      setError(err.message || 'Lỗi khi lưu đơn');
      showToast(err.message || 'Lỗi khi lưu đơn', 'error');
      await loadActiveOrder(currentTableId, currentOrder?.id); // the order may have been saved even if the reply was lost
    } finally {
      setLoading(false);
    }
  };

  const handleNextStatus = async (item) => {
    setChangingItem(true);
    try {
      await orderApi.updateItemStatus(item.id, ITEM_STATUS[item.status].next, item.status);
    } catch (err) {
      showToast(err.message, 'error');
    }
    await loadActiveOrder(currentTableId, currentOrder?.id);
    setChangingItem(false);
  };

  const handleCancelItem = async (quantity, reason) => {
    setChangingItem(true);
    let billClosed = false;
    try {
      const order = await orderApi.cancelItem(cancelingItem.id, { quantity, reason });
      billClosed = order.status === 'CANCELLED';
      showToast(
        billClosed ? 'Đã hủy món cuối cùng, đơn được đóng' : 'Đã hủy món',
        'success'
      );
    } catch (err) {
      showToast(err.message, 'error');
    }
    setCancelingItem(null);
    loadTables();
    await loadActiveOrder(currentTableId, currentOrder?.id);
    if (billClosed) setGoneBillId(null); // closed on purpose here, nothing to warn about
    setChangingItem(false);
  };

  // Checkout handling
  const handleProcessCheckout = async (paymentMethod) => {
    if (!currentOrder) {
      showToast('Vui lòng bấm [Gửi Bếp & Lưu] trước khi thanh toán!', 'error');
      return;
    }
    lastBillLoad.current++;
    setLoading(true);
    setError('');

    try {
      const checkoutPayload = {
        paymentMethod,
        discountPercent: Number(discountPercent),
        expectedTotal: currentOrder.totalAmount,
      };

      const paidOrder = await orderApi.checkout(currentOrder.id, checkoutPayload);
      setPaidOrderInfo(paidOrder);
      setPaymentSuccess(true);
      setCurrentOrder(null);
      setDiscountPercent(0);
      setTableKept(null);
      tableApi.getTableById(paidOrder.tableId).then((t) => setTableKept(t.status === 'OCCUPIED')).catch(() => {});
      showToast('Thanh toán đơn hàng thành công!', 'success');
    } catch (err) {
      setError(err.message || 'Thanh toán thất bại');
      showToast(err.message || 'Thanh toán thất bại', 'error');
      await loadActiveOrder(currentTableId, currentOrder?.id);
    } finally {
      setLoading(false);
    }
  };

  const filteredMenuItems = menuItems.filter((item) => {
    const matchCat = !selectedCategory || item.categoryId === selectedCategory;
    const matchKey = !keyword || item.name.toLowerCase().includes(keyword.toLowerCase());
    return matchCat && matchKey;
  });

  const selectedTableObj = tables.find((t) => String(t.id) === String(currentTableId));

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 text-left">
      {/* Title & Navigation */}
      <div className="no-print flex items-center justify-between pb-4 border-b border-slate-200 mb-6">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <Utensils className="w-6 h-6 text-blue-600" />
            Hệ Thống Bán Hàng & Thu Ngân (POS)
          </h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Gọi món nhanh tại bàn, quản lý thực đơn phục vụ và thanh toán hóa đơn
          </p>
        </div>

        <button
          onClick={() => navigate('/pos/tables')}
          className="px-4 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-800 text-xs font-bold transition-colors"
        >
          ← Xem Sơ Đồ Bàn
        </button>
      </div>

      {error && (
        <div className="no-print mb-4 flex items-center gap-2 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Payment Success Invoice View */}
      {paymentSuccess && paidOrderInfo ? (
        <div className="receipt-printable bg-white rounded-3xl p-8 border border-slate-200 shadow-xl max-w-lg mx-auto text-center space-y-6 animate-in zoom-in-95">
          <div className="flex flex-col items-center gap-2 pb-3 border-b border-dashed border-slate-200">
            <BrandLogo asLink={false} size="md" showText={true} subtitle="Phiếu Thanh Toán (POS)" className="justify-center" />
          </div>
          <div className="no-print w-14 h-14 rounded-full bg-emerald-100 text-emerald-600 flex items-center justify-center mx-auto">
            <CheckCircle className="w-8 h-8" />
          </div>
          <div>
            <h2 className="font-display text-2xl font-bold text-slate-900">Thanh Toán Hoàn Tất!</h2>
            {tableKept ? (
              <p className="no-print mt-2 px-3 py-2 rounded-xl bg-amber-100 text-amber-900 text-xs font-semibold">
                Bàn vẫn giữ Có khách vì còn món chưa ra. Khi khách đi, bấm Bàn Trống ở Sơ đồ bàn.
              </p>
            ) : (
              <p className="no-print min-h-4 text-xs text-slate-500 mt-1">
                {tableKept === false && 'Bàn đã được giải phóng sang trạng thái Trống'}
              </p>
            )}
          </div>

          <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200 text-xs space-y-2 text-left">
            <div className="flex justify-between font-mono font-bold text-slate-800">
              <span>Hóa đơn:</span>
              <span>{paidOrderInfo.orderNumber}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Bàn:</span>
              <span className="font-semibold">{paidOrderInfo.tableNumber} ({paidOrderInfo.zone})</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Phương thức:</span>
              <span className="font-bold text-blue-600">
                {paidOrderInfo.paymentMethod === 'BANK_TRANSFER_QR' ? 'Chuyển khoản VietQR' : paidOrderInfo.paymentMethod === 'CASH' ? 'Tiền mặt' : 'Thẻ'}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-500">Giảm giá:</span>
              <span className="text-emerald-600 font-semibold">{paidOrderInfo.discountPercent}%</span>
            </div>
            <div className="pt-2 border-t border-slate-200 flex justify-between font-extrabold text-sm text-slate-900">
              <span>Tổng thanh toán:</span>
              <span className="text-amber-600">{Number(paidOrderInfo.finalAmount).toLocaleString('vi-VN')} đ</span>
            </div>
          </div>

          <div className="no-print flex gap-2">
            <button
              onClick={() => window.print()}
              className="flex-1 min-h-11 py-2.5 bg-slate-900 hover:bg-slate-800 text-white rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 shadow-md"
            >
              <Printer className="w-4 h-4" /> In Hóa Đơn
            </button>
            <button
              onClick={() => {
                setPaymentSuccess(false);
                setPaidOrderInfo(null);
                loadTables();
                loadActiveOrder(currentTableId, currentOrder?.id);
              }}
              className="flex-1 min-h-11 py-2.5 bg-amber-600 hover:bg-amber-700 text-white rounded-xl text-xs font-bold"
            >
              Tiếp Tục Bán Hàng
            </button>
          </div>
        </div>
      ) : (
        /* POS Layout: Left catalog & Right order cart */
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left: Menu Catalog (7 cols) */}
          <div className="lg:col-span-7 space-y-4">
            {/* Search & Category Filter */}
            <div className="flex flex-col sm:flex-row gap-2">
              <div className="relative flex-1">
                <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  placeholder="Tìm món ăn nhanh..."
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                  className="w-full pl-9 pr-3 py-2 text-xs bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
                />
              </div>

              <div className="flex gap-1.5 overflow-x-auto pb-1">
                <button
                  onClick={() => setSelectedCategory(null)}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold whitespace-nowrap transition-colors ${
                    selectedCategory === null
                      ? 'bg-blue-600 text-white'
                      : 'bg-white text-slate-600 border border-slate-200'
                  }`}
                >
                  Tất cả
                </button>
                {categories.map((c) => (
                  <button
                    key={c.id}
                    onClick={() => setSelectedCategory(c.id)}
                    className={`px-3 py-1.5 rounded-xl text-xs font-bold whitespace-nowrap transition-colors ${
                      selectedCategory === c.id
                        ? 'bg-blue-600 text-white'
                        : 'bg-white text-slate-600 border border-slate-200'
                    }`}
                  >
                    {c.name}
                  </button>
                ))}
              </div>
            </div>

            {/* Dishes list */}
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 max-h-[600px] overflow-y-auto pr-1">
              {filteredMenuItems.map((dish) => (
                <button
                  key={dish.id}
                  onClick={() => handleAddItem(dish)}
                  disabled={loading || !dish.isAvailable}
                  className={`bg-white p-3 rounded-2xl border border-slate-200/80 shadow-2xs transition-all text-left flex flex-col justify-between group h-44 ${
                    dish.isAvailable ? 'hover:border-blue-400 hover:shadow-md' : 'opacity-60 cursor-not-allowed'
                  }`}
                >
                  <img
                    src={dish.imageUrl || '/images/menu/goi-cuon-tom-thit.jpg'}
                    alt={dish.name}
                    loading="lazy"
                    onError={(e) => {
                      e.currentTarget.onerror = null;
                      e.currentTarget.src = '/images/menu/goi-cuon-tom-thit.jpg';
                    }}
                    className="w-full h-20 rounded-xl object-cover"
                  />
                  <div>
                    <h4 className="font-bold text-xs text-slate-900 group-hover:text-blue-600 transition-colors line-clamp-1 mt-1.5">
                      {dish.name}
                    </h4>
                    <p className="text-xs font-extrabold text-amber-600 mt-0.5">
                      {Number(dish.price).toLocaleString('vi-VN')} đ
                    </p>
                  </div>
                  <div className="w-full py-1 rounded-lg bg-blue-50 group-hover:bg-blue-600 group-hover:text-white text-blue-700 text-[10px] font-bold text-center transition-colors">
                    {dish.isAvailable ? '+ Thêm vào bàn' : 'Hết hàng'}
                  </div>
                </button>
              ))}
            </div>
          </div>

          {/* Right: Order Cart & Bill Checkout (5 cols) */}
          <div className="lg:col-span-5 bg-white rounded-3xl border border-slate-200 shadow-md p-5 flex flex-col justify-between space-y-4">
            {/* Header: Select table */}
            <div className="space-y-3 pb-3 border-b border-slate-100">
              <div className="flex flex-wrap items-center justify-between gap-1">
                <span className="text-xs font-bold text-slate-700">Chọn bàn phục vụ:</span>
                {currentOrder && (
                  <span className="px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 font-mono text-[11px] font-bold whitespace-nowrap">
                    {currentOrder.orderNumber}
                  </span>
                )}
              </div>

              <select
                value={currentTableId}
                disabled={loading || changingItem}
                onChange={(e) => {
                  const targetId = e.target.value;
                  if (cartItems.length > 0) {
                    setPendingTableId(targetId);
                  } else {
                    switchTable(targetId);
                  }
                }}
                className="w-full px-3 py-2 text-xs font-bold bg-slate-50 border border-slate-300 rounded-xl focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              >
                {tables.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.tableNumber} - {t.zone} ({t.capacity} chỗ) [{t.status === 'AVAILABLE' ? 'Trống' : 'Có khách'}]
                  </option>
                ))}
              </select>
            </div>

            {currentOrder?.note && (
              <p className="px-2.5 py-1.5 rounded-lg bg-amber-50 border border-amber-200 text-[11px] text-amber-900 wrap-anywhere">
                Ghi chú đơn: {currentOrder.note}
              </p>
            )}

            {/* Cart Items List */}
            <div className="flex-1 space-y-4">
              {sentItems.length === 0 && cartItems.length === 0 && (
                <div className="py-12 text-center text-slate-500 text-xs">
                  Chưa có món nào được thêm vào bàn này. Hãy chọn món từ thực đơn!
                </div>
              )}

              {sentItems.length > 0 && (
                <section aria-labelledby="sent-items-title" className="space-y-2">
                  <h2 id="sent-items-title" className="text-xs font-bold text-slate-700">Đã gửi bếp</h2>
                  <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
                    {sentItems.map((item) => {
                      const status = ITEM_STATUS[item.status];
                      return (
                        <div key={item.id} className="p-2.5 bg-slate-50 rounded-xl border border-slate-200/60 text-xs">
                          <div className="flex items-start justify-between gap-2">
                            <p className="font-bold text-slate-900">{item.menuItemName}</p>
                            <span className="font-bold text-slate-800 tabular-nums whitespace-nowrap">
                              {Number(item.subtotal).toLocaleString('vi-VN')} đ
                            </span>
                          </div>
                          <p className="text-[11px] text-slate-600 tabular-nums">
                            {item.quantity} × {Number(item.price).toLocaleString('vi-VN')} đ
                          </p>
                          {item.note && (
                            <p className="text-[11px] text-slate-800 wrap-anywhere">Ghi chú: {item.note}</p>
                          )}
                          <div className="flex flex-wrap items-center gap-2 mt-1.5">
                            <span className={`px-2 py-1 rounded-lg text-[11px] font-bold whitespace-nowrap ${status.chip}`}>
                              {status.label}
                            </span>
                            {status.next && (
                              <button
                                type="button"
                                // The same spot becomes the next step, so ignore the second half of a double click
                                onClick={(e) => e.detail < 2 && handleNextStatus(item)}
                                disabled={changingItem}
                                className="min-h-8 px-2.5 rounded-lg bg-white border border-slate-300 hover:bg-slate-100 text-slate-800 text-[11px] font-bold whitespace-nowrap transition-colors"
                              >
                                {status.action}
                              </button>
                            )}
                            {item.status === 'QUEUED' && (
                              <button
                                type="button"
                                onClick={() => setCancelingItem(item)}
                                aria-label={`Hủy món ${item.menuItemName}`}
                                className="min-h-8 px-2.5 rounded-lg bg-white border border-rose-300 hover:bg-rose-50 text-rose-700 text-[11px] font-bold whitespace-nowrap transition-colors"
                              >
                                Hủy món
                              </button>
                            )}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </section>
              )}

              {cartItems.length > 0 && (
                <section aria-labelledby="new-items-title" className="space-y-2">
                  <h2 id="new-items-title" className="text-xs font-bold text-slate-700">Món mới, chưa gửi</h2>
                  <fieldset disabled={loading} className="min-w-0 space-y-2 max-h-72 overflow-y-auto pr-1">
                    {cartItems.map((item) => (
                      <div key={item.menuItemId} className="p-2.5 bg-amber-50/60 rounded-xl border border-amber-200 text-xs space-y-2">
                        <div className="flex items-start justify-between gap-2">
                          <p className="font-bold text-slate-900">{item.name}</p>
                          <span className="font-bold text-slate-800 tabular-nums whitespace-nowrap">
                            {(item.price * item.quantity).toLocaleString('vi-VN')} đ
                          </span>
                        </div>
                        <div className="flex flex-wrap items-center gap-2">
                          <div className="flex items-center bg-white border border-slate-200 rounded-lg">
                            <button
                              type="button"
                              onClick={() => handleUpdateQuantity(item.menuItemId, -1)}
                              aria-label={`Giảm số lượng ${item.name}`}
                              className="min-w-8 min-h-8 flex items-center justify-center text-slate-600 hover:text-slate-900 active:bg-slate-100 rounded-l-lg transition-colors cursor-pointer"
                            >
                              <Minus className="w-3.5 h-3.5" />
                            </button>
                            <span className="w-7 text-center font-bold text-slate-800 text-xs tabular-nums">
                              {item.quantity}
                            </span>
                            <button
                              type="button"
                              onClick={() => handleUpdateQuantity(item.menuItemId, 1)}
                              aria-label={`Tăng số lượng ${item.name}`}
                              className="min-w-8 min-h-8 flex items-center justify-center text-slate-600 hover:text-slate-900 active:bg-slate-100 rounded-r-lg transition-colors cursor-pointer"
                            >
                              <Plus className="w-3.5 h-3.5" />
                            </button>
                          </div>
                          <button
                            type="button"
                            onClick={() => handleRemoveItem(item.menuItemId)}
                            aria-label={`Bỏ món ${item.name}`}
                            className="min-w-8 min-h-8 flex items-center justify-center text-slate-500 hover:text-rose-600 rounded-lg transition-colors cursor-pointer"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                          <label className="flex-1 basis-40 flex items-center gap-1.5 text-[11px] font-semibold text-slate-600">
                            Ghi chú
                            <input
                              type="text"
                              maxLength={255}
                              value={item.note}
                              onChange={(e) => handleChangeNote(item.menuItemId, e.target.value)}
                              placeholder="Ít đá, không hành..."
                              className="flex-1 min-w-0 min-h-8 px-2.5 text-xs font-normal text-slate-900 bg-white border border-slate-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
                            />
                          </label>
                        </div>
                      </div>
                    ))}
                  </fieldset>
                </section>
              )}
            </div>

            {/* Calculation summary & Actions */}
            <div className="pt-3 border-t border-slate-100 space-y-3">
              {/* Discount selector */}
              <div className="flex items-center justify-between text-xs">
                <span className="text-slate-600 flex items-center gap-1 font-semibold">
                  <Percent className="w-3.5 h-3.5 text-amber-600" /> Chiết khấu / Giảm giá:
                </span>
                <select
                  value={discountPercent}
                  onChange={(e) => setDiscountPercent(Number(e.target.value))}
                  className="px-2 py-1 bg-white border border-slate-200 rounded-lg font-bold text-xs"
                >
                  <option value={0}>0%</option>
                  <option value={5}>5%</option>
                  <option value={10}>10%</option>
                  <option value={15}>15%</option>
                  <option value={20}>20%</option>
                </select>
              </div>

              {/* Subtotal & Final */}
              <div className="space-y-1 text-xs">
                <div className="flex justify-between text-slate-500">
                  <span>Tạm tính ({sentItems.reduce((s, i) => s + i.quantity, 0) + newItemCount} món):</span>
                  <span>{subtotal.toLocaleString('vi-VN')} đ</span>
                </div>
                {discountPercent > 0 && (
                  <div className="flex justify-between text-emerald-600 font-semibold">
                    <span>Giảm giá ({discountPercent}%):</span>
                    <span>-{discountAmount.toLocaleString('vi-VN')} đ</span>
                  </div>
                )}
                <div className="flex justify-between text-base font-extrabold text-slate-900 pt-1 border-t border-slate-100">
                  <span>Cần thanh toán:</span>
                  <span className="text-amber-600">{finalAmount.toLocaleString('vi-VN')} đ</span>
                </div>
              </div>

              {newItemCount > 0 && (
                <p role="status" className="px-2.5 py-2 rounded-lg bg-amber-100 text-amber-900 text-xs font-semibold">
                  Còn {newItemCount} món chưa gửi. Gửi bếp trước khi thanh toán.
                </p>
              )}

              {goneBillId && (
                <div role="alert" className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs space-y-2">
                  <p>
                    Hóa đơn của {selectedTableObj?.tableNumber || 'bàn này'} đã chuyển bàn, đã thu tiền hoặc đã hủy ở máy khác.
                    Món gọi tiếp sẽ tính vào hóa đơn khác ở bàn này.
                  </p>
                  <button
                    type="button"
                    onClick={() => setGoneBillId(null)}
                    className="min-h-10 px-3 rounded-xl border border-rose-300 bg-white hover:bg-rose-50 font-bold"
                  >
                    Vẫn gọi cho {selectedTableObj?.tableNumber || 'bàn này'}
                  </button>
                </div>
              )}

              {unservedItems.length > 0 && (
                <p className="px-2.5 py-2 rounded-lg bg-slate-100 text-slate-800 text-xs">
                  <strong>Chưa ra:</strong>{' '}
                  {unservedItems
                    .map((i) => `${i.quantity}× ${i.menuItemName} (${ITEM_STATUS[i.status].label.toLowerCase()})`)
                    .join(', ')}
                  . Khách không đợi thì hủy món chờ nấu trước khi thu.
                </p>
              )}

              {/* Action Buttons */}
              <div className="grid grid-cols-2 gap-2 pt-1">
                <button
                  onClick={handleSaveOrder}
                  disabled={loading || Boolean(goneBillId) || cartItems.length === 0}
                  className="py-2.5 px-3 bg-blue-600 hover:bg-blue-700 text-white rounded-xl text-xs font-bold shadow-md shadow-blue-600/20 flex items-center justify-center gap-1.5 transition-colors disabled:opacity-50"
                >
                  <Send className="w-3.5 h-3.5" /> Gửi Bếp & Lưu
                </button>

                <button
                  onClick={() => {
                    lastBillLoad.current++;
                    setIsQrModalOpen(true);
                  }}
                  disabled={!canPay}
                  className="py-2.5 px-3 bg-indigo-600 hover:bg-indigo-700 text-white rounded-xl text-xs font-bold shadow-md shadow-indigo-600/20 flex items-center justify-center gap-1.5 transition-colors disabled:opacity-50"
                >
                  <QrCode className="w-3.5 h-3.5" /> VietQR CK
                </button>
              </div>

              {/* Cash & Card quick checkout */}
              <div className="grid grid-cols-2 gap-2">
                <button
                  onClick={() => handleProcessCheckout('CASH')}
                  disabled={!canPay}
                  className="py-2 px-3 bg-emerald-600 hover:bg-emerald-700 text-white rounded-xl text-xs font-bold flex items-center justify-center gap-1 transition-colors disabled:opacity-50"
                >
                  <Banknote className="w-3.5 h-3.5" /> Thu Tiền Mặt
                </button>
                <button
                  onClick={() => handleProcessCheckout('CARD')}
                  disabled={!canPay}
                  className="py-2 px-3 bg-slate-800 hover:bg-slate-900 text-white rounded-xl text-xs font-bold flex items-center justify-center gap-1 transition-colors disabled:opacity-50"
                >
                  <CreditCard className="w-3.5 h-3.5" /> Quẹt Thẻ POS
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* VietQR Popup */}
      <VietQrModal
        isOpen={isQrModalOpen}
        onClose={() => setIsQrModalOpen(false)}
        amount={finalAmount}
        orderNumber={currentOrder?.orderNumber}
        onConfirmPayment={() => handleProcessCheckout('BANK_TRANSFER_QR')}
      />

      {cancelingItem && (
        <CancelItemModal
          item={cancelingItem}
          onClose={() => setCancelingItem(null)}
          onConfirm={handleCancelItem}
        />
      )}

      {/* Confirmation modal for unsaved items on table switch */}
      {pendingTableId && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-xs animate-in fade-in"
        >
          <div className="bg-white rounded-2xl shadow-2xl w-full max-w-sm overflow-hidden border border-slate-200 p-5 space-y-4 text-left">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-amber-100 text-amber-700 flex items-center justify-center shrink-0">
                <AlertCircle className="w-5 h-5" aria-hidden="true" />
              </div>
              <div>
                <h3 className="font-bold text-sm text-slate-900">Món ăn chưa gửi bếp!</h3>
                <p className="text-xs text-slate-500 mt-0.5">
                  Bàn hiện tại có món chưa lưu. Nếu chuyển bàn khác, các món vừa chọn sẽ bị hủy.
                </p>
              </div>
            </div>

            <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
              <button
                type="button"
                onClick={() => setPendingTableId(null)}
                className="px-3 py-1.5 rounded-xl border border-slate-300 text-slate-700 text-xs font-semibold hover:bg-slate-50 transition-colors"
              >
                Giữ lại bàn này
              </button>
              <button
                type="button"
                onClick={() => {
                  switchTable(pendingTableId);
                  setPendingTableId(null);
                }}
                className="px-3.5 py-1.5 rounded-xl bg-amber-600 hover:bg-amber-700 text-white text-xs font-bold shadow-xs transition-colors"
              >
                Bỏ món & Chuyển bàn
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
