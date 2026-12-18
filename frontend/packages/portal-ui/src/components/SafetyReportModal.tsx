import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { EduChainApiError, type SafetyIncidentDto } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Button, Modal, Select, Textarea, useToast } from '@educhain/ui';
import {
  SAFETY_CATEGORY_OPTIONS,
  SAFETY_SEVERITY_OPTIONS,
  safetyReportFormSchema,
  type SafetyReportFormValues,
} from '@educhain/utils';
import { ShieldAlert } from 'lucide-react';

export interface SafetyReportModalProps {
  open: boolean;
  onClose: () => void;
  sessionId: number;
  reportedUserId?: number;
  peerName?: string;
  onReported?: (incident: SafetyIncidentDto) => void;
}

export const SafetyReportModal: React.FC<SafetyReportModalProps> = ({
  open,
  onClose,
  sessionId,
  reportedUserId,
  peerName,
  onReported,
}) => {
  const { sessionApi } = useAuth();
  const { toast } = useToast();
  const [submitError, setSubmitError] = useState<string | null>(null);

  const form = useForm<SafetyReportFormValues>({
    resolver: zodResolver(safetyReportFormSchema),
    defaultValues: {
      category: 'HARASSMENT',
      severity: 'HIGH',
      description: '',
      endSessionImmediately: true,
    },
  });

  useEffect(() => {
    if (open) {
      form.reset({
        category: 'HARASSMENT',
        severity: 'HIGH',
        description: '',
        endSessionImmediately: true,
      });
      setSubmitError(null);
    }
  }, [form, open]);

  const handleSubmit = async (values: SafetyReportFormValues) => {
    setSubmitError(null);
    try {
      const incident = await sessionApi.reportSafetyIncident(sessionId, {
        reportedUserId,
        category: values.category,
        severity: values.severity,
        description: values.description.trim(),
        endSessionImmediately: values.endSessionImmediately,
      });
      toast({
        tone: 'warning',
        title: 'Urgent Safety Report Submitted',
        description: `Incident #${incident.id} logged with participant timeline and escalated to Faculty Admin.`,
      });
      onClose();
      onReported?.(incident);
    } catch (err) {
      setSubmitError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="md"
      title="Report Misconduct or Harassment"
      description={
        peerName
          ? `Session #${sessionId} · Escalated immediately to College Faculty Admin`
          : `Session #${sessionId} · Protected campus safety escalation`
      }
    >
      <form onSubmit={form.handleSubmit(handleSubmit)} className="space-y-4" noValidate>
        <Alert tone="warning" title="Protected Campus Safety Escalation">
          <div className="flex items-start gap-2">
            <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <span>
              Submitting this report captures an immutable log of room timestamps and participants
              and routes an <strong>URGENT</strong> ticket directly to the College Faculty Admin.
            </span>
          </div>
        </Alert>

        {submitError && (
          <Alert tone="error" title="Unable to file safety report">
            {submitError}
          </Alert>
        )}

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Select
            label="Incident Category"
            options={[...SAFETY_CATEGORY_OPTIONS]}
            error={form.formState.errors.category?.message}
            {...form.register('category')}
          />
          <Select
            label="Severity"
            options={[...SAFETY_SEVERITY_OPTIONS]}
            error={form.formState.errors.severity?.message}
            {...form.register('severity')}
          />
        </div>

        <Textarea
          label="What Happened?"
          rows={4}
          placeholder="Describe the misconduct, harassment, or unsafe behavior clearly..."
          error={form.formState.errors.description?.message}
          {...form.register('description')}
        />

        <label className="flex cursor-pointer items-start gap-2.5 rounded-xl border border-amber-300/60 bg-amber-50/70 p-3 text-xs text-navy-900 dark:border-amber-700/40 dark:bg-dusk-950/70 dark:text-champagne">
          <input
            type="checkbox"
            className="mt-0.5 h-4 w-4 rounded border-mist text-terracotta focus:ring-terracotta"
            {...form.register('endSessionImmediately')}
          />
          <span>
            <strong>Freeze & end live room immediately</strong> (locks room entry and marks
            the session disputed for urgent Faculty Admin review)
          </span>
        </label>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" variant="danger" loading={form.formState.isSubmitting}>
            Submit Urgent Safety Report
          </Button>
        </div>
      </form>
    </Modal>
  );
};
