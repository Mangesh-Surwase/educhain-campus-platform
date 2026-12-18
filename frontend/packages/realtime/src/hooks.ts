import { useCallback, useContext, useEffect } from 'react';
import {
  RealtimeContext,
  type ConversationHandlers,
} from './RealtimeContext';

export function useNotifications() {
  const ctx = useContext(RealtimeContext);

  return {
    hasProvider: ctx.hasProvider,
    connected: ctx.connected,
    notifications: ctx.notifications,
    unreadCount: ctx.unreadCount,
    latestNotification: ctx.latestNotification,
    loading: ctx.loadingNotifications,
    refreshNotifications: ctx.refreshNotifications,
    markRead: ctx.markNotificationRead,
    markAllRead: ctx.markAllNotificationsRead,
  };
}

export function useChat(conversationId?: string | null, handlers?: ConversationHandlers) {
  const ctx = useContext(RealtimeContext);

  const onMessage = handlers?.onMessage;
  const onTyping = handlers?.onTyping;
  const onReadReceipt = handlers?.onReadReceipt;

  useEffect(() => {
    if (!conversationId) return;
    return ctx.subscribeConversation(conversationId, {
      onMessage,
      onTyping,
      onReadReceipt,
    });
  }, [conversationId, ctx, onMessage, onTyping, onReadReceipt]);

  const sendMessage = useCallback(
    (text: string, attachments?: Parameters<typeof ctx.sendChatMessage>[0]['attachments']) => {
      if (!conversationId) return false;
      return ctx.sendChatMessage({ conversationId, text, attachments });
    },
    [conversationId, ctx],
  );

  const sendTyping = useCallback(
    (typing: boolean) => {
      if (!conversationId) return false;
      return ctx.sendTyping(conversationId, typing);
    },
    [conversationId, ctx],
  );

  const markRead = useCallback(() => {
    if (!conversationId) return false;
    return ctx.sendChatRead(conversationId);
  }, [conversationId, ctx]);

  return {
    connected: ctx.connected,
    lastError: ctx.lastStompError,
    subscribeConversation: ctx.subscribeConversation,
    sendMessage,
    sendTyping,
    markRead,
    sendChatMessage: ctx.sendChatMessage,
  };
}
