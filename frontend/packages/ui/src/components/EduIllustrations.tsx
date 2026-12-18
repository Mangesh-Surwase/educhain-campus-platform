import React from 'react';

export interface IllustrationProps {
  className?: string;
}

export const CollaborationHeroSvg: React.FC<IllustrationProps> = ({ className = '' }) => (
  <svg
    viewBox="0 0 360 220"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    className={className}
  >
    <defs>
      <linearGradient id="ec-card-grad" x1="0" y1="0" x2="360" y2="220" gradientUnits="userSpaceOnUse">
        <stop offset="0%" stopColor="#3D4E6D" stopOpacity="0.92" />
        <stop offset="100%" stopColor="#1E2738" stopOpacity="0.96" />
      </linearGradient>
      <linearGradient id="ec-amber-grad" x1="0" y1="0" x2="120" y2="120" gradientUnits="userSpaceOnUse">
        <stop offset="0%" stopColor="#FDE4BC" />
        <stop offset="100%" stopColor="#CB8B59" />
      </linearGradient>
    </defs>

    {/* Subtle atmospheric halo */}
    <circle cx="285" cy="52" r="56" fill="#FDE4BC" fillOpacity="0.16" />
    <circle cx="72" cy="175" r="44" fill="#7D93B2" fillOpacity="0.18" />

    {/* Main elevated classroom node */}
    <rect x="24" y="22" width="212" height="136" rx="18" fill="url(#ec-card-grad)" stroke="#7D93B2" strokeOpacity="0.35" strokeWidth="1.5" />
    <circle cx="44" cy="40" r="3.5" fill="#CB8B59" />
    <circle cx="56" cy="40" r="3.5" fill="#FDE4BC" />
    <circle cx="68" cy="40" r="3.5" fill="#D8E2F3" fillOpacity="0.6" />

    {/* Code / skill syllabus tracks */}
    <rect x="42" y="60" width="96" height="10" rx="5" fill="#D8E2F3" fillOpacity="0.9" />
    <rect x="42" y="80" width="148" height="8" rx="4" fill="#7D93B2" fillOpacity="0.45" />
    <rect x="42" y="96" width="122" height="8" rx="4" fill="#7D93B2" fillOpacity="0.35" />

    {/* Live classroom call pill */}
    <rect x="42" y="118" width="92" height="24" rx="12" fill="url(#ec-amber-grad)" />
    <circle cx="57" cy="130" r="4" fill="#161D2B" />
    <rect x="67" y="127" width="52" height="6" rx="3" fill="#161D2B" fillOpacity="0.85" />

    {/* Knowledge graph connector */}
    <path
      d="M236 86 C268 86, 266 132, 294 132"
      stroke="#CB8B59"
      strokeWidth="2.5"
      strokeDasharray="5 4"
      strokeLinecap="round"
    />

    {/* Verified mentor / achievement badge card */}
    <rect x="208" y="114" width="132" height="82" rx="16" fill="#FDE4BC" stroke="#CB8B59" strokeOpacity="0.5" strokeWidth="1.5" />
    <circle cx="234" cy="144" r="14" fill="#3D4E6D" />
    <path
      d="M234 136 L236.4 141.6 L242 144 L236.4 146.4 L234 152 L231.6 146.4 L226 144 L231.6 141.6 Z"
      fill="#FDE4BC"
    />
    <rect x="256" y="135" width="66" height="8" rx="4" fill="#1E2738" />
    <rect x="256" y="149" width="48" height="6" rx="3" fill="#3D4E6D" fillOpacity="0.65" />
    <rect x="222" y="170" width="102" height="10" rx="5" fill="#CB8B59" fillOpacity="0.35" />
  </svg>
);

export const LiveBroadcastSvg: React.FC<IllustrationProps> = ({ className = '' }) => (
  <svg
    viewBox="0 0 120 80"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    className={className}
  >
    <circle cx="60" cy="40" r="30" stroke="#7D93B2" strokeOpacity="0.3" strokeWidth="1.5" strokeDasharray="4 3" />
    <circle cx="60" cy="40" r="20" stroke="#CB8B59" strokeOpacity="0.55" strokeWidth="2" />
    <circle cx="60" cy="40" r="10" fill="#FDE4BC" />
    <path d="M57 35.5 L66 40 L57 44.5 Z" fill="#3D4E6D" />
  </svg>
);

export const VerifiedTranscriptSvg: React.FC<IllustrationProps> = ({ className = '' }) => (
  <svg
    viewBox="0 0 120 80"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    className={className}
  >
    <rect x="24" y="10" width="54" height="60" rx="10" fill="#D8E2F3" fillOpacity="0.55" stroke="#7D93B2" strokeOpacity="0.5" />
    <rect x="34" y="24" width="34" height="6" rx="3" fill="#3D4E6D" />
    <rect x="34" y="36" width="26" height="5" rx="2.5" fill="#7D93B2" />
    <rect x="34" y="47" width="30" height="5" rx="2.5" fill="#7D93B2" />
    <circle cx="80" cy="52" r="16" fill="#3D4E6D" stroke="#FDE4BC" strokeWidth="2.5" />
    <path d="M74 52 L78 56 L86.5 47.5" stroke="#FDE4BC" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
  </svg>
);

export const EmptySearchSvg: React.FC<IllustrationProps> = ({ className = '' }) => (
  <svg
    viewBox="0 0 140 96"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    className={className}
  >
    <circle cx="62" cy="44" r="24" fill="#D8E2F3" fillOpacity="0.45" stroke="#3D4E6D" strokeWidth="2.2" />
    <circle cx="62" cy="44" r="14" stroke="#7D93B2" strokeWidth="1.5" strokeDasharray="3 3" />
    <path d="M79 61 L98 80" stroke="#CB8B59" strokeWidth="4.5" strokeLinecap="round" />
    <path d="M108 24 L110.2 29.4 L115.6 31.6 L110.2 33.8 L108 39.2 L105.8 33.8 L100.4 31.6 L105.8 29.4 Z" fill="#FDE4BC" stroke="#CB8B59" strokeWidth="1" />
  </svg>
);

export const EmptyCalendarSvg: React.FC<IllustrationProps> = ({ className = '' }) => (
  <svg
    viewBox="0 0 140 96"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    className={className}
  >
    <rect x="28" y="20" width="84" height="62" rx="14" fill="#D8E2F3" fillOpacity="0.45" stroke="#3D4E6D" strokeWidth="2" />
    <path d="M28 38 H112" stroke="#3D4E6D" strokeWidth="2" />
    <path d="M48 14 V26 M92 14 V26" stroke="#CB8B59" strokeWidth="3" strokeLinecap="round" />
    <rect x="42" y="48" width="16" height="12" rx="4" fill="#FDE4BC" stroke="#CB8B59" strokeWidth="1.2" />
    <rect x="64" y="48" width="32" height="12" rx="4" fill="#7D93B2" fillOpacity="0.35" />
    <rect x="42" y="66" width="54" height="6" rx="3" fill="#7D93B2" fillOpacity="0.3" />
  </svg>
);

export const EmptyInboxSvg: React.FC<IllustrationProps> = ({ className = '' }) => (
  <svg
    viewBox="0 0 140 96"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    className={className}
  >
    <rect x="24" y="24" width="92" height="54" rx="14" fill="#D8E2F3" fillOpacity="0.45" stroke="#3D4E6D" strokeWidth="2" />
    <path d="M26 30 L70 58 L114 30" stroke="#3D4E6D" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
    <circle cx="106" cy="24" r="10" fill="#FDE4BC" stroke="#CB8B59" strokeWidth="2" />
    <path d="M106 20 V28 M102 24 H110" stroke="#3D4E6D" strokeWidth="1.8" strokeLinecap="round" />
  </svg>
);
