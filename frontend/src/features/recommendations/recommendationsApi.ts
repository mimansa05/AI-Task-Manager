import { apiRequest } from '../../shared/api/client';
import type {
  AiConsentState,
  ApiResult,
  RecommendationItem,
  RecommendationRun,
} from '../../shared/api/types';

export function getAiConsent(): Promise<ApiResult<AiConsentState>> {
  return apiRequest<AiConsentState>('/ai/consent');
}

export function grantAiConsent(disclosureVersion: string): Promise<ApiResult<AiConsentState>> {
  return apiRequest<AiConsentState>('/ai/consent', {
    method: 'POST',
    body: { disclosureVersion },
  });
}

export function revokeAiConsent(): Promise<ApiResult<void>> {
  return apiRequest<void>('/ai/consent', { method: 'DELETE' });
}

export function getRecommendations(): Promise<ApiResult<RecommendationRun>> {
  return apiRequest<RecommendationRun>('/ai/recommendations');
}

export function generateRecommendations(): Promise<ApiResult<RecommendationRun>> {
  return apiRequest<RecommendationRun>('/ai/recommendations/generate', { method: 'POST' });
}

export function dismissRecommendationItem(itemId: string): Promise<ApiResult<RecommendationItem>> {
  return apiRequest<RecommendationItem>(`/ai/recommendations/items/${itemId}/dismiss`, {
    method: 'POST',
  });
}

export function selectRecommendationItem(itemId: string): Promise<ApiResult<RecommendationItem>> {
  return apiRequest<RecommendationItem>(`/ai/recommendations/items/${itemId}/select`, {
    method: 'POST',
  });
}
