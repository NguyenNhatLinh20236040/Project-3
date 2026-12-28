import React, { useState, useEffect } from 'react';
import { X, QrCode, CheckCircle, Copy, Check } from 'lucide-react';

export default function VietQrModal({ isOpen, onClose, amount, orderNumber, onConfirmPayment }) {
  const [copiedKey, setCopiedKey] = useState('');

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const formattedAmount = Number(amount || 0).toLocaleString('vi-VN');
  const memo = `THANH TOAN ${orderNumber || 'DON HANG'}`;
  const accountNo = '0988888888';
  
  // Real dynamic VietQR image url from vietqr.io (or placeholder qr)
  const qrUrl = `https://api.vietqr.io/image/970422-${accountNo}-compact2.png?amount=${amount}&addInfo=${encodeURIComponent(memo)}&accountName=NHA%20HANG%20GOLDEN%20SPOON`;

  const handleCopy = (key, text) => {
    if (navigator?.clipboard?.writeText) {
      navigator.clipboard.writeText(String(text));
    }
    setCopiedKey(key);
    setTimeout(() => setCopiedKey(''), 1800);
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="vietqr-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in"
    >
      <div className="bg-white rounded-2xl shadow-2xl w-full max-w-sm overflow-hidden border border-slate-100 text-center">
        {/* Header */}
        <div className="px-5 py-3.5 bg-blue-600 text-white flex items-center justify-between">
          <div className="flex items-center gap-2">
            <QrCode className="w-5 h-5" />
            <h3 id="vietqr-modal-title" className="font-bold text-sm">Chuyển Khoản Ngân Hàng (VietQR)</h3>
          </div>
          <button 
            onClick={onClose}
            aria-label="Đóng"
            className="min-w-9 min-h-9 p-1.5 rounded-lg text-blue-100 hover:text-white hover:bg-white/10 transition-colors flex items-center justify-center"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Content */}
        <div className="p-6 space-y-4">
          <div className="p-3 bg-slate-50 border border-slate-200 rounded-xl inline-block shadow-inner">
            <img
              src={qrUrl}
              alt="VietQR Payment"
              className="w-52 h-52 object-contain mx-auto rounded-lg"
              onError={(e) => {
                // Fallback to placeholder if offline
                e.target.src = 'https://api.qrserver.com/v1/create-qr-code/?size=250x250&data=' + encodeURIComponent(memo + ' - ' + amount);
              }}
            />
          </div>

          <div className="space-y-1 text-xs">
            <p className="text-slate-500 font-medium">Số tiền cần thanh toán:</p>
            <div className="flex items-center justify-center gap-2">
              <p className="text-xl font-extrabold text-blue-600 tabular-nums">{formattedAmount} đ</p>
              <button
                type="button"
                onClick={() => handleCopy('amount', amount || 0)}
                className="px-2 py-1 rounded-lg bg-blue-50 hover:bg-blue-100 text-blue-700 text-[11px] font-semibold inline-flex items-center gap-1 transition-colors"
                title="Sao chép số tiền"
              >
                {copiedKey === 'amount' ? <Check className="w-3 h-3 text-emerald-600" /> : <Copy className="w-3 h-3" />}
                {copiedKey === 'amount' ? 'Đã chép' : 'Copy'}
              </button>
            </div>
          </div>

          <div className="p-3 bg-blue-50/80 border border-blue-200/60 rounded-xl text-left text-xs space-y-2">
            <div className="flex justify-between items-center">
              <span className="text-slate-500">Ngân hàng:</span>
              <span className="font-bold text-slate-800">MB Bank (Quân Đội)</span>
            </div>
            <div className="flex justify-between items-center">
              <span className="text-slate-500">Số tài khoản:</span>
              <div className="flex items-center gap-1.5">
                <span className="font-mono font-bold text-slate-800">0988 888 888</span>
                <button
                  type="button"
                  onClick={() => handleCopy('account', accountNo)}
                  className="px-1.5 py-0.5 rounded bg-white hover:bg-blue-100 border border-blue-200 text-blue-700 text-[10px] font-semibold inline-flex items-center gap-1 transition-colors"
                  title="Sao chép số tài khoản"
                >
                  {copiedKey === 'account' ? <Check className="w-2.5 h-2.5 text-emerald-600" /> : <Copy className="w-2.5 h-2.5" />}
                  {copiedKey === 'account' ? 'Đã chép' : 'Copy'}
                </button>
              </div>
            </div>
            <div className="flex justify-between items-center">
              <span className="text-slate-500">Chủ tài khoản:</span>
              <span className="font-bold text-slate-800">NHÀ HÀNG GOLDEN SPOON</span>
            </div>
            <div className="flex justify-between items-center gap-2">
              <span className="text-slate-500 shrink-0">Nội dung CK:</span>
              <div className="flex items-center gap-1.5 min-w-0">
                <span className="font-mono font-bold text-blue-700 truncate">{memo}</span>
                <button
                  type="button"
                  onClick={() => handleCopy('memo', memo)}
                  className="px-1.5 py-0.5 rounded bg-white hover:bg-blue-100 border border-blue-200 text-blue-700 text-[10px] font-semibold inline-flex items-center gap-1 shrink-0 transition-colors"
                  title="Sao chép nội dung chuyển khoản"
                >
                  {copiedKey === 'memo' ? <Check className="w-2.5 h-2.5 text-emerald-600" /> : <Copy className="w-2.5 h-2.5" />}
                  {copiedKey === 'memo' ? 'Đã chép' : 'Copy'}
                </button>
              </div>
            </div>
          </div>

          <button
            onClick={() => {
              if (onConfirmPayment) onConfirmPayment();
              onClose();
            }}
            className="min-h-11 w-full py-2.5 bg-emerald-600 hover:bg-emerald-700 active:scale-95 text-white rounded-xl text-xs font-bold shadow-md shadow-emerald-600/20 flex items-center justify-center gap-1.5 transition-all"
          >
            <CheckCircle className="w-4 h-4" />
            Xác Nhận Khách Đã Chuyển Khoản
          </button>
        </div>
      </div>
    </div>
  );
}
