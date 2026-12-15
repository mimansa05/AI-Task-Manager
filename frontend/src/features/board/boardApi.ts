import { apiRequest } from '../../shared/api/client';
import type {
  ApiResult,
  BoardData,
  CategoryItem,
  TaskItem,
  TaskPriority,
  TaskStatus,
} from '../../shared/api/types';

export function fetchBoard(params?: {
  categoryId?: string;
  priority?: TaskPriority;
}): Promise<ApiResult<BoardData>> {
  const qs = new URLSearchParams();
  if (params?.categoryId) qs.set('categoryId', params.categoryId);
  if (params?.priority) qs.set('priority', params.priority);
  const query = qs.toString();
  return apiRequest<BoardData>(`/board${query ? `?${query}` : ''}`);
}

export function createCategory(name: string): Promise<ApiResult<CategoryItem>> {
  return apiRequest<CategoryItem>('/categories', { method: 'POST', body: { name } });
}

export function renameCategory(categoryId: string, name: string): Promise<ApiResult<CategoryItem>> {
  return apiRequest<CategoryItem>(`/categories/${categoryId}`, { method: 'PATCH', body: { name } });
}

export function deleteCategory(categoryId: string): Promise<ApiResult<void>> {
  return apiRequest<void>(`/categories/${categoryId}`, { method: 'DELETE' });
}

export function moveTaskStatus(
  taskId: string,
  status: TaskStatus,
  version: number,
): Promise<ApiResult<TaskItem>> {
  return apiRequest<TaskItem>(`/tasks/${taskId}/status`, {
    method: 'PATCH',
    body: { status, version },
  });
}
