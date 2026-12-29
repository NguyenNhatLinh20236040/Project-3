import React, { useState, useEffect, useRef, useCallback } from 'react';
import { ChefHat, AlertCircle } from 'lucide-react';
import { kitchenApi } from '../../api/kitchenApi';
import { menuApi } from '../../api/menuApi';
import { orderApi } from '../../api/orderApi';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { ITEM_STATUS } from '../../utils/itemStatus';

const REFRESH_MS = 5000;
const HIDDEN_KEY = 'kitchenHiddenCategories';
const COLUMNS = ['QUEUED', 'COOKING', 'READY'];

const readHidden = () => {
  try {
    const saved = JSON.parse(localStorage.getItem(HIDDEN_KEY));
    return Array.isArray(saved) ? saved : [];
  } catch {
    return [];
  }
};

// Defined once, so a later render cannot reopen a dialog that is closing
const openModal = (el) => {
  if (el && !el.open) el.showModal();
};

const place = (item) => item.tableNumber || 'Mang về';

export default function KitchenPage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const [items, setItems] = useState(null); // null until the first load
  const [categories, setCategories] = useState(null); // null until loaded, so the filter row never pushes cards down
  const [hidden, setHidden] = useState(readHidden);
  const [byTable, setByTable] = useState(false);
  const [busy, setBusy] = useState([]);
  const [updatedAt, setUpdatedAt] = useState(null);
  const [loadError, setLoadError] = useState('');
  const [soldOutItem, setSoldOutItem] = useState(null);
  const lastRequest = useRef(0); // a reply that is not the newest one is out of date
  const hasCategories = useRef(false);

  const load = useCallback(async () => {
    const request = ++lastRequest.current;
    try {
      const data = await kitchenApi.getItems();
      if (request !== lastRequest.current) return;
      setItems(data || []);
      setUpdatedAt(new Date());
      setLoadError('');
    } catch (err) {
      if (request === lastRequest.current) setLoadError(err.message);
    }
  }, []);

  const loadCategories = useCallback(async () => {
    try {
      const data = await menuApi.getCategories({ timeout: 4000 });
      hasCategories.current = true;
      setCategories(data || []);
    } catch {
      setCategories([]); // show the dishes anyway, the next refresh tries again
    }
  }, []);

  useEffect(() => {
    const refresh = () => {
      if (document.hidden) return;
      load();
      if (!hasCategories.current) loadCategories();
    };
    refresh();
    const timer = setInterval(refresh, REFRESH_MS);
    document.addEventListener('visibilitychange', refresh);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', refresh);
    };
  }, [load, loadCategories]);

  const run = async (item, action) => {
    lastRequest.current++; // drop a refresh that started before this change
    setBusy((prev) => [...prev, item.id]);
    try {
      await action();
    } catch (err) {
      showToast(err.message, 'error');
    }
    await load();
    setBusy((prev) => prev.filter((id) => id !== item.id));
    // The pressed button is gone with its old card: keyboard users continue from the moved card
    requestAnimationFrame(() => {
      if (document.activeElement !== document.body) return;
      const target = document.getElementById(`dish-${item.id}`) || document.getElementById('kitchen-title');
      target?.focus({ preventScroll: true });
    });
  };

  const move = (item, status) => run(item, () => orderApi.updateItemStatus(item.id, status, item.status));

  const setAvailable = (item, available) =>
    run(item, async () => {
      await kitchenApi.setAvailability(item.menuItemId, available);
      showToast(available ? `Đã mở bán lại ${item.name}` : `Đã báo hết ${item.name}`, 'success');
    });

  const toggleCategory = (name) => {
    const next = hidden.includes(name) ? hidden.filter((n) => n !== name) : [...hidden, name];
    localStorage.setItem(HIDDEN_KEY, JSON.stringify(next));
    setHidden(next);
  };

  const all = items || [];
  const shown = all.filter((i) => !hidden.includes(i.categoryName));
  const hiddenCount = all.length - shown.length;
  const inColumn = (status) =>
    shown.filter((i) => i.status === status || (status === 'QUEUED' && i.status === 'CANCELLED'));
  // The list is sorted, so the bill with the longest wait comes first
  const orders = [...new Set(shown.map((i) => i.orderId))].map((id) => shown.filter((i) => i.orderId === id));

  const renderDish = (item, showPlace) => {
    const status = ITEM_STATUS[item.status];
    const isBusy = busy.includes(item.id);
    // A waiting dish can be cancelled off the bill, so waiters cannot send a dish back to the queue
    const canUndo = status?.undo && !(status.undo === 'QUEUED' && user?.role === 'ROLE_STAFF');
    const cancelled = item.status === 'CANCELLED';
    return (
      <div className="space-y-2">
        <div className="flex items-start justify-between gap-2">
          {showPlace && <p className="text-base font-extrabold text-slate-900">{place(item)}</p>}
          <p className="text-sm font-semibold text-slate-700 tabular-nums whitespace-nowrap">
            {item.status === 'READY' && item.readyMinutes !== null
              ? `Xong ${item.readyMinutes} phút trước`
              : `${item.waitingMinutes} phút`}
          </p>
        </div>
        <p className={`text-lg font-bold leading-snug wrap-anywhere ${cancelled ? 'line-through text-slate-500' : 'text-slate-900'}`}>
          {item.quantity}× {item.name}
        </p>
        {item.note && (
          <p className="px-2 py-1 rounded-lg bg-amber-100 text-amber-950 text-sm font-semibold wrap-anywhere">{item.note}</p>
        )}
        {cancelled && (
          <p className="text-sm font-semibold text-rose-700 wrap-anywhere">
            Đã hủy: {item.cancelReason} ({item.cancelledBy})
          </p>
        )}
        {!cancelled && (
          <>
            <div className="flex flex-wrap gap-1.5 text-xs font-bold empty:hidden">
              {!showPlace && <span className={`px-2 py-1 rounded-lg ${status.chip}`}>{status.label}</span>}
              {item.late && <span className="px-2 py-1 rounded-lg bg-rose-600 text-white">Trễ</span>}
              {item.paid && <span className="px-2 py-1 rounded-lg bg-emerald-100 text-emerald-800">Đã thanh toán</span>}
              {!item.available && <span className="px-2 py-1 rounded-lg bg-slate-200 text-slate-800">Hết hàng</span>}
            </div>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                disabled={isBusy}
                // Another card can slide under the finger, so ignore the second half of a double tap
                onClick={(e) => e.detail < 2 && move(item, status.next)}
                aria-label={`${status.action}: ${item.name}, ${place(item)}`}
                className="flex-1 min-h-12 px-4 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-sm font-bold whitespace-nowrap focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:ring-offset-2 focus-visible:outline-hidden transition-colors disabled:opacity-50"
              >
                {status.action}
              </button>
              {canUndo && (
                <button
                  type="button"
                  disabled={isBusy}
                  onClick={(e) => e.detail < 2 && move(item, status.undo)}
                  aria-label={`Hoàn tác: ${item.name}, ${place(item)}`}
                  className="min-h-12 px-3 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-sm font-semibold whitespace-nowrap focus-visible:ring-2 focus-visible:ring-amber-500 focus-visible:outline-hidden transition-colors disabled:opacity-50"
                >
                  Hoàn tác
                </button>
              )}
              {(item.status === 'QUEUED' || !item.available) && (
                <button
                  type="button"
                  disabled={isBusy}
                  onClick={() => (item.available ? setSoldOutItem(item) : setAvailable(item, true))}
                  aria-label={`${item.available ? 'Báo hết món' : 'Mở bán lại'}: ${item.name}`}
                  className="min-h-12 px-3 rounded-xl border border-rose-200 bg-white hover:bg-rose-50 text-rose-700 text-sm font-semibold whitespace-nowrap focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:outline-hidden transition-colors disabled:opacity-50"
                >
                  {item.available ? 'Báo hết' : 'Mở bán lại'}
                </button>
              )}
            </div>
          </>
        )}
      </div>
    );
  };

  const cardClass = (late) =>
    `p-4 bg-white rounded-2xl border shadow-2xs ${late ? 'border-rose-500 ring-1 ring-rose-500' : 'border-slate-200'}`;

  const waitingTables = soldOutItem
    ? [...new Set(all.filter((i) => i.menuItemId === soldOutItem.menuItemId && i.status === 'QUEUED').map(place))]
    : [];

  return (
    <div className="px-4 sm:px-6 lg:px-8 py-6 space-y-4 text-left">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 pb-4">
        <h1 id="kitchen-title" tabIndex={-1} className="text-2xl font-bold text-slate-900 flex items-center gap-2 focus:outline-hidden">
          <ChefHat className="w-6 h-6 text-amber-600" aria-hidden="true" />
          Màn Hình Bếp
        </h1>
        <div className="flex flex-wrap items-center gap-3">
          {updatedAt && (
            <p className="text-sm text-slate-600 tabular-nums">Cập nhật {updatedAt.toLocaleTimeString('vi-VN')}</p>
          )}
          <div role="group" aria-label="Cách xếp món" className="flex rounded-xl border border-slate-300 overflow-hidden">
            {[false, true].map((value) => (
              <button
                key={String(value)}
                type="button"
                aria-pressed={byTable === value}
                onClick={() => setByTable(value)}
                className={`min-h-11 px-4 text-sm font-bold focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-amber-500 focus-visible:outline-hidden transition-colors ${
                  byTable === value ? 'bg-slate-900 text-white' : 'bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                {value ? 'Theo bàn' : 'Theo món'}
              </button>
            ))}
          </div>
        </div>
      </div>

      {categories?.length > 0 && (
        <div role="group" aria-label="Danh mục hiện trên màn hình" className="flex flex-wrap gap-x-5 gap-y-1">
          {categories.map((c) => (
            <label key={c.id} className="min-h-11 inline-flex items-center gap-2 text-sm font-semibold text-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={!hidden.includes(c.name)}
                onChange={() => toggleCategory(c.name)}
                className="w-5 h-5 accent-amber-600"
              />
              {c.name}
            </label>
          ))}
        </div>
      )}

      {hiddenCount > 0 && (
        <p className="text-sm font-semibold text-amber-900 bg-amber-100 rounded-xl px-3 py-2">
          Đang ẩn {hiddenCount} món thuộc danh mục khác
        </p>
      )}

      {loadError && (
        <p role="alert" className="flex items-center gap-2 text-sm font-semibold text-rose-800 bg-rose-50 border border-rose-200 rounded-xl px-3 py-2">
          <AlertCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
          {updatedAt
            ? `Mất kết nối, đang hiện dữ liệu lúc ${updatedAt.toLocaleTimeString('vi-VN')}`
            : 'Chưa tải được danh sách món, đang thử lại'}
        </p>
      )}

      {items === null || categories === null ? (
        !loadError && <p className="py-20 text-center text-slate-600">Đang tải món...</p>
      ) : shown.length === 0 ? (
        <p className="py-20 text-center text-slate-600">Không có món nào đang chờ</p>
      ) : byTable ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3 items-start">
          {orders.map((dishes) => (
            <section key={dishes[0].orderId} aria-label={place(dishes[0])} className={cardClass(dishes.some((d) => d.late))}>
              <h2 className="text-lg font-extrabold text-slate-900 mb-3">{place(dishes[0])}</h2>
              <ul className="divide-y divide-slate-200">
                {dishes.map((item) => (
                  <li key={item.id} id={`dish-${item.id}`} tabIndex={-1} className="py-3 first:pt-0 last:pb-0 focus-visible:outline-2 focus-visible:outline-amber-500">{renderDish(item, false)}</li>
                ))}
              </ul>
            </section>
          ))}
        </div>
      ) : (
        <div className="grid gap-4 lg:grid-cols-3 items-start">
          {COLUMNS.map((status) => {
            const dishes = inColumn(status);
            return (
              <section key={status} aria-labelledby={`column-${status}`} className="space-y-3 min-w-0">
                <h2 id={`column-${status}`} className={`px-3 py-2 rounded-xl text-sm font-bold ${ITEM_STATUS[status].chip}`}>
                  {ITEM_STATUS[status].label} ({dishes.filter((i) => i.status === status).length})
                </h2>
                <ul className="space-y-3">
                  {dishes.map((item) => (
                    <li key={item.id} id={`dish-${item.id}`} tabIndex={-1} className={`${cardClass(item.late)} focus-visible:outline-2 focus-visible:outline-amber-500`}>{renderDish(item, true)}</li>
                  ))}
                </ul>
              </section>
            );
          })}
        </div>
      )}

      {soldOutItem && (
        <dialog
          ref={openModal}
          onClose={() => setSoldOutItem(null)}
          aria-labelledby="sold-out-title"
          className="m-auto w-[calc(100%-2rem)] max-w-sm bg-white rounded-2xl shadow-2xl border border-slate-200 p-5 text-left backdrop:bg-slate-950/60"
        >
          <div className="space-y-4">
            <h3 id="sold-out-title" className="font-bold text-base text-slate-900">Báo hết {soldOutItem.name}?</h3>
            <p className="text-sm text-slate-700">Khách và nhân viên sẽ không gọi thêm được món này.</p>
            {waitingTables.length > 0 && (
              <p className="text-sm font-semibold text-amber-900 bg-amber-100 rounded-xl px-3 py-2">
                {waitingTables.join(', ')} còn đợi món này, hãy báo phục vụ. Món đang đợi không tự hủy.
              </p>
            )}
            <div className="flex justify-end gap-2 pt-2 border-t border-slate-100">
              <button
                type="button"
                autoFocus
                onClick={(e) => e.currentTarget.closest('dialog').close()}
                className="min-h-11 px-4 rounded-xl border border-slate-300 text-slate-700 text-sm font-semibold hover:bg-slate-50 transition-colors"
              >
                Vẫn còn món
              </button>
              <button
                type="button"
                onClick={(e) => {
                  setAvailable(soldOutItem, false);
                  e.currentTarget.closest('dialog').close();
                }}
                className="min-h-11 px-4 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-sm font-bold transition-colors"
              >
                Báo hết món
              </button>
            </div>
          </div>
        </dialog>
      )}
    </div>
  );
}
