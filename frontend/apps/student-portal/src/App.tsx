import React from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import {
  AuthProvider,
  ForgotPasswordPage,
  LandingGate,
  LoginPage,
  PublicLandingPage,
  RegisterPage,
  ResetPasswordPage,
  VerifyOtpPage,
} from '@educhain/auth-lib';
import { SplashScreen, ThemeProvider, ToastProvider } from '@educhain/ui';
import { RealtimeProvider } from '@educhain/realtime';
import {
  BountyBoardPage,
  BroadcastWebinarsPage,
  ExploreMarketplacePage,
  LeaderboardPage,
  MentorDirectoryPage,
  MentorOfficeHoursPage,
  MentorshipsWorkspacePage,
  MessagesPage,
  MySkillsPage,
  NotificationsPage,
  OnboardingPage,
  PortalHomePage,
  ProfilePage,
  ProtectedProfileLayout,
  PublicTranscriptPage,
  RequestsHubPage,
  RewardsStorePage,
  ScheduleCalendarPage,
  SessionRoomPage,
  SessionsHubPage,
  SettingsPage,
  ShowcaseProfilePage,
  SkillDetailPage,
  WalletPage,
} from '@educhain/portal-ui';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

export interface PortalAppProps {
  skipInitialRefresh?: boolean;
}

export const App: React.FC<PortalAppProps> = ({ skipInitialRefresh = false }) => (
  <ThemeProvider>
    <ToastProvider>
      <SplashScreen portalLabel="Student Portal" disabled={skipInitialRefresh} />
      <AuthProvider
        portal="student"
        apiBaseUrl={API_BASE_URL}
        skipInitialRefresh={skipInitialRefresh}
      >
        <RealtimeProvider wsBaseUrl={API_BASE_URL} disableSocket={skipInitialRefresh}>
    <Routes>
      <Route path="/login" element={<LoginPage mode="student" portalLabel="Student Portal" />} />
      <Route path="/register" element={<RegisterPage mode="student" portalLabel="Student Portal" />} />
      <Route path="/verify" element={<VerifyOtpPage portalLabel="Student Portal" />} />
      <Route path="/forgot" element={<ForgotPasswordPage portalLabel="Student Portal" />} />
      <Route path="/reset" element={<ResetPasswordPage portalLabel="Student Portal" />} />
      <Route path="/transcript/:slug" element={<PublicTranscriptPage portalName="Student Portal" />} />

      <Route
        path="/"
        element={
          <LandingGate portal="student" landing={<PublicLandingPage portal="student" />}>
            <ProtectedProfileLayout portal="student">
              <PortalHomePage
                portalName="Student Portal"
                nextPhaseSummary="Explore live peer messaging, Senior Broadcast webinars, and verified campus credits."
              />
            </ProtectedProfileLayout>
          </LandingGate>
        }
      />

      <Route element={<ProtectedProfileLayout portal="student" />}>
        <Route path="/onboarding" element={<OnboardingPage portalName="Student Portal" />} />
        <Route path="/explore" element={<ExploreMarketplacePage portalName="Student Portal" />} />
        <Route path="/skills/:id" element={<SkillDetailPage portalName="Student Portal" />} />
        <Route path="/bounties" element={<BountyBoardPage portalName="Student Portal" />} />
        <Route path="/mentors" element={<MentorDirectoryPage portalName="Student Portal" />} />
        <Route path="/mentorships" element={<MentorshipsWorkspacePage portalName="Student Portal" />} />
        <Route path="/mentorships/:id" element={<MentorshipsWorkspacePage portalName="Student Portal" />} />
        <Route path="/webinars" element={<BroadcastWebinarsPage portalName="Student Portal" />} />
        <Route path="/office-hours" element={<MentorOfficeHoursPage portalName="Student Portal" />} />
        <Route path="/my-skills" element={<MySkillsPage portalName="Student Portal" />} />
        <Route path="/requests" element={<RequestsHubPage portalName="Student Portal" />} />
        <Route path="/schedule" element={<ScheduleCalendarPage portalName="Student Portal" />} />
        <Route path="/sessions" element={<SessionsHubPage portalName="Student Portal" />} />
        <Route path="/sessions/:id" element={<SessionRoomPage portalName="Student Portal" />} />
        <Route path="/wallet" element={<WalletPage portalName="Student Portal" />} />
        <Route path="/rewards" element={<RewardsStorePage portalName="Student Portal" />} />
        <Route path="/leaderboard" element={<LeaderboardPage portalName="Student Portal" />} />
        <Route path="/messages" element={<MessagesPage portalName="Student Portal" />} />
        <Route path="/notifications" element={<NotificationsPage portalName="Student Portal" />} />
        <Route path="/profile" element={<ProfilePage portalName="Student Portal" />} />
        <Route path="/u/:id" element={<ShowcaseProfilePage portalName="Student Portal" />} />
        <Route path="/settings" element={<SettingsPage portalName="Student Portal" />} />
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
        </RealtimeProvider>
      </AuthProvider>
    </ToastProvider>
  </ThemeProvider>
);
