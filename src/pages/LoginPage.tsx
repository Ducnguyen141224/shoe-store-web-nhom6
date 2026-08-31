import { AuthForm } from "@/components/store/auth-form";
import { CategoryMedia } from "@/components/store/product-media";

export default function LoginPage() { return <div className="auth-layout"><div className="auth-image"><CategoryMedia index={0} alt="Phong cách giày thể thao nam SOLEVA" /><div><strong>MOVE IN YOUR OWN WAY</strong><span>SOLEVA / CITY SERIES</span></div></div><AuthForm mode="login" /></div>; }
