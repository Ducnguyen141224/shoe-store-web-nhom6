import { Link } from "react-router-dom";

const columns = [
  ["Mua sắm", [["Sản phẩm", "/san-pham"], ["Giày nam", "/san-pham?gioi-tinh=nam"], ["Giày nữ", "/san-pham?gioi-tinh=nu"], ["Sản phẩm mới", "/san-pham?sap-xep=moi"]]],
  ["Hỗ trợ", [["Giỏ hàng", "/gio-hang"], ["Đơn hàng", "/tai-khoan/don-hang"], ["Yêu thích", "/yeu-thich"]]],
  ["Tài khoản", [["Hồ sơ", "/tai-khoan"], ["Đổi mật khẩu", "/tai-khoan/mat-khau"], ["Đổi email", "/tai-khoan/email"]]],
] as const;

export function Footer() {
  return (
    <footer className="site-footer">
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
      </div>
      <div className="shell footer-bottom"><span>© 2026 SOLEVA. Dữ liệu sản phẩm dùng cho mục đích minh họa.</span><span>Việt Nam · VND</span></div>
    </footer>
  );
}
