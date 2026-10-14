import { ArrowRight } from "lucide-react";
import { Link } from "react-router-dom";

const columns = [
  ["Mua sắm", [["Sản phẩm", "/san-pham"], ["Giày nam", "/san-pham?gioi-tinh=nam"], ["Giày nữ", "/san-pham?gioi-tinh=nu"], ["Sản phẩm mới", "/san-pham?sap-xep=moi"]]],
  ["Hỗ trợ", [["Liên hệ", "#"], ["Hướng dẫn mua hàng", "#"], ["Đổi trả", "#"], ["Câu hỏi thường gặp", "#"]]],
  ["SOLEVA", [["Giới thiệu", "#"], ["Chính sách", "#"], ["Điều khoản", "#"], ["Tuyển dụng", "#"]]],
  ["Theo dõi", [["Instagram", "#"], ["TikTok", "#"], ["Facebook", "#"]]],
] as const;

export function Footer() {
  return (
    <footer className="site-footer">
      <div className="shell footer-grid">
        <div className="footer-brand">
          <div className="brand">SOLEVA</div>
          <p className="body-copy mt-4 text-sm">Giày cho chuyển động thật, được chọn theo cách của bạn.</p>
          <form className="newsletter">
            <label className="sr-only" htmlFor="newsletter-email">Email nhận tin</label>
            <input id="newsletter-email" type="email" placeholder="Email của bạn" />
            <button type="submit" aria-label="Đăng ký nhận tin"><ArrowRight size={19} aria-hidden="true" /></button>
          </form>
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
