import React, { useCallback, useEffect, useState } from 'react';
import {
  EduChainApiError,
  type AnalyticsOverviewDto,
  type AnalyticsTrendDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Card, Skeleton } from '@educhain/ui';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { AdminShell } from '../components/AdminShell';

export const AdminAnalyticsPage: React.FC = () => {
  const { adminApi } = useAuth();

  const [overview, setOverview] = useState<AnalyticsOverviewDto | null>(null);
  const [trends, setTrends] = useState<AnalyticsTrendDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, tr] = await Promise.all([
        adminApi.getAnalyticsOverview(),
        adminApi.getAnalyticsTrends(),
      ]);
      setOverview(ov);
      setTrends(tr);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [adminApi]);

  useEffect(() => {
    void loadAnalytics();
  }, [loadAnalytics]);

  return (
    <AdminShell title="Platform Governance Analytics">
      <div className="space-y-6">
        {error && <Alert tone="error">{error}</Alert>}

        {loading || !overview ? (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
            {[1, 2, 3].map((i) => (
              <Card key={i}>
                <Skeleton className="h-20 w-full" />
              </Card>
            ))}
          </div>
        ) : (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <Card title="Open Urgent Tickets">
                <p className="text-3xl font-extrabold text-rose-600 dark:text-rose-400">
                  {overview.openUrgentReports}
                </p>
                <p className="mt-1 text-xs text-mist-dark dark:text-mist-light">
                  {overview.openReports} total open reports
                </p>
              </Card>

              <Card title="Resolved Reports">
                <p className="text-3xl font-extrabold text-emerald-600 dark:text-emerald-400">
                  {overview.resolvedReports}
                </p>
                <p className="mt-1 text-xs text-mist-dark dark:text-mist-light">
                  Out of {overview.totalReports} total tickets
                </p>
              </Card>

              <Card title="Suspensions & Bans">
                <p className="text-3xl font-extrabold text-navy-900 dark:text-frost">
                  {overview.totalSuspensions}
                </p>
                <p className="mt-1 text-xs text-mist-dark dark:text-mist-light">
                  {overview.activeAnnouncements} active announcements · {overview.auditLogCount} audit logs
                </p>
              </Card>
            </div>

            <Card
              title="Daily Governance Activity"
              subtitle="Trends across urgent safety tickets, resolutions, suspensions, and mentor approvals."
            >
              <div className="h-80 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={trends}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="date" />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="urgentReportsOpened" name="Urgent Reports" fill="#e11d48" />
                    <Bar dataKey="reportsResolved" name="Resolved" fill="#10b981" />
                    <Bar dataKey="suspensionsIssued" name="Suspensions" fill="#f59e0b" />
                    <Bar dataKey="mentorsApproved" name="Mentors Approved" fill="#3b82f6" />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </Card>
          </>
        )}
      </div>
    </AdminShell>
  );
};
