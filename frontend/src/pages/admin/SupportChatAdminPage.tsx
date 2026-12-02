import { useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, ArrowUpRight, CheckCheck, MessageSquare, Search, SendHorizontal } from "lucide-react";
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";

import { formatPrice } from "@/lib/format";
import { apiAsset } from "@/services/http";
import {
  formatChatTime,
  getAdminSupportConversation,
  listAdminSupportConversations,
  markAdminSupportRead,
  sendAdminSupportMessage,
  subscribeSupportChatStream,
  type SupportChatMessage,
  type SupportConversationSummary,
  type SupportStreamEvent,
} from "@/services/support-chat";
import "./support-chat-admin.css";

function upsertConversation(
  list: SupportConversationSummary[],
  updated: SupportConversationSummary,
): SupportConversationSummary[] {
  const without = list.filter(item => item.id !== updated.id);
  const next = [updated, ...without];
  return next.sort((a, b) => {
    const tA = a.lastMessageAt ? new Date(a.lastMessageAt).getTime() : 0;
    const tB = b.lastMessageAt ? new Date(b.lastMessageAt).getTime() : 0;
    return tB - tA || b.id - a.id;
  });
}

function appendUniqueMessage(list: SupportChatMessage[], incoming: SupportChatMessage) {
  if (list.some(item => item.id === incoming.id)) {
    return list.map(item => (item.id === incoming.id ? incoming : item));
  }
  return [...list, incoming];
}

export default function SupportChatAdminPage() {
  const queryClient = useQueryClient();
  const [conversations, setConversations] = useState<SupportConversationSummary[]>([]);
  const [loadingList, setLoadingList] = useState(true);
  const [search, setSearch] = useState("");
  const [unreadOnly, setUnreadOnly] = useState(false);

  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [activeConversation, setActiveConversation] = useState<SupportConversationSummary | null>(null);
  const [messages, setMessages] = useState<SupportChatMessage[]>([]);
  const [loadingThread, setLoadingThread] = useState(false);

  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");
  const [pageVisible, setPageVisible] = useState(() => typeof document === "undefined" || !document.hidden);

  const selectedIdRef = useRef<number | null>(selectedId);
  const unreadOnlyRef = useRef(unreadOnly);
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const composerRef = useRef<HTMLTextAreaElement>(null);
  const composingRef = useRef(false);

  useEffect(() => {
    const onVisibility = () => setPageVisible(!document.hidden);
    document.addEventListener("visibilitychange", onVisibility);
    return () => document.removeEventListener("visibilitychange", onVisibility);
  }, []);

  useEffect(() => {
    selectedIdRef.current = selectedId;
  }, [selectedId]);

  useEffect(() => {
    unreadOnlyRef.current = unreadOnly;
  }, [unreadOnly]);

  const invalidateBadge = useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ["support-chat", "admin-unread"] });
  }, [queryClient]);

  useEffect(() => {
    if (!pageVisible) return;
    let active = true;
    const timer = window.setTimeout(() => {
      listAdminSupportConversations(search, unreadOnly)
        .then(items => {
          if (!active) return;
          setConversations(items);
          setLoadingList(false);
        })
        .catch(cause => {
          if (!active) return;
          setError(cause instanceof Error ? cause.message : "Chưa tải được danh sách hội thoại.");
          setLoadingList(false);
        });
    }, 150);
    return () => {
      active = false;
      window.clearTimeout(timer);
    };
  }, [search, unreadOnly, pageVisible]);

  const selectConversation = useCallback((conversationId: number | null) => {
    selectedIdRef.current = conversationId;
    setSelectedId(conversationId);
    setError("");
    if (conversationId === null) {
      setActiveConversation(null);
      setMessages([]);
      setLoadingThread(false);
      return;
    }
    setLoadingThread(true);
    getAdminSupportConversation(conversationId)
      .then(detail => {
        if (selectedIdRef.current !== conversationId) return;
        setActiveConversation(detail.conversation);
        setMessages(detail.messages);
        if (detail.conversation.unreadForAdmin > 0) {
          void markAdminSupportRead(conversationId)
            .then(updated => {
              if (selectedIdRef.current !== conversationId) return;
              setActiveConversation(updated);
              setConversations(prev => {
                const next = upsertConversation(prev, updated);
                return unreadOnlyRef.current ? next.filter(c => c.unreadForAdmin > 0 || c.id === updated.id) : next;
              });
              invalidateBadge();
            })
            .catch(() => {});
        }
      })
      .catch(cause => {
        if (selectedIdRef.current !== conversationId) return;
        setError(cause instanceof Error ? cause.message : "Chưa tải được nội dung cuộc trò chuyện.");
      })
      .finally(() => {
        if (selectedIdRef.current === conversationId) setLoadingThread(false);
      });
  }, [invalidateBadge]);

  // Real-time SSE updates across all customer threads while this tab is visible.
  useEffect(() => {
    if (!pageVisible) return;
    let active = true;
    const unsubscribe = subscribeSupportChatStream(
      "ADMIN",
      (event: SupportStreamEvent) => {
        if (!active) return;
        invalidateBadge();

        if (event.conversation) {
          setConversations(prev => {
            const next = upsertConversation(prev, event.conversation!);
            return unreadOnlyRef.current
              ? next.filter(item => item.unreadForAdmin > 0 || item.id === selectedIdRef.current)
              : next;
          });
          if (event.conversation.id === selectedIdRef.current) {
            setActiveConversation(event.conversation);
          }
        }

        if (event.type === "message" && event.message && event.conversationId === selectedIdRef.current) {
          setMessages(prev => appendUniqueMessage(prev, event.message!));
          if (event.message.senderRole === "CUSTOMER") {
            void markAdminSupportRead(event.conversationId)
              .then(updated => {
                if (!active) return;
                setActiveConversation(updated);
                setConversations(prev => upsertConversation(prev, updated));
                invalidateBadge();
              })
              .catch(() => {});
          }
        } else if (event.type === "read" && event.conversationId === selectedIdRef.current) {
          const nowIso = new Date().toISOString();
          setMessages(prev => prev.map(msg => (
            msg.senderRole === "ADMIN" && !msg.readAt
              ? { ...msg, readAt: nowIso }
              : msg
          )));
        }
      },
    );

    return () => {
      active = false;
      unsubscribe();
    };
  }, [pageVisible, invalidateBadge]);

  // Refresh active thread when switching back to this tab.
  useEffect(() => {
    if (!pageVisible) return;
    const currentId = selectedIdRef.current;
    if (currentId === null) return;
    getAdminSupportConversation(currentId)
      .then(detail => {
        if (selectedIdRef.current !== currentId) return;
        setActiveConversation(detail.conversation);
        setMessages(detail.messages);
      })
      .catch(() => {});
  }, [pageVisible]);

  useLayoutEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: "auto" });
  }, [messages.length, selectedId]);

  async function handleSend(textOverride?: string) {
    const content = (textOverride ?? draft).trim();
    if (!content || sending || selectedId === null) return;
    setSending(true);
    setError("");
    try {
      const saved = await sendAdminSupportMessage(selectedId, content);
      setMessages(prev => appendUniqueMessage(prev, saved));
      setDraft("");
      invalidateBadge();
      composerRef.current?.focus();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Không gửi được phản hồi.");
    } finally {
      setSending(false);
    }
  }

  const totalUnread = conversations.reduce((sum, item) => sum + item.unreadForAdmin, 0);
  const latestAdminMsgId = [...messages].reverse().find(m => m.senderRole === "ADMIN")?.id;

  return (
    <section className="admin-chat-workspace" data-has-selection={selectedId !== null} aria-label="Hộp thư hỗ trợ khách hàng">
      <aside className="admin-chat-sidebar" aria-label="Danh sách hội thoại khách hàng">
        <div className="admin-chat-sidebar-head">
          <div className="admin-chat-sidebar-top">
            <h2>Hội thoại khách hàng</h2>
          </div>
          <label className="admin-chat-search">
            <Search size={16} aria-hidden="true" />
            <span className="sr-only">Tìm kiếm khách hàng</span>
            <input
              type="search"
              placeholder="Tìm theo tên, email, SĐT..."
              value={search}
              onChange={event => setSearch(event.target.value)}
            />
          </label>
          <div className="admin-chat-filters" role="tablist" aria-label="Lọc hội thoại">
            <button
              type="button"
              role="tab"
              aria-selected={!unreadOnly}
              data-active={!unreadOnly}
              className="admin-chat-filter-btn"
              onClick={() => setUnreadOnly(false)}
            >
              Tất cả
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={unreadOnly}
              data-active={unreadOnly}
              className="admin-chat-filter-btn"
              onClick={() => setUnreadOnly(true)}
            >
              Chưa đọc{totalUnread > 0 ? ` (${totalUnread})` : ""}
            </button>
          </div>
        </div>

        <div className="admin-chat-list">
          {loadingList ? (
            <p className="admin-chat-list-empty">Đang tải danh sách tin nhắn...</p>
          ) : conversations.length === 0 ? (
            <p className="admin-chat-list-empty">
              {unreadOnly ? "Không có tin nhắn chưa đọc." : "Chưa có khách hàng nào nhắn tin."}
            </p>
          ) : (
            conversations.map(conv => (
              <button
                key={conv.id}
                type="button"
                className="admin-chat-conv-item"
                data-active={conv.id === selectedId}
                data-unread={conv.unreadForAdmin > 0}
                onClick={() => selectConversation(conv.id)}
              >
                <span className="admin-chat-avatar" aria-hidden="true">
                  {conv.customerName.trim().charAt(0).toLocaleUpperCase("vi") || "K"}
                </span>
                <span className="admin-chat-conv-body">
                  <span className="admin-chat-conv-row">
                    <span className="admin-chat-conv-name">{conv.customerName}</span>
                    <span className="admin-chat-conv-time">{formatChatTime(conv.lastMessageAt)}</span>
                  </span>
                  <span className="admin-chat-conv-row">
                    <span className="admin-chat-conv-preview">
                      {conv.lastSenderRole === "ADMIN" ? "Bạn: " : ""}
                      {conv.lastMessagePreview || "Chưa có tin nhắn"}
                    </span>
                    {conv.unreadForAdmin > 0 && (
                      <span className="admin-chat-unread-pill">
                        {conv.unreadForAdmin > 99 ? "99+" : conv.unreadForAdmin}
                      </span>
                    )}
                  </span>
                </span>
              </button>
            ))
          )}
        </div>
      </aside>

      <div className="admin-chat-main">
        {!activeConversation ? (
          <div className="admin-chat-placeholder">
            <MessageSquare size={36} strokeWidth={1.6} aria-hidden="true" />
            <strong>Chọn một cuộc hội thoại để phản hồi</strong>
            <p>Tin nhắn mới từ khách hàng sẽ hiển thị tại đây.</p>
          </div>
        ) : (
          <>
            <header className="admin-chat-thread-head">
              <div className="admin-chat-customer-info">
                <button
                  type="button"
                  className="admin-chat-back-btn"
                  aria-label="Quay lại danh sách"
                  onClick={() => selectConversation(null)}
                >
                  <ArrowLeft size={16} aria-hidden="true" />
                </button>
                <span className="admin-chat-avatar" aria-hidden="true">
                  {activeConversation.customerName.trim().charAt(0).toLocaleUpperCase("vi") || "K"}
                </span>
                <div className="admin-chat-customer-meta">
                  <strong>{activeConversation.customerName}</strong>
                  <span>
                    {activeConversation.customerEmail}
                    {activeConversation.customerPhone ? ` · ${activeConversation.customerPhone}` : ""}
                  </span>
                </div>
              </div>
              <Link
                to={`/admin/hau-mai?tab=orders&customerId=${encodeURIComponent(String(activeConversation.customerId))}&customerName=${encodeURIComponent(activeConversation.customerName)}&customerEmail=${encodeURIComponent(activeConversation.customerEmail)}`}
                className="admin-chat-orders-link"
              >
                Xem đơn hàng <ArrowUpRight size={14} aria-hidden="true" />
              </Link>
            </header>

            <div className="admin-chat-messages" role="log" aria-live="polite">
              {loadingThread ? (
                <p className="admin-chat-list-empty">Đang tải nội dung hội thoại...</p>
              ) : messages.length === 0 ? (
                <p className="admin-chat-list-empty">Chưa có tin nhắn nào trong cuộc hội thoại này.</p>
              ) : (
                messages.map(msg => {
                  const isMine = msg.senderRole === "ADMIN";
                  return (
                    <div key={msg.id} className="admin-chat-msg-row" data-mine={isMine}>
                      <div className="admin-chat-bubble">
                        {msg.product && (
                          msg.product.slug ? (
                            <Link
                              to={`/san-pham/${msg.product.slug}`}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="admin-chat-product-card"
                            >
                              {msg.product.imageUrl && (
                                <img src={apiAsset(msg.product.imageUrl)} alt={msg.product.name} />
                              )}
                              <div>
                                <strong>{msg.product.name}</strong>
                                {msg.product.price != null && <span>{formatPrice(Number(msg.product.price))}</span>}
                              </div>
                            </Link>
                          ) : (
                            <div className="admin-chat-product-card">
                              {msg.product.imageUrl && (
                                <img src={apiAsset(msg.product.imageUrl)} alt={msg.product.name} />
                              )}
                              <div>
                                <strong>{msg.product.name}</strong>
                                {msg.product.price != null && <span>{formatPrice(Number(msg.product.price))}</span>}
                              </div>
                            </div>
                          )
                        )}
                        {msg.content}
                      </div>
                      <span className="admin-chat-msg-meta">
                        <span>{isMine ? `${msg.senderName} (Shop)` : activeConversation.customerName} · {formatChatTime(msg.createdAt)}</span>
                        {isMine && msg.id === latestAdminMsgId && msg.readAt && (
                          <span className="inline-flex items-center gap-0.5">
                            <CheckCheck size={13} aria-hidden="true" /> Khách đã xem
                          </span>
                        )}
                      </span>
                    </div>
                  );
                })
              )}
              <div ref={messagesEndRef} />
            </div>

            {error && <div className="admin-chat-error" role="alert">{error}</div>}

            <form
              className="admin-chat-composer"
              onSubmit={event => {
                event.preventDefault();
                void handleSend();
              }}
            >
              <textarea
                ref={composerRef}
                rows={1}
                maxLength={2000}
                placeholder={`Phản hồi ${activeConversation.customerName}... (Enter để gửi)`}
                value={draft}
                onChange={event => setDraft(event.target.value)}
                onCompositionStart={() => { composingRef.current = true; }}
                onCompositionEnd={() => { composingRef.current = false; }}
                onKeyDown={event => {
                  if (event.key === "Enter" && !event.shiftKey && !composingRef.current) {
                    event.preventDefault();
                    void handleSend();
                  }
                }}
              />
              <button
                type="submit"
                className="admin-chat-send-btn"
                disabled={sending || !draft.trim()}
              >
                <SendHorizontal size={16} aria-hidden="true" /> Gửi
              </button>
            </form>
          </>
        )}
      </div>
    </section>
  );
}
