import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import type {
  ApiErrorPayload,
  ChatMessageDto,
  NotificationDto,
  ReadReceiptEvent,
  SendChatMessagePayload,
  TypingIndicatorEvent,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { useToast } from '@educhain/ui';

export interface StompLikeClient {
  activate: () => void;
  deactivate: () => Promise<void> | void;
  subscribe: (
    destination: string,
    callback: (message: { body: string }) => void,
  ) => { unsubscribe: () => void };
  publish: (params: { destination: string; body?: string }) => void;
}

export interface StompClientFactoryArgs {
  brokerURL: string;
  connectHeaders: Record<string, string>;
  onConnect: () => void;
  onDisconnect: () => void;
  onStompError: (message: string) => void;
}

export interface ConversationHandlers {
  onMessage?: (message: ChatMessageDto) => void;
  onTyping?: (event: TypingIndicatorEvent) => void;
  onReadReceipt?: (event: ReadReceiptEvent) => void;
}

export interface RealtimeContextValue {
  hasProvider: boolean;
  connected: boolean;
  notifications: NotificationDto[];
  unreadCount: number;
  latestNotification: NotificationDto | null;
  lastStompError: ApiErrorPayload | null;
  loadingNotifications: boolean;
  refreshNotifications: () => Promise<void>;
  markNotificationRead: (id: string) => Promise<void>;
  markAllNotificationsRead: () => Promise<void>;
  subscribeConversation: (conversationId: string, handlers: ConversationHandlers) => () => void;
  sendChatMessage: (payload: SendChatMessagePayload) => boolean;
  sendTyping: (conversationId: string, typing: boolean) => boolean;
  sendChatRead: (conversationId: string) => boolean;
}

const NOOP_CONTEXT: RealtimeContextValue = {
  hasProvider: false,
  connected: false,
  notifications: [],
  unreadCount: 0,
  latestNotification: null,
  lastStompError: null,
  loadingNotifications: false,
  refreshNotifications: async () => {},
  markNotificationRead: async () => {},
  markAllNotificationsRead: async () => {},
  subscribeConversation: () => () => {},
  sendChatMessage: () => false,
  sendTyping: () => false,
  sendChatRead: () => false,
};

export const RealtimeContext = createContext<RealtimeContextValue>(NOOP_CONTEXT);

export interface RealtimeProviderProps {
  wsBaseUrl?: string;
  disableSocket?: boolean;
  clientFactory?: (args: StompClientFactoryArgs) => StompLikeClient;
  children: React.ReactNode;
}

export function deriveWsBrokerUrl(httpOrWsBase: string, accessToken: string): string {
  const cleaned = httpOrWsBase.replace(/\/+$/, '');
  let wsBase = cleaned;
  if (cleaned.startsWith('https://')) {
    wsBase = `wss://${cleaned.slice('https://'.length)}`;
  } else if (cleaned.startsWith('http://')) {
    wsBase = `ws://${cleaned.slice('http://'.length)}`;
  } else if (!cleaned.startsWith('ws://') && !cleaned.startsWith('wss://')) {
    wsBase = `ws://${cleaned}`;
  }
  return `${wsBase}/ws?access_token=${encodeURIComponent(accessToken)}`;
}

function safeJsonParse<T>(raw: string): T | null {
  try {
    return JSON.parse(raw) as T;
  } catch {
    return null;
  }
}

export const RealtimeProvider: React.FC<RealtimeProviderProps> = ({
  wsBaseUrl,
  disableSocket = false,
  clientFactory,
  children,
}) => {
  const { apiClient, communicationApi, accessToken, isAuthenticated } = useAuth();
  const { toast } = useToast();

  const [connected, setConnected] = useState(false);
  const [notifications, setNotifications] = useState<NotificationDto[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [latestNotification, setLatestNotification] = useState<NotificationDto | null>(null);
  const [lastStompError, setLastStompError] = useState<ApiErrorPayload | null>(null);
  const [loadingNotifications, setLoadingNotifications] = useState(false);

  const clientRef = useRef<StompLikeClient | null>(null);
  const listenersRef = useRef<Map<string, Set<ConversationHandlers>>>(new Map());
  const activeConvSubsRef = useRef<Map<string, Array<{ unsubscribe: () => void }>>>(new Map());
  const toastRef = useRef(toast);
  toastRef.current = toast;

  const refreshNotifications = useCallback(async () => {
    if (!isAuthenticated) {
      setNotifications([]);
      setUnreadCount(0);
      return;
    }
    setLoadingNotifications(true);
    try {
      const [feed, count] = await Promise.all([
        communicationApi.listNotifications({ page: 0, size: 12 }),
        communicationApi.getUnreadCount(),
      ]);
      setNotifications(Array.isArray(feed.items) ? feed.items : []);
      setUnreadCount(typeof count === 'number' ? count : 0);
    } catch {
      // Keep graceful state when communication-service is unreachable or mocked out in unrelated unit tests
    } finally {
      setLoadingNotifications(false);
    }
  }, [communicationApi, isAuthenticated]);

  useEffect(() => {
    if (!isAuthenticated || !accessToken) {
      setNotifications([]);
      setUnreadCount(0);
      setLatestNotification(null);
      setLastStompError(null);
      setConnected(false);
      return;
    }
    void refreshNotifications();
  }, [accessToken, isAuthenticated, refreshNotifications]);

  const attachConversationTopics = useCallback(
    (client: StompLikeClient, conversationId: string) => {
      if (activeConvSubsRef.current.has(conversationId)) {
        return;
      }
      const dispatch = (fn: (h: ConversationHandlers) => void) => {
        const set = listenersRef.current.get(conversationId);
        if (!set) return;
        for (const handler of set) {
          fn(handler);
        }
      };

      const subs = [
        client.subscribe(`/topic/conversation.${conversationId}`, (msg) => {
          const parsed = safeJsonParse<ChatMessageDto>(msg.body);
          if (parsed) dispatch((h) => h.onMessage?.(parsed));
        }),
        client.subscribe(`/topic/conversation.${conversationId}.typing`, (msg) => {
          const parsed = safeJsonParse<TypingIndicatorEvent>(msg.body);
          if (parsed) dispatch((h) => h.onTyping?.(parsed));
        }),
        client.subscribe(`/topic/conversation.${conversationId}.read`, (msg) => {
          const parsed = safeJsonParse<ReadReceiptEvent>(msg.body);
          if (parsed) dispatch((h) => h.onReadReceipt?.(parsed));
        }),
      ];
      activeConvSubsRef.current.set(conversationId, subs);
    },
    [],
  );

  useEffect(() => {
    if (!isAuthenticated || !accessToken || disableSocket) {
      if (clientRef.current) {
        void clientRef.current.deactivate();
        clientRef.current = null;
      }
      activeConvSubsRef.current.clear();
      setConnected(false);
      return;
    }

    const resolvedBase =
      wsBaseUrl ??
      apiClient.defaults.baseURL ??
      (typeof window !== 'undefined' ? window.location.origin : 'http://localhost:8080');
    const brokerURL = deriveWsBrokerUrl(resolvedBase, accessToken);
    const connectHeaders = { Authorization: `Bearer ${accessToken}` };

    let notifSub: { unsubscribe: () => void } | null = null;
    let errorSub: { unsubscribe: () => void } | null = null;
    let mounted = true;

    const handleConnected = (client: StompLikeClient) => {
      if (!mounted) return;
      setConnected(true);
      setLastStompError(null);

      notifSub = client.subscribe('/user/queue/notifications', (msg) => {
        const dto = safeJsonParse<NotificationDto>(msg.body);
        if (!dto) return;
        setLatestNotification(dto);
        setNotifications((prev) => [dto, ...prev.filter((item) => item.id !== dto.id)].slice(0, 30));
        setUnreadCount((prev) => prev + 1);
        toastRef.current({
          title: dto.title,
          description: dto.body,
          tone: dto.urgent ? 'warning' : 'info',
        });
      });

      errorSub = client.subscribe('/user/queue/errors', (msg) => {
        const err = safeJsonParse<ApiErrorPayload>(msg.body);
        if (err) {
          setLastStompError(err);
          toastRef.current({
            title: err.code || 'Messaging Error',
            description: err.message,
            tone: 'error',
          });
        }
      });

      for (const conversationId of listenersRef.current.keys()) {
        attachConversationTopics(client, conversationId);
      }
    };

    let client: StompLikeClient;
    if (clientFactory) {
      client = clientFactory({
        brokerURL,
        connectHeaders,
        onConnect: () => handleConnected(client),
        onDisconnect: () => mounted && setConnected(false),
        onStompError: (message) =>
          mounted && setLastStompError({ code: 'INTERNAL_ERROR', message }),
      });
    } else {
      const stomp = new Client({
        brokerURL,
        connectHeaders,
        reconnectDelay: 5000,
        heartbeatIncoming: 10000,
        heartbeatOutgoing: 10000,
      });
      const wrapped: StompLikeClient = {
        activate: () => stomp.activate(),
        deactivate: () => stomp.deactivate(),
        subscribe: (destination, callback): StompSubscription =>
          stomp.subscribe(destination, (frame: IMessage) => callback({ body: frame.body })),
        publish: (params) => stomp.publish(params),
      };
      stomp.onConnect = () => handleConnected(wrapped);
      stomp.onWebSocketClose = () => mounted && setConnected(false);
      stomp.onStompError = (frame) => {
        if (!mounted) return;
        setLastStompError({
          code: 'UNAUTHORIZED',
          message: frame.headers['message'] || 'Real-time connection rejected',
        });
      };
      client = wrapped;
    }

    clientRef.current = client;
    client.activate();

    return () => {
      mounted = false;
      notifSub?.unsubscribe();
      errorSub?.unsubscribe();
      for (const subs of activeConvSubsRef.current.values()) {
        subs.forEach((s) => s.unsubscribe());
      }
      activeConvSubsRef.current.clear();
      void client.deactivate();
      if (clientRef.current === client) {
        clientRef.current = null;
      }
      setConnected(false);
    };
  }, [
    accessToken,
    apiClient.defaults.baseURL,
    attachConversationTopics,
    clientFactory,
    disableSocket,
    isAuthenticated,
    wsBaseUrl,
  ]);

  const markNotificationRead = useCallback(
    async (id: string) => {
      const updated = await communicationApi.markNotificationRead(id);
      let decremented = false;
      setNotifications((prev) =>
        prev.map((item) => {
          if (item.id === id) {
            if (!item.readAt) decremented = true;
            return updated;
          }
          return item;
        }),
      );
      if (decremented) {
        setUnreadCount((prev) => Math.max(0, prev - 1));
      } else {
        void communicationApi
          .getUnreadCount()
          .then(setUnreadCount)
          .catch(() => {});
      }
    },
    [communicationApi],
  );

  const markAllNotificationsRead = useCallback(async () => {
    await communicationApi.markAllNotificationsRead();
    const readAt = new Date().toISOString();
    setNotifications((prev) => prev.map((item) => (item.readAt ? item : { ...item, readAt })));
    setUnreadCount(0);
  }, [communicationApi]);

  const subscribeConversation = useCallback(
    (conversationId: string, handlers: ConversationHandlers) => {
      const set = listenersRef.current.get(conversationId) ?? new Set<ConversationHandlers>();
      set.add(handlers);
      listenersRef.current.set(conversationId, set);

      if (connected && clientRef.current) {
        attachConversationTopics(clientRef.current, conversationId);
      }

      return () => {
        const current = listenersRef.current.get(conversationId);
        if (!current) return;
        current.delete(handlers);
        if (current.size === 0) {
          listenersRef.current.delete(conversationId);
          const subs = activeConvSubsRef.current.get(conversationId);
          subs?.forEach((s) => s.unsubscribe());
          activeConvSubsRef.current.delete(conversationId);
        }
      };
    },
    [attachConversationTopics, connected],
  );

  const sendChatMessage = useCallback(
    (payload: SendChatMessagePayload): boolean => {
      if (!clientRef.current || !connected) return false;
      clientRef.current.publish({
        destination: '/app/chat.send',
        body: JSON.stringify(payload),
      });
      return true;
    },
    [connected],
  );

  const sendTyping = useCallback(
    (conversationId: string, typing: boolean): boolean => {
      if (!clientRef.current || !connected) return false;
      clientRef.current.publish({
        destination: '/app/chat.typing',
        body: JSON.stringify({ conversationId, typing }),
      });
      return true;
    },
    [connected],
  );

  const sendChatRead = useCallback(
    (conversationId: string): boolean => {
      if (!clientRef.current || !connected) return false;
      clientRef.current.publish({
        destination: '/app/chat.read',
        body: JSON.stringify({ conversationId }),
      });
      return true;
    },
    [connected],
  );

  const value = useMemo<RealtimeContextValue>(
    () => ({
      hasProvider: true,
      connected,
      notifications,
      unreadCount,
      latestNotification,
      lastStompError,
      loadingNotifications,
      refreshNotifications,
      markNotificationRead,
      markAllNotificationsRead,
      subscribeConversation,
      sendChatMessage,
      sendTyping,
      sendChatRead,
    }),
    [
      connected,
      notifications,
      unreadCount,
      latestNotification,
      lastStompError,
      loadingNotifications,
      refreshNotifications,
      markNotificationRead,
      markAllNotificationsRead,
      subscribeConversation,
      sendChatMessage,
      sendTyping,
      sendChatRead,
    ],
  );

  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>;
};

export function useRealtime(): RealtimeContextValue {
  return useContext(RealtimeContext);
}
