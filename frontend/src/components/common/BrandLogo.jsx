import React, { useId } from 'react';
import { Link } from 'react-router-dom';

/**
 * BrandLogo — Component nhận diện thương hiệu Golden Spoon dùng chung cho cả 3 phân hệ
 * & mẫu in hóa đơn thanh toán (Receipt).
 *
 * @param {string}  to        - Đường dẫn điều hướng khi click (mặc định '/')
 * @param {'sm'|'md'|'lg'} size - Kích thước biểu tượng
 * @param {boolean} showText  - Hiển thị tên thương hiệu kèm subtitle
 * @param {string}  subtitle  - Dòng chữ phụ bên dưới tên thương hiệu
 * @param {'light'|'dark'} theme - 'light' cho nền sáng (Navbar), 'dark' cho nền tối (Footer)
 * @param {boolean} asLink    - Bọc trong <Link> hay thẻ <div> tĩnh (dùng cho hóa đơn in / modal)
 * @param {string}  className - Class bổ sung (ví dụ căn giữa khi in hóa đơn)
 */
export default function BrandLogo({
  to = '/',
  size = 'md',
  showText = true,
  subtitle = 'Ẩm Thực & Quản Trị',
  theme = 'light',
  asLink = true,
  className = '',
}) {
  const gradId = useId();
  const sizeClasses = {
    sm: 'h-8 w-10',
    md: 'h-10 w-12',
    lg: 'h-14 w-16',
  };

  const titleSizeClasses = {
    sm: 'text-base',
    md: 'text-xl',
    lg: 'text-2xl',
  };

  const titleColor =
    theme === 'dark'
      ? 'text-amber-400 group-hover:text-amber-300'
      : 'text-slate-900 group-hover:text-amber-600';

  const subtitleColor =
    theme === 'dark' ? 'text-slate-400' : 'text-amber-600';

  const content = (
    <>
      <div
        className={`${sizeClasses[size] || sizeClasses.md} flex items-center justify-center rounded-xl bg-slate-950 px-1.5 shadow-md shadow-amber-500/15 border border-amber-500/30 transition-transform group-hover:scale-105 print:filter print:grayscale shrink-0`}
        aria-hidden="true"
      >
        {/* Vector chiếc thìa vàng uốn lượn tách nền chuẩn theo thiết kế Golden Spoon */}
        <svg
          viewBox="0 0 120 56"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          className="w-full h-full"
        >
          <defs>
            <linearGradient id={gradId} x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="#FDE68A" />
              <stop offset="45%" stopColor="#F59E0B" />
              <stop offset="100%" stopColor="#B45309" />
            </linearGradient>
          </defs>
          {/* Thân thìa trên kéo dài sang bầu thìa */}
          <path
            d="M14 23C10 23 7 25.5 7 28.5C7 31.5 10 34 14 34C29 34 48 33 63 27.5C70 25 74.5 19.5 81 15.5C86.5 12 94.5 11.5 101.5 14C108.5 16.5 113 22 113 28C113 34 108.5 39.5 101.5 42C94.5 44.5 86.5 44 81 40.5C75.5 37 72.5 32.5 66.5 31.5C63.5 31 60.5 31.8 58 33"
            stroke={`url(#${gradId})`}
            strokeWidth="4.2"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          {/* Nét giao thoa ở cổ cán thìa */}
          <path
            d="M14 23C28 23 44 25 56 24.5C59 24.3 61.5 23.7 63.5 22.8"
            stroke={`url(#${gradId})`}
            strokeWidth="3.8"
            strokeLinecap="round"
          />
          {/* Ánh sáng phản chiếu trong lòng bầu thìa */}
          <path
            d="M78 22.5C83 18 92 17.5 99 20C103 21.5 105.5 24 106.5 26.5"
            stroke={`url(#${gradId})`}
            strokeWidth="3.2"
            strokeLinecap="round"
            opacity="0.9"
          />
        </svg>
      </div>

      {showText && (
        <div className="flex flex-col text-left">
          <span
            className={`font-display ${titleSizeClasses[size] || titleSizeClasses.md} font-bold tracking-tight leading-tight transition-colors ${titleColor}`}
          >
            Golden Spoon
          </span>
          {subtitle && (
            <span
              className={`block text-[10px] uppercase tracking-wider font-semibold -mt-0.5 ${subtitleColor}`}
            >
              {subtitle}
            </span>
          )}
        </div>
      )}
    </>
  );

  if (!asLink) {
    return (
      <div className={`inline-flex items-center gap-2.5 group ${className}`}>
        {content}
      </div>
    );
  }

  return (
    <Link
      to={to}
      aria-label="Golden Spoon Trang chủ"
      className={`inline-flex items-center gap-2.5 group ${className}`}
    >
      {content}
    </Link>
  );
}
