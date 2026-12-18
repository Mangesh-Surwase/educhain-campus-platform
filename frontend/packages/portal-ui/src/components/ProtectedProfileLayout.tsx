import React from 'react';
import { Outlet } from 'react-router-dom';
import type { PortalAudience } from '@educhain/api-client';
import { RequireAuth } from '@educhain/auth-lib';
import { OnboardingGate, ProfileProvider } from '../ProfileContext';

export interface ProtectedProfileLayoutProps {
  portal: PortalAudience;
  children?: React.ReactNode;
}

export const ProtectedProfileLayout: React.FC<ProtectedProfileLayoutProps> = ({
  portal,
  children,
}) => (
  <RequireAuth portal={portal}>
    <ProfileProvider>
      <OnboardingGate>{children ?? <Outlet />}</OnboardingGate>
    </ProfileProvider>
  </RequireAuth>
);
