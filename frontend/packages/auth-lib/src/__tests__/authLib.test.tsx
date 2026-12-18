import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom';
import React from 'react';
import { AuthProvider, useAuth } from '../AuthContext';
import { LandingGate } from '../LandingGate';
import { RequireAuth } from '../RequireAuth';
import { AdminLoginPage } from '../screens/AdminLoginPage';
import { LoginPage } from '../screens/LoginPage';
import { PublicLandingPage } from '../screens/PublicLandingPage';
import { RegisterPage } from '../screens/RegisterPage';
import { VerifyOtpPage } from '../screens/VerifyOtpPage';
import { tokenMatchesPortal } from '../tokenStore';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: [aud.toUpperCase()], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

const MockApiBootstrap: React.FC<{
  handler: (url: string, method: string, data: unknown) => { status?: number; body: unknown };
  children: React.ReactNode;
}> = ({ handler, children }) => {
  const { apiClient } = useAuth();
  apiClient.defaults.adapter = async (cfg) => {
    const url = cfg.url ?? '';
    const method = (cfg.method ?? 'get').toLowerCase();
    const parsedData =
      typeof cfg.data === 'string' && cfg.data ? JSON.parse(cfg.data) : cfg.data;
    const result = handler(url, method, parsedData);
    return {
      status: result.status ?? 200,
      statusText: 'OK',
      headers: {},
      config: cfg,
      data: result.body,
    };
  };
  return <>{children}</>;
};

describe('auth-lib', () => {
  it('validates JWT portal audience claims', () => {
    const studentJwt = makeFakeJwt('student');
    expect(tokenMatchesPortal(studentJwt, 'student')).toBe(true);
    expect(tokenMatchesPortal(studentJwt, 'mentor')).toBe(false);
    expect(tokenMatchesPortal(studentJwt, 'admin')).toBe(false);
  });

  it('redirects unauthenticated users to login via RequireAuth', () => {
    render(
      <MemoryRouter initialEntries={['/dashboard']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <Routes>
            <Route path="/login" element={<div>Student Login Page</div>} />
            <Route
              path="/dashboard"
              element={
                <RequireAuth portal="student">
                  <div>Secret Student Dashboard</div>
                </RequireAuth>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByText('Student Login Page')).toBeInTheDocument();
  });

  it('renders protected content after matching portal session is set in memory', () => {
    const LoginScreen: React.FC = () => {
      const { setSession } = useAuth();
      const navigate = useNavigate();
      return (
        <button
          type="button"
          onClick={() => {
            setSession({
              accessToken: makeFakeJwt('student'),
              expiresIn: 900,
              user: {
                id: 10,
                fullName: 'Riya',
                email: 'riya@college.edu.in',
                primaryPortal: 'STUDENT',
                roles: ['STUDENT'],
                twoFactorEnabled: false,
              },
            });
            navigate('/');
          }}
        >
          Sign In
        </button>
      );
    };

    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <Routes>
            <Route path="/login" element={<LoginScreen />} />
            <Route
              path="/"
              element={
                <RequireAuth portal="student">
                  <div>Authenticated Student Home</div>
                </RequireAuth>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(screen.getByText('Authenticated Student Home')).toBeInTheDocument();
  });

  it('renders PublicLandingPage on unauthenticated / with interactive previews and portal switcher', () => {
    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <Routes>
            <Route
              path="/"
              element={
                <LandingGate portal="student" landing={<PublicLandingPage portal="student" />}>
                  <div>Authenticated Dashboard</div>
                </LandingGate>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(
      screen.getByRole('heading', { name: /Learn faster from campus peers & placed seniors/i }),
    ).toBeInTheDocument();
    expect(screen.getByText(/TCS Digital & Ninja Interview Prep/i)).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: 'Portal switcher' })).toBeInTheDocument();
    expect(screen.getByText(/4\. Verified Skill Transcripts/i)).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Campus platform metrics' })).toBeInTheDocument();

    const likeButton = screen.getByRole('button', { name: 'Like preview skill' });
    expect(likeButton).toHaveAttribute('aria-pressed', 'false');
    expect(likeButton).toHaveTextContent('38');
    fireEvent.click(likeButton);
    expect(likeButton).toHaveAttribute('aria-pressed', 'true');
    expect(likeButton).toHaveTextContent('39');

    fireEvent.click(screen.getByRole('button', { name: /Preview 5★ Session Reward/i }));
    expect(screen.getByRole('button', { name: /Reset Credit Preview/i })).toBeInTheDocument();
  });

  it('renders Admin landing without self-registration CTAs', () => {
    render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <PublicLandingPage portal="admin" />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByRole('button', { name: /Faculty Sign In/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Create Student Account/i })).not.toBeInTheDocument();
  });

  it('validates LoginPage credentials and renders split editorial AuthLayout', async () => {
    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <LoginPage mode="student" portalLabel="Student Portal" />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByText('Student Sign In')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Back to landing/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(await screen.findByText('Enter a valid college email address')).toBeInTheDocument();
  });

  it('supports two-step TOTP challenge flow on AdminLoginPage', async () => {
    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <MockApiBootstrap
            handler={(url) => {
              if (url === '/api/auth/admin/login') {
                return {
                  body: {
                    success: true,
                    data: {
                      twoFactorRequired: true,
                      challengeId: 'chg-99',
                      setupRequired: true,
                      secret: 'JBSWY3DPEHPK3PXP',
                    },
                    timestamp: new Date().toISOString(),
                  },
                };
              }
              return { body: { success: true, data: {}, timestamp: new Date().toISOString() } };
            }}
          >
            <AdminLoginPage portalLabel="Faculty Admin Portal" />
          </MockApiBootstrap>
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByText('1. Credentials')).toBeInTheDocument();
    expect(screen.getByText('2. Authenticator Verification')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Admin Email'), {
      target: { value: 'faculty@college.edu.in' },
    });
    fireEvent.change(screen.getByLabelText('Password'), {
      target: { value: 'StrongFacultyPass!99' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Continue to Verification' }));

    expect(await screen.findByText('Two-Factor Verification')).toBeInTheDocument();
    expect(await screen.findByText('JBSWY3DPEHPK3PXP')).toBeInTheDocument();
    expect(screen.getByLabelText('Authenticator / Recovery Code')).toBeInTheDocument();
  });

  it('shows academic email helper and mono PRN field on RegisterPage', () => {
    render(
      <MemoryRouter initialEntries={['/register']}>
        <AuthProvider portal="mentor" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <RegisterPage mode="mentor" portalLabel="Mentor / Senior Portal" />
        </AuthProvider>
      </MemoryRouter>,
    );

    const prnInput = screen.getByLabelText('PRN / Roll Number');
    expect(prnInput.className).toContain('font-mono');
    expect(screen.getByText(/Senior \/ Mentor Track enables skill verification/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('College Email'), {
      target: { value: 'aarav@college.edu.in' },
    });
    expect(screen.getByText('Verified academic email pattern detected')).toBeInTheDocument();
  });

  it('pre-fills email and submits 6-digit segmented OTP on VerifyOtpPage', async () => {
    render(
      <MemoryRouter initialEntries={['/verify?email=riya@college.edu.in']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <MockApiBootstrap
            handler={(url) => {
              if (url === '/api/auth/verify-otp') {
                return {
                  body: {
                    success: true,
                    data: { message: 'Account verified successfully.' },
                    timestamp: new Date().toISOString(),
                  },
                };
              }
              return { body: { success: true, data: {}, timestamp: new Date().toISOString() } };
            }}
          >
            <VerifyOtpPage portalLabel="Student Portal" />
          </MockApiBootstrap>
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByLabelText('College Email')).toHaveValue('riya@college.edu.in');
    const otpInput = screen.getByLabelText('6-Digit OTP');
    fireEvent.change(otpInput, { target: { value: '482910' } });
    expect(screen.getByText('6/6 digits')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Verify Account' }));
    await waitFor(() => {
      expect(screen.getByText(/Account verified successfully/i)).toBeInTheDocument();
    });
  });
});
