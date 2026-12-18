import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  EduChainApiError,
  type ChatAttachmentDto,
  type ChatMessageDto,
  type ConversationDto,
  type ReadReceiptEvent,
  type TypingIndicatorEvent,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { useChat } from '@educhain/realtime';
import { Alert, Badge, Button, Card, EmptyState, SkeletonCard } from '@educhain/ui';
import { chatMessageSchema, formatIstDateTime } from '@educhain/utils';
import {
  Check,
  CheckCheck,
  History,
  MessageSquare,
  Paperclip,
  Radio,
  Search,
  Send,
  X,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface MessagesPageProps {
  portalName: string;
}

const PAGE_LIMIT = 30;

function formatBytes(bytes: number): string {
  if (!bytes || bytes < 1024) return `${bytes || 0} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export const MessagesPage: React.FC<MessagesPageProps> = ({ portalName }) => {
  const { user, communicationApi, userApi } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();

  const paramConversationId = searchParams.get('conversationId');
  const paramPeerId = searchParams.get('peerId');
  const paramContextType = searchParams.get('contextType');
  const paramContextId = searchParams.get('contextId');

  const [conversations, setConversations] = useState<ConversationDto[]>([]);
  const [selectedId, setSelectedId] = useState<string | null>(paramConversationId);
  const [messages, setMessages] = useState<ChatMessageDto[]>([]);
  const [searchTerm, setSearchTerm] = useState('');
  const [loadingConversations, setLoadingConversations] = useState(true);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [loadingOlder, setLoadingOlder] = useState(false);
  const [hasMoreOlder, setHasMoreOlder] = useState(false);
  const [uploadingAttachment, setUploadingAttachment] = useState(false);
  const [draftText, setDraftText] = useState('');
  const [stagedAttachments, setStagedAttachments] = useState<ChatAttachmentDto[]>([]);
  const [peerTyping, setPeerTyping] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement>(null);
  const typingTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const peerTypingClearRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const threadEndRef = useRef<HTMLDivElement>(null);

  const activeConversation = useMemo(
    () => conversations.find((c) => c.id === selectedId) ?? null,
    [conversations, selectedId],
  );

  // Sync deep-link ?peerId=... or load existing conversations
  useEffect(() => {
    let active = true;
    const bootstrap = async () => {
      setLoadingConversations(true);
      setError(null);
      try {
        let list = await communicationApi.listConversations();

        if (paramPeerId) {
          const parsedPeerId = Number(paramPeerId);
          if (!Number.isNaN(parsedPeerId) && parsedPeerId > 0) {
            const contextType =
              paramContextType === 'REQUEST' ||
              paramContextType === 'SESSION' ||
              paramContextType === 'MENTORSHIP' ||
              paramContextType === 'GENERAL'
                ? paramContextType
                : 'GENERAL';
            const parsedContextId =
              paramContextId && !Number.isNaN(Number(paramContextId))
                ? Number(paramContextId)
                : undefined;

            const started = await communicationApi.startConversation({
              participantId: parsedPeerId,
              contextType,
              contextId: parsedContextId,
            });
            list = [started, ...list.filter((c) => c.id !== started.id)];
            if (active) {
              setSelectedId(started.id);
              setSearchParams({ conversationId: started.id }, { replace: true });
            }
          }
        } else if (paramConversationId && active) {
          setSelectedId(paramConversationId);
        } else if (list.length > 0 && active) {
          setSelectedId((prev) => prev ?? list[0].id);
        }

        if (active) {
          setConversations(list);
        }
      } catch (err) {
        if (active) {
          setError(EduChainApiError.fromAxiosError(err).message);
        }
      } finally {
        if (active) {
          setLoadingConversations(false);
        }
      }
    };

    void bootstrap();
    return () => {
      active = false;
    };
  }, [communicationApi, paramContextId, paramContextType, paramConversationId, paramPeerId, setSearchParams]);

  const handleIncomingMessage = useCallback(
    (incoming: ChatMessageDto) => {
      setMessages((prev) =>
        prev.some((m) => m.id === incoming.id) ? prev : [...prev, incoming],
      );
      setPeerTyping(false);
      setConversations((prev) => {
        const updated = prev.map((c) =>
          c.id === incoming.conversationId
            ? {
                ...c,
                lastMessage: {
                  senderId: incoming.senderId,
                  text: incoming.text || '[Attachment]',
                  at: incoming.createdAt,
                },
                updatedAt: incoming.createdAt,
                unreadCount:
                  incoming.senderId === user?.id || c.id === selectedId
                    ? 0
                    : c.unreadCount + 1,
              }
            : c,
        );
        return [...updated].sort(
          (a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime(),
        );
      });
    },
    [selectedId, user?.id],
  );

  const handleTypingEvent = useCallback(
    (event: TypingIndicatorEvent) => {
      if (event.userId === user?.id) return;
      setPeerTyping(event.typing);
      if (peerTypingClearRef.current) {
        clearTimeout(peerTypingClearRef.current);
      }
      if (event.typing) {
        peerTypingClearRef.current = setTimeout(() => setPeerTyping(false), 3500);
      }
    },
    [user?.id],
  );

  const handleReadReceipt = useCallback((receipt: ReadReceiptEvent) => {
    setMessages((prev) =>
      prev.map((m) => {
        if (m.conversationId !== receipt.conversationId) return m;
        if (m.readBy.includes(receipt.readerId)) return m;
        return {
          ...m,
          readBy: [...m.readBy, receipt.readerId],
          deliveryState: 'READ',
        };
      }),
    );
  }, []);

  const {
    connected,
    lastError,
    sendMessage: sendStompMessage,
    sendTyping,
    markRead: sendStompRead,
  } = useChat(selectedId, {
    onMessage: handleIncomingMessage,
    onTyping: handleTypingEvent,
    onReadReceipt: handleReadReceipt,
  });

  useEffect(() => {
    if (lastError) {
      setError(`${lastError.code}: ${lastError.message}`);
    }
  }, [lastError]);

  // Load recent messages when selected conversation changes
  useEffect(() => {
    if (!selectedId) {
      setMessages([]);
      setHasMoreOlder(false);
      return;
    }
    let active = true;
    const loadThread = async () => {
      setLoadingMessages(true);
      setPeerTyping(false);
      setError(null);
      try {
        const list = await communicationApi.getMessages(selectedId, { limit: PAGE_LIMIT });
        if (!active) return;
        setMessages(list);
        setHasMoreOlder(list.length >= PAGE_LIMIT);

        // Clear unread badge on open
        setConversations((prev) =>
          prev.map((c) => (c.id === selectedId ? { ...c, unreadCount: 0 } : c)),
        );
        if (connected) {
          sendStompRead();
        } else {
          void communicationApi.markConversationRead(selectedId).catch(() => {});
        }
      } catch (err) {
        if (active) {
          setError(EduChainApiError.fromAxiosError(err).message);
        }
      } finally {
        if (active) {
          setLoadingMessages(false);
        }
      }
    };
    void loadThread();
    return () => {
      active = false;
    };
  }, [communicationApi, connected, selectedId, sendStompRead]);

  useEffect(() => {
    threadEndRef.current?.scrollIntoView?.({ behavior: 'smooth' });
  }, [messages.length, selectedId]);

  const handleLoadOlder = async () => {
    if (!selectedId || messages.length === 0) return;
    const oldestAt = messages[0].createdAt;
    setLoadingOlder(true);
    setError(null);
    try {
      const older = await communicationApi.getMessages(selectedId, {
        before: oldestAt,
        limit: PAGE_LIMIT,
      });
      setMessages((prev) => {
        const seen = new Set(prev.map((m) => m.id));
        const uniqueOlder = older.filter((m) => !seen.has(m.id));
        return [...uniqueOlder, ...prev];
      });
      setHasMoreOlder(older.length >= PAGE_LIMIT);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoadingOlder(false);
    }
  };

  const handleAttachFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadingAttachment(true);
    setError(null);
    try {
      const uploaded = await userApi.uploadFile('attachments', file);
      setStagedAttachments((prev) => [
        ...prev.slice(0, 4),
        {
          fileId: uploaded.fileId,
          name: file.name,
          size: file.size,
          mime: file.type || 'application/octet-stream',
        },
      ]);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setUploadingAttachment(false);
      e.target.value = '';
    }
  };

  const handleOpenAttachment = async (fileId: string) => {
    try {
      const res = await userApi.getFileUrl(fileId);
      window.open(res.url, '_blank', 'noopener,noreferrer');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleDraftChange = (val: string) => {
    setDraftText(val);
    if (!connected || !selectedId) return;
    sendTyping(val.trim().length > 0);
    if (typingTimerRef.current) clearTimeout(typingTimerRef.current);
    if (val.trim().length > 0) {
      typingTimerRef.current = setTimeout(() => sendTyping(false), 2000);
    }
  };

  const handleSend = (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!selectedId) return;
    setError(null);

    const trimmed = draftText.trim();
    if (!trimmed && stagedAttachments.length === 0) {
      setError('Enter a message or attach a file before sending.');
      return;
    }
    if (trimmed) {
      const parsed = chatMessageSchema.safeParse({ text: trimmed });
      if (!parsed.success) {
        setError(parsed.error.issues[0]?.message ?? 'Message is too long.');
        return;
      }
    }

    if (!connected) {
      setError('Connecting to live messaging… Please try again in a moment.');
      return;
    }

    const ok = sendStompMessage(
      trimmed,
      stagedAttachments.length > 0 ? stagedAttachments : undefined,
    );
    if (ok) {
      sendTyping(false);
      setDraftText('');
      setStagedAttachments([]);
    }
  };

  const filteredConversations = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    if (!q) return conversations;
    return conversations.filter(
      (c) =>
        c.peerName.toLowerCase().includes(q) ||
        c.contextType.toLowerCase().includes(q) ||
        (c.lastMessage?.text ?? '').toLowerCase().includes(q),
    );
  }, [conversations, searchTerm]);

  return (
    <PortalShell portalName={portalName}>
      {error && <Alert tone="error">{error}</Alert>}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
        {/* Conversation List Sidebar */}
        <div className="lg:col-span-4">
          <Card
            title="Messages"
            subtitle="1:1 peer & contextual exchange threads"
            action={
              <span
                className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 font-mono text-[11px] font-semibold ${
                  connected
                    ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300'
                    : 'bg-frost/60 text-mist-dark dark:bg-dusk-950 dark:text-mist-light'
                }`}
              >
                <Radio className="h-3 w-3" aria-hidden="true" />
                {connected ? 'Connected' : 'Offline'}
              </span>
            }
          >
            <div className="mb-3">
              <div className="relative">
                <Search
                  className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-mist-dark"
                  aria-hidden="true"
                />
                <input
                  type="text"
                  aria-label="Search conversations"
                  value={searchTerm}
                  onChange={(e) => setSearchTerm(e.target.value)}
                  placeholder="Search peer or topic…"
                  className="w-full rounded-xl border border-mist/40 bg-white/90 py-2 pl-9 pr-3.5 text-sm text-navy-900 placeholder:text-mist-dark focus:border-terracotta focus:outline-none focus:ring-2 focus:ring-terracotta/30 dark:border-mist/25 dark:bg-dusk-950/75 dark:text-white"
                />
              </div>
            </div>

            {loadingConversations ? (
              <SkeletonCard />
            ) : filteredConversations.length === 0 ? (
              <EmptyState
                variant="inbox"
                title="No conversations yet"
                description="Use 'Message Peer' on a skill offer, profile, or request to start chatting."
              />
            ) : (
              <div className="space-y-1.5" role="list" aria-label="Conversations">
                {filteredConversations.map((conv) => {
                  const active = conv.id === selectedId;
                  const initials = (conv.peerName || 'P')
                    .split(' ')
                    .filter(Boolean)
                    .slice(0, 2)
                    .map((p) => p[0]?.toUpperCase())
                    .join('');
                  return (
                    <button
                      key={conv.id}
                      type="button"
                      onClick={() => {
                        setSelectedId(conv.id);
                        setSearchParams({ conversationId: conv.id }, { replace: true });
                      }}
                      className={`flex w-full items-start gap-3 rounded-2xl border p-3 text-left transition ${
                        active
                          ? 'border-terracotta bg-champagne/45 shadow-frost-sm dark:border-champagne/40 dark:bg-navy-800'
                          : 'border-mist/25 bg-white/75 hover:bg-frost/40 dark:border-mist/20 dark:bg-dusk-950/50 dark:hover:bg-navy-800/40'
                      }`}
                    >
                      <div className="relative shrink-0">
                        <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-navy-600 font-display text-xs font-bold text-champagne">
                          {initials || 'P'}
                        </div>
                        <span
                          aria-label={conv.peerOnline ? 'Online' : 'Offline'}
                          title={conv.peerOnline ? 'Online' : 'Offline'}
                          className={`absolute -bottom-0.5 -right-0.5 h-3 w-3 rounded-full border-2 border-white dark:border-dusk-900 ${
                            conv.peerOnline ? 'bg-emerald-500' : 'bg-mist/60'
                          }`}
                        />
                      </div>

                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex items-center justify-between gap-2">
                          <span className="truncate font-display text-sm font-bold text-navy-900 dark:text-white">
                            {conv.peerName}
                          </span>
                          {conv.unreadCount > 0 && (
                            <Badge tone="terracotta">{conv.unreadCount}</Badge>
                          )}
                        </div>
                        <div className="flex flex-wrap items-center gap-1.5">
                          <Badge tone="neutral">
                            {conv.contextType}
                            {conv.contextId ? ` #${conv.contextId}` : ''}
                          </Badge>
                        </div>
                        {conv.lastMessage && (
                          <p className="truncate text-xs text-mist-dark dark:text-mist-light">
                            {conv.lastMessage.text}
                          </p>
                        )}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </Card>
        </div>

        {/* Active Conversation Thread */}
        <div className="lg:col-span-8">
          {!activeConversation ? (
            <Card>
              <EmptyState
                variant="inbox"
                title="Select a conversation"
                description="Choose a thread from the sidebar or message a peer directly from any Skill Offer or Exchange Request."
              />
            </Card>
          ) : (
            <Card>
              {/* Thread Header */}
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-mist/20 pb-3.5">
                <div className="flex items-center gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                        {activeConversation.peerName}
                      </h2>
                      <span
                        className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                          activeConversation.peerOnline
                            ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300'
                            : 'bg-frost/70 text-mist-dark dark:bg-dusk-950 dark:text-mist-light'
                        }`}
                      >
                        <span
                          className={`h-1.5 w-1.5 rounded-full ${
                            activeConversation.peerOnline ? 'bg-emerald-500' : 'bg-mist'
                          }`}
                        />
                        {activeConversation.peerOnline ? 'Online' : 'Offline'}
                      </span>
                      <Badge tone="champagne">
                        {activeConversation.contextType}
                        {activeConversation.contextId ? ` #${activeConversation.contextId}` : ''}
                      </Badge>
                    </div>
                  </div>
                </div>

                {activeConversation.peerId && (
                  <Link
                    to={`/u/${activeConversation.peerId}`}
                    className="rounded-xl border border-mist/35 px-3 py-1.5 text-xs font-semibold text-navy-800 transition hover:bg-frost/50 dark:border-mist/25 dark:text-frost"
                  >
                    View Profile →
                  </Link>
                )}
              </div>

              {/* Messages Feed */}
              <div className="mt-4 flex h-[400px] flex-col justify-between">
                <div className="flex-1 space-y-3 overflow-y-auto pr-1">
                  {hasMoreOlder && (
                    <div className="flex justify-center pb-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        loading={loadingOlder}
                        onClick={() => void handleLoadOlder()}
                      >
                        <History className="mr-1.5 h-3.5 w-3.5" aria-hidden="true" />
                        Load older messages
                      </Button>
                    </div>
                  )}

                  {loadingMessages ? (
                    <SkeletonCard />
                  ) : messages.length === 0 ? (
                    <div className="flex h-full flex-col items-center justify-center text-center text-sm text-mist-dark dark:text-mist-light">
                      <MessageSquare className="mb-2 h-6 w-6 text-terracotta" aria-hidden="true" />
                      <p>Start the conversation with {activeConversation.peerName}.</p>
                    </div>
                  ) : (
                    messages.map((msg) => {
                      const isMine = msg.senderId === user?.id;
                      return (
                        <div
                          key={msg.id}
                          className={`flex flex-col ${isMine ? 'items-end' : 'items-start'}`}
                        >
                          <div
                            className={`max-w-[82%] rounded-2xl px-4 py-2.5 text-sm shadow-frost-sm ${
                              isMine
                                ? 'bg-navy-600 text-white'
                                : 'border border-mist/25 bg-frost/45 text-navy-900 dark:border-mist/20 dark:bg-dusk-950/75 dark:text-frost'
                            }`}
                          >
                            {msg.text && <p className="whitespace-pre-wrap break-words">{msg.text}</p>}

                            {msg.attachments && msg.attachments.length > 0 && (
                              <div className="mt-2 flex flex-wrap gap-1.5">
                                {msg.attachments.map((att) => (
                                  <button
                                    key={att.fileId}
                                    type="button"
                                    onClick={() => void handleOpenAttachment(att.fileId)}
                                    className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs font-medium ${
                                      isMine
                                        ? 'border-white/25 bg-white/10 text-champagne hover:bg-white/20'
                                        : 'border-mist/35 bg-white text-navy-800 hover:bg-frost/50 dark:bg-dusk-900 dark:text-frost'
                                    }`}
                                  >
                                    <Paperclip className="h-3 w-3" aria-hidden="true" />
                                    <span>{att.name}</span>
                                    <span className="font-mono text-[10px] opacity-75">
                                      ({formatBytes(att.size)})
                                    </span>
                                  </button>
                                ))}
                              </div>
                            )}
                          </div>

                          <div className="mt-1 flex items-center gap-1.5 font-mono text-[10px] text-mist-dark dark:text-mist">
                            <span>{formatIstDateTime(msg.createdAt)}</span>
                            {isMine && (
                              <span className="inline-flex items-center gap-0.5 text-terracotta-700 dark:text-champagne">
                                {msg.deliveryState === 'READ' ? (
                                  <CheckCheck className="h-3 w-3" aria-hidden="true" />
                                ) : (
                                  <Check className="h-3 w-3" aria-hidden="true" />
                                )}
                                {msg.deliveryState}
                              </span>
                            )}
                          </div>
                        </div>
                      );
                    })
                  )}
                  <div ref={threadEndRef} />
                </div>

                {/* Typing Status */}
                <div className="h-5 pt-1 text-xs font-medium text-terracotta-700 dark:text-champagne">
                  {peerTyping && <span>{activeConversation.peerName} is typing…</span>}
                </div>

                {/* Message Composer */}
                <form onSubmit={handleSend} className="mt-2 space-y-2 border-t border-mist/20 pt-3">
                  {stagedAttachments.length > 0 && (
                    <div className="flex flex-wrap gap-1.5">
                      {stagedAttachments.map((att) => (
                        <span
                          key={att.fileId}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-terracotta/35 bg-champagne/45 px-2.5 py-1 text-xs font-medium text-navy-900 dark:bg-navy-800 dark:text-champagne"
                        >
                          <Paperclip className="h-3 w-3" aria-hidden="true" />
                          {att.name}
                          <button
                            type="button"
                            aria-label={`Remove ${att.name}`}
                            onClick={() =>
                              setStagedAttachments((prev) =>
                                prev.filter((item) => item.fileId !== att.fileId),
                              )
                            }
                            className="ml-0.5 rounded hover:text-red-600"
                          >
                            <X className="h-3 w-3" aria-hidden="true" />
                          </button>
                        </span>
                      ))}
                    </div>
                  )}

                  <div className="flex items-end gap-2">
                    <input
                      ref={fileInputRef}
                      type="file"
                      className="hidden"
                      aria-label="Attach chat file"
                      onChange={(e) => void handleAttachFile(e)}
                    />
                    <Button
                      type="button"
                      variant="secondary"
                      size="sm"
                      loading={uploadingAttachment}
                      aria-label="Upload attachment"
                      onClick={() => fileInputRef.current?.click()}
                    >
                      <Paperclip className="h-4 w-4" aria-hidden="true" />
                    </Button>

                    <div className="flex-1">
                      <textarea
                        rows={2}
                        maxLength={2000}
                        aria-label="Message composer"
                        value={draftText}
                        onChange={(e) => handleDraftChange(e.target.value)}
                        onKeyDown={(e) => {
                          if (e.key === 'Enter' && !e.shiftKey) {
                            e.preventDefault();
                            handleSend();
                          }
                        }}
                        placeholder={`Message ${activeConversation.peerName} (max 2000 chars)…`}
                        className="w-full resize-none rounded-xl border border-mist/40 bg-white/90 px-3.5 py-2 text-sm text-navy-900 placeholder:text-mist-dark focus:border-terracotta focus:outline-none focus:ring-2 focus:ring-terracotta/30 dark:border-mist/25 dark:bg-dusk-950/75 dark:text-white"
                      />
                    </div>

                    <Button type="submit" variant="primary" aria-label="Send message">
                      <Send className="mr-1.5 h-4 w-4" aria-hidden="true" />
                      Send
                    </Button>
                  </div>

                  <div className="flex justify-end font-mono text-[10px] text-mist-dark dark:text-mist-light">
                    {draftText.length}/2000
                  </div>
                </form>
              </div>
            </Card>
          )}
        </div>
      </div>
    </PortalShell>
  );
};
