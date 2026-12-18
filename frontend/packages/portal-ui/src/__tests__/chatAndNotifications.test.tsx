import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type { ChatMessageDto, ConversationDto } from '@educhain/api-client';
import {
  RealtimeProvider,
  type StompClientFactoryArgs,
  type StompLikeClient,
} from '@educhain/realtime';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { MessagesPage } from '../screens/MessagesPage';
import { ShowcaseProfilePage } from '../screens/ShowcaseProfilePage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface ChatMockState {
  conversations: ConversationDto[];
  messages: ChatMessageDto[];
  startedPayloads: unknown[];
  publishedFrames: Array<{ destination: string; body?: string }>;
  beforeQueries: Array<string | undefined>;
}

const ChatBootstrap: React.FC<{ state: ChatMockState; children: React.ReactNode }> = ({
  state,
  children,
}) => {
  const { apiClient, setSession, isAuthenticated } = useAuth();

  useEffect(() => {
    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();
      const params = (cfg.params ?? {}) as Record<string, unknown>;

      const ok = (data: unknown, meta?: unknown) => ({
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: { success: true, data, meta, timestamp: new Date().toISOString() },
      });

      if (url === '/api/users/me') {
        return ok({
          userId: 10,
          fullName: 'Riya Sharma',
          departmentId: 1,
          departmentCode: 'COMP',
          yearOfStudy: 2,
          division: 'A',
          bio: 'Full-stack learner.',
          skillsKnownSummary: ['Java'],
          skillsWantedSummary: ['React'],
          languages: ['English'],
          timezone: 'Asia/Kolkata',
          onboardingCompleted: true,
          profileCompleteness: 95,
          reliabilityScore: 5.0,
          transcriptSlug: 'riya-10',
        });
      }
      if (url === '/api/users/22/showcase') {
        return ok({
          profile: {
            userId: 22,
            fullName: 'Arjun Kulkarni',
            departmentId: 1,
            departmentCode: 'COMP',
            yearOfStudy: 4,
            division: 'A',
            bio: 'Senior mentor.',
            skillsKnownSummary: ['Spring Boot'],
            skillsWantedSummary: ['Rust'],
            languages: ['English'],
            reliabilityScore: 4.9,
            transcriptSlug: 'arjun-22',
          },
          avatarUrl: null,
          achievements: [],
        });
      }
      if (url === '/api/reviews/users/22') {
        return ok({
          reviews: [],
          reputation: { userId: 22, bayesianScore: 4.9, ratingCount: 5 },
        });
      }
      if (url === '/api/notifications') {
        return ok([], { page: 0, size: 12, totalElements: 0, totalPages: 0 });
      }
      if (url === '/api/notifications/unread-count') {
        return ok({ unreadCount: 0 });
      }
      if (url === '/api/chat/conversations' && method === 'get') {
        return ok(state.conversations);
      }
      if (url === '/api/chat/conversations' && method === 'post') {
        const body = JSON.parse(typeof cfg.data === 'string' ? cfg.data : '{}');
        state.startedPayloads.push(body);
        return ok(state.conversations[0]);
      }
      if (url === '/api/chat/conversations/conv-55/messages' && method === 'get') {
        const before = params.before as string | undefined;
        state.beforeQueries.push(before);
        if (before) {
          return ok([
            {
              id: 'm-older-1',
              conversationId: 'conv-55',
              senderId: 22,
              text: 'Earlier prep checklist uploaded',
              attachments: [],
              readBy: [22, 10],
              deliveryState: 'READ',
              createdAt: '2026-12-12T10:00:00Z',
            },
          ]);
        }
        return ok(state.messages);
      }
      if (url === '/api/chat/conversations/conv-55/read') {
        return ok({
          conversationId: 'conv-55',
          readerId: 10,
          readAt: new Date().toISOString(),
        });
      }
      if (url === '/api/files' && method === 'post') {
        return ok({
          fileId: 'att-uuid-77',
          bucket: 'attachments',
          size: 4096,
          mime: 'application/pdf',
          url: 'http://localhost:9000/attachments/notes.pdf',
        });
      }
      return ok({});
    };

    if (!isAuthenticated) {
      setSession({
        accessToken: makeFakeJwt('student'),
        expiresIn: 900,
        user: {
          id: 10,
          fullName: 'Riya Sharma',
          email: 'riya@college.edu.in',
          primaryPortal: 'STUDENT',
          roles: ['STUDENT'],
          twoFactorEnabled: false,
        },
      });
    }
  }, [apiClient, isAuthenticated, setSession, state]);

  return isAuthenticated ? <>{children}</> : <div>Bootstrapping...</div>;
};

function makeChatState(): ChatMockState {
  const recentMessages: ChatMessageDto[] = Array.from({ length: 30 }, (_, idx) => ({
    id: `m-${idx + 1}`,
    conversationId: 'conv-55',
    senderId: idx % 2 === 0 ? 22 : 10,
    text: idx === 29 ? 'Ready for your Spring Boot session?' : `History message #${idx + 1}`,
    attachments: [],
    readBy: [22, 10],
    deliveryState: 'READ',
    createdAt: new Date(Date.UTC(2026, 11, 13, 4, idx, 0)).toISOString(),
  }));

  return {
    conversations: [
      {
        id: 'conv-55',
        type: 'DIRECT',
        participantIds: [10, 22],
        peerId: 22,
        peerName: 'Arjun Kulkarni',
        peerAvatarFileId: null,
        peerOnline: true,
        contextType: 'REQUEST',
        contextId: 55,
        lastMessage: {
          senderId: 22,
          text: 'Ready for your Spring Boot session?',
          at: recentMessages[29].createdAt,
        },
        unreadCount: 1,
        createdAt: '2026-12-13T04:00:00Z',
        updatedAt: recentMessages[29].createdAt,
      },
    ],
    messages: recentMessages,
    startedPayloads: [],
    publishedFrames: [],
    beforeQueries: [],
  };
}

describe('Phase 7D real-time chat UI and Message Peer triggers', () => {
  it('opens contextual conversation, shows live typing & STOMP send/receive/read receipt, and loads older messages', async () => {
    const state = makeChatState();
    const callbacks = new Map<string, (msg: { body: string }) => void>();

    const factory = (args: StompClientFactoryArgs): StompLikeClient => ({
      activate: () => args.onConnect(),
      deactivate: () => {},
      subscribe: (dest, cb) => {
        callbacks.set(dest, cb);
        return {
          unsubscribe: () => {
            callbacks.delete(dest);
          },
        };
      },
      publish: (frame) => {
        state.publishedFrames.push(frame);
      },
    });

    render(
      <ThemeProvider>
        <ToastProvider>
          <MemoryRouter initialEntries={['/messages?peerId=22&contextType=REQUEST&contextId=55']}>
            <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
              <RealtimeProvider wsBaseUrl="http://localhost:8080" clientFactory={factory}>
                <ChatBootstrap state={state}>
                  <Routes>
                    <Route element={<ProtectedProfileLayout portal="student" />}>
                      <Route
                        path="/messages"
                        element={<MessagesPage portalName="Student Portal" />}
                      />
                    </Route>
                  </Routes>
                </ChatBootstrap>
              </RealtimeProvider>
            </AuthProvider>
          </MemoryRouter>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(
      await screen.findByText('Ready for your Spring Boot session?', {}, { timeout: 5000 }),
    ).toBeInTheDocument();
    expect(state.startedPayloads[0]).toMatchObject({
      participantId: 22,
      contextType: 'REQUEST',
      contextId: 55,
    });

    // Verify older pagination works cleanly
    fireEvent.click(await screen.findByRole('button', { name: /Load older messages/i }));
    expect(
      await screen.findByText('Earlier prep checklist uploaded', {}, { timeout: 5000 }),
    ).toBeInTheDocument();
    expect(state.beforeQueries.some((q) => Boolean(q))).toBe(true);

    // Emit ephemeral peer typing indicator
    act(() => {
      callbacks.get('/topic/conversation.conv-55.typing')?.({
        body: JSON.stringify({
          conversationId: 'conv-55',
          userId: 22,
          typing: true,
          at: new Date().toISOString(),
        }),
      });
    });
    expect(await screen.findByText('Arjun Kulkarni is typing…')).toBeInTheDocument();

    // Upload attachment + compose and send STOMP message
    const fileInput = screen.getByLabelText('Attach chat file') as HTMLInputElement;
    const pdfFile = new File(['hello'], 'notes.pdf', { type: 'application/pdf' });
    fireEvent.change(fileInput, { target: { files: [pdfFile] } });
    expect(await screen.findByText('notes.pdf', {}, { timeout: 5000 })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Message composer'), {
      target: { value: 'Yes! Sharing my notes now.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Send message' }));

    await waitFor(() =>
      expect(
        state.publishedFrames.some(
          (f) =>
            f.destination === '/app/chat.send' &&
            f.body?.includes('Yes! Sharing my notes now.') &&
            f.body?.includes('att-uuid-77'),
        ),
      ).toBe(true),
    );

    // Simulate echoed STOMP broadcast returning to thread + READ receipt
    act(() => {
      callbacks.get('/topic/conversation.conv-55')?.({
        body: JSON.stringify({
          id: 'm-live-99',
          conversationId: 'conv-55',
          senderId: 10,
          text: 'Yes! Sharing my notes now.',
          attachments: [
            { fileId: 'att-uuid-77', name: 'notes.pdf', size: 4096, mime: 'application/pdf' },
          ],
          readBy: [10],
          deliveryState: 'DELIVERED',
          createdAt: new Date().toISOString(),
        }),
      });
    });
    const renderedMatches = await screen.findAllByText('Yes! Sharing my notes now.');
    expect(renderedMatches.length).toBeGreaterThanOrEqual(2);
  });

  it('navigates from ShowcaseProfilePage Message Peer CTA into MessagesPage', async () => {
    const state = makeChatState();

    render(
      <ThemeProvider>
        <ToastProvider>
          <MemoryRouter initialEntries={['/u/22']}>
            <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
              <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
                <ChatBootstrap state={state}>
                  <Routes>
                    <Route element={<ProtectedProfileLayout portal="student" />}>
                      <Route
                        path="/u/:id"
                        element={<ShowcaseProfilePage portalName="Student Portal" />}
                      />
                      <Route
                        path="/messages"
                        element={<MessagesPage portalName="Student Portal" />}
                      />
                    </Route>
                  </Routes>
                </ChatBootstrap>
              </RealtimeProvider>
            </AuthProvider>
          </MemoryRouter>
        </ToastProvider>
      </ThemeProvider>,
    );

    const msgPeerBtn = await screen.findByRole('button', { name: /Message Peer/i }, { timeout: 5000 });
    fireEvent.click(msgPeerBtn);

    expect(
      await screen.findByText('1:1 peer & contextual exchange threads', {}, { timeout: 5000 }),
    ).toBeInTheDocument();
  });
});
