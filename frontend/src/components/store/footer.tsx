import { Link } from "react-router-dom";
import { NewsletterForm } from "@/components/store/newsletter-form";

const columns = [
  ["Mua sắm", [["Sản phẩm", "/san-pham"], ["Giày nam", "/san-pham?gioi-tinh=nam"], ["Giày nữ", "/san-pham?gioi-tinh=nu"], ["Sản phẩm mới", "/san-pham?sap-xep=moi"]]],
  ["Hỗ trợ", [["Liên hệ", "/lien-he"], ["Hướng dẫn size", "/chinh-sach/size-guide"], ["Đổi trả", "/chinh-sach/returns"], ["Giao hàng", "/chinh-sach/shipping"]]],
  ["SOLEVA", [["Giới thiệu", "/chinh-sach/about"], ["Bảo mật", "/chinh-sach/privacy"], ["Điều khoản", "/chinh-sach/terms"]]],
  ["Tài khoản", [["Hồ sơ", "/tai-khoan"], ["Đơn hàng", "/tai-khoan/don-hang"], ["Yêu thích", "/yeu-thich"]]],
] as const;

export function Footer() {
  return (
    <footer className="site-footer">
      <div className="shell footer-grid">
        <div className="footer-brand">
          <div className="brand">SOLEVA</div>
          <p className="body-copy mt-4 text-sm">Giày cho chuyển động thật, được chọn theo cách của bạn.</p>
          <NewsletterForm />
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
