import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import type { PortalAudience } from '@educhain/api-client';
import { useAuth } from './AuthContext';
import { tokenMatchesPortal } from './tokenStore';

export interface RequireAuthProps {
  portal: PortalAudience;
  children: React.ReactNode;
}

export const RequireAuth: React.FC<RequireAuthProps> = ({ portal, children }) => {
  const { isAuthenticated, isLoading, accessToken } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <div className="p-6 text-sm text-slate-600">Checking session...</div>;
  }

  if (!isAuthenticated || !tokenMatchesPortal(accessToken, portal)) {
    return (
      <Navigate
        to="/login"
        replace
        state={{
          from: location.pathname,
          portalMismatch: accessToken && !tokenMatchesPortal(accessToken, portal),
        }}
      />
    );
  }

  return <>{children}</>;
};
