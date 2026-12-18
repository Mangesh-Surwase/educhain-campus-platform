import React, { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  EduChainApiError,
  type BlockedUserDto,
  type NotificationPreferenceDto,
  type NotificationPreferencesDto,
  type PrivacySettingsDto,
  type TotpConfirmResponse,
  type TotpSetupResponse,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  Input,
  SkeletonCard,
  useTheme,
  type ThemePreference,
} from '@educhain/ui';
import { notificationPreferencesSchema } from '@educhain/utils';
import { Bell, Eye, Laptop, Moon, Palette, Shield, Sun } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface SettingsPageProps {
  portalName: string;
}

type SettingsTab = 'privacy' | 'notifications' | 'appearance' | 'security';

const DEFAULT_PRIVACY: PrivacySettingsDto = {
  showEmail: false,
  showYear: true,
  showCredits: false,
  showInLeaderboard: true,
  showTranscript: true,
  searchable: true,
};

const PRIVACY_LABELS: Array<{ key: keyof PrivacySettingsDto; label: string; description: string }> =
  [
    {
      key: 'searchable',
      label: 'Searchable in Peer Discovery',
      description: 'Allow verified campus peers to find your profile.',
    },
    {
      key: 'showTranscript',
      label: 'Public Skill Transcript',
      description:
        'Allow anyone with your transcript link to view your verified skills & achievements.',
    },
    {
      key: 'showYear',
      label: 'Show Academic Year & Division',
      description: 'Display your current year and division on your public profile.',
    },
    {
      key: 'showEmail',
      label: 'Show College Email',
      description: 'Display your official college email on your profile.',
    },
    {
      key: 'showCredits',
      label: 'Show Credit Balance Summary',
      description: 'Display credit stats on your profile when enabled.',
    },
    {
      key: 'showInLeaderboard',
      label: 'Appear in Campus Leaderboard',
      description: 'Include your profile in top contributor rankings.',
    },
  ];

const THEME_OPTIONS: Array<{
  id: ThemePreference;
  label: string;
  description: string;
  icon: React.ReactNode;
}> = [
  {
    id: 'light',
    label: 'Frost Light',
    description: 'Clean Frost Ice (#F7F9FC) & Warm Champagne highlights for daylight readability.',
    icon: <Sun className="h-5 w-5 text-terracotta" aria-hidden="true" />,
  },
  {
    id: 'dark',
    label: 'Winter Dusk Dark',
    description: 'Low-glare Deep Dusk (#161D2B / #1E2738) surfaces for late-night study sessions.',
    icon: <Moon className="h-5 w-5 text-champagne" aria-hidden="true" />,
  },
  {
    id: 'system',
    label: 'System Auto',
    description: 'Automatically follows your operating system light or dark preference.',
    icon: <Laptop className="h-5 w-5 text-mist" aria-hidden="true" />,
  },
];

const PALETTE_SWATCHES = [
  { name: 'Deep Slate Navy', hex: '#3D4E6D', className: 'bg-navy-600 text-white' },
  { name: 'Mist Blue', hex: '#7D93B2', className: 'bg-mist text-white' },
  { name: 'Frost Ice', hex: '#D8E2F3', className: 'bg-frost text-navy-900' },
  { name: 'Warm Champagne', hex: '#FDE4BC', className: 'bg-champagne text-navy-900' },
  { name: 'Terracotta CTA', hex: '#CB8B59', className: 'bg-terracotta text-white' },
];

export const SettingsPage: React.FC<SettingsPageProps> = ({ portalName }) => {
  const { user, authApi, userApi, communicationApi } = useAuth();
  const { theme, setTheme } = useTheme();
  const [searchParams, setSearchParams] = useSearchParams();

  const tabParam = searchParams.get('tab');
  const initialTab: SettingsTab =
    tabParam === 'notifications' ||
    tabParam === 'appearance' ||
    tabParam === 'security' ||
    tabParam === 'privacy'
      ? tabParam
      : 'privacy';

  const [activeTab, setActiveTab] = useState<SettingsTab>(initialTab);
  const [privacy, setPrivacy] = useState<PrivacySettingsDto>(DEFAULT_PRIVACY);
  const [notifications, setNotifications] = useState<NotificationPreferenceDto[]>([]);
  const [commPrefs, setCommPrefs] = useState<NotificationPreferencesDto>({
    userId: user?.id ?? 0,
    emailEnabled: true,
    inAppEnabled: true,
    chatDigestEnabled: true,
    quietHoursStart: '',
    quietHoursEnd: '',
    updatedAt: '',
  });
  const [blockedUsers, setBlockedUsers] = useState<BlockedUserDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [savingPrivacy, setSavingPrivacy] = useState(false);
  const [savingNotifications, setSavingNotifications] = useState(false);
  const [savingCommPrefs, setSavingCommPrefs] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const [totpSetup, setTotpSetup] = useState<TotpSetupResponse | null>(null);
  const [totpCode, setTotpCode] = useState('');
  const [totpConfirmed, setTotpConfirmed] = useState<TotpConfirmResponse | null>(null);

  const selectTab = (tab: SettingsTab) => {
    setActiveTab(tab);
    setSearchParams({ tab }, { replace: true });
  };

  useEffect(() => {
    if (
      tabParam === 'privacy' ||
      tabParam === 'notifications' ||
      tabParam === 'appearance' ||
      tabParam === 'security'
    ) {
      setActiveTab(tabParam);
    }
  }, [tabParam]);

  const loadSettings = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const [priv, prefs, blocks, channelPrefs] = await Promise.all([
        userApi.getPrivacy(),
        userApi.getNotificationPreferences(),
        userApi.listBlockedUsers(),
        communicationApi.getPreferences().catch(() => null),
      ]);
      setPrivacy(priv);
      setNotifications(prefs);
      setBlockedUsers(blocks);
      if (channelPrefs && typeof channelPrefs.emailEnabled === 'boolean') {
        setCommPrefs({
          ...channelPrefs,
          quietHoursStart: channelPrefs.quietHoursStart ?? '',
          quietHoursEnd: channelPrefs.quietHoursEnd ?? '',
        });
      }
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [communicationApi, userApi]);

  useEffect(() => {
    void loadSettings();
  }, [loadSettings]);

  const handleSavePrivacy = async () => {
    setSavingPrivacy(true);
    setErrorMessage(null);
    setStatusMessage(null);
    try {
      setPrivacy(await userApi.updatePrivacy(privacy));
      setStatusMessage('Privacy settings updated.');
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSavingPrivacy(false);
    }
  };

  const toggleNotificationPref = (index: number) => {
    setNotifications((prev) =>
      prev.map((item, idx) => (idx === index ? { ...item, enabled: !item.enabled } : item)),
    );
  };

  const handleSaveNotifications = async () => {
    setSavingNotifications(true);
    setErrorMessage(null);
    setStatusMessage(null);
    try {
      setNotifications(await userApi.updateNotificationPreferences(notifications));
      setStatusMessage('Notification preferences saved.');
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSavingNotifications(false);
    }
  };

  const handleSaveChannelPreferences = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setStatusMessage(null);

    const parsed = notificationPreferencesSchema.safeParse({
      emailEnabled: commPrefs.emailEnabled,
      inAppEnabled: commPrefs.inAppEnabled,
      chatDigestEnabled: commPrefs.chatDigestEnabled,
      quietHoursStart: commPrefs.quietHoursStart?.trim() || null,
      quietHoursEnd: commPrefs.quietHoursEnd?.trim() || null,
    });
    if (!parsed.success) {
      setErrorMessage(parsed.error.issues[0]?.message ?? 'Invalid notification settings');
      return;
    }

    setSavingCommPrefs(true);
    try {
      const updated = await communicationApi.updatePreferences({
        emailEnabled: parsed.data.emailEnabled,
        inAppEnabled: parsed.data.inAppEnabled,
        chatDigestEnabled: parsed.data.chatDigestEnabled,
        quietHoursStart: parsed.data.quietHoursStart || null,
        quietHoursEnd: parsed.data.quietHoursEnd || null,
      });
      setCommPrefs({
        ...updated,
        quietHoursStart: updated.quietHoursStart ?? '',
        quietHoursEnd: updated.quietHoursEnd ?? '',
      });
      setStatusMessage('Real-time notification channels and quiet hours updated.');
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSavingCommPrefs(false);
    }
  };

  const handleUnblock = async (blockedUserId: number) => {
    setErrorMessage(null);
    setStatusMessage(null);
    try {
      await userApi.unblockUser(blockedUserId);
      setBlockedUsers((prev) => prev.filter((item) => item.blockedUserId !== blockedUserId));
      setStatusMessage('User unblocked.');
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleEnable2fa = async () => {
    setErrorMessage(null);
    try {
      setTotpSetup(await authApi.setup2fa());
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleConfirm2fa = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    try {
      const res = await authApi.confirm2fa({ code: totpCode.trim() });
      setTotpConfirmed(res);
      setTotpSetup(null);
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
      {errorMessage && <Alert tone="error">{errorMessage}</Alert>}

      {/* Settings Navigation Tabs */}
      <div
        role="tablist"
        aria-label="Settings sections"
        className="flex flex-wrap gap-2 rounded-2xl border border-mist/25 bg-white/80 p-1.5 shadow-frost-sm backdrop-blur-md dark:border-mist/20 dark:bg-dusk-900/80"
      >
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'privacy'}
          onClick={() => selectTab('privacy')}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium transition ${
            activeTab === 'privacy'
              ? 'bg-navy-600 text-white shadow-frost-sm'
              : 'text-navy-700 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800'
          }`}
        >
          <Eye className="h-4 w-4" aria-hidden="true" />
          Privacy & Visibility
        </button>

        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'notifications'}
          onClick={() => selectTab('notifications')}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium transition ${
            activeTab === 'notifications'
              ? 'bg-navy-600 text-white shadow-frost-sm'
              : 'text-navy-700 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800'
          }`}
        >
          <Bell className="h-4 w-4" aria-hidden="true" />
          Notifications
        </button>

        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'appearance'}
          onClick={() => selectTab('appearance')}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium transition ${
            activeTab === 'appearance'
              ? 'bg-navy-600 text-white shadow-frost-sm'
              : 'text-navy-700 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800'
          }`}
        >
          <Palette className="h-4 w-4" aria-hidden="true" />
          Appearance & Theme
        </button>

        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'security'}
          onClick={() => selectTab('security')}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium transition ${
            activeTab === 'security'
              ? 'bg-navy-600 text-white shadow-frost-sm'
              : 'text-navy-700 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800'
          }`}
        >
          <Shield className="h-4 w-4" aria-hidden="true" />
          Security & Sessions
          {blockedUsers.length > 0 && <Badge tone="warning">{blockedUsers.length}</Badge>}
        </button>
      </div>

      {activeTab === 'privacy' && (
        <div role="tabpanel" aria-label="Privacy & Visibility" className="space-y-6">
          <Card
            title="Privacy Controls"
            subtitle="Choose what verified peers and public transcript links can see."
          >
            {loading ? (
              <SkeletonCard />
            ) : (
              <div className="space-y-4">
                <div className="divide-y divide-mist/20 rounded-2xl border border-mist/25 bg-white/75 dark:bg-dusk-950/45">
                  {PRIVACY_LABELS.map((item) => (
                    <label
                      key={item.key}
                      className="flex cursor-pointer items-center justify-between gap-4 px-4 py-3.5"
                    >
                      <div>
                        <p className="text-sm font-medium text-navy-900 dark:text-white">
                          {item.label}
                        </p>
                        <p className="text-xs text-mist-dark dark:text-mist-light">
                          {item.description}
                        </p>
                      </div>
                      <input
                        type="checkbox"
                        checked={privacy[item.key]}
                        onChange={(e) =>
                          setPrivacy((prev) => ({ ...prev, [item.key]: e.target.checked }))
                        }
                        className="h-4 w-4 rounded border-mist/50 text-terracotta focus:ring-terracotta"
                      />
                    </label>
                  ))}
                </div>
                <div className="flex justify-end">
                  <Button
                    type="button"
                    loading={savingPrivacy}
                    onClick={() => void handleSavePrivacy()}
                  >
                    Save Privacy Settings
                  </Button>
                </div>
              </div>
            )}
          </Card>
        </div>
      )}

      {activeTab === 'notifications' && (
        <div role="tabpanel" aria-label="Notifications" className="space-y-6">
          <Card
            title="Notification Channel Preferences & Quiet Hours"
            subtitle="Manage real-time portal alerts, email notifications, offline message summaries, and quiet hours."
          >
            {loading ? (
              <SkeletonCard />
            ) : (
              <form onSubmit={handleSaveChannelPreferences} className="space-y-4">
                <div className="divide-y divide-mist/20 rounded-2xl border border-mist/25 bg-white/75 dark:bg-dusk-950/45">
                  <label className="flex cursor-pointer items-center justify-between gap-4 px-4 py-3.5">
                    <div>
                      <p className="text-sm font-medium text-navy-900 dark:text-white">
                        In-App Real-Time Notifications
                      </p>
                      <p className="text-xs text-mist-dark dark:text-mist-light">
                        Receive instant in-app notifications as activity happens.
                      </p>
                    </div>
                    <input
                      type="checkbox"
                      checked={commPrefs.inAppEnabled}
                      onChange={(e) =>
                        setCommPrefs((prev) => ({ ...prev, inAppEnabled: e.target.checked }))
                      }
                      className="h-4 w-4 rounded border-mist/50 text-terracotta focus:ring-terracotta"
                    />
                  </label>

                  <label className="flex cursor-pointer items-center justify-between gap-4 px-4 py-3.5">
                    <div>
                      <p className="text-sm font-medium text-navy-900 dark:text-white">
                        Email Activity Alerts
                      </p>
                      <p className="text-xs text-mist-dark dark:text-mist-light">
                        Receive HTML email alerts for accepted requests, session reminders, and credit grants.
                      </p>
                    </div>
                    <input
                      type="checkbox"
                      checked={commPrefs.emailEnabled}
                      onChange={(e) =>
                        setCommPrefs((prev) => ({ ...prev, emailEnabled: e.target.checked }))
                      }
                      className="h-4 w-4 rounded border-mist/50 text-terracotta focus:ring-terracotta"
                    />
                  </label>

                  <label className="flex cursor-pointer items-center justify-between gap-4 px-4 py-3.5">
                    <div>
                      <p className="text-sm font-medium text-navy-900 dark:text-white">
                        Offline Peer Chat Digest
                      </p>
                      <p className="text-xs text-mist-dark dark:text-mist-light">
                        Send an alert when a peer messages you while you are offline.
                      </p>
                    </div>
                    <input
                      type="checkbox"
                      checked={commPrefs.chatDigestEnabled}
                      onChange={(e) =>
                        setCommPrefs((prev) => ({ ...prev, chatDigestEnabled: e.target.checked }))
                      }
                      className="h-4 w-4 rounded border-mist/50 text-terracotta focus:ring-terracotta"
                    />
                  </label>
                </div>

                <div className="grid grid-cols-1 gap-4 rounded-2xl border border-mist/25 bg-frost/20 p-4 dark:bg-dusk-950/45 sm:grid-cols-2">
                  <Input
                    label="Quiet Hours Start (24h, HH:mm)"
                    mono
                    value={commPrefs.quietHoursStart ?? ''}
                    onChange={(e) =>
                      setCommPrefs((prev) => ({ ...prev, quietHoursStart: e.target.value }))
                    }
                    placeholder="22:00"
                  />
                  <Input
                    label="Quiet Hours End (24h, HH:mm)"
                    mono
                    value={commPrefs.quietHoursEnd ?? ''}
                    onChange={(e) =>
                      setCommPrefs((prev) => ({ ...prev, quietHoursEnd: e.target.value }))
                    }
                    placeholder="07:00"
                  />
                  <p className="text-xs text-mist-dark dark:text-mist-light sm:col-span-2">
                    Non-urgent emails are held during your scheduled quiet hours. Urgent safety alerts always deliver immediately.
                  </p>
                </div>

                <div className="flex justify-end">
                  <Button type="submit" loading={savingCommPrefs}>
                    Save Channel Preferences
                  </Button>
                </div>
              </form>
            )}
          </Card>

          <Card
            title="Notification Preferences"
            subtitle="Configure In-App and Email alerts per activity category."
          >
            {loading ? (
              <SkeletonCard />
            ) : notifications.length === 0 ? (
              <p className="text-sm text-mist-dark dark:text-mist-light">
                No notification preferences configured.
              </p>
            ) : (
              <div className="space-y-4">
                <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                  {notifications.map((pref, index) => (
                    <label
                      key={`${pref.channel}-${pref.eventGroup}`}
                      className="flex cursor-pointer items-center justify-between rounded-xl border border-mist/25 bg-frost/25 px-4 py-3 text-sm dark:bg-dusk-950/50"
                    >
                      <span className="font-medium text-navy-800 dark:text-frost">
                        {pref.eventGroup} · <span className="font-mono">{pref.channel}</span>
                      </span>
                      <input
                        type="checkbox"
                        checked={pref.enabled}
                        onChange={() => toggleNotificationPref(index)}
                        className="h-4 w-4 rounded border-mist/50 text-terracotta focus:ring-terracotta"
                      />
                    </label>
                  ))}
                </div>
                <div className="flex justify-end">
                  <Button
                    type="button"
                    loading={savingNotifications}
                    onClick={() => void handleSaveNotifications()}
                  >
                    Save Notification Preferences
                  </Button>
                </div>
              </div>
            )}
          </Card>
        </div>
      )}

      {activeTab === 'appearance' && (
        <div role="tabpanel" aria-label="Appearance & Theme" className="space-y-6">
          <Card
            title="Winter Dusk & Warm Amber Theme"
            subtitle="Choose how EduChain renders across all cards, calendars, and live rooms."
          >
            <div className="grid gap-4 md:grid-cols-3">
              {THEME_OPTIONS.map((option) => {
                const selected = theme === option.id;
                return (
                  <button
                    key={option.id}
                    type="button"
                    onClick={() => setTheme(option.id)}
                    aria-pressed={selected}
                    className={`flex flex-col justify-between rounded-2xl border p-4 text-left transition ${
                      selected
                        ? 'border-terracotta bg-champagne/40 shadow-frost-sm dark:bg-terracotta/15'
                        : 'border-mist/30 bg-white/75 hover:bg-frost/40 dark:bg-dusk-950/55 dark:hover:bg-navy-800/50'
                    }`}
                  >
                    <div className="space-y-2.5">
                      <div className="flex items-center justify-between">
                        {option.icon}
                        {selected && <Badge tone="terracotta">Active</Badge>}
                      </div>
                      <p className="font-display text-base font-semibold text-navy-900 dark:text-white">
                        {option.label}
                      </p>
                      <p className="text-xs leading-relaxed text-mist-dark dark:text-mist-light">
                        {option.description}
                      </p>
                    </div>
                  </button>
                );
              })}
            </div>
          </Card>

          <Card
            variant="glass"
            title="Design Palette Tokens"
            subtitle="Unified surface & action hierarchy shared across Student, Mentor, and Admin portals."
          >
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
              {PALETTE_SWATCHES.map((swatch) => (
                <div
                  key={swatch.hex}
                  className={`rounded-xl border border-mist/25 p-3 ${swatch.className}`}
                >
                  <p className="font-display text-xs font-semibold">{swatch.name}</p>
                  <p className="mt-1 font-mono text-[11px] opacity-85">{swatch.hex}</p>
                </div>
              ))}
            </div>
          </Card>
        </div>
      )}

      {activeTab === 'security' && (
        <div role="tabpanel" aria-label="Security & Sessions" className="space-y-6">
          <Card
            title="Two-Step Verification"
            subtitle="Protect your campus account with Google Authenticator or Authy."
          >
            {totpConfirmed ? (
              <Alert tone="success" title="Authenticator Enabled">
                Save your single-use recovery codes:{' '}
                <span className="font-mono">{totpConfirmed.recoveryCodes.join(', ')}</span>
              </Alert>
            ) : totpSetup ? (
              <form onSubmit={handleConfirm2fa} className="space-y-4">
                <p className="text-sm text-navy-800 dark:text-frost">
                  Secret:{' '}
                  <code className="rounded-lg border border-mist/30 bg-frost/40 px-2.5 py-1 font-mono text-xs dark:bg-dusk-950">
                    {totpSetup.secret}
                  </code>
                </p>
                <Input
                  label="Confirm 6-digit Authenticator Code"
                  mono
                  value={totpCode}
                  onChange={(e) => setTotpCode(e.target.value)}
                  placeholder="123456"
                />
                <Button type="submit">Verify &amp; Enable</Button>
              </form>
            ) : (
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2 text-sm text-navy-700 dark:text-frost">
                  <span>Authenticator Status:</span>
                  <Badge tone={user?.twoFactorEnabled ? 'success' : 'neutral'}>
                    {user?.twoFactorEnabled ? 'Enabled' : 'Not enabled'}
                  </Badge>
                </div>
                {!user?.twoFactorEnabled && (
                  <Button variant="secondary" onClick={() => void handleEnable2fa()}>
                    Set Up Authenticator
                  </Button>
                )}
              </div>
            )}
          </Card>

          <Card
            title="Blocked Users"
            subtitle="Blocked users cannot view your showcase profile or send exchange requests."
          >
            {loading ? (
              <SkeletonCard />
            ) : blockedUsers.length === 0 ? (
              <p className="text-sm text-mist-dark dark:text-mist-light">
                You have not blocked any users.
              </p>
            ) : (
              <ul className="divide-y divide-mist/20 rounded-2xl border border-mist/25 bg-white/75 dark:bg-dusk-950/45">
                {blockedUsers.map((entry) => (
                  <li
                    key={entry.blockedUserId}
                    className="flex items-center justify-between px-4 py-3 text-sm"
                  >
                    <div>
                      <p className="font-medium text-navy-900 dark:text-white">{entry.fullName}</p>
                      <p className="font-mono text-xs text-mist-dark dark:text-mist-light">
                        Blocked user #{entry.blockedUserId}
                      </p>
                    </div>
                    <Button
                      type="button"
                      variant="secondary"
                      size="sm"
                      onClick={() => void handleUnblock(entry.blockedUserId)}
                    >
                      Unblock
                    </Button>
                  </li>
                ))}
              </ul>
            )}
          </Card>
        </div>
      )}
    </PortalShell>
  );
};
