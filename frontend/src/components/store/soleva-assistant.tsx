import { memo, useCallback, useEffect, useId, useLayoutEffect, useRef, useState, type FormEvent, type MouseEvent } from "react";
import { AnimatePresence, motion, useMotionValue, useReducedMotion, useSpring, useTransform } from "motion/react";
import * as Dialog from "@radix-ui/react-dialog";
import { Link } from "react-router-dom";
import { Camera, Plus, Trash2, X } from "lucide-react";
import { useAuth } from "@/components/store/auth-provider";
import { trackInteraction } from "@/services/interactions";
import type { AssistantChatRequest, AssistantChatResponse, AssistantProduct, AssistantConversation, AssistantConversationSummary } from "@/services/assistant";
import { ASSISTANT_IMAGE_ACCEPT, loadAssistantConversation, resetAssistantConversation, validateAssistantImage, uploadAssistantOutfitImage, listAssistantConversations, activateAssistantConversation, loadOlderAssistantMessages, deleteAssistantConversation } from "@/services/assistant";
import { useOutfitAttachment } from "@/hooks/use-outfit-attachment";
import { AssistantOutfitCard, AssistantOutfitPhoto, OutfitAttachButton, OutfitAttachmentPreview } from "@/components/store/assistant-outfit";
import { formatPrice } from "@/lib/format";
import { AssistantCartAction } from "@/components/store/assistant-cart-action";
import { AssistantOrderAction } from "@/components/store/assistant-order-action";
import { AssistantComparisonTable } from "@/components/store/assistant-comparison";
import { OPEN_SUPPORT_CHAT_EVENT } from "@/services/support-chat";

type MascotState = "idle" | "greeting" | "thinking" | "talking" | "happy";
type Message = { id: string; role: "user" | "assistant"; content: string; imageUrl?: string; products?: AssistantProduct[]; retrievalStatus?: AssistantChatResponse["retrievalStatus"]; cartProposal?: AssistantChatResponse["cartProposal"]; understandingStatus?: AssistantChatResponse["understandingStatus"]; orderSelection?: AssistantChatResponse["orderSelection"]; comparison?: AssistantChatResponse["comparison"]; outfit?: AssistantChatResponse["outfit"]; outfitImageId?: string | null; localImageUrl?: string };
type ChatbotProps = {
  /** Backend adapter: return the complete assistant reply. Keep API keys on the server. */
  onSend?: (request: AssistantChatRequest) => Promise<string | AssistantChatResponse>;
  showDemoControls?: boolean;
  initialGreeting?: string;
  onOpenChange?: (open: boolean) => void;
};
type MascotProps = { state?: MascotState; className?: string; label?: string };

const stateLabels: Record<MascotState, string> = {
  idle: "Đứng chờ", greeting: "Chào bạn", thinking: "Đang suy nghĩ", talking: "Đang trả lời", happy: "Vui vẻ",
};
const states: MascotState[] = ["idle", "greeting", "thinking", "talking", "happy"];
const initialMessage: Message = {
  id: "welcome", role: "assistant",
  content: "Chào bạn, mình là Sole! Bạn muốn tìm một đôi sneaker đi học, đi làm hay dạo phố? Cho mình biết ngân sách và size nhé.",
};
const focusClass = "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-black focus-visible:ring-offset-2";

let welcomeExpiresAt: number | null = null;
function dismissDocumentWelcome() { welcomeExpiresAt = 0; }

/** Inline SVG vinyl toy. Each instance has isolated gradient/filter IDs. */
export const SneakerMascot = memo(function SneakerMascot({ state = "idle", className = "", label = "Sole, trợ lý chọn sneaker" }: MascotProps) {
  const id = useId().replace(/:/g, "");
  const prefersReducedMotion = useReducedMotion();
  const [pageVisible, setPageVisible] = useState(() => typeof document === "undefined" || !document.hidden);
  const reduced = prefersReducedMotion || !pageVisible;
  const mx = useMotionValue(0), my = useMotionValue(0);
  const sx = useSpring(mx, { stiffness: 110, damping: 22 });
  const sy = useSpring(my, { stiffness: 110, damping: 22 });
  const bodyX = useTransform(sx, n => n * 2), bodyY = useTransform(sy, n => n * 1.5);
  const headX = useTransform(sx, n => n * 3), headY = useTransform(sy, n => n * 2);
  const faceX = useTransform(sx, n => n * 3), faceY = useTransform(sy, n => n * 2);
  const eyesX = useTransform(sx, n => n * 3), eyesY = useTransform(sy, n => n * 2);
  const headphonesX = useTransform(sx, n => n * 2);
  const sproutX = useTransform(sx, n => n * 4);
  const happyEyes = state === "greeting" || state === "happy";
  const loop = (duration: number) => ({ duration, repeat: reduced ? 0 : Infinity, ease: "easeInOut" as const });
  const paint = (name: string) => `url(#${id}-${name})`;

  useEffect(() => {
    const updateVisibility = () => setPageVisible(!document.hidden);
    document.addEventListener("visibilitychange", updateVisibility);
    return () => document.removeEventListener("visibilitychange", updateVisibility);
  }, []);

  function follow(event: MouseEvent<SVGSVGElement>) {
    if (reduced) return;
    const bounds = event.currentTarget.getBoundingClientRect();
    mx.set(((event.clientX - bounds.left) / bounds.width - 0.5) * 2);
    my.set(((event.clientY - bounds.top) / bounds.height - 0.5) * 2);
  }

  return <svg viewBox="0 0 320 360" role="img" aria-labelledby={`${id}-title`} className={className}
    onMouseMove={follow} onMouseLeave={() => { mx.set(0); my.set(0); }} xmlns="http://www.w3.org/2000/svg">
    <title id={`${id}-title`}>{label} — {stateLabels[state]}</title>
    <defs>
      <clipPath id={`${id}-eyelids`} clipPathUnits="userSpaceOnUse">
        <motion.rect x="110" width="100" initial={false}
          animate={reduced || happyEyes ? { y: 129, height: 30 } : { y: [129, 129, 143, 129], height: [30, 30, 2, 30] }}
          transition={reduced || happyEyes ? { duration: 0 } : { duration: 3.8, times: [0, 0.93, 0.96, 1], repeat: Infinity, ease: "easeInOut" }} />
      </clipPath>
      <radialGradient id={`${id}-porcelain`} cx="34%" cy="22%" r="85%">
        <stop offset="0" stopColor="#FFFFFF" /><stop offset="0.52" stopColor="#FFFFFF" />
        <stop offset="0.85" stopColor="#DCDCDC" /><stop offset="1" stopColor="#9B9B9B" />
      </radialGradient>
      <radialGradient id={`${id}-belly`} cx="37%" cy="30%" r="75%">
        <stop offset="0" stopColor="#FFFFFF" /><stop offset="0.65" stopColor="#F3F3F3" /><stop offset="1" stopColor="#B3B3B3" />
      </radialGradient>
      <radialGradient id={`${id}-eye`} cx="32%" cy="24%" r="80%">
        <stop offset="0" stopColor="#555555" /><stop offset="0.42" stopColor="#141414" /><stop offset="1" stopColor="#000000" />
      </radialGradient>
      <linearGradient id={`${id}-black`} x1="0" y1="0" x2="1" y2="1">
        <stop stopColor="#505050" /><stop offset="0.45" stopColor="#161616" /><stop offset="1" stopColor="#000000" />
      </linearGradient>
      <linearGradient id={`${id}-sole`} x1="0" y1="0" x2="0" y2="1">
        <stop stopColor="#FFFFFF" /><stop offset="1" stopColor="#BDBDBD" />
      </linearGradient>
      <linearGradient id={`${id}-face`} x1="0" y1="0" x2="0.8" y2="1">
        <stop stopColor="#FFFFFF" /><stop offset="1" stopColor="#EEEEEE" />
      </linearGradient>
      <filter id={`${id}-soft`} x="-35%" y="-35%" width="170%" height="185%" colorInterpolationFilters="sRGB">
        <feDropShadow dx="0" dy="3" stdDeviation="3" floodColor="#000000" floodOpacity="0.16" />
      </filter>
      <filter id={`${id}-ground`} x="-50%" y="-150%" width="200%" height="400%">
        <feGaussianBlur stdDeviation="5" />
      </filter>
      <pattern id={`${id}-stripes`} width="18" height="18" patternUnits="userSpaceOnUse" patternTransform="rotate(-35)">
        <rect width="18" height="18" fill="#FFFFFF" /><rect width="9" height="18" fill="#000000" />
      </pattern>
    </defs>

    <ellipse cx="160" cy="346" rx="54" ry="6" fill="#000000" opacity="0.09" filter={paint("ground")} />
    <motion.g initial={false} animate={reduced ? { y: 0 } : {
      y: state === "happy" ? [-8, -20, -8] : state === "greeting" ? [-7, -15, -7] : [-6, -13, -6],
    }} transition={loop(state === "happy" ? 1.8 : state === "greeting" ? 3 : 4.8)}>
      <motion.g style={{ x: bodyX, y: bodyY }} data-layer="body">
        <g data-layer="legs" fill={paint("porcelain")}>
          <rect x="112" y="276" width="36" height="37" rx="16" /><rect x="174" y="276" width="36" height="37" rx="16" />
        </g>
        <g data-layer="sneakers" filter={paint("soft")} stroke="#000000" strokeWidth="1.6" strokeLinejoin="round">
          <g transform="translate(89 294) rotate(-7 34 20)">
            <path d="M5 18Q6 7 20 9L30 2L56 4L61 18L65 27Q38 38 4 29Z" fill={paint("porcelain")} />
            <path d="M5 18Q15 14 23 20L25 29L3 29Z" fill={paint("black")} />
            <path d="M31 4L55 5L59 17L46 17L38 10Z" fill="#000000" />
            <path d="M2 28Q35 33 65 26L65 34Q33 42 2 35Z" fill={paint("sole")} />
            <path d="M4 35Q34 42 65 34L65 38Q35 46 4 39Z" fill="#000000" />
            <path d="M27 13L39 17M25 17L37 21M23 21L35 25" stroke="#FFFFFF" strokeWidth="2.5" strokeLinecap="round" />
            <path d="M41 19Q44 25 53 20L60 16L50 27Q40 30 38 24Z" fill="#000000" stroke="none" />
            <circle cx="14" cy="23" r="0.7" /><circle cx="18" cy="24" r="0.7" />
            <path d="M9 33L57 32" stroke="#A0A0A0" strokeWidth="0.7" />
          </g>
          <g transform="translate(170 293) rotate(7 34 20)">
            <path d="M4 18L9 5L34 2L44 10Q59 8 65 22L66 29Q37 38 4 29Z" fill={paint("porcelain")} />
            <path d="M45 20Q57 14 64 20L67 29L44 30Z" fill={paint("black")} />
            <path d="M9 5L33 3L28 12L16 18L5 17Z" fill="#000000" />
            <path d="M3 28Q37 34 68 28L67 36Q36 43 3 35Z" fill={paint("sole")} />
            <path d="M3 35Q37 43 67 35L67 40Q36 47 3 40Z" fill="#000000" />
            <path d="M31 14L43 17M33 18L45 21M35 22L47 25" stroke="#FFFFFF" strokeWidth="2.5" strokeLinecap="round" />
            <path d="M14 18Q15 26 23 22L34 15L24 28Q14 31 12 24Z" fill="#000000" stroke="none" />
            <circle cx="54" cy="24" r="0.7" /><circle cx="58" cy="23" r="0.7" />
            <path d="M10 33L58 34" stroke="#A0A0A0" strokeWidth="0.7" />
          </g>
        </g>
        <g data-layer="torso" filter={paint("soft")}>
          <g data-layer="arms">
            <motion.g data-layer="resting-left-arm" initial={false}
              animate={{ opacity: !reduced && state === "greeting" ? [1, 0, 0, 1] : !reduced && state === "happy" ? 0 : 1 }}
              transition={state === "greeting" && !reduced ? { duration: 3.2, times: [0, 0.12, 0.78, 1], ease: "easeInOut" } : { duration: 0.2 }}>
              <path d="M116 227C102 220 93 229 88 241L80 258C76 267 80 274 87 276C97 279 102 269 105 260L119 244Z" fill={paint("porcelain")} />
              <path d="M81 258Q75 271 87 274" fill="none" stroke="#000000" strokeOpacity="0.10" strokeWidth="1.2" strokeLinecap="round" />
              <path d="M90 241L85 253" fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" />
            </motion.g>
            <motion.g data-layer="waving-arm" initial={false}
              style={{ transformOrigin: "114px 235px", transformBox: "view-box" }}
              animate={{
                rotate: reduced ? -85 : state === "greeting" ? [-85, -6, 12, -6, 12, -6, 12, -6, -85] : state === "happy" ? [-8, 8, -8] : -85,
                opacity: reduced ? 0 : state === "greeting" ? [0, 1, 1, 0] : state === "happy" ? 1 : 0,
              }}
              transition={state === "greeting" && !reduced
                ? { duration: 3.2, times: [0, 0.16, 0.25, 0.34, 0.43, 0.52, 0.61, 0.7, 1], ease: "easeInOut",
                    opacity: { duration: 3.2, times: [0, 0.12, 0.78, 1], ease: "easeInOut" } }
                : state === "happy" ? loop(1.8) : { type: "spring", stiffness: 90, damping: 20 }}>
              <path d="M130 231C118 228 109 220 100 212C91 204 88 195 80 192C72 189 65 194 66 202C68 215 79 226 90 236C101 247 115 252 129 246Z" fill={paint("porcelain")} />
              <path d="M69 204Q74 218 87 228" fill="none" stroke="#000000" strokeOpacity="0.10" strokeWidth="1.2" strokeLinecap="round" />
              <path d="M73 199Q76 195 80 201" fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" />
            </motion.g>
            <motion.g data-layer="right-arm" initial={false}
              style={{ transformOrigin: "210px 235px", transformBox: "view-box" }}
              animate={{ rotate: reduced ? 0 : state === "happy" ? [0, -18, 0] : 0 }}
              transition={state === "happy" ? loop(1.8) : { type: "spring", stiffness: 90, damping: 20 }}>
              <path d="M197 227C211 217 223 225 230 236L240 254C245 263 242 271 235 273C226 276 221 266 217 258L202 246Z" fill={paint("porcelain")} />
              <path d="M239 254Q246 267 235 271" fill="none" stroke="#000000" strokeOpacity="0.10" strokeWidth="1.2" strokeLinecap="round" />
              <path d="M229 241L234 251" fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" />
            </motion.g>
          </g>
          <ellipse cx="160" cy="251" rx="69" ry="59" fill={paint("belly")} />
          <path d="M126 226Q112 242 116 260" stroke="#FFFFFF" strokeOpacity="0.8" strokeWidth="7" strokeLinecap="round" fill="none" />
        </g>
      </motion.g>

      <motion.g data-layer="scarf-tail" style={{ transformOrigin: "192px 203px", transformBox: "view-box" }}
        animate={{ rotate: reduced ? 0 : [0, -2, 0] }} transition={loop(4.8)}>
        <path d="M183 198Q214 191 228 203Q241 212 264 207L254 229L243 227L235 235Q217 212 186 221Z" fill={paint("stripes")} stroke="#000000" strokeWidth="1.5" filter={paint("soft")} />
        <path d="M211 206Q233 217 253 215" stroke="#FFFFFF" strokeWidth="2" opacity="0.45" fill="none" />
      </motion.g>

      <motion.g style={{ x: headX, y: headY }}>
        <motion.g data-layer="head" style={{ transformOrigin: "160px 192px", transformBox: "view-box" }}
          animate={{ rotate: state === "thinking" ? 6 : reduced ? 0 : state === "talking" ? [0, -1.5, 0] : 0 }}
          transition={state === "talking" && !reduced ? loop(2.4) : { type: "spring", stiffness: 90, damping: 20 }}>
          <motion.g data-layer="sprout" style={{ x: sproutX, transformOrigin: "159px 68px", transformBox: "view-box" }}
            animate={{ rotate: reduced ? 0 : state === "thinking" ? [-4, 4, -4] : [-2, 2, -2] }} transition={loop(state === "thinking" ? 2 : 4.8)}>
            <path d="M159 70Q164 48 157 34" fill="none" stroke="#000000" strokeWidth="5" strokeLinecap="round" />
            <path d="M158 49Q133 51 131 28Q152 24 158 49Z" fill={paint("black")} />
            <path d="M160 44Q161 20 185 19Q189 41 160 44Z" fill={paint("black")} />
            <path d="M139 33L153 45M177 25L165 38" stroke="#FFFFFF" strokeWidth="1.5" opacity="0.3" />
          </motion.g>
          <path d="M76 135Q70 58 157 56Q247 55 245 139" fill="none" stroke="#000000" strokeWidth="17" strokeLinecap="round" />
          <path d="M81 114Q87 63 157 62Q224 60 239 116" fill="none" stroke="#FFFFFF" strokeWidth="5" opacity="0.7" />
          <path d="M77 131Q76 69 157 67Q241 64 243 132L241 155Q236 202 162 205Q88 203 79 164Z" fill={paint("porcelain")} filter={paint("soft")} />
          <path d="M105 91Q127 76 151 78" stroke="#FFFFFF" strokeWidth="8" strokeLinecap="round" opacity="0.8" fill="none" />
          <motion.g data-layer="headphones" style={{ x: headphonesX }} filter={paint("soft")}>
            <rect x="67" y="116" width="23" height="51" rx="11" fill={paint("black")} />
            <rect x="69" y="122" width="10" height="36" rx="5" fill={paint("porcelain")} />
            <rect x="231" y="115" width="23" height="51" rx="11" fill={paint("black")} />
            <rect x="242" y="121" width="9" height="36" rx="4.5" fill={paint("porcelain")} />
            <path d="M73 128V148M246 127V147" stroke="#FFFFFF" strokeWidth="2" opacity="0.7" strokeLinecap="round" />
          </motion.g>
          <motion.g data-layer="face" style={{ x: faceX, y: faceY }}>
            <rect x="94" y="104" width="132" height="82" rx="35" fill={paint("face")} stroke="#000000" strokeWidth="5" />
            <path d="M108 119Q119 109 134 110" fill="none" stroke="#FFFFFF" strokeWidth="3" strokeLinecap="round" />
            <motion.g data-layer="eye-parallax" style={{ x: eyesX, y: eyesY }}>
            <motion.g data-layer="eyes" animate={{ y: state === "thinking" ? -5 : 0, x: state === "thinking" ? 3 : 0 }} transition={{ type: "spring", stiffness: 90, damping: 20 }}>
              <motion.path d="M119 123Q126 119 133 122M185 122Q192 118 199 122" fill="none" stroke="#000000" strokeWidth="3.5" strokeLinecap="round"
                animate={{ y: state === "thinking" ? -3 : 0 }} />
              {happyEyes ? <g fill="none" stroke="#000000" strokeWidth="5" strokeLinecap="round">
                <path d="M118 146Q127 131 136 146" /><path d="M184 146Q193 131 202 146" />
              </g> : <g data-layer="open-eyes" clipPath={paint("eyelids")}>
                <ellipse cx="127" cy="144" rx="12" ry="15" fill={paint("eye")} /><ellipse cx="193" cy="144" rx="12" ry="15" fill={paint("eye")} />
                <circle cx="123" cy="138" r="4" fill="#FFFFFF" /><circle cx="189" cy="138" r="4" fill="#FFFFFF" />
                <circle cx="131" cy="149" r="1.7" fill="#FFFFFF" opacity="0.7" /><circle cx="197" cy="149" r="1.7" fill="#FFFFFF" opacity="0.7" />
              </g>}
            </motion.g>
            </motion.g>
            {state === "talking" ? <motion.ellipse cx="160" cy="165" rx="6" ry="6" fill="#000000"
              style={{ transformOrigin: "160px 165px", transformBox: "view-box" }} animate={{ scaleY: reduced ? 0.6 : [0.35, 1, 0.5, 0.85, 0.35] }} transition={loop(0.9)} />
              : state === "thinking" ? <circle cx="160" cy="166" r="3.5" fill="#000000" />
                : <path d="M152 162Q160 172 169 162" fill="none" stroke="#000000" strokeWidth="3" strokeLinecap="round" />}
          </motion.g>
        </motion.g>
      </motion.g>
      <g data-layer="scarf-collar" filter={paint("soft")}>
        <path d="M111 192Q157 208 205 192L207 210Q160 228 111 210Z" fill={paint("stripes")} stroke="#000000" strokeWidth="1.5" />
        <path d="M115 194Q159 208 201 194" stroke="#FFFFFF" strokeWidth="2" fill="none" opacity="0.5" />
        <ellipse cx="199" cy="207" rx="11" ry="13" fill={paint("black")} /><path d="M196 200L201 212" stroke="#FFFFFF" strokeWidth="3" />
      </g>
    </motion.g>

    <AnimatePresence>
      {state === "thinking" && <motion.g key="thought" data-layer="thought-bubble" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
        <motion.g animate={{ y: reduced ? 0 : [0, -4, 0] }} transition={loop(2)}>
          <path d="M250 64H286Q300 64 300 79V89Q300 103 286 103H263L251 113L253 102Q240 100 240 88V79Q240 64 250 64Z" fill="#FFFFFF" stroke="#000000" strokeWidth="2" />
          {[258, 270, 282].map((cx, index) => <motion.circle key={cx} cx={cx} cy="84" r="3" fill="#000000"
            animate={{ opacity: reduced ? 1 : [0.3, 1, 0.3], y: reduced ? 0 : [0, -2, 0] }} transition={{ ...loop(1.2), delay: index * 0.18 }} />)}
        </motion.g>
      </motion.g>}
      {state === "happy" && <motion.g key="sparkles" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} fill="none" stroke="#000000" strokeWidth="2.5" strokeLinecap="round">
        <motion.path d="M46 104V116M40 110H52M270 169V185M262 177H278M63 267V277M58 272H68"
          animate={{ opacity: reduced ? 1 : [0.4, 1, 0.4] }} transition={loop(0.85)} />
      </motion.g>}
    </AnimatePresence>
  </svg>;
});

function SmallIcon({ name }: { name: "close" | "send" | "arrow" }) {
  return <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    {name === "close" && <path d="M6 6L18 18M18 6L6 18" />}
    {name === "send" && <><path d="M20 4L10 14M20 4L14 21L10 14L3 10Z" /></>}
    {name === "arrow" && <path d="M7 17L17 7M7 7H17V17" />}
  </svg>;
}

function demoReply(text: string) {
  if (/size|cỡ|kích thước/i.test(text)) return "Mình đã ghi nhận yêu cầu về size. Khi kết nối catalog, mình sẽ kiểm tra đúng tổ hợp màu–size còn hàng. Bạn cho mình thêm ngân sách và mục đích sử dụng nhé. Đây là câu trả lời demo, chưa tra cứu sản phẩm thật.";
  if (/giá|triệu|nghìn|ngân sách/i.test(text)) return "Mình đã hiểu khoảng ngân sách bạn muốn. Bạn thích sneaker trắng, đen hay phối trắng–đen? Cho mình biết size và bạn thường đi học, đi làm hay dạo phố nhé. Đây là chế độ demo, chưa có kết quả từ catalog.";
  return "Mình hiểu rồi! Bạn cho mình biết ngân sách, size và màu yêu thích nhé. Khi được kết nối backend, mình sẽ tìm những đôi thực sự còn hàng cho bạn. Hiện bạn đang trải nghiệm bản demo giao diện.";
}

function restoredMessages(conversation: AssistantConversation): Message[] {
  const messages: Message[] = [...conversation.messages];
  const selection = conversation.orderSelection;
  if (selection && !messages.some(message => message.orderSelection?.id === selection.id)) {
    messages.push({ id: `selection-${selection.id}`, role: "assistant",
      content: "Lựa chọn đặt hàng gần nhất của bạn:", orderSelection: selection });
  }
  return messages.length ? messages : [initialMessage];
}

export default function SneakerMascotChatbot({ onSend, showDemoControls = true, initialGreeting = "Chọn sneaker cùng Sole nhé!", onOpenChange }: ChatbotProps) {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const [showWelcome, setShowWelcome] = useState(() => welcomeExpiresAt === null || Date.now() < welcomeExpiresAt);
  const [messages, setMessages] = useState<Message[]>([initialMessage]);
  const [draft, setDraft] = useState("");
  const [attachment, setAttachment] = useState<{ file: File; url: string } | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const imageUrlsRef = useRef(new Set<string>());
  const outfitAttachment = useOutfitAttachment();
  const [waiting, setWaiting] = useState(false);
  const [typing, setTyping] = useState(false);
  const [greeting, setGreeting] = useState(false);
  const [demoState, setDemoState] = useState<MascotState | null>(null);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState<number>();
  const [activeSelectionId, setActiveSelectionId] = useState<string | null>(null);
  const [historyLoading, setHistoryLoading] = useState(!!user && !!onSend);
  const [historyFailed, setHistoryFailed] = useState(false);
  const [conversationId, setConversationId] = useState("");
  const [conversations, setConversations] = useState<AssistantConversationSummary[]>([]);
  const [before, setBefore] = useState<string | null>(null);
  const [hasMore, setHasMore] = useState(false);
  const [olderLoading, setOlderLoading] = useState(false);
  const [historyReady, setHistoryReady] = useState(true);
  const [listError, setListError] = useState("");
  const [deleteReview, setDeleteReview] = useState(false);
  const [orderBusy, setOrderBusy] = useState(false);
  const backendConnected = !!onSend;
  const userId = user?.id;
  const [historyVersion, setHistoryVersion] = useState(0);
  const reduced = useReducedMotion();
  const transcriptRef = useRef<HTMLDivElement | null>(null);
  const prependHeightRef = useRef<number | null>(null);
  const followLatestRef = useRef(true);
  const savedScrollTopRef = useRef(0);
  const [followingLatest, setFollowingLatest] = useState(true);
  const attachTranscript = useCallback((element: HTMLDivElement | null) => {
    transcriptRef.current = element;
    if (element) element.scrollTop = followLatestRef.current ? element.scrollHeight : savedScrollTopRef.current;
  }, []);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const sendingRef = useRef(false);
  const abortRef = useRef<AbortController | null>(null);
  const streamRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const demoWaitRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const greetingRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const composingRef = useRef(false);
  const transcriptId = useId();
  const hasConversationMessages = messages.some(message => message.id !== initialMessage.id);
  const historyBusy = waiting || typing || orderBusy || historyLoading || olderLoading || historyFailed;
  const deleteButtonRef = useRef<HTMLButtonElement>(null);
  const deleteConfirmRef = useRef<HTMLButtonElement>(null);
  const focusComposerRef = useRef(false);
  useEffect(() => {
    if (!historyLoading && focusComposerRef.current) {
      focusComposerRef.current = false;
      inputRef.current?.focus();
    }
  }, [historyLoading, conversationId]);
  useEffect(() => { if (deleteReview) deleteConfirmRef.current?.focus(); }, [deleteReview]);
  const mood = demoState ?? (waiting ? "thinking" : typing ? "talking" : draft.trim() ? "thinking" : greeting ? "greeting" : "idle");

  useEffect(() => {
    const used = new Set([...messages.map(message => message.imageUrl), attachment?.url]);
    for (const url of imageUrlsRef.current) {
      if (!used.has(url)) { URL.revokeObjectURL(url); imageUrlsRef.current.delete(url); }
    }
  }, [messages, attachment]);

  useEffect(() => {
    const urls = imageUrlsRef.current;
    return () => { for (const url of urls) URL.revokeObjectURL(url); };
  }, []);

  function chooseImage(file: File | undefined) {
    if (!file || sendingRef.current || orderBusy || historyLoading || historyFailed) return;
    const problem = validateAssistantImage(file);
    if (problem) { setAttachment(null); setError(problem); return; }
    const url = URL.createObjectURL(file);
    imageUrlsRef.current.add(url);
    outfitAttachment.clear();
    setAttachment({ file, url });
    setError("");
    inputRef.current?.focus();
  }

  useEffect(() => {
    if (!userId || !backendConnected) return;
    const controller = new AbortController();
    loadAssistantConversation(controller.signal).then(conversation => {
      if (controller.signal.aborted) return;
      setMessages(restoredMessages(conversation));
      setRevision(conversation.revision);
      setActiveSelectionId(conversation.orderSelection?.id ?? null);
      setConversationId(conversation.id); setBefore(conversation.before); setHasMore(conversation.hasMore); setHistoryReady(conversation.historyReady);
      setHistoryFailed(false); setHistoryLoading(false);
      listAssistantConversations(controller.signal).then(setConversations).catch(() => { if (!controller.signal.aborted) setListError("Chưa tải được danh sách cuộc trò chuyện."); });
    }).catch(cause => {
      if (controller.signal.aborted) return;
      setHistoryFailed(true); setHistoryLoading(false);
      setError(cause instanceof Error ? cause.message : "Chưa tải được hội thoại.");
    });
    return () => controller.abort();
  }, [userId, backendConnected, historyVersion]);

  function restoreConversation(conversation: AssistantConversation) {
    setDeleteReview(false);
    followLatestRef.current = true;
    setMessages(restoredMessages(conversation));
    setRevision(conversation.revision); setActiveSelectionId(conversation.orderSelection?.id ?? null);
    setConversationId(conversation.id); setBefore(conversation.before); setHasMore(conversation.hasMore); setHistoryReady(conversation.historyReady);
    setHistoryFailed(false); setAttachment(null); setDraft(""); outfitAttachment.clear();
  }

  async function changeConversation(id: string) {
    if (!id || id === conversationId || sendingRef.current || orderBusy || historyLoading || olderLoading) return;
    setHistoryLoading(true); setError("");
    try { restoreConversation(await activateAssistantConversation(id)); }
    catch (cause) { setError(cause instanceof Error ? cause.message : "Chưa mở được cuộc trò chuyện."); }
    finally { setHistoryLoading(false); }
  }

  async function loadOlder() {
    if (!conversationId || !before || olderLoading || sendingRef.current || historyLoading) return;
    setOlderLoading(true); setError("");
    try {
      const page = await loadOlderAssistantMessages(conversationId, before);
      const element = transcriptRef.current;
      prependHeightRef.current = element ? element.scrollHeight - element.scrollTop : null;
      followLatestRef.current = false;
      setMessages(previous => {
        const merged = [...page.messages.filter(message => !previous.some(old => old.id === message.id)), ...previous];
        return merged.filter(message => !message.id.startsWith("selection-") || !merged.some(other =>
          other.id !== message.id && other.orderSelection?.id === message.orderSelection?.id));
      });
      setBefore(page.before); setHasMore(page.hasMore);
    } catch (cause) { setError(cause instanceof Error ? cause.message : "Chưa tải được tin nhắn cũ."); }
    finally { setOlderLoading(false); }
  }

  async function refreshConversationList() {
    try { setConversations(await listAssistantConversations()); setListError(""); }
    catch { setListError("Chưa tải được danh sách cuộc trò chuyện. Bấm tải lại để thử."); }
  }

  async function newConversation() {
    if (!hasConversationMessages) { inputRef.current?.focus(); return; }
    if (sendingRef.current || orderBusy || historyLoading || olderLoading) return;
    setHistoryLoading(true); setError("");
    try {
      const empty = conversations.find(item => item.id !== conversationId && item.messageCount === 0);
      let conversation = empty
        ? await activateAssistantConversation(empty.id)
        : await resetAssistantConversation();
      if (empty && (conversation.messages.length || conversation.orderSelection)) {
        conversation = await resetAssistantConversation();
      }
      restoreConversation(conversation);
      await refreshConversationList();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Chưa tạo được cuộc trò chuyện.");
    } finally { focusComposerRef.current = true; setHistoryLoading(false); }
  }

  async function deleteConversation() {
    if (!conversationId || !hasConversationMessages || sendingRef.current || orderBusy || historyLoading || olderLoading) return;
    setHistoryLoading(true); setError("");
    try { restoreConversation(await deleteAssistantConversation(conversationId)); await refreshConversationList(); }
    catch (cause) { setError(cause instanceof Error ? cause.message : "Chưa xóa được cuộc trò chuyện."); }
    finally { focusComposerRef.current = true; setHistoryLoading(false); }
  }

  useEffect(() => {
    welcomeExpiresAt ??= Date.now() + 5000;
    const timeout = setTimeout(() => setShowWelcome(false), Math.max(0, welcomeExpiresAt - Date.now()));
    return () => clearTimeout(timeout);
  }, []);

  useLayoutEffect(() => {
    const element = transcriptRef.current;
    if (element && prependHeightRef.current !== null) {
      element.scrollTop = element.scrollHeight - prependHeightRef.current;
      savedScrollTopRef.current = element.scrollTop; prependHeightRef.current = null;
    } else if (element && followLatestRef.current) element.scrollTop = element.scrollHeight;
  }, [messages, waiting, open]);

  function pauseFollowing() {
    followLatestRef.current = false;
    setFollowingLatest(false);
  }

  function followLatest() {
    followLatestRef.current = true;
    setFollowingLatest(true);
    const element = transcriptRef.current;
    if (element) element.scrollTop = element.scrollHeight;
  }

  useEffect(() => () => {
    abortRef.current?.abort();
    if (streamRef.current) clearInterval(streamRef.current);
    if (demoWaitRef.current) clearTimeout(demoWaitRef.current);
    if (greetingRef.current) clearTimeout(greetingRef.current);
  }, []);

  const changeOpen = useCallback((value: boolean) => {
    setOpen(value);
    onOpenChange?.(value);
    if (value) { dismissDocumentWelcome(); setShowWelcome(false); }
    setDemoState(null);
    setGreeting(value);
    if (greetingRef.current) clearTimeout(greetingRef.current);
    if (value) greetingRef.current = setTimeout(() => setGreeting(false), 2200);
  }, [onOpenChange]);

  useEffect(() => {
    const closeForSupportChat = () => changeOpen(false);
    window.addEventListener(OPEN_SUPPORT_CHAT_EVENT, closeForSupportChat);
    return () => window.removeEventListener(OPEN_SUPPORT_CHAT_EVENT, closeForSupportChat);
  }, [changeOpen]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const image = attachment;
    const originalDraft = draft;
    const caption = draft.trim();
    const displayText = caption || (image ? "Tìm giày tương tự ảnh này" : outfitAttachment.attachment ? "Gợi ý giày phù hợp với outfit trong ảnh này." : "");
    if (!displayText || sendingRef.current || orderBusy || historyLoading || historyFailed || (user && backendConnected && revision === undefined)) return;
    followLatest();
    sendingRef.current = true;
    setDemoState(null); setGreeting(false); setError(""); setDraft(""); setAttachment(null); setWaiting(true);
    const sentId = crypto.randomUUID();
    const nextMessages: Message[] = [...messages, { id: sentId, role: "user", content: displayText, imageUrl: image?.url,
      outfitImageId: outfitAttachment.attachment?.imageId, localImageUrl: outfitAttachment.attachment?.previewUrl }];
    setMessages(nextMessages);
    const controller = new AbortController();
    abortRef.current = controller;
    try {
      let result: string | AssistantChatResponse;
      if (onSend) {
        let imageId = outfitAttachment.attachment?.imageId;
        if (outfitAttachment.attachment && !imageId) {
          const uploaded = await uploadAssistantOutfitImage(outfitAttachment.attachment.file, controller.signal);
          imageId = uploaded.key; outfitAttachment.uploaded(imageId);
          setMessages(previous => previous.map(message => message.id === sentId ? { ...message, outfitImageId: uploaded.key } : message));
        }
        result = await onSend({ message: image ? caption : displayText, history: [], revision, image: image?.file, signal: controller.signal, outfitImageId: imageId });
      }
      else {
        await new Promise<void>(resolve => { demoWaitRef.current = setTimeout(resolve, 1100); });
        result = demoReply(displayText);
      }
      const response = typeof result === "string" ? result : result.reply;
      const details = typeof result === "string" ? {} : { products: result.products, retrievalStatus: result.retrievalStatus, cartProposal: result.cartProposal, understandingStatus: result.understandingStatus, orderSelection: result.orderSelection, comparison: result.comparison, outfit: result.outfit };
      if (controller.signal.aborted) return;
      if (typeof result !== "string") {
        setRevision(result.revision);
        setActiveSelectionId(result.activeOrderSelectionId ?? null);
      }
      if (!response?.trim()) throw new Error("Chưa nhận được nội dung trả lời. Bạn thử lại nhé.");
      outfitAttachment.clear();
      setWaiting(false);
      const replyId = crypto.randomUUID();
      if (reduced || (typeof result !== "string" && result.outfit)) {
        setMessages(previous => [...previous, { id: replyId, role: "assistant", content: response, ...details }]);
        sendingRef.current = false;
        return;
      }
      setTyping(true);
      setMessages(previous => [...previous, { id: replyId, role: "assistant", content: "", ...details }]);
      const characters = Array.from(response);
      let cursor = 0;
      streamRef.current = setInterval(() => {
        cursor = Math.min(cursor + 8, characters.length);
        const visible = characters.slice(0, cursor).join("");
        setMessages(previous => previous.map(message => message.id === replyId ? { ...message, content: visible } : message));
        if (cursor >= characters.length) {
          if (streamRef.current) clearInterval(streamRef.current);
          streamRef.current = null;
          setTyping(false); sendingRef.current = false;
        }
      }, 64);
    } catch (cause) {
      if (controller.signal.aborted) return;
      setWaiting(false); setTyping(false); sendingRef.current = false;
      setError(cause instanceof Error ? cause.message : "Không kết nối được trợ lý. Bạn thử lại nhé.");
      setDraft(originalDraft); setAttachment(image);
      setMessages(previous => previous.filter(message => message.id !== nextMessages[nextMessages.length - 1].id));
      inputRef.current?.focus();
    }
  }

  return <Dialog.Root modal={false} open={open} onOpenChange={changeOpen}>
    <div className="fixed right-2.5 bottom-[max(12px,env(safe-area-inset-bottom))] z-50 flex items-end gap-1 font-sans text-black sm:right-4">
      <AnimatePresence>
      {!open && showWelcome && <motion.div key="welcome" initial={{ opacity: 0, y: reduced ? 0 : 4 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={{ duration: reduced ? 0 : 0.15 }}
        className="hidden sm:block mb-5 max-w-32 rounded-xl rounded-br-sm border border-black/10 bg-white px-3 py-2 text-[11px] leading-relaxed shadow-sm">
        {initialGreeting}
      </motion.div>}
      </AnimatePresence>
      <Dialog.Trigger asChild>
        <button type="button" aria-label="Mở trợ lý tư vấn sneaker SOLEVA" className={`relative h-14 w-12 cursor-pointer rounded-2xl bg-transparent sm:h-20 sm:w-18 ${focusClass}`}>
          {!open && <SneakerMascot state={demoState ?? (showWelcome ? "greeting" : "idle")} className="h-full w-full" />}
        </button>
      </Dialog.Trigger>
    </div>
    <AnimatePresence>
      {open && <Dialog.Portal forceMount>
        <Dialog.Content asChild onInteractOutside={event => event.preventDefault()}
          onOpenAutoFocus={event => { event.preventDefault(); inputRef.current?.focus({ preventScroll: true }); }}>
          <motion.section initial={reduced ? { opacity: 0 } : { opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }}
            exit={reduced ? { opacity: 0 } : { opacity: 0, y: 6 }} transition={{ duration: 0.18, ease: "easeOut" }}
            className="fixed right-2.5 bottom-[max(12px,env(safe-area-inset-bottom))] z-[70] flex h-[min(520px,calc(100dvh-32px))] w-[min(380px,calc(100vw-20px))] flex-col overflow-hidden rounded-2xl border border-black/15 bg-white font-sans text-black shadow-xl outline-none sm:right-4">
            <header className="flex shrink-0 items-center gap-2 border-b border-black/10 px-3 py-2">
              <div className="h-14 w-12 shrink-0"><SneakerMascot state={mood} className="h-full w-full" /></div>
              <div className="min-w-0 flex-1">
                <Dialog.Title className="text-sm font-bold tracking-tight">Sole · Trợ lý sneaker</Dialog.Title>
                <Dialog.Description className="mt-1 text-[11px] text-black/60">{onSend ? "Chọn giày cùng bạn" : "Bản demo · chưa kết nối AI"}</Dialog.Description>
              </div>
              <Dialog.Close asChild><button type="button" aria-label="Đóng khung chat" className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-full hover:bg-black/5 ${focusClass}`}><SmallIcon name="close" /></button></Dialog.Close>
            </header>
            {showDemoControls && <details className="shrink-0 border-b border-black/10 px-3 py-2">
              <summary className={`cursor-pointer rounded text-[11px] text-black/60 ${focusClass}`}>Thử biểu cảm mascot</summary>
              <fieldset className="pt-2">
              <legend className="sr-only">Demo Controls: thử biểu cảm mascot</legend>
              <div className="mb-2 flex items-center justify-between text-[10px] tracking-wide"><span className="font-bold uppercase">Demo Controls</span>
                <button type="button" disabled={!demoState} onClick={() => setDemoState(null)} className={`rounded px-2 py-1 underline underline-offset-2 disabled:opacity-35 ${focusClass}`}>Tự động</button></div>
              <div className="flex flex-wrap gap-1.5">{states.map(state => <button key={state} type="button" aria-pressed={demoState === state} title={stateLabels[state]}
                onClick={() => setDemoState(state)} className={`min-h-9 rounded-full border px-2.5 py-1 text-[11px] transition-colors ${demoState === state ? "border-black bg-black text-white" : "border-black/15 bg-white text-black hover:border-black"} ${focusClass}`}>{state}</button>)}</div>
            </fieldset></details>}
            <div ref={attachTranscript} id={transcriptId} role="log" aria-label="Hội thoại với Sole" aria-live={typing ? "off" : "polite"} aria-relevant="additions text"
              tabIndex={0}
              onWheel={event => { if (event.deltaY < 0) pauseFollowing(); }}
              onTouchStart={pauseFollowing}
              onKeyDown={event => { if (["ArrowUp", "PageUp", "Home"].includes(event.key)) pauseFollowing(); }}
              onScroll={event => {
                const element = event.currentTarget;
                savedScrollTopRef.current = element.scrollTop;
                const nearBottom = element.scrollHeight - element.scrollTop - element.clientHeight < 32;
                followLatestRef.current = nearBottom;
                setFollowingLatest(nearBottom);
              }}
              className="min-h-0 flex-1 space-y-3 overflow-y-auto overscroll-contain px-3 py-3 [overflow-wrap:anywhere]">
              {user && backendConnected && <div className="space-y-2 text-xs">
                <div className="flex items-center justify-between gap-3">
                  <label htmlFor={`${transcriptId}-conversations`} className="text-black/65">Lịch sử trò chuyện</label>
                  <button type="button" disabled={historyBusy || !hasConversationMessages} onClick={() => void newConversation()}
                    title={!hasConversationMessages ? "Bạn đang ở cuộc trò chuyện trống" : "Bắt đầu cuộc trò chuyện mới"}
                    className={`inline-flex min-h-9 shrink-0 items-center gap-1 rounded-lg px-2 font-medium text-black/75 hover:bg-black/5 disabled:opacity-40 ${focusClass}`}>
                    <Plus size={15} aria-hidden="true" />Chat mới
                  </button>
                </div>
                <div className="flex items-center gap-2">
                  <select id={`${transcriptId}-conversations`} value={conversationId} aria-label="Chọn cuộc trò chuyện"
                    onFocus={() => { void refreshConversationList(); }} onChange={event => { void changeConversation(event.target.value); }}
                    disabled={historyBusy}
                    className={`min-h-10 min-w-0 flex-1 rounded-lg border border-black/15 bg-white px-2 text-xs ${focusClass}`}>
                    {!conversations.some(item => item.id === conversationId) && <option value={conversationId}>Cuộc trò chuyện hiện tại</option>}
                    {conversations.map(item => <option key={item.id} value={item.id}>{item.title} · {item.messageCount} tin</option>)}
                  </select>
                  {hasConversationMessages && !!conversationId && <button ref={deleteButtonRef} type="button" disabled={historyBusy}
                    aria-label="Xóa cuộc trò chuyện này" title="Xóa cuộc trò chuyện này" aria-expanded={deleteReview}
                    aria-controls={`${transcriptId}-delete-review`} onClick={() => setDeleteReview(value => !value)}
                    className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-lg border border-black/15 text-black/60 hover:bg-black/5 hover:text-black disabled:opacity-40 ${focusClass}`}>
                    <Trash2 size={16} aria-hidden="true" />
                  </button>}
                </div>
                <p className="text-[10px] text-black/50">Lịch sử được lưu riêng theo tài khoản.</p>
                {deleteReview && hasConversationMessages && <div id={`${transcriptId}-delete-review`} className="rounded-lg border border-black/15 p-2" role="group" aria-label="Xác nhận xóa cuộc trò chuyện">
                  <p>Xóa cuộc trò chuyện này? Không thể khôi phục. Đơn hàng đã tạo vẫn được giữ.</p>
                  <button ref={deleteConfirmRef} type="button" onClick={() => void deleteConversation()} disabled={historyBusy} className={`min-h-9 pr-4 font-semibold underline ${focusClass}`}>Xác nhận xóa</button>
                  <button type="button" onClick={() => { setDeleteReview(false); deleteButtonRef.current?.focus(); }} disabled={historyBusy} className={`min-h-9 underline ${focusClass}`}>Giữ lại</button>
                </div>}
                {listError && <p role="status">{listError} <button type="button" onClick={() => void refreshConversationList()} className="min-h-9 underline">Tải lại danh sách</button></p>}
                {!historyReady && <p role="status" className="text-amber-800">Kho lịch sử tạm mất kết nối. Tin mới được giữ trong hàng đợi; chưa tải được tin cũ.
                  <button type="button" disabled={waiting || typing || orderBusy || historyLoading} onClick={() => {setHistoryLoading(true);setHistoryVersion(value => value+1);}}
                    className="min-h-9 pl-2 underline">Tải lại lịch sử</button></p>}
                {hasMore && <button type="button" disabled={olderLoading || waiting || typing || historyLoading} onClick={() => void loadOlder()}
                  className={`min-h-9 w-full rounded-lg border border-black/15 disabled:opacity-50 ${focusClass}`}>{olderLoading ? "Đang tải tin cũ…" : "Tải tin nhắn cũ hơn"}</button>}
              </div>}
              {historyLoading && <p role="status" className="text-xs">Đang tải hội thoại…</p>}
              {messages.map(message => <div key={message.id} className={`flex flex-col ${message.role === "user" ? "items-end" : "items-start"}`}>
                {message.role === "assistant" && message.outfit ? <span className="sr-only">Sole:</span> : <div className={`max-w-[92%] whitespace-pre-wrap rounded-xl px-3 py-2 text-[13px] leading-5 ${message.role === "user" ? "rounded-br-sm bg-black text-white" : "rounded-bl-sm bg-neutral-100 text-black"}`}>
                  {message.imageUrl && <img src={message.imageUrl} alt="Ảnh giày bạn gửi để tìm kiếm" className="mb-2 max-h-36 w-full rounded-lg object-contain" />}
                  <span className="sr-only">{message.role === "user" ? "Bạn: " : "Sole: "}</span>{message.content || "…"}
                </div>}
                {message.role === "user" && <AssistantOutfitPhoto imageId={message.outfitImageId} previewUrl={message.localImageUrl} />}
                {message.role === "assistant" && message.understandingStatus === "AVAILABLE" && <p className="mt-1 text-[10px] text-black/60">Có tham khảo tương tác của bạn trong 30 ngày; yêu cầu hiện tại được ưu tiên.</p>}
                {message.cartProposal && <AssistantCartAction proposal={message.cartProposal} replying={typing} onNavigate={() => changeOpen(false)} />}
                {message.orderSelection && (message.orderSelection.id === activeSelectionId
                  ? <AssistantOrderAction selection={message.orderSelection} disabled={waiting || typing || historyLoading}
                      onRevision={setRevision} onBusyChange={setOrderBusy} onNavigate={() => changeOpen(false)} />
                  : <p className="mt-2 text-xs text-black/60">Lựa chọn trước đây. Dùng thẻ đặt hàng mới nhất hoặc kiểm tra danh sách đơn hàng.</p>)}
                {message.comparison && <AssistantComparisonTable comparison={message.comparison}
                  onProductClick={productId => { trackInteraction("AI_RECOMMENDATION_CLICK", productId, user?.id); changeOpen(false); }} />}
                {message.outfit && <AssistantOutfitCard outfit={message.outfit}
                  onProductClick={productId => { trackInteraction("AI_RECOMMENDATION_CLICK", productId, user?.id); changeOpen(false); }} />}
                {message.role === "assistant" && message.products && !message.comparison && !message.outfit && !message.orderSelection && <>
                  {message.retrievalStatus === "UNAVAILABLE" && <p className="mt-1 text-[11px] text-black/60">Chưa kết nối được dữ liệu sản phẩm.</p>}
                  {message.retrievalStatus === "DISABLED" && <p className="mt-1 text-[11px] text-black/60">Chưa bật tra cứu catalog.</p>}
                  {message.products.length > 0 && <ul className="mt-2 w-full space-y-2" aria-label="Sản phẩm tìm được từ catalog">
                    {message.products.map(product => <li key={product.id}>
                      <Link to={`/san-pham/${encodeURIComponent(product.slug)}`}
                        onClick={() => { trackInteraction("AI_RECOMMENDATION_CLICK", product.id, user?.id); changeOpen(false); }}
                        className={`block rounded-xl border border-black/15 p-3 text-[12px] hover:border-black ${focusClass}`}>
                        <strong className="block">{product.name}</strong>
                        <span className="mt-1 block">{product.price != null ? formatPrice(Number(product.price)) : "Chưa có giá"}</span>
                        <span className="mt-1 block text-black/60">{product.variants.slice(0, 4).map(v => `${v.color} · ${v.size}`).join(" / ")}</span>
                        <span className="mt-1 block underline underline-offset-2">Xem sản phẩm →</span>
                      </Link>
                    </li>)}
                  </ul>}
                </>}
              </div>)}
              {waiting && <div role="status" className="flex w-fit items-center gap-2 rounded-2xl bg-neutral-100 px-4 py-3 text-xs text-black/60">
                <span>{messages.at(-1)?.imageUrl ? "Sole đang tìm giày theo ảnh" : messages.at(-1)?.localImageUrl || messages.at(-1)?.outfitImageId ? "Sole đang phân tích outfit" : "Sole đang suy nghĩ"}</span><span className="flex gap-1" aria-hidden="true">{[0, 1, 2].map(n => <motion.span key={n} className="h-1 w-1 rounded-full bg-black"
                  animate={{ y: reduced ? 0 : [0, -3, 0] }} transition={{ duration: 0.8, repeat: Infinity, delay: n * 0.15 }} />)}</span>
              </div>}
              {messages.length === 1 && <div className="flex flex-wrap gap-2">{["Sneaker đi học dưới 1 triệu", "Giày trắng đen size 40", "Phối giày với áo thun trắng và quần jean"].map(text => <button key={text} type="button" onClick={() => { setDraft(text); setDemoState(null); inputRef.current?.focus(); }}
                className={`flex min-h-9 items-center gap-2 rounded-lg border border-black/15 px-2.5 py-1.5 text-left text-[11px] hover:border-black ${focusClass}`}>{text}<SmallIcon name="arrow" /></button>)}</div>}
            </div>
            <footer className="shrink-0 border-t border-black/10 bg-white p-3">
              {!followingLatest && <button type="button" onClick={followLatest} className={`mb-2 min-h-9 w-full rounded-lg border border-black/15 px-3 text-xs hover:bg-neutral-100 ${focusClass}`}>Về tin nhắn mới nhất ↓</button>}
              {error && <div className="mb-3 rounded-xl border border-black/20 p-3 text-xs leading-relaxed"><p role="alert">{error}</p>
                {user && backendConnected && <button type="button" disabled={waiting || typing || orderBusy || historyLoading}
                  className={`mt-1 min-h-9 underline underline-offset-2 ${focusClass}`}
                  onClick={() => { setError(""); setHistoryLoading(true); setHistoryVersion(v => v+1); }}>Tải lại hội thoại</button>}
              </div>}
              {outfitAttachment.attachment && <OutfitAttachmentPreview attachment={outfitAttachment.attachment}
                disabled={waiting || typing || orderBusy || historyLoading} onRemove={outfitAttachment.clear} />}
              {attachment && <div className="mb-2 flex items-center gap-2 rounded-xl border border-black/15 p-2">
                <img src={attachment.url} alt="Ảnh đã chọn để tìm giày" className="h-14 w-14 shrink-0 rounded-lg object-contain" />
                <div className="min-w-0 flex-1 text-[11px]">
                  <p className="truncate font-medium">{attachment.file.name}</p>
                  <p className="mt-1 text-black/60">Gửi ảnh để tìm giày tương tự. Có thể thêm size, ngân sách.</p>
                </div>
                <button type="button" aria-label="Bỏ ảnh đã chọn" onClick={() => setAttachment(null)}
                  className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-lg hover:bg-black/5 ${focusClass}`}><X size={16} /></button>
              </div>}
              <form onSubmit={submit} className="flex items-end gap-1.5 rounded-2xl border border-black/20 bg-white p-1.5 focus-within:border-black">
                <input ref={fileInputRef} type="file" accept={ASSISTANT_IMAGE_ACCEPT} className="hidden" aria-label="Chọn ảnh giày để tìm kiếm"
                  disabled={!user || !backendConnected || waiting || typing || orderBusy || historyLoading || historyFailed}
                  onChange={event => { chooseImage(event.target.files?.[0]); event.target.value = ""; }} />
                <button type="button" aria-label="Tìm giày bằng ảnh" title="Tìm giày bằng ảnh (JPEG, PNG hoặc WebP, tối đa 8 MB)"
                  disabled={!user || !backendConnected || waiting || typing || orderBusy || historyLoading || historyFailed}
                  onClick={() => fileInputRef.current?.click()}
                  className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-lg hover:bg-black/5 disabled:opacity-30 ${focusClass}`}><Camera size={18} aria-hidden="true" /></button>
                <OutfitAttachButton disabled={!user || !backendConnected || waiting || typing || orderBusy || historyLoading || historyFailed}
                  onSelect={file => { try { outfitAttachment.select(file); setAttachment(null); setError(""); } catch (cause) { setError(cause instanceof Error ? cause.message : "Không chọn được ảnh."); } }} />
                <label htmlFor={`${transcriptId}-input`} className="sr-only">Tin nhắn cho trợ lý Sole</label>
                <textarea id={`${transcriptId}-input`} ref={inputRef} value={draft} rows={1} maxLength={2000} disabled={waiting || typing || orderBusy || historyLoading || historyFailed}
                  placeholder={attachment ? "Thêm size, ngân sách…" : outfitAttachment.attachment ? "Thêm ngân sách, size, dịp…" : "Nhắn tin cho Sole…"} onChange={event => { setDraft(event.target.value); setDemoState(null); }}
                  onCompositionStart={() => { composingRef.current = true; }} onCompositionEnd={() => { composingRef.current = false; }}
                  onKeyDown={event => { if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing && !composingRef.current) { event.preventDefault(); event.currentTarget.form?.requestSubmit(); } }}
                  className="max-h-20 min-h-9 min-w-0 flex-1 resize-none bg-transparent px-1 py-1.5 text-base leading-6 text-black outline-none placeholder:text-black/45 disabled:opacity-60 sm:text-sm" />
                <button type="submit" disabled={(!draft.trim() && !attachment && !outfitAttachment.attachment) || waiting || typing || orderBusy || historyLoading || historyFailed} aria-label={attachment ? "Gửi ảnh tìm giày" : outfitAttachment.attachment ? "Gửi ảnh phối outfit" : "Gửi tin nhắn"} className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-black text-white disabled:cursor-not-allowed disabled:opacity-30 ${focusClass}`}><SmallIcon name="send" /></button>
              </form>
              <p className="mt-1.5 text-center text-[10px] leading-4 text-black/50">{onSend ? "Kiểm tra sản phẩm trước khi đặt hàng." : "Demo giao diện, chưa tra cứu sản phẩm thật."}</p>
            </footer>
          </motion.section>
        </Dialog.Content>
      </Dialog.Portal>}
    </AnimatePresence>
  </Dialog.Root>;
}
