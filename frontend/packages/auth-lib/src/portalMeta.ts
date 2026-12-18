import type { PortalAudience } from '@educhain/api-client';

export interface PortalDescriptor {
  id: PortalAudience;
  shortLabel: string;
  label: string;
  port: number;
  defaultUrl: string;
  eyebrow: string;
  headline: string;
  description: string;
  highlights: string[];
  allowRegistration: boolean;
}

function readPortalUrl(envKey: string, fallback: string): string {
  try {
    const env = (import.meta as unknown as { env?: Record<string, string | undefined> }).env;
    const candidate = env?.[envKey]?.trim();
    return candidate || fallback;
  } catch {
    return fallback;
  }
}

export function getPortalDescriptors(): PortalDescriptor[] {
  return [
    {
      id: 'student',
      shortLabel: 'Student',
      label: 'Student Portal',
      port: 5173,
      defaultUrl: readPortalUrl('VITE_STUDENT_PORTAL_URL', 'http://localhost:5173'),
      eyebrow: 'Campus Peer Learning',
      headline: 'Swap real engineering & campus skills with verified peers.',
      description:
        'Exchange 1-on-1 study sessions, join Senior placement broadcasts, and turn high-rated mentoring hours into verified Campus Credits.',
      highlights: [
        'Official college email & PRN roster verification',
        'Smart weekly scheduling & conflict protection',
        'In-meeting safety reporting & verified credits',
      ],
      allowRegistration: true,
    },
    {
      id: 'mentor',
      shortLabel: 'Mentor / Senior',
      label: 'Mentor / Senior Portal',
      port: 5174,
      defaultUrl: readPortalUrl('VITE_MENTOR_PORTAL_URL', 'http://localhost:5174'),
      eyebrow: 'Senior Authority & Webinars',
      headline: 'Host placement broadcasts and verify junior skill mastery.',
      description:
        'Lead 1-to-many webinars like TCS Digital prep, hold structured office hours, endorse student proofs, and build your public mentoring impact.',
      highlights: [
        'Executive Senior badge & verified achievements showcase',
        'Live broadcast webinars & cohort office hours',
        'Earn priority reputation & college credit awards',
      ],
      allowRegistration: true,
    },
    {
      id: 'admin',
      shortLabel: 'Faculty Admin',
      label: 'Faculty Admin Portal',
      port: 5175,
      defaultUrl: readPortalUrl('VITE_ADMIN_PORTAL_URL', 'http://localhost:5175'),
      eyebrow: 'Campus Governance & Safety',
      headline: 'Moderate campus safety, mentor approvals, and credit awards.',
      description:
        'Triage urgent in-session misconduct alerts, review senior mentor applications, approve credit milestones, and inspect department analytics.',
      highlights: [
        'Mandatory two-step authenticator verification',
        'Urgent harassment & misconduct evidence triage',
        'Faculty-audited credit grants & reward approvals',
      ],
      allowRegistration: false,
    },
  ];
}

export function getPortalDescriptor(portal: PortalAudience): PortalDescriptor {
  const list = getPortalDescriptors();
  return list.find((item) => item.id === portal) ?? list[0];
}

export function inferPortalFromLabel(label: string): PortalAudience {
  const normalized = label.toLowerCase();
  if (normalized.includes('admin') || normalized.includes('faculty')) {
    return 'admin';
  }
  if (normalized.includes('mentor') || normalized.includes('senior')) {
    return 'mentor';
  }
  return 'student';
}
