import { NeumorphicAuth } from "@/components/store/neumorphic-auth";
import { useLocation } from "react-router-dom";

export default function AuthPage() {
  const location = useLocation();
  const defaultMode = location.pathname.includes("dang-ky") ? "register" : "login";
  return <NeumorphicAuth key={defaultMode} defaultMode={defaultMode} />;
}
