import React from 'react';
import type { PortalAudience } from '@educhain/api-client';
import { Loader2 } from 'lucide-react';
import { useAuth } from './AuthContext';
import { tokenMatchesPortal } from './tokenStore';

export interface LandingGateProps {
  portal: PortalAudience;
  landing: React.ReactNode;
  children: React.ReactNode;
}

export const LandingGate: React.FC<LandingGateProps> = ({ portal, landing, children }) => {
  const { isAuthenticated, isLoading, accessToken } = useAuth();

  if (isLoading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-frost-soft text-sm text-navy-700 dark:bg-dusk-950 dark:text-frost">
        <div className="flex items-center gap-2.5 rounded-2xl border border-mist/30 bg-white/85 px-5 py-3 shadow-frost-sm backdrop-blur-md dark:bg-dusk-900/85">
          <Loader2 className="h-4 w-4 animate-spin text-terracotta" aria-hidden="true" />
          <span>Restoring your EduChain session...</span>
        </div>
      </div>
    );
  }

  if (!isAuthenticated || !tokenMatchesPortal(accessToken, portal)) {
    return <>{landing}</>;
  }

  return <>{children}</>;
};
