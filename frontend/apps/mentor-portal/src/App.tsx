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
  MentorApplicationPage,
  MentorDirectoryPage,
  MentorImpactPage,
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
  VerificationQueuePage,
  WalletPage,
} from '@educhain/portal-ui';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

export interface PortalAppProps {
  skipInitialRefresh?: boolean;
}

export const App: React.FC<PortalAppProps> = ({ skipInitialRefresh = false }) => (
  <ThemeProvider>
    <ToastProvider>
      <SplashScreen portalLabel="Mentor & Senior Portal" disabled={skipInitialRefresh} />
      <AuthProvider
        portal="mentor"
        apiBaseUrl={API_BASE_URL}
        skipInitialRefresh={skipInitialRefresh}
      >
        <RealtimeProvider wsBaseUrl={API_BASE_URL} disableSocket={skipInitialRefresh}>
        <Routes>
          <Route path="/login" element={<LoginPage mode="mentor" portalLabel="Mentor / Senior Portal" />} />
          <Route path="/register" element={<RegisterPage mode="mentor" portalLabel="Mentor / Senior Portal" />} />
          <Route path="/verify" element={<VerifyOtpPage portalLabel="Mentor / Senior Portal" />} />
          <Route path="/forgot" element={<ForgotPasswordPage portalLabel="Mentor / Senior Portal" />} />
          <Route path="/reset" element={<ResetPasswordPage portalLabel="Mentor / Senior Portal" />} />
          <Route path="/transcript/:slug" element={<PublicTranscriptPage portalName="Mentor / Senior Portal" />} />

          <Route
            path="/"
            element={
              <LandingGate portal="mentor" landing={<PublicLandingPage portal="mentor" />}>
                <ProtectedProfileLayout portal="mentor">
                  <PortalHomePage
                    portalName="Mentor / Senior Portal"
                    nextPhaseSummary="Host Senior Broadcast webinars, mentor students via direct chat, and track your campus impact."
                  />
                </ProtectedProfileLayout>
              </LandingGate>
            }
          />

          <Route element={<ProtectedProfileLayout portal="mentor" />}>
            <Route path="/onboarding" element={<OnboardingPage portalName="Mentor / Senior Portal" />} />
            <Route
              path="/learn"
              element={
                <ExploreMarketplacePage
                  portalName="Mentor / Senior Portal"
                  heading="Learn from Campus Peers"
                  subtitle="Browse skills taught by fellow seniors and students across campus."
                />
              }
            />
            <Route path="/skills/:id" element={<SkillDetailPage portalName="Mentor / Senior Portal" />} />
            <Route path="/bounties" element={<BountyBoardPage portalName="Mentor / Senior Portal" />} />
            <Route path="/mentors" element={<MentorDirectoryPage portalName="Mentor / Senior Portal" />} />
            <Route path="/mentorships" element={<MentorshipsWorkspacePage portalName="Mentor / Senior Portal" />} />
            <Route path="/mentorships/:id" element={<MentorshipsWorkspacePage portalName="Mentor / Senior Portal" />} />
            <Route path="/impact" element={<MentorImpactPage portalName="Mentor / Senior Portal" />} />
            <Route path="/webinars" element={<BroadcastWebinarsPage portalName="Mentor / Senior Portal" />} />
            <Route path="/office-hours" element={<MentorOfficeHoursPage portalName="Mentor / Senior Portal" />} />
            <Route path="/apply" element={<MentorApplicationPage portalName="Mentor / Senior Portal" />} />
            <Route path="/status" element={<MentorApplicationPage portalName="Mentor / Senior Portal" />} />
            <Route path="/my-skills" element={<MySkillsPage portalName="Mentor / Senior Portal" />} />
            <Route path="/requests" element={<RequestsHubPage portalName="Mentor / Senior Portal" />} />
            <Route path="/schedule" element={<ScheduleCalendarPage portalName="Mentor / Senior Portal" />} />
            <Route path="/sessions" element={<SessionsHubPage portalName="Mentor / Senior Portal" />} />
            <Route path="/sessions/:id" element={<SessionRoomPage portalName="Mentor / Senior Portal" />} />
            <Route path="/wallet" element={<WalletPage portalName="Mentor / Senior Portal" />} />
            <Route path="/rewards" element={<RewardsStorePage portalName="Mentor / Senior Portal" />} />
            <Route path="/leaderboard" element={<LeaderboardPage portalName="Mentor / Senior Portal" />} />
            <Route path="/messages" element={<MessagesPage portalName="Mentor / Senior Portal" />} />
            <Route path="/notifications" element={<NotificationsPage portalName="Mentor / Senior Portal" />} />
            <Route
              path="/verifications"
              element={<VerificationQueuePage portalName="Mentor / Senior Portal" />}
            />
            <Route path="/profile" element={<ProfilePage portalName="Mentor / Senior Portal" />} />
            <Route path="/u/:id" element={<ShowcaseProfilePage portalName="Mentor / Senior Portal" />} />
            <Route path="/settings" element={<SettingsPage portalName="Mentor / Senior Portal" />} />
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        </RealtimeProvider>
      </AuthProvider>
    </ToastProvider>
  </ThemeProvider>
);
