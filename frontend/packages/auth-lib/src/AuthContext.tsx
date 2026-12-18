import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import {
  createAdminApi,
  createApiClient,
  createAuthApi,
  createCommunicationApi,
  createCreditApi,
  createExchangeApi,
  createMentorshipApi,
  createReviewApi,
  createSessionApi,
  createSkillApi,
  createUserApi,
  type AuthTokenResponse,
  type AuthUserSummary,
  type AxiosInstance,
  type PortalAudience,
} from '@educhain/api-client';
import { InMemoryTokenStore, tokenMatchesPortal } from './tokenStore';

export interface AuthContextValue {
  portal: PortalAudience;
  user: AuthUserSummary | null;
  accessToken: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  portalError: string | null;
  apiClient: AxiosInstance;
  authApi: ReturnType<typeof createAuthApi>;
  userApi: ReturnType<typeof createUserApi>;
  skillApi: ReturnType<typeof createSkillApi>;
  exchangeApi: ReturnType<typeof createExchangeApi>;
  sessionApi: ReturnType<typeof createSessionApi>;
  reviewApi: ReturnType<typeof createReviewApi>;
  creditApi: ReturnType<typeof createCreditApi>;
  communicationApi: ReturnType<typeof createCommunicationApi>;
  mentorshipApi: ReturnType<typeof createMentorshipApi>;
  adminApi: ReturnType<typeof createAdminApi>;
  setSession: (session: AuthTokenResponse) => void;
  clearSession: (error?: string) => void;
  logout: () => Promise<void>;
  logoutAll: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export interface AuthProviderProps {
  portal: PortalAudience;
  apiBaseUrl: string;
  skipInitialRefresh?: boolean;
  children: React.ReactNode;
}

export const AuthProvider: React.FC<AuthProviderProps> = ({
  portal,
  apiBaseUrl,
  skipInitialRefresh = false,
  children,
}) => {
  const tokenStoreRef = useRef(new InMemoryTokenStore());
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [user, setUser] = useState<AuthUserSummary | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(!skipInitialRefresh);
  const [portalError, setPortalError] = useState<string | null>(null);

  const clearSession = useCallback((error?: string) => {
    tokenStoreRef.current.clear();
    setAccessToken(null);
    setUser(null);
    setPortalError(error ?? null);
  }, []);

  const setSession = useCallback(
    (session: AuthTokenResponse) => {
      if (!tokenMatchesPortal(session.accessToken, portal)) {
        clearSession(`This account cannot access the ${portal} portal.`);
        return;
      }
      tokenStoreRef.current.setToken(session.accessToken);
      setAccessToken(session.accessToken);
      setUser(session.user);
      setPortalError(null);
    },
    [clearSession, portal],
  );

  const apiClient = useMemo(
    () =>
      createApiClient({
        baseURL: apiBaseUrl,
        getAccessToken: () => tokenStoreRef.current.getToken(),
        onTokenRefreshed: setSession,
        onUnauthorized: () => clearSession(),
      }),
    [apiBaseUrl, clearSession, setSession],
  );

  const authApi = useMemo(() => createAuthApi(apiClient), [apiClient]);
  const userApi = useMemo(() => createUserApi(apiClient), [apiClient]);
  const skillApi = useMemo(() => createSkillApi(apiClient), [apiClient]);
  const exchangeApi = useMemo(() => createExchangeApi(apiClient), [apiClient]);
  const sessionApi = useMemo(() => createSessionApi(apiClient), [apiClient]);
  const reviewApi = useMemo(() => createReviewApi(apiClient), [apiClient]);
  const creditApi = useMemo(() => createCreditApi(apiClient), [apiClient]);
  const communicationApi = useMemo(() => createCommunicationApi(apiClient), [apiClient]);
  const mentorshipApi = useMemo(() => createMentorshipApi(apiClient), [apiClient]);
  const adminApi = useMemo(() => createAdminApi(apiClient), [apiClient]);

  useEffect(() => {
    if (skipInitialRefresh) {
      return;
    }
    let mounted = true;
    authApi
      .refreshSession()
      .then((session) => {
        if (mounted) {
          setSession(session);
        }
      })
      .catch(() => {
        if (mounted) {
          clearSession();
        }
      })
      .finally(() => {
        if (mounted) {
          setIsLoading(false);
        }
      });
    return () => {
      mounted = false;
    };
  }, [authApi, clearSession, setSession, skipInitialRefresh]);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      clearSession();
    }
  }, [authApi, clearSession]);

  const logoutAll = useCallback(async () => {
    try {
      await authApi.logoutAll();
    } finally {
      clearSession();
    }
  }, [authApi, clearSession]);

  const value: AuthContextValue = {
    portal,
    user,
    accessToken,
    isAuthenticated: Boolean(accessToken && user && tokenMatchesPortal(accessToken, portal)),
    isLoading,
    portalError,
    apiClient,
    authApi,
    userApi,
    skillApi,
    exchangeApi,
    sessionApi,
    reviewApi,
    creditApi,
    communicationApi,
    mentorshipApi,
    adminApi,
    setSession,
    clearSession,
    logout,
    logoutAll,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
