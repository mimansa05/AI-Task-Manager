import { apiRequest } from '../../shared/api/client';
import type {
  ApiResult,
  MessageResponse,
  NotificationItem,
  NotificationPage,
} from '../../shared/api/types';

export function listNotifications(unreadOnly = false): Promise<ApiResult<NotificationPage>> {
  const qs = unreadOnly ? '?unreadOnly=true' : '';
  return apiRequest<NotificationPage>(`/notifications${qs}`);
}

export function markNotificationRead(id: string): Promise<ApiResult<NotificationItem>> {
  return apiRequest<NotificationItem>(`/notifications/${id}/read`, { method: 'POST' });
}

export function markAllNotificationsRead(): Promise<ApiResult<MessageResponse>> {
  return apiRequest<MessageResponse>('/notifications/read-all', { method: 'POST' });
}
