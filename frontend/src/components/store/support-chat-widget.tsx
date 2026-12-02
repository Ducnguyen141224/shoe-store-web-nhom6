import { ArrowUpRight, CheckCheck, MessageCircle, SendHorizontal, Store, X } from "lucide-react";
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";

import { useAuth } from "@/components/store/auth-provider";
import { formatPrice } from "@/lib/format";
import { apiAsset } from "@/services/http";
import {
  OPEN_SUPPORT_CHAT_EVENT,
  formatChatTime,
  getAdminSupportUnreadCount,
  getCustomerSupportThread,
  getCustomerSupportUnreadCount,
  markCustomerSupportRead,
  sendCustomerSupportMessage,
  subscribeSupportChatStream,
  type SupportChatMessage,
  type SupportProductDraft,
  type SupportStreamEvent,
} from "@/services/support-chat";
import "./support-chat-widget.css";

function appendUniqueMessage(list: SupportChatMessage[], incoming: SupportChatMessage) {
  if (list.some(item => item.id === incoming.id)) {
    return list.map(item => (item.id === incoming.id ? incoming : item));
  }
  return [...list, incoming];
}

export default function SupportChatWidget({ hidden = false }: { hidden?: boolean } = {}) {
  const { user, isLoading } = useAuth();
  const isCustomer = user?.role === "CUSTOMER";
  const isAdmin = user?.role === "ADMIN";

  const [open, setOpen] = useState(false);
  const panelOpen = open && !hidden;
  const [pageVisible, setPageVisible] = useState(() => typeof document === "undefined" || !document.hidden);
  const [messages, setMessages] = useState<SupportChatMessage[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loadingThread, setLoadingThread] = useState(false);
  const [sending, setSending] = useState(false);
  const [draft, setDraft] = useState("");
  const [productDraft, setProductDraft] = useState<SupportProductDraft | null>(null);
  const [error, setError] = useState("");

  const listRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const composingRef = useRef(false);

  useEffect(() => {
    const onVisibility = () => setPageVisible(!document.hidden);
    document.addEventListener("visibilitychange", onVisibility);
    return () => document.removeEventListener("visibilitychange", onVisibility);
  }, []);

  const loadCustomerThread = useCallback(() => {
    if (!isCustomer) return;
    setLoadingThread(true);
    setError("");
    getCustomerSupportThread()
      .then(thread => {
        setMessages(thread.messages);
        setUnreadCount(0);
        if (thread.unreadCount > 0) {
          void markCustomerSupportRead().catch(() => {});
        }
      })
      .catch(cause => {
        setError(cause instanceof Error ? cause.message : "Chưa tải được cuộc trò chuyện.");
      })
      .finally(() => {
        setLoadingThread(false);
      });
  }, [isCustomer]);

  const openPanel = useCallback((product?: SupportProductDraft | null) => {
    if (product) setProductDraft(product);
    setOpen(true);
    setError("");
    loadCustomerThread();
  }, [loadCustomerThread]);

  useEffect(() => {
    const onOpenWithProduct = (event: Event) => {
      const custom = event as CustomEvent<SupportProductDraft | undefined>;
      openPanel(custom.detail ?? null);
    };
    window.addEventListener(OPEN_SUPPORT_CHAT_EVENT, onOpenWithProduct);
    return () => window.removeEventListener(OPEN_SUPPORT_CHAT_EVENT, onOpenWithProduct);
  }, [openPanel]);

  // Lightweight unread badge polling while panel is closed and tab is visible.
  useEffect(() => {
    if (!user || !pageVisible || panelOpen) return;
    let active = true;

    const refreshUnread = () => {
      if (isCustomer) {
        getCustomerSupportUnreadCount()
          .then(res => { if (active) setUnreadCount(res.unreadCount); })
          .catch(() => {});
      } else if (isAdmin) {
        getAdminSupportUnreadCount()
          .then(res => { if (active) setUnreadCount(res.unreadCount); })
          .catch(() => {});
      }
    };

    refreshUnread();
    const interval = window.setInterval(refreshUnread, 15000);
    return () => {
      active = false;
      window.clearInterval(interval);
    };
  }, [user, isCustomer, isAdmin, pageVisible, panelOpen]);

  // Real-time SSE stream only while the chat dialog is open and this tab is active.
  useEffect(() => {
    if (!isCustomer || !panelOpen || !pageVisible) return;
    let active = true;

    const unsubscribe = subscribeSupportChatStream(
      "CUSTOMER",
      (event: SupportStreamEvent) => {
        if (!active) return;
        if (event.type === "message" && event.message) {
          setMessages(prev => appendUniqueMessage(prev, event.message!));
          if (event.message.senderRole === "ADMIN" && !event.message.readAt) {
            setUnreadCount(0);
            void markCustomerSupportRead().catch(() => {});
          }
        } else if (event.type === "read") {
          const nowIso = new Date().toISOString();
          setMessages(prev => prev.map(msg => (
            msg.senderRole === "CUSTOMER" && !msg.readAt
              ? { ...msg, readAt: nowIso }
              : msg
          )));
          if (event.conversation) {
            setUnreadCount(event.conversation.unreadForCustomer);
          }
        }
      },
    );

    return () => {
      active = false;
      unsubscribe();
    };
  }, [isCustomer, panelOpen, pageVisible]);

  // Sync missed messages silently if the user switched back to this tab while chat is open.
  useEffect(() => {
    if (!isCustomer || !panelOpen || !pageVisible) return;
    let active = true;
    getCustomerSupportThread()
      .then(thread => {
        if (!active) return;
        setMessages(thread.messages);
        if (thread.unreadCount > 0) {
          setUnreadCount(0);
          void markCustomerSupportRead().catch(() => {});
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [isCustomer, panelOpen, pageVisible]);

  useLayoutEffect(() => {
    if (!panelOpen) return;
    const node = listRef.current;
    if (node) {
      node.scrollTop = node.scrollHeight;
    }
  }, [panelOpen, messages.length, loadingThread]);

  useEffect(() => {
    if (panelOpen && isCustomer) {
      inputRef.current?.focus({ preventScroll: true });
    }
  }, [panelOpen, isCustomer, productDraft]);

  useEffect(() => {
    if (!panelOpen) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") setOpen(false);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [panelOpen]);

  async function submitMessage() {
    const content = draft.trim();
    if (!content || sending || !isCustomer) return;
    setSending(true);
    setError("");
    const attachedProductId = productDraft?.id ?? null;
    const hadNoMessages = messages.length === 0;
    try {
      const saved = await sendCustomerSupportMessage(content, attachedProductId);
      setMessages(prev => appendUniqueMessage(prev, saved));
      setDraft("");
      setProductDraft(null);
      inputRef.current?.focus();
      if (hadNoMessages) {
        window.setTimeout(() => {
          getCustomerSupportThread()
            .then(thread => setMessages(thread.messages))
            .catch(() => {});
        }, 350);
      }
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Không gửi được tin nhắn. Bạn thử lại nhé.");
    } finally {
      setSending(false);
    }
  }

  const latestCustomerMsgId = [...messages].reverse().find(m => m.senderRole === "CUSTOMER")?.id;

  if (hidden) return null;

  return (
    <>
      {!panelOpen && (
        <div className="support-chat-launcher">
          <span className="support-chat-tooltip" aria-hidden="true">
            {isAdmin ? "Hộp thư khách hàng" : "Chat với chủ shop"}
          </span>
          <button
            type="button"
            className="support-chat-fab"
            onClick={() => openPanel()}
            aria-label={unreadCount > 0 ? `Chat với chủ cửa hàng (${unreadCount} tin nhắn chưa đọc)` : "Chat với chủ cửa hàng"}
            title={isAdmin ? "Hộp thư khách hàng" : "Chat trực tiếp với chủ cửa hàng"}
          >
            <MessageCircle size={23} strokeWidth={2.1} aria-hidden="true" />
            {unreadCount > 0 && (
              <span className="support-chat-fab-badge" aria-hidden="true">
                {unreadCount > 99 ? "99+" : unreadCount}
              </span>
            )}
          </button>
        </div>
      )}

      {panelOpen && (
        <section
          className="support-chat-panel"
          role="dialog"
          aria-label="Chat trực tiếp với chủ cửa hàng SOLEVA"
        >
          <header className="support-chat-header">
            <div className="support-chat-store-avatar" aria-hidden="true">S</div>
            <div className="support-chat-header-info">
              <h2>Chủ cửa hàng SOLEVA</h2>
            </div>
            <button
              type="button"
              className="support-chat-close"
              aria-label="Đóng khung chat với cửa hàng"
              onClick={() => setOpen(false)}
            >
              <X size={19} aria-hidden="true" />
            </button>
          </header>

          {isLoading ? (
            <div className="support-chat-body">
              <div className="support-chat-empty">
                <p>Đang kiểm tra phiên đăng nhập...</p>
              </div>
            </div>
          ) : !user ? (
            <div className="support-chat-body">
              <div className="support-chat-empty">
                <span className="support-chat-empty-icon" aria-hidden="true">
                  <Store size={24} />
                </span>
                <h3>Nhắn tin trực tiếp với SOLEVA</h3>
                <p>Đăng nhập để trò chuyện trực tiếp với chủ cửa hàng và lưu lại lịch sử hội thoại của bạn.</p>
                <Link
                  to="/dang-nhap"
                  className="support-chat-auth-cta"
                  onClick={() => setOpen(false)}
                >
                  Đăng nhập để bắt đầu chat
                </Link>
                <p className="support-chat-hotline-hint">
                  Hoặc gọi hotline: <a href="tel:0949276795">0949 276 795</a>
                </p>
              </div>
            </div>
          ) : isAdmin ? (
            <div className="support-chat-body">
              <div className="support-chat-empty">
                <span className="support-chat-empty-icon" aria-hidden="true">
                  <MessageCircle size={24} />
                </span>
                <h3>Không gian phản hồi khách hàng</h3>
                <p>
                  {unreadCount > 0
                    ? `Hiện có ${unreadCount} tin nhắn từ khách hàng đang chờ bạn phản hồi.`
                    : "Bạn đang đăng nhập tài khoản quản trị. Mở hộp thư Admin để trò chuyện trực tiếp với khách hàng."}
                </p>
                <Link
                  to="/admin/tin-nhan"
                  className="support-chat-auth-cta"
                  onClick={() => setOpen(false)}
                >
                  Mở hộp thư khách hàng <ArrowUpRight size={16} aria-hidden="true" />
                </Link>
              </div>
            </div>
          ) : (
            <>
              <div className="support-chat-body" ref={listRef} role="log" aria-live="polite">
                {loadingThread ? (
                  <div className="support-chat-empty">
                    <p>Đang tải lịch sử trò chuyện...</p>
                  </div>
                ) : messages.length === 0 ? (
                  <div className="support-chat-empty">
                    <span className="support-chat-empty-icon" aria-hidden="true">
                      <MessageCircle size={24} />
                    </span>
                    <h3>Xin chào {user.fullName}!</h3>
                    <p>Hãy để lại tin nhắn cho chủ cửa hàng SOLEVA, shop sẽ phản hồi trực tiếp cho bạn ngay tại đây.</p>
                  </div>
                ) : (
                  messages.map(msg => {
                    const isMine = msg.senderRole === "CUSTOMER";
                    return (
                      <div key={msg.id} className="support-chat-row" data-mine={isMine}>
                        <div className="support-chat-bubble">
                          {msg.product && (
                            msg.product.slug ? (
                              <Link
                                to={`/san-pham/${msg.product.slug}`}
                                className="support-chat-product-card"
                                onClick={() => setOpen(false)}
                              >
                                {msg.product.imageUrl && (
                                  <img
                                    src={apiAsset(msg.product.imageUrl)}
                                    alt={msg.product.name}
                                    className="support-chat-product-thumb"
                                  />
                                )}
                                <span className="support-chat-product-meta">
                                  <strong>{msg.product.name}</strong>
                                  {msg.product.price != null && <span>{formatPrice(Number(msg.product.price))}</span>}
                                </span>
                              </Link>
                            ) : (
                              <div className="support-chat-product-card">
                                {msg.product.imageUrl && (
                                  <img
                                    src={apiAsset(msg.product.imageUrl)}
                                    alt={msg.product.name}
                                    className="support-chat-product-thumb"
                                  />
                                )}
                                <span className="support-chat-product-meta">
                                  <strong>{msg.product.name}</strong>
                                  {msg.product.price != null && <span>{formatPrice(Number(msg.product.price))}</span>}
                                </span>
                              </div>
                            )
                          )}
                          {msg.content}
                        </div>
                        <span className="support-chat-meta">
                          <span>{isMine ? "Bạn" : "SOLEVA"} · {formatChatTime(msg.createdAt)}</span>
                          {isMine && msg.id === latestCustomerMsgId && msg.readAt && (
                            <span title="Chủ cửa hàng đã xem" className="inline-flex items-center gap-0.5 text-[#1746e0]">
                              <CheckCheck size={13} aria-hidden="true" /> Đã xem
                            </span>
                          )}
                        </span>
                      </div>
                    );
                  })
                )}
              </div>

              {productDraft && (
                <div className="support-chat-draft-product">
                  {productDraft.imageUrl && (
                    <img
                      src={productDraft.imageUrl}
                      alt={productDraft.name}
                      className="support-chat-product-thumb"
                    />
                  )}
                  <div className="support-chat-draft-product-copy">
                    <small>Đang hỏi về sản phẩm</small>
                    <strong>{productDraft.name}</strong>
                    <span>{formatPrice(productDraft.price)}</span>
                  </div>
                  <button
                    type="button"
                    className="support-chat-close"
                    aria-label="Bỏ đính kèm sản phẩm"
                    onClick={() => setProductDraft(null)}
                  >
                    <X size={16} aria-hidden="true" />
                  </button>
                </div>
              )}

              {error && <div className="support-chat-error" role="alert">{error}</div>}

              <form
                className="support-chat-composer"
                onSubmit={event => {
                  event.preventDefault();
                  void submitMessage();
                }}
              >
                <textarea
                  ref={inputRef}
                  rows={1}
                  maxLength={2000}
                  className="support-chat-input"
                  placeholder={productDraft ? `Nhắn shop về ${productDraft.name}...` : "Nhập tin nhắn gửi chủ cửa hàng..."}
                  value={draft}
                  onChange={event => setDraft(event.target.value)}
                  onCompositionStart={() => { composingRef.current = true; }}
                  onCompositionEnd={() => { composingRef.current = false; }}
                  onKeyDown={event => {
                    if (event.key === "Enter" && !event.shiftKey && !composingRef.current) {
                      event.preventDefault();
                      void submitMessage();
                    }
                  }}
                />
                <button
                  type="submit"
                  className="support-chat-send"
                  disabled={sending || !draft.trim()}
                  aria-label="Gửi tin nhắn"
                >
                  <SendHorizontal size={18} aria-hidden="true" />
                </button>
              </form>
            </>
          )}
        </section>
      )}
    </>
  );
}
