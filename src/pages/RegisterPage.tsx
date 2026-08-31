import { AuthForm } from "@/components/store/auth-form";
import { CategoryMedia } from "@/components/store/product-media";

export default function RegisterPage() { return <div className="auth-layout register-layout"><div className="auth-image"><CategoryMedia index={1} alt="Phong cách giày thể thao nữ SOLEVA" /><div><strong>YOUR PACE. YOUR FORM.</strong><span>SOLEVA / STUDIO SERIES</span></div></div><AuthForm mode="register" /></div>; }
