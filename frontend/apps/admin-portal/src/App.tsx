import React from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { SplashScreen, ThemeProvider, ToastProvider } from '@educhain/ui';
import {
  AdminLoginPage,
  AuthProvider,
  ForgotPasswordPage,
  LandingGate,
  PublicLandingPage,
  RequireAuth,
  ResetPasswordPage,
} from '@educhain/auth-lib';
import { RealtimeProvider } from '@educhain/realtime';
import { AdminAnalyticsPage } from './screens/AdminAnalyticsPage';
import { AdminAnnouncementsPage } from './screens/AdminAnnouncementsPage';
import { AdminAuditLogsPage } from './screens/AdminAuditLogsPage';
import { AdminCreditGovernancePage } from './screens/AdminCreditGovernancePage';
import { AdminMentorApprovalsPage } from './screens/AdminMentorApprovalsPage';
import { AdminNotificationsPage } from './screens/AdminNotificationsPage';
import { AdminOverviewPage } from './screens/AdminOverviewPage';
import { AdminSafetyQueuePage } from './screens/AdminSafetyQueuePage';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

export interface PortalAppProps {
  skipInitialRefresh?: boolean;
}

export const App: React.FC<PortalAppProps> = ({ skipInitialRefresh = false }) => (
  <ThemeProvider>
    <ToastProvider>
      <SplashScreen portalLabel="Faculty Admin Portal" disabled={skipInitialRefresh} />
      <AuthProvider
        portal="admin"
        apiBaseUrl={API_BASE_URL}
        skipInitialRefresh={skipInitialRefresh}
      >
        <RealtimeProvider wsBaseUrl={API_BASE_URL} disableSocket={skipInitialRefresh}>
    <Routes>
      <Route path="/login" element={<AdminLoginPage portalLabel="Faculty Admin Portal" />} />
      <Route path="/forgot" element={<ForgotPasswordPage portalLabel="Faculty Admin Portal" />} />
      <Route path="/reset" element={<ResetPasswordPage portalLabel="Faculty Admin Portal" />} />
      <Route
        path="/"
        element={
          <LandingGate portal="admin" landing={<PublicLandingPage portal="admin" />}>
            <RequireAuth portal="admin">
              <AdminOverviewPage />
            </RequireAuth>
          </LandingGate>
        }
      />
      <Route
        path="/safety"
        element={
          <RequireAuth portal="admin">
            <AdminSafetyQueuePage />
          </RequireAuth>
        }
      />
      <Route
        path="/mentor-approvals"
        element={
          <RequireAuth portal="admin">
            <AdminMentorApprovalsPage />
          </RequireAuth>
        }
      />
      <Route
        path="/credits"
        element={
          <RequireAuth portal="admin">
            <AdminCreditGovernancePage />
          </RequireAuth>
        }
      />
      <Route
        path="/announcements"
        element={
          <RequireAuth portal="admin">
            <AdminAnnouncementsPage />
          </RequireAuth>
        }
      />
      <Route
        path="/audit-logs"
        element={
          <RequireAuth portal="admin">
            <AdminAuditLogsPage />
          </RequireAuth>
        }
      />
      <Route
        path="/analytics"
        element={
          <RequireAuth portal="admin">
            <AdminAnalyticsPage />
          </RequireAuth>
        }
      />
      <Route
        path="/notifications"
        element={
          <RequireAuth portal="admin">
            <AdminNotificationsPage />
          </RequireAuth>
        }
      />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
        </RealtimeProvider>
      </AuthProvider>
    </ToastProvider>
  </ThemeProvider>
);
