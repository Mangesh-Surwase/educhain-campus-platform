import React from 'react';
import { AchievementsSection } from '../components/AchievementsSection';
import { AvailabilitySection } from '../components/AvailabilitySection';
import { PortalShell } from '../components/PortalShell';
import { ProfileDetailsSection } from '../components/ProfileDetailsSection';

export interface ProfilePageProps {
  portalName: string;
}

export const ProfilePage: React.FC<ProfilePageProps> = ({ portalName }) => (
  <PortalShell portalName={portalName}>
    <ProfileDetailsSection />
    <AvailabilitySection />
    <AchievementsSection />
  </PortalShell>
);
