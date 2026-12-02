import { Phone } from "lucide-react";
import { useId } from "react";
import { Link } from "react-router-dom";

import "./store-footer.css";

const columns = [
  ["Mua sắm", [["Sản phẩm", "/san-pham"], ["Giày nam", "/san-pham?gioi-tinh=nam"], ["Giày nữ", "/san-pham?gioi-tinh=nu"], ["Sản phẩm giảm giá", "/san-pham?giam-gia=true"]]],
  ["Hỗ trợ", [["Giỏ hàng", "/gio-hang"], ["Đơn hàng", "/tai-khoan/don-hang"], ["Yêu thích", "/yeu-thich"]]],
  ["Tài khoản", [["Hồ sơ", "/tai-khoan"], ["Đổi mật khẩu", "/tai-khoan/mat-khau"], ["Đổi email", "/tai-khoan/email"]]],
] as const;

const CONTACT = {
  hotlineDisplay: "0949 276 795",
  hotlineHref: "tel:0949276795",
  zaloHref: "https://zalo.me/0949276795",
  messengerHref: "https://m.me/VanNam2503",
} as const;

function ZaloIcon() {
  const maskId = useId();
  return (
    <svg viewBox="0 0 48 48" width="23" height="23" fill="none" aria-hidden="true">
      <defs>
        <mask id={maskId}>
          <rect width="48" height="48" fill="white" />
          <path
            d="M8.2 17.2 H15.4 L8.2 27.4 H15.4 M25.65 20.95 V27.4 M29.6 16.6 V27.4"
            stroke="black"
            strokeWidth="2.3"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <circle cx="22.5" cy="24.1" r="3.15" stroke="black" strokeWidth="2.3" />
          <circle cx="36.7" cy="24.1" r="3.15" stroke="black" strokeWidth="2.3" />
        </mask>
      </defs>
      <path
        fill="currentColor"
        mask={`url(#${maskId})`}
        d="M13 4 H35 C40.52 4 45 8.48 45 14 V30 C45 35.52 40.52 40 35 40 H15.8 L8.4 44.2 C7.3 44.8 6 43.9 6.2 42.6 L7.1 38.4 C4.6 36.5 3 33.4 3 30 V14 C3 8.48 7.48 4 13 4 Z"
      />
    </svg>
  );
}

function MessengerIcon() {
  return (
    <svg viewBox="0 0 24 24" width="22" height="22" fill="none" aria-hidden="true">
      <path
        fill="currentColor"
        fillRule="evenodd"
        clipRule="evenodd"
        d="M12 2C6.36 2 2 6.13 2 11.7c0 2.91 1.19 5.44 3.14 7.17.16.14.26.35.27.57l.05 1.78c.02.57.61.94 1.13.71l1.98-.87c.17-.08.36-.09.54-.04.9.25 1.87.38 2.89.38 5.64 0 10-4.13 10-9.7C22 6.13 17.64 2 12 2Zm5.98 7.45-2.93 4.65c-.47.74-1.47.92-2.17.4l-2.34-1.75a.6.6 0 0 0-.72 0l-3.16 2.4c-.42.32-.97-.18-.69-.63l2.93-4.65c.47-.74 1.47-.92 2.17-.4l2.34 1.75a.6.6 0 0 0 .72 0l3.16-2.4c.42-.32.97.18.69.63Z"
      />
    </svg>
  );
}

export function Footer() {
  return (
    <footer className="site-footer store-footer">
      <div className="shell footer-grid">
        <div className="footer-brand">
          <div className="brand">SOLEVA</div>
          <p className="body-copy mt-4 text-sm">Giày cho chuyển động thật, được chọn theo cách của bạn.</p>
        </div>
        {columns.map(([title, items]) => (
          <div className="footer-column" key={title}>
            <h2>{title}</h2>
            {items.map(([label, href]) => <Link to={href} key={label}>{label}</Link>)}
          </div>
        ))}
        <div className="footer-column footer-contact">
          <h2>Liên hệ</h2>
          <div className="footer-hotline">
            <span className="footer-hotline-icon" aria-hidden="true">
              <Phone size={17} strokeWidth={1.9} />
            </span>
            <div className="footer-hotline-body">
              <span className="footer-hotline-label">Hotline</span>
              <a className="footer-hotline-number" href={CONTACT.hotlineHref}>
                {CONTACT.hotlineDisplay}
              </a>
            </div>
          </div>
          <div className="footer-socials" aria-label="Kênh liên hệ trực tuyến">
            <a
              className="footer-social-link footer-social-zalo"
              href={CONTACT.zaloHref}
              target="_blank"
              rel="noopener noreferrer"
              aria-label="Nhắn tin qua Zalo"
              title="Nhắn tin qua Zalo"
            >
              <ZaloIcon />
            </a>
            <a
              className="footer-social-link footer-social-messenger"
              href={CONTACT.messengerHref}
              target="_blank"
              rel="noopener noreferrer"
              aria-label="Nhắn tin qua Messenger"
              title="Nhắn tin qua Messenger"
            >
              <MessengerIcon />
            </a>
          </div>
        </div>
      </div>
      <div className="shell footer-bottom"><span>© 2026 SOLEVA. Dữ liệu sản phẩm dùng cho mục đích minh họa.</span><span>Việt Nam · VND</span></div>
    </footer>
  );
}
