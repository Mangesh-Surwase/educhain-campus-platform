import React, { useState } from 'react';
import { EduChainApiError, type TotpConfirmResponse, type TotpSetupResponse } from '@educhain/api-client';
import {
  Alert,
  Badge,
  Button,
  Card,
  EduChainLogo,
  Input,
  PageTransition,
  ThemeToggle,
} from '@educhain/ui';
import { Lock, LogOut, ShieldCheck, Sliders, Users } from 'lucide-react';
import { useAuth } from '../AuthContext';

export interface PortalHomeStubProps {
  portalName: string;
  nextPhaseSummary: string;
}

export const PortalHomeStub: React.FC<PortalHomeStubProps> = ({
  portalName,
  nextPhaseSummary,
}) => {
  const { user, portal, authApi, logout, logoutAll } = useAuth();
  const [totpSetup, setTotpSetup] = useState<TotpSetupResponse | null>(null);
  const [totpCode, setTotpCode] = useState('');
  const [totpConfirmed, setTotpConfirmed] = useState<TotpConfirmResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleEnable2fa = async () => {
    setError(null);
    try {
      setTotpSetup(await authApi.setup2fa());
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleConfirm2fa = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      const res = await authApi.confirm2fa({ code: totpCode.trim() });
      setTotpConfirmed(res);
      setTotpSetup(null);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <div className="flex min-h-screen bg-frost-soft text-navy-900 dark:bg-dusk-950 dark:text-frost-soft">
      {/* Admin Command Sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col justify-between border-r border-mist/25 bg-navy-600 p-4 text-white dark:bg-dusk-900 md:flex">
        <div className="space-y-6">
          <EduChainLogo variant="navy" size="sm" showTagline />
          <Badge tone="champagne">{portalName}</Badge>

          <nav aria-label="Admin Navigation" className="space-y-1.5 text-sm">
            <div className="relative flex items-center gap-2.5 rounded-xl bg-white/14 px-3 py-2 font-medium text-white shadow-frost-sm">
              <span className="absolute left-0 top-1.5 bottom-1.5 w-1 rounded-r-full bg-terracotta" />
              <ShieldCheck className="h-4 w-4 text-champagne" aria-hidden="true" />
              <span>Security Overview</span>
            </div>
            <div className="flex items-center justify-between rounded-xl px-3 py-2 text-frost/70">
              <span className="inline-flex items-center gap-2.5">
                <Users className="h-4 w-4" aria-hidden="true" />
                <span>Campus Directory</span>
              </span>
              <span className="font-mono text-[10px] text-champagne/80">Soon</span>
            </div>
            <div className="flex items-center justify-between rounded-xl px-3 py-2 text-frost/70">
              <span className="inline-flex items-center gap-2.5">
                <Sliders className="h-4 w-4" aria-hidden="true" />
                <span>Moderation Queue</span>
              </span>
              <span className="font-mono text-[10px] text-champagne/80">Soon</span>
            </div>
          </nav>
        </div>

        <div className="rounded-2xl border border-white/15 bg-white/8 p-3 text-xs">
          <p className="font-semibold text-white">{user?.fullName ?? 'Faculty Admin'}</p>
          <p className="mt-0.5 truncate font-mono text-[11px] text-champagne/85">
            {user?.email ?? 'admin@college.edu.in'}
          </p>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 h-16 border-b border-mist/25 bg-white/85 backdrop-blur-xl dark:border-mist/20 dark:bg-dusk-950/85">
          <div className="mx-auto flex h-full max-w-5xl items-center justify-between gap-4 px-6">
            <div className="flex items-center gap-3">
              <div className="md:hidden">
                <EduChainLogo size="sm" />
              </div>
              <h1 className="font-display text-base font-bold text-navy-900 dark:text-white sm:text-lg">
                Command Center · Account Security
              </h1>
            </div>
            <div className="flex items-center gap-2">
              <ThemeToggle />
              <Button variant="secondary" size="sm" onClick={logout}>
                <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                Sign Out
              </Button>
              <Button variant="ghost" size="sm" onClick={logoutAll}>
                Logout All Devices
              </Button>
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-5xl flex-1 space-y-6 px-6 py-8">
          <PageTransition className="space-y-6">
            <Card
              variant="navy"
              title={`Welcome, ${user?.fullName ?? 'Faculty Administrator'}`}
              subtitle="Verified faculty session protected with automatic session rotation."
              action={<Badge tone="champagne">{portalName}</Badge>}
            >
              <dl className="grid grid-cols-1 gap-4 text-sm sm:grid-cols-3">
                <div>
                  <dt className="text-frost/75">Email</dt>
                  <dd className="font-mono font-medium text-white">{user?.email}</dd>
                </div>
                <div>
                  <dt className="text-frost/75">Active Workspace</dt>
                  <dd className="font-mono font-medium uppercase text-champagne">{portal}</dd>
                </div>
                <div>
                  <dt className="text-frost/75">Assigned Roles</dt>
                  <dd className="font-medium text-white">{user?.roles.join(', ')}</dd>
                </div>
              </dl>
            </Card>

            <Card
              title="Two-Step Verification"
              subtitle="Protect privileged campus governance actions with an authenticator app."
            >
              {error && (
                <div className="mb-3">
                  <Alert tone="error">{error}</Alert>
                </div>
              )}
              {totpConfirmed && (
                <Alert tone="success">
                  Two-step verification enabled! Save these recovery codes safely:{' '}
                  <span className="font-mono">{totpConfirmed.recoveryCodes.join(', ')}</span>
                </Alert>
              )}

              {!totpSetup && !totpConfirmed && (
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div className="flex items-center gap-3 text-sm text-navy-700 dark:text-frost">
                    <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-frost/60 text-navy-800 dark:bg-navy-800 dark:text-champagne">
                      <Lock className="h-5 w-5" aria-hidden="true" />
                    </span>
                    <span>
                      Status:{' '}
                      <strong className="text-navy-900 dark:text-white">
                        {user?.twoFactorEnabled ? 'Enabled & Verified' : 'Not yet enrolled'}
                      </strong>
                    </span>
                  </div>
                  {!user?.twoFactorEnabled && (
                    <Button onClick={handleEnable2fa}>Set Up Authenticator App</Button>
                  )}
                </div>
              )}

              {totpSetup && (
                <form onSubmit={handleConfirm2fa} className="mt-4 space-y-4">
                  <Alert tone="info">
                    Add secret{' '}
                    <code className="font-mono font-semibold">{totpSetup.secret}</code> in Google
                    Authenticator / Authy, then enter the 6-digit code below.
                  </Alert>
                  <div className="max-w-xs">
                    <Input
                      label="6-Digit Authenticator Code"
                      inputMode="numeric"
                      maxLength={6}
                      value={totpCode}
                      onChange={(e) => setTotpCode(e.target.value)}
                      required
                    />
                  </div>
                  <div className="flex gap-2">
                    <Button type="submit">Verify &amp; Enable</Button>
                    <Button type="button" variant="ghost" onClick={() => setTotpSetup(null)}>
                      Cancel
                    </Button>
                  </div>
                </form>
              )}
            </Card>

            <Alert tone="info" title="Upcoming Admin Command Center Modules">
              {nextPhaseSummary}
            </Alert>
          </PageTransition>
        </main>
      </div>
    </div>
  );
};
