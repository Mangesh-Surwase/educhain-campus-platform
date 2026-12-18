import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { EduChainApiError, type TotpConfirmResponse, type TotpSetupResponse } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, Input } from '@educhain/ui';
import { AdminShell } from '../components/AdminShell';

export const AdminOverviewPage: React.FC = () => {
  const { user, authApi } = useAuth();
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
    <AdminShell title="Faculty Admin Command Center">
      {error && <Alert tone="error">{error}</Alert>}

      {/* Slate Navy Command Banner */}
      <section className="relative overflow-hidden rounded-3xl border border-mist/30 bg-gradient-to-br from-navy-700 via-navy-600 to-dusk-900 p-7 text-white shadow-frost-md">
        <div className="flex flex-col justify-between gap-6 md:flex-row md:items-center">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-2">
              <Badge tone="champagne">Faculty Authority Console</Badge>
              <span className="rounded-full bg-white/12 px-2.5 py-0.5 font-mono text-[11px] text-frost">
                Verified Faculty Session
              </span>
            </div>
            <h2 className="font-display text-2xl font-extrabold sm:text-3xl">
              Welcome, {user?.fullName ?? 'Faculty Admin'}
            </h2>
            <p className="max-w-2xl text-sm text-frost/85">
              Govern campus credit policies, approve Faculty honors grants &amp; student reward
              redemptions, resolve disputes, and monitor security settings.
            </p>
          </div>
          <div className="shrink-0">
            <Link to="/credits">
              <Button variant="primary" size="lg">
                Open Credit Governance
              </Button>
            </Link>
          </div>
        </div>
      </section>

      <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
        {/* Quick Navigation to Credit Governance */}
        <Card
          title="Credit Economy & Rewards Governance"
          subtitle="Manage policies, college credit grants, catalog perks, and credit disputes."
        >
          <ul className="space-y-2 text-sm text-navy-700 dark:text-frost/85">
            <li>• Version credit policy rules (welcome bonus, hourly rates, earn cap, decay).</li>
            <li>• Approve Faculty credit nominations &amp; fulfillment vouchers.</li>
            <li>• Resolve settlement disputes and apply audited manual adjustments.</li>
          </ul>
          <div className="flex flex-wrap gap-2 pt-4">
            <Link to="/credits">
              <Button variant="secondary" size="sm">
                Credit Governance
              </Button>
            </Link>
            <Link to="/safety">
              <Button variant="secondary" size="sm">
                Safety Queue
              </Button>
            </Link>
            <Link to="/mentor-approvals">
              <Button variant="secondary" size="sm">
                Mentor Approvals
              </Button>
            </Link>
            <Link to="/announcements">
              <Button variant="secondary" size="sm">
                Announcements
              </Button>
            </Link>
            <Link to="/analytics">
              <Button variant="secondary" size="sm">
                Analytics
              </Button>
            </Link>
          </div>
        </Card>

        {/* TOTP Security Panel */}
        <Card
          title="Two-Step Verification"
          subtitle="Hardware-compatible 6-digit verification protecting Faculty Admin actions."
          action={
            <Button size="sm" onClick={() => void handleEnable2fa()}>
              Manage Authenticator
            </Button>
          }
        >
          {totpConfirmed && (
            <div className="mb-3 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-900 dark:border-emerald-700/50 dark:bg-dusk-950 dark:text-emerald-200">
              Two-factor authentication is active.
            </div>
          )}

          {totpSetup ? (
            <form onSubmit={handleConfirm2fa} className="space-y-3">
              <div className="rounded-xl border border-mist/35 bg-frost/45 p-3 font-mono text-xs dark:border-mist/25 dark:bg-dusk-950">
                Secret: <strong>{totpSetup.secret}</strong>
              </div>
              <div className="flex flex-col gap-2 sm:flex-row sm:items-end">
                <div className="flex-1">
                  <Input
                    label="6-Digit Authenticator Code"
                    value={totpCode}
                    onChange={(e) => setTotpCode(e.target.value)}
                    placeholder="000000"
                    className="font-mono tracking-[0.3em]"
                  />
                </div>
                <Button type="submit">Verify &amp; Enable</Button>
              </div>
            </form>
          ) : (
            <p className="text-xs leading-relaxed text-mist-dark dark:text-mist-light">
              Signed in as <span className="font-mono">{user?.email}</span>. Rotate your secret key
              anytime before sensitive credit policy updates.
            </p>
          )}
        </Card>
      </div>
    </AdminShell>
  );
};
