import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import {
  EduChainApiError,
  type DepartmentDto,
  type ProfileResponse,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { DEFAULT_DEPARTMENTS } from '@educhain/utils';
import { Alert, Button } from '@educhain/ui';

export interface ProfileContextValue {
  profile: ProfileResponse | null;
  departments: DepartmentDto[];
  isLoadingProfile: boolean;
  profileError: string | null;
  refreshProfile: () => Promise<void>;
  setProfile: (next: ProfileResponse | null) => void;
}

const ProfileContext = createContext<ProfileContextValue | null>(null);

export const ProfileProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, userApi } = useAuth();
  const [profile, setProfile] = useState<ProfileResponse | null>(null);
  const [departments, setDepartments] = useState<DepartmentDto[]>(DEFAULT_DEPARTMENTS);
  const [isLoadingProfile, setIsLoadingProfile] = useState<boolean>(false);
  const [profileError, setProfileError] = useState<string | null>(null);

  const refreshProfile = useCallback(async () => {
    if (!isAuthenticated) {
      setProfile(null);
      setProfileError(null);
      setIsLoadingProfile(false);
      return;
    }
    setIsLoadingProfile(true);
    setProfileError(null);
    try {
      const [loadedProfile, loadedDepts] = await Promise.all([
        userApi.getMyProfile(),
        userApi.getDepartments().catch(() => DEFAULT_DEPARTMENTS),
      ]);
      setProfile(loadedProfile);
      if (loadedDepts.length > 0) {
        setDepartments(loadedDepts);
      }
    } catch (err) {
      setProfileError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setIsLoadingProfile(false);
    }
  }, [isAuthenticated, userApi]);

  useEffect(() => {
    void refreshProfile();
  }, [refreshProfile]);

  return (
    <ProfileContext.Provider
      value={{
        profile,
        departments,
        isLoadingProfile,
        profileError,
        refreshProfile,
        setProfile,
      }}
    >
      {children}
    </ProfileContext.Provider>
  );
};

export function useProfile(): ProfileContextValue {
  const ctx = useContext(ProfileContext);
  if (!ctx) {
    throw new Error('useProfile must be used within a ProfileProvider');
  }
  return ctx;
}

export const OnboardingGate: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { profile, isLoadingProfile, profileError, refreshProfile } = useProfile();
  const location = useLocation();

  if (isLoadingProfile && !profile) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50 p-6 text-sm text-slate-600">
        Loading your campus profile...
      </div>
    );
  }

  if (profileError && !profile) {
    return (
      <div className="mx-auto mt-12 max-w-lg space-y-4 px-6">
        <Alert tone="error" title="Unable to load profile">
          {profileError}
        </Alert>
        <Button onClick={() => void refreshProfile()}>Retry</Button>
      </div>
    );
  }

  if (profile && !profile.onboardingCompleted && location.pathname !== '/onboarding') {
    return <Navigate to="/onboarding" replace state={{ from: location.pathname }} />;
  }

  return <>{children}</>;
};
