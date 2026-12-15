import { apiRequest } from '../../shared/api/client';
import type { AnalyticsSummary, ApiResult } from '../../shared/api/types';

export function fetchAnalyticsSummary(params: {
  from?: string;
  to?: string;
  timeZone?: string;
}): Promise<ApiResult<AnalyticsSummary>> {
  const qs = new URLSearchParams();
  if (params.from) qs.set('from', params.from);
  if (params.to) qs.set('to', params.to);
  if (params.timeZone) qs.set('timeZone', params.timeZone);
  const query = qs.toString();
  return apiRequest<AnalyticsSummary>(`/analytics/summary${query ? `?${query}` : ''}`);
}
