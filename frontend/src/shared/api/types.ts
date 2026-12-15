export interface ApiProblemError {
  type?: string;
  title: string;
  status: number;
  detail: string;
  instance?: string;
  code: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

export type ApiResult<T> = { ok: true; data: T } | { ok: false; error: ApiProblemError };

export interface UserProfile {
  id: string;
  email: string;
  timeZone: string;
  emailVerifiedAt: string | null;
}

export interface AuthSession {
  accessToken: string;
  expiresInSeconds: number;
  user: UserProfile;
}

export interface MessageResponse {
  message: string;
}

export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH';
export type TaskStatus = 'TO_DO' | 'IN_PROGRESS' | 'DONE';

export interface TaskItem {
  id: string;
  categoryId: string | null;
  categoryName: string | null;
  title: string;
  details: string | null;
  dueAt: string | null;
  dueTimeZone: string | null;
  priority: TaskPriority;
  status: TaskStatus;
  overdue: boolean;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface TaskPage {
  items: TaskItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CategoryItem {
  id: string;
  name: string;
  createdAt: string;
  updatedAt: string;
}

export interface BoardData {
  columns: {
    TO_DO: TaskItem[];
    IN_PROGRESS: TaskItem[];
    DONE: TaskItem[];
  };
  categories: CategoryItem[];
}

export type ReminderKind = 'BEFORE_24_HOURS' | 'AT_DEADLINE';

export interface NotificationItem {
  id: string;
  taskId: string;
  taskTitle: string;
  kind: ReminderKind;
  scheduledAt: string;
  createdAt: string;
  readAt: string | null;
}

export interface NotificationPage {
  items: NotificationItem[];
  unreadCount: number;
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AiConsentState {
  consented: boolean;
  disclosureVersion: string;
  disclosureSummary: string;
  disclosedFields: string[];
  consentedAt: string | null;
  revokedAt: string | null;
}

export interface RecommendationItem {
  id: string;
  taskId: string;
  taskTitle: string;
  taskPriority: TaskPriority;
  taskStatus: TaskStatus;
  taskDueAt: string | null;
  rank: number;
  reason: string;
  dismissedAt: string | null;
  selectedAt: string | null;
}

export interface RecommendationRun {
  runId: string | null;
  consentDisclosureVersion: string | null;
  generatedAt: string | null;
  resultState: 'READY' | 'EMPTY_ELIGIBLE_TASKS' | 'NOT_GENERATED';
  message: string | null;
  items: RecommendationItem[];
}

export interface AnalyticsSummary {
  from: string;
  to: string;
  timeZone: string;
  tasksCreated: number;
  tasksCompleted: number;
  tasksDueInRange: number;
  tasksDueCompletedByEnd: number;
  completionRate: number | null;
  completionRateAvailable: boolean;
  overdueTasks: number;
}
