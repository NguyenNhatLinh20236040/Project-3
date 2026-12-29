import React, { useState, useRef } from 'react';
import { menuApi } from '../api/menuApi';
import { openModal } from '../utils/openModal';

const EMPTY = { name: '', description: '' };
const inputClass =
  'w-full min-h-11 px-3 text-sm font-normal text-slate-900 bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden';
const plainButton =
  'min-h-11 px-3 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold whitespace-nowrap focus-visible:ring-2 focus-visible:ring-purple-500 focus-visible:outline-hidden transition-colors disabled:opacity-50';
const mainButton =
  'min-h-11 px-4 rounded-xl bg-purple-600 hover:bg-purple-700 text-white text-xs font-bold whitespace-nowrap transition-colors disabled:opacity-50';

/** onChanged() reloads categories and dishes on the page behind. */
export default function CategoryModal({ categories, onClose, onChanged }) {
  const [added, setAdded] = useState(EMPTY);
  const [edited, setEdited] = useState(null); // copy of the category being edited
  const [deletingId, setDeletingId] = useState(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const nameInput = useRef(null);

  const run = async (action, reset) => {
    setSaving(true);
    setError('');
    try {
      await action();
      reset();
      nameInput.current?.focus(); // the pressed button is gone or disabled
    } catch (err) {
      setError(err.message);
    }
    setSaving(false);
    onChanged(); // after a refusal too: another admin may have changed the list
  };

  const handleAdd = (e) => {
    e.preventDefault();
    run(() => menuApi.createCategory(added), () => setAdded(EMPTY));
  };

  const handleEdit = (e) => {
    e.preventDefault();
    const { id, name, description, icon } = edited;
    run(() => menuApi.updateCategory(id, { name, description, icon }), () => setEdited(null));
  };

  return (
    <dialog
      ref={openModal}
      onKeyDown={(e) => e.key === 'Escape' && saving && e.preventDefault()}
      onClose={onClose}
      aria-labelledby="category-title"
      className="m-auto w-[calc(100%-2rem)] max-w-2xl max-h-[calc(100dvh-2rem)] overflow-y-auto bg-white rounded-2xl shadow-2xl border border-slate-200 p-5 text-left backdrop:bg-slate-950/60"
    >
      <div className="space-y-4">
        <div className="flex items-center justify-between gap-3">
          <h2 id="category-title" className="font-bold text-base text-slate-900">Danh mục món</h2>
          <button type="button" disabled={saving} onClick={(e) => e.currentTarget.closest('dialog').close()} className={plainButton}>
            Đóng
          </button>
        </div>

        {error && (
          <p role="alert" className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm">{error}</p>
        )}

        <form onSubmit={handleAdd} className="grid gap-3 sm:grid-cols-[1fr_1fr_auto] items-end text-xs font-semibold text-slate-700">
          <label className="space-y-1">
            Tên danh mục mới *
            <input
              ref={nameInput}
              required
              maxLength={100}
              value={added.name}
              onChange={(e) => setAdded({ ...added, name: e.target.value })}
              className={inputClass}
            />
          </label>
          <label className="space-y-1">
            Mô tả
            <input
              maxLength={255}
              value={added.description}
              onChange={(e) => setAdded({ ...added, description: e.target.value })}
              className={inputClass}
            />
          </label>
          <button type="submit" disabled={saving} className={mainButton}>Thêm</button>
        </form>

        <ul className="divide-y divide-slate-200 border-y border-slate-200">
          {categories.map((c) => (
            <li key={c.id} className="py-3">
              {edited?.id === c.id ? (
                <form onSubmit={handleEdit} className="grid gap-2 sm:grid-cols-[1fr_1fr_auto_auto]">
                  <input
                    autoFocus
                    required
                    maxLength={100}
                    aria-label={`Tên mới của ${c.name}`}
                    value={edited.name}
                    onChange={(e) => setEdited({ ...edited, name: e.target.value })}
                    className={inputClass}
                  />
                  <input
                    maxLength={255}
                    aria-label={`Mô tả của ${c.name}`}
                    placeholder="Mô tả"
                    value={edited.description || ''}
                    onChange={(e) => setEdited({ ...edited, description: e.target.value })}
                    className={inputClass}
                  />
                  <button type="submit" disabled={saving} className={mainButton}>Lưu</button>
                  <button type="button" disabled={saving} onClick={() => setEdited(null)} className={plainButton}>Bỏ</button>
                </form>
              ) : (
                <div className="flex flex-wrap items-center gap-2">
                  <div className="flex-1 min-w-40">
                    <p className="font-bold text-sm text-slate-900 wrap-anywhere">{c.name}</p>
                    <p className="text-xs text-slate-600 wrap-anywhere">
                      {c.itemCount} món{c.description && `, ${c.description}`}
                    </p>
                  </div>
                  {deletingId === c.id ? (
                    <>
                      <span className="text-xs font-semibold text-rose-800">Xóa {c.name}?</span>
                      <button
                        type="button"
                        disabled={saving}
                        onClick={() => run(() => menuApi.deleteCategory(c.id), () => setDeletingId(null))}
                        className="min-h-11 px-4 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold whitespace-nowrap transition-colors disabled:opacity-50"
                      >
                        Xóa hẳn
                      </button>
                      <button type="button" autoFocus disabled={saving} onClick={() => setDeletingId(null)} className={plainButton}>
                        Giữ lại
                      </button>
                    </>
                  ) : (
                    <>
                      <button type="button" disabled={saving} onClick={() => setEdited(c)} aria-label={`Sửa ${c.name}`} className={plainButton}>
                        Sửa
                      </button>
                      <button
                        type="button"
                        disabled={saving || c.itemCount > 0}
                        onClick={() => setDeletingId(c.id)}
                        aria-label={`Xóa ${c.name}`}
                        className={plainButton}
                      >
                        Xóa
                      </button>
                    </>
                  )}
                </div>
              )}
            </li>
          ))}
        </ul>
        <p className="text-xs text-slate-600">Chỉ xóa được danh mục không còn món. Hãy sửa món để chuyển sang danh mục khác trước.</p>
      </div>
    </dialog>
  );
}
