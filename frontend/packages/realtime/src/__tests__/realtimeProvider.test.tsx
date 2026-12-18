import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { ToastProvider } from '@educhain/ui';
import {
  RealtimeProvider,
  deriveWsBrokerUrl,
  useNotifications,
  type StompClientFactoryArgs,
  type StompLikeClient,
} from '../index';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '42', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

describe('@educhain/realtime', () => {
  it('derives ws/wss broker URL with access_token query parameter cleanly', () => {
    expect(deriveWsBrokerUrl('http://localhost:8080/', 'tok 123')).toBe(
      'ws://localhost:8080/ws?access_token=tok%20123',
    );
    expect(deriveWsBrokerUrl('https://campus.educhain.in', 'abc')).toBe(
      'wss://campus.educhain.in/ws?access_token=abc',
    );
  });

  it('connects STOMP on auth, streams live /user/queue/notifications alerts + toasts, and cleans up on logout', async () => {
    const callbacks = new Map<string, (msg: { body: string }) => void>();
    let activated = false;
    let deactivated = false;
    const capturedArgs: StompClientFactoryArgs[] = [];
    let readMarkedId: string | null = null;

    const factory = (args: StompClientFactoryArgs): StompLikeClient => {
      capturedArgs.push(args);
      return {
        activate: () => {
          activated = true;
          args.onConnect();
        },
        deactivate: () => {
          deactivated = true;
        },
        subscribe: (dest, cb) => {
          callbacks.set(dest, cb);
          return {
            unsubscribe: () => {
              callbacks.delete(dest);
            },
          };
        },
        publish: () => {},
      };
    };

    const Harness: React.FC = () => {
      const { apiClient, setSession, isAuthenticated, logout } = useAuth();
      const { connected, unreadCount, notifications, markRead } = useNotifications();

      useEffect(() => {
        apiClient.defaults.adapter = async (cfg) => {
          const url = cfg.url ?? '';
          const method = (cfg.method ?? 'get').toLowerCase();
          const ok = (data: unknown, meta?: unknown) => ({
            status: 200,
            statusText: 'OK',
            headers: {},
            config: cfg,
            data: { success: true, data, meta, timestamp: new Date().toISOString() },
          });

          if (url === '/api/notifications' && method === 'get') {
            return ok([], { page: 0, size: 12, totalElements: 0, totalPages: 0 });
          }
          if (url === '/api/notifications/unread-count') {
            return ok({ unreadCount: 1 });
          }
          if (url === '/api/notifications/notif-live-1/read') {
            readMarkedId = 'notif-live-1';
            return ok({
              id: 'notif-live-1',
              userId: 42,
              type: 'EXCHANGE_ACCEPTED',
              title: 'Request accepted',
              body: 'Riya accepted your Spring Boot request',
              deepLink: '/requests',
              urgent: false,
              channelStatus: { IN_APP: 'DELIVERED' },
              readAt: '2026-12-13T04:00:00Z',
              createdAt: '2026-12-13T03:59:00Z',
            });
          }
          if (url === '/api/auth/logout') {
            return ok(null);
          }
          return ok({});
        };

        if (!isAuthenticated) {
          setSession({
            accessToken: makeFakeJwt('student'),
            expiresIn: 900,
            user: {
              id: 42,
              fullName: 'Dev Student',
              email: 'dev@college.edu.in',
              primaryPortal: 'STUDENT',
              roles: ['STUDENT'],
              twoFactorEnabled: false,
            },
          });
        }
      }, [apiClient, isAuthenticated, setSession]);

      return (
        <div>
          <span data-testid="ws-connected">{String(connected)}</span>
          <span data-testid="unread-count">{unreadCount}</span>
          <span data-testid="notif-count">{notifications.length}</span>
          <button type="button" onClick={() => void markRead('notif-live-1')}>
            Read One
          </button>
          <button type="button" onClick={() => void logout()}>
            Sign Out
          </button>
        </div>
      );
    };

    render(
      <ToastProvider>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <RealtimeProvider wsBaseUrl="http://localhost:8080" clientFactory={factory}>
            <Harness />
          </RealtimeProvider>
        </AuthProvider>
      </ToastProvider>,
    );

    await waitFor(() => expect(screen.getByTestId('ws-connected')).toHaveTextContent('true'));
    expect(activated).toBe(true);
    expect(capturedArgs[0]?.connectHeaders.Authorization).toContain('Bearer ');
    expect(callbacks.has('/user/queue/notifications')).toBe(true);

    // Push live notification frame over STOMP
    act(() => {
      callbacks.get('/user/queue/notifications')?.({
        body: JSON.stringify({
          id: 'notif-live-1',
          userId: 42,
          type: 'EXCHANGE_ACCEPTED',
          title: 'Request accepted',
          body: 'Riya accepted your Spring Boot request',
          deepLink: '/requests',
          urgent: false,
          channelStatus: { IN_APP: 'DELIVERED' },
          readAt: null,
          createdAt: '2026-12-13T03:59:00Z',
        }),
      });
    });

    expect(await screen.findByText('Request accepted')).toBeInTheDocument();
    expect(screen.getByTestId('notif-count')).toHaveTextContent('1');

    fireEvent.click(screen.getByRole('button', { name: 'Read One' }));
    await waitFor(() => expect(readMarkedId).toBe('notif-live-1'));

    fireEvent.click(screen.getByRole('button', { name: 'Sign Out' }));
    await waitFor(() => expect(deactivated).toBe(true));
  });
});
