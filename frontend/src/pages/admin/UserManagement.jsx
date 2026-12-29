import React, { useState, useEffect, useCallback, useRef } from 'react';
import { UsersRound, Plus } from 'lucide-react';
import { userApi } from '../../api/userApi';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';

const ROLES = { ROLE_STAFF: 'Nhân viên', ROLE_KITCHEN: 'Bếp', ROLE_ADMIN: 'Quản lý' };
const EMPTY = { username: '', password: '', fullName: '', phone: '', email: '', role: 'ROLE_STAFF' };
const TITLES = {
  create: 'Thêm tài khoản',
  edit: 'Sửa tài khoản',
  password: 'Đặt lại mật khẩu',
  lock: 'Khóa tài khoản',
};
const SUBMIT = { create: 'Thêm tài khoản', edit: 'Lưu thay đổi', password: 'Đặt mật khẩu mới', lock: 'Khóa tài khoản' };

const inputClass =
  'mt-1 w-full min-h-11 px-3 text-sm font-normal text-slate-900 bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden disabled:bg-slate-100 disabled:text-slate-600';
const rowButton =
  'min-h-11 px-3 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold whitespace-nowrap focus-visible:ring-2 focus-visible:ring-purple-500 focus-visible:outline-hidden transition-colors disabled:opacity-50';

export default function UserManagement() {
  const { user: me, rename } = useAuth();
  const { showToast } = useToast();
  const [users, setUsers] = useState(null); // null until loaded
  const [loadError, setLoadError] = useState('');
  const [mode, setMode] = useState(null); // create, edit, password or lock
  const [target, setTarget] = useState(null);
  const [form, setForm] = useState(EMPTY);
  const [showPassword, setShowPassword] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const dialog = useRef(null); // closing the element itself gives focus back to the button that opened it

  // Stable, so it runs once when the dialog appears and a later render cannot reopen it while it is closing
  const openDialog = useCallback((el) => {
    dialog.current = el;
    if (el && !el.open) el.showModal();
  }, []);

  const load = useCallback(
    () =>
      userApi
        .getUsers()
        .then((data) => {
          setUsers(data || []);
          setLoadError('');
        })
        .catch((err) => setLoadError(err.message)),
    []
  );

  useEffect(() => {
    load();
  }, [load]);

  const isMe = (u) => u?.username === me?.username;

  const open = (nextMode, u = null) => {
    setMode(nextMode);
    setTarget(u);
    setForm(u ? { ...EMPTY, fullName: u.fullName, phone: u.phone || '', email: u.email || '', role: u.role } : EMPTY);
    setShowPassword(false);
    setError('');
  };

  const run = async (action, message) => {
    setSaving(true);
    setError('');
    try {
      await action();
      dialog.current?.focus(); // the disabled button lost focus, and only a focused dialog gives it back
      dialog.current?.close();
      showToast(message, 'success');
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    const { username, password, ...profile } = form;
    if (mode === 'create') run(() => userApi.createUser(form), `Đã tạo tài khoản ${username.trim()}`);
    if (mode === 'edit') {
      // Send the role only when it was changed here: this list may be older than another admin's change
      const role = profile.role === target.role ? null : profile.role;
      run(async () => {
        const saved = await userApi.updateUser(target.id, { ...profile, role });
        if (isMe(target)) rename(saved.fullName);
      }, `Đã lưu ${profile.fullName}`);
    }
    if (mode === 'password') run(() => userApi.resetPassword(target.id, password), `Đã đặt mật khẩu mới cho ${target.fullName}`);
    if (mode === 'lock') run(() => userApi.setActive(target.id, false), `Đã khóa ${target.fullName}`);
  };

  const unlock = async (u) => {
    try {
      await userApi.setActive(u.id, true);
      showToast(`Đã mở khóa ${u.fullName}`, 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
    load();
  };

  const field = (name, label, props) => (
    <label className="block text-xs font-semibold text-slate-700">
      {label}
      <input
        value={form[name]}
        onChange={(e) => setForm({ ...form, [name]: e.target.value })}
        className={inputClass}
        {...props}
      />
    </label>
  );

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6 text-left">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-200 pb-5">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <UsersRound className="w-6 h-6 text-purple-600" aria-hidden="true" />
            Tài Khoản Nhân Viên
          </h1>
          <p className="text-xs text-slate-600 mt-0.5">Người nghỉ việc thì khóa tài khoản, lịch sử đơn hàng vẫn giữ tên họ</p>
        </div>
        <button
          type="button"
          onClick={() => open('create')}
          className="min-h-11 px-4 bg-purple-600 hover:bg-purple-700 text-white rounded-xl text-xs font-bold shadow-md shadow-purple-600/20 flex items-center gap-1.5 transition-colors self-start"
        >
          <Plus className="w-4 h-4" aria-hidden="true" /> Thêm tài khoản
        </button>
      </div>

      {loadError && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-3 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm">
          Không tải được danh sách tài khoản: {loadError}
          <button type="button" onClick={load} className={rowButton}>Thử lại</button>
        </div>
      )}

      {users === null ? (
        !loadError && <p className="py-16 text-center text-slate-600 text-sm">Đang tải tài khoản...</p>
      ) : (
        <div className="bg-white rounded-3xl border border-slate-200 shadow-xs overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-slate-600 font-bold border-b border-slate-200">
              <tr>
                <th className="p-4">Họ tên</th>
                <th className="p-4">Tên đăng nhập</th>
                <th className="p-4">Vai trò</th>
                <th className="p-4">Trạng thái</th>
                <th className="p-4">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="p-4 font-bold text-sm text-slate-900 min-w-40">
                    {u.fullName}{isMe(u) && ' (bạn)'}
                  </td>
                  <td className="p-4 text-slate-700">{u.username}</td>
                  <td className="p-4 text-slate-700 whitespace-nowrap">{ROLES[u.role] || 'Khách hàng'}</td>
                  <td className="p-4">
                    <span
                      className={`px-2 py-1 rounded-lg font-bold whitespace-nowrap ${
                        u.active ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-800'
                      }`}
                    >
                      {u.active ? 'Hoạt động' : 'Đã khóa'}
                    </span>
                  </td>
                  <td className="p-4">
                    <div className="flex gap-2">
                      <button type="button" onClick={() => open('edit', u)} aria-label={`Sửa ${u.fullName}`} className={rowButton}>
                        Sửa
                      </button>
                      <button type="button" onClick={() => open('password', u)} aria-label={`Đặt lại mật khẩu ${u.fullName}`} className={rowButton}>
                        Mật khẩu
                      </button>
                      {!isMe(u) && (
                        <button
                          type="button"
                          onClick={() => (u.active ? open('lock', u) : unlock(u))}
                          aria-label={`${u.active ? 'Khóa' : 'Mở khóa'} ${u.fullName}`}
                          className={rowButton}
                        >
                          {u.active ? 'Khóa' : 'Mở khóa'}
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {mode && (
        <dialog
          ref={openDialog}
          // Not onCancel: Chrome lets a second Escape through and the error would be lost
          onKeyDown={(e) => e.key === 'Escape' && saving && e.preventDefault()}
          onClose={() => setMode(null)}
          tabIndex={-1}
          aria-labelledby="account-dialog-title"
          className="m-auto w-[calc(100%-2rem)] max-w-md max-h-[calc(100dvh-2rem)] overflow-y-auto bg-white rounded-2xl shadow-2xl border border-slate-200 p-5 text-left backdrop:bg-slate-950/60"
        >
          <form onSubmit={handleSubmit} className="space-y-4">
            <h2 id="account-dialog-title" className="font-bold text-base text-slate-900">
              {TITLES[mode]}{target && `: ${target.fullName}`}
            </h2>

            {error && (
              <p role="alert" className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm">{error}</p>
            )}

            {mode === 'lock' && (
              <p className="text-sm text-slate-700">
                {target.fullName} sẽ bị đăng xuất ngay trên mọi máy và không đăng nhập lại được đến khi bạn mở khóa.
              </p>
            )}

            {(mode === 'create' || mode === 'edit') && (
              <>
                {field('fullName', 'Họ tên *', { required: true, maxLength: 100, autoFocus: true })}
                {mode === 'create' && field('username', 'Tên đăng nhập *', { required: true, maxLength: 50, autoComplete: 'off' })}
                <label className="block text-xs font-semibold text-slate-700">
                  Vai trò *
                  <select
                    value={form.role}
                    disabled={isMe(target)}
                    onChange={(e) => setForm({ ...form, role: e.target.value })}
                    className={inputClass}
                  >
                    {!ROLES[form.role] && <option value={form.role}>Khách hàng</option>}
                    {Object.entries(ROLES).map(([value, label]) => (
                      <option key={value} value={value}>{label}</option>
                    ))}
                  </select>
                </label>
                {isMe(target) && <p className="text-xs text-slate-600">Bạn không tự đổi vai trò của mình được.</p>}
                {field('phone', 'Số điện thoại', { type: 'tel', maxLength: 20 })}
                {field('email', 'Email', { type: 'email', maxLength: 100 })}
              </>
            )}

            {(mode === 'create' || mode === 'password') && (
              <div>
                {field('password', mode === 'create' ? 'Mật khẩu *' : 'Mật khẩu mới *', {
                  type: showPassword ? 'text' : 'password',
                  required: true,
                  maxLength: 64,
                  autoComplete: 'new-password',
                  autoFocus: mode === 'password',
                  'aria-describedby': 'password-rule',
                })}
                <p id="password-rule" className="mt-1 text-xs text-slate-600">Từ 8 đến 64 ký tự</p>
                <label className="min-h-11 inline-flex items-center gap-2 text-xs font-semibold text-slate-700">
                  <input
                    type="checkbox"
                    checked={showPassword}
                    onChange={(e) => setShowPassword(e.target.checked)}
                    className="w-5 h-5 accent-purple-600"
                  />
                  Hiện mật khẩu
                </label>
                {mode === 'password' && (
                  <p className="p-3 rounded-xl bg-amber-100 text-amber-900 text-xs font-semibold">
                    {isMe(target)
                      ? 'Bạn sẽ bị đăng xuất trên mọi máy, gồm cả máy này, rồi đăng nhập lại bằng mật khẩu mới.'
                      : 'Báo mật khẩu mới trực tiếp cho nhân viên. Các máy đang đăng nhập sẽ bị đăng xuất.'}
                  </p>
                )}
              </div>
            )}

            <div className="flex justify-end gap-2 pt-3 border-t border-slate-100">
              <button type="button" disabled={saving} onClick={() => dialog.current?.close()} className={rowButton}>
                Bỏ qua
              </button>
              <button
                type="submit"
                disabled={saving}
                className={`min-h-11 px-4 rounded-xl text-white text-xs font-bold transition-colors disabled:opacity-50 ${
                  mode === 'lock' ? 'bg-rose-600 hover:bg-rose-700' : 'bg-purple-600 hover:bg-purple-700'
                }`}
              >
                {SUBMIT[mode]}
              </button>
            </div>
          </form>
        </dialog>
      )}
    </div>
  );
}
