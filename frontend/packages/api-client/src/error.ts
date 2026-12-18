import type { ApiErrorPayload, ErrorDetail } from './types';

export class EduChainApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details: ErrorDetail[];
  readonly correlationId?: string;

  constructor(
    status: number,
    code: string,
    message: string,
    details: ErrorDetail[] = [],
    correlationId?: string,
  ) {
    super(message);
    this.name = 'EduChainApiError';
    this.status = status;
    this.code = code;
    this.details = details;
    this.correlationId = correlationId;
  }

  static fromAxiosError(err: unknown): EduChainApiError {
    if (err instanceof EduChainApiError) {
      return err;
    }
    const maybeAxios = err as {
      response?: {
        status?: number;
        data?: { error?: ApiErrorPayload; correlationId?: string };
      };
      message?: string;
    };
    const status = maybeAxios?.response?.status ?? 0;
    const envelopeError = maybeAxios?.response?.data?.error;
    if (envelopeError) {
      return new EduChainApiError(
        status,
        envelopeError.code,
        envelopeError.message,
        envelopeError.details ?? [],
        maybeAxios.response?.data?.correlationId,
      );
    }
    return new EduChainApiError(
      status,
      status === 0 ? 'NETWORK_ERROR' : 'INTERNAL_ERROR',
      maybeAxios?.message ?? 'Request failed',
    );
  }
}
