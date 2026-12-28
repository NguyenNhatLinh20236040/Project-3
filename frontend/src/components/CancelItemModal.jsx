import React, { useState } from 'react';
import { Minus, Plus } from 'lucide-react';

export default function CancelItemModal({ item, onClose, onConfirm }) {
  const [quantity, setQuantity] = useState(1);
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const changeQuantity = (delta) => setQuantity((q) => Math.min(item.quantity, Math.max(1, q + delta)));

  const handleSubmit = (e) => {
    e.preventDefault();
    setSubmitting(true); // a second click would cancel one more portion
    onConfirm(quantity, reason.trim());
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="cancel-item-title"
      onKeyDown={(e) => e.key === 'Escape' && !submitting && onClose()}
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-xs animate-in fade-in"
    >
      <form
        onSubmit={handleSubmit}
        className="bg-white rounded-2xl shadow-2xl w-full max-w-sm border border-slate-200 p-5 space-y-4 text-left text-xs"
      >
        <div>
          <h3 id="cancel-item-title" className="font-bold text-sm text-slate-900">Hủy món đã gửi bếp?</h3>
          <p className="text-slate-600 mt-0.5">{item.menuItemName}, đang có {item.quantity} phần</p>
        </div>

        {item.quantity > 1 && (
          <div>
            <p className="font-semibold text-slate-700 mb-1">Số phần hủy</p>
            <div className="inline-flex items-center border border-slate-300 rounded-lg">
              <button
                type="button"
                onClick={() => changeQuantity(-1)}
                aria-label="Giảm số phần hủy"
                className="min-w-10 min-h-10 flex items-center justify-center text-slate-600 hover:text-slate-900"
              >
                <Minus className="w-4 h-4" />
              </button>
              <span aria-live="polite" className="w-8 text-center font-bold text-slate-900 tabular-nums">{quantity}</span>
              <button
                type="button"
                onClick={() => changeQuantity(1)}
                aria-label="Tăng số phần hủy"
                className="min-w-10 min-h-10 flex items-center justify-center text-slate-600 hover:text-slate-900"
              >
                <Plus className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}

        <label className="block font-semibold text-slate-700">
          Lý do (bắt buộc)
          <input
            type="text"
            list="cancel-reasons"
            required
            pattern=".*\S.*"
            title="Ghi lý do hủy món"
            maxLength={200}
            autoFocus
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Chọn gợi ý hoặc gõ lý do khác"
            className="mt-1 w-full min-h-10 px-3 py-2 font-normal text-slate-900 border border-slate-300 rounded-xl focus:ring-2 focus:ring-rose-500 focus:outline-hidden"
          />
          <datalist id="cancel-reasons">
            <option value="Khách đổi ý" />
            <option value="Bấm nhầm" />
            <option value="Hết nguyên liệu" />
          </datalist>
        </label>

        <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="min-h-10 px-3.5 rounded-xl border border-slate-300 text-slate-700 font-semibold hover:bg-slate-50 transition-colors disabled:opacity-50"
          >
            Giữ lại
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="min-h-10 px-4 rounded-xl bg-rose-600 hover:bg-rose-700 text-white font-bold transition-colors disabled:opacity-50"
          >
            Hủy món
          </button>
        </div>
      </form>
    </div>
  );
}
