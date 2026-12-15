import { apiRequest } from '../../shared/api/client';
import type {
  ApiResult,
  CategoryItem,
  TaskItem,
  TaskPage,
  TaskPriority,
  TaskStatus,
} from '../../shared/api/types';

export interface ListTasksParams {
  status?: TaskStatus;
  priority?: TaskPriority;
  categoryId?: string;
  uncategorized?: boolean;
  overdue?: boolean;
  q?: string;
  page?: number;
  size?: number;
}

export function listTasks(params: ListTasksParams = {}): Promise<ApiResult<TaskPage>> {
  const search = new URLSearchParams();
  if (params.status) search.set('status', params.status);
  if (params.priority) search.set('priority', params.priority);
  if (params.categoryId) search.set('categoryId', params.categoryId);
  if (params.uncategorized) search.set('uncategorized', 'true');
  if (params.overdue) search.set('overdue', 'true');
  if (params.q) search.set('q', params.q);
  if (params.page !== undefined) search.set('page', String(params.page));
  if (params.size !== undefined) search.set('size', String(params.size));
  const qs = search.toString();
  return apiRequest<TaskPage>(`/tasks${qs ? `?${qs}` : ''}`);
}

export function listTaskCategories(): Promise<ApiResult<CategoryItem[]>> {
  return apiRequest<CategoryItem[]>('/categories');
}

export function createTask(payload: {
  title: string;
  details?: string | null;
  dueAt?: string | null;
  dueTimeZone?: string | null;
  priority?: TaskPriority;
  status?: TaskStatus;
  categoryId?: string | null;
}): Promise<ApiResult<TaskItem>> {
  return apiRequest<TaskItem>('/tasks', { method: 'POST', body: payload });
}

export function updateTask(
  taskId: string,
  payload: {
    version: number;
    title?: string;
    details?: string | null;
    clearDetails?: boolean;
    dueAt?: string | null;
    clearDueAt?: boolean;
    dueTimeZone?: string | null;
    priority?: TaskPriority;
    status?: TaskStatus;
    categoryId?: string | null;
    clearCategory?: boolean;
  },
): Promise<ApiResult<TaskItem>> {
  return apiRequest<TaskItem>(`/tasks/${taskId}`, { method: 'PATCH', body: payload });
}

export function deleteTask(taskId: string): Promise<ApiResult<void>> {
  return apiRequest<void>(`/tasks/${taskId}`, { method: 'DELETE' });
}
