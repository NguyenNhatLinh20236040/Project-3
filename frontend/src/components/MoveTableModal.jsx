import React, { useState, useEffect } from 'react';
import { tableApi } from '../api/tableApi';
import { openModal } from '../utils/openModal';

/** onMove(targetTable) resolves when the move is done and throws when the server refuses it. */
export default function MoveTableModal({ order, onMove, onClose }) {
  const [freeTables, setFreeTables] = useState(null); // null until loaded
  const [targetId, setTargetId] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const loadFreeTables = () =>
    tableApi
      .getTables()
      .then((tables) => setFreeTables((tables || []).filter((t) => t.status === 'AVAILABLE')))
      .catch((err) => setError('Không tải được danh sách bàn: ' + err.message));

  useEffect(() => {
    loadFreeTables();
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    const dialog = e.currentTarget.closest('dialog');
    setSaving(true);
    setError('');
    try {
      await onMove(freeTables.find((t) => String(t.id) === targetId));
      dialog.focus(); // the disabled button lost focus, and only a focused dialog gives it back
      dialog.close();
    } catch (err) {
      setError(err.message);
      setTargetId('');
      await loadFreeTables(); // someone may have taken the table
      setSaving(false);
    }
  };

  const zones = [...new Set((freeTables || []).map((t) => t.zone))];
  const dishCount = order.items.reduce((sum, i) => sum + i.quantity, 0);

  return (
    <dialog
      ref={openModal}
      tabIndex={-1}
      // Not onCancel: Chrome lets a second Escape through and the refusal would be lost
      onKeyDown={(e) => e.key === 'Escape' && saving && e.preventDefault()}
      onClose={onClose}
      aria-labelledby="move-table-title"
      className="m-auto w-[calc(100%-2rem)] max-w-sm bg-white rounded-2xl shadow-2xl border border-slate-200 p-5 text-left backdrop:bg-slate-950/60"
    >
      <form onSubmit={handleSubmit} className="space-y-4 text-sm">
        <div>
          <h2 id="move-table-title" className="font-bold text-base text-slate-900">Đổi bàn cho {order.tableNumber}</h2>
          <p className="text-slate-700 mt-0.5 tabular-nums">
            {dishCount} món, {Number(order.finalAmount).toLocaleString('vi-VN')} đ
          </p>
        </div>

        {error && (
          <p role="alert" className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-800">{error}</p>
        )}

        {freeTables?.length === 0 ? (
          <p className="p-3 rounded-xl bg-amber-100 text-amber-900 font-semibold">Không còn bàn trống</p>
        ) : (
          <label className="block font-semibold text-slate-700">
            Chuyển sang
            <select
              required
              value={targetId}
              onChange={(e) => setTargetId(e.target.value)}
              className="mt-1 w-full min-h-11 px-3 font-normal text-slate-900 bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-amber-500 focus:outline-hidden"
            >
              <option value="">{freeTables ? 'Chọn bàn trống' : 'Đang tải...'}</option>
              {zones.map((zone) => (
                <optgroup key={zone} label={zone}>
                  {freeTables.filter((t) => t.zone === zone).map((t) => (
                    <option key={t.id} value={t.id}>{t.tableNumber}, {t.capacity} chỗ</option>
                  ))}
                </optgroup>
              ))}
            </select>
          </label>
        )}

        <div className="flex justify-end gap-2 pt-3 border-t border-slate-100">
          <button
            type="button"
            disabled={saving}
            onClick={(e) => e.currentTarget.closest('dialog').close()}
            className="min-h-11 px-4 rounded-xl border border-slate-300 text-slate-700 font-semibold hover:bg-slate-50 transition-colors disabled:opacity-50"
          >
            Giữ nguyên
          </button>
          <button
            type="submit"
            disabled={saving || !targetId}
            className="min-h-11 px-4 rounded-xl bg-amber-700 hover:bg-amber-800 text-white font-bold transition-colors disabled:opacity-50"
          >
            Đổi bàn
          </button>
        </div>
      </form>
    </dialog>
  );
}
