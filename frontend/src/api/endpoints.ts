import { api } from "./client";
import type {
  AuthResponse,
  Comment,
  Member,
  Notification,
  Page,
  Project,
  ProjectRole,
  Task,
  TaskPriority,
  TaskStatus,
  User,
  UserSummary,
} from "./types";

export const authApi = {
  login: (body: { email: string; password: string }) =>
    api.post<AuthResponse>("/auth/login", body).then((r) => r.data),
  signup: (body: { username: string; email: string; fullName: string; password: string }) =>
    api.post<AuthResponse>("/auth/signup", body).then((r) => r.data),
  me: () => api.get<User>("/users/me").then((r) => r.data),
};

export const usersApi = {
  search: (q: string) => api.get<UserSummary[]>("/users/search", { params: { q } }).then((r) => r.data),
};

export const projectsApi = {
  list: () => api.get<Project[]>("/projects").then((r) => r.data),
  get: (id: number) => api.get<Project>(`/projects/${id}`).then((r) => r.data),
  create: (body: { name: string; description?: string }) =>
    api.post<Project>("/projects", body).then((r) => r.data),
  update: (id: number, body: { name: string; description?: string | null }) =>
    api.put<Project>(`/projects/${id}`, body).then((r) => r.data),
  remove: (id: number) => api.delete(`/projects/${id}`),
  members: (id: number) => api.get<Member[]>(`/projects/${id}/members`).then((r) => r.data),
  addMember: (id: number, body: { username: string; role: ProjectRole }) =>
    api.post<Member>(`/projects/${id}/members`, body).then((r) => r.data),
  changeRole: (id: number, userId: number, role: ProjectRole) =>
    api.patch<Member>(`/projects/${id}/members/${userId}`, { role }).then((r) => r.data),
  removeMember: (id: number, userId: number) => api.delete(`/projects/${id}/members/${userId}`),
};

export interface TaskFilters {
  q?: string;
  assigneeId?: number;
  priority?: TaskPriority;
}

/** Board size cap; the API pages beyond this. */
export const BOARD_PAGE_SIZE = 200;

export const tasksApi = {
  board: (projectId: number, filters: TaskFilters) =>
    api
      .get<Page<Task>>(`/projects/${projectId}/tasks`, {
        params: { ...filters, size: BOARD_PAGE_SIZE, sort: "position,asc" },
      })
      .then((r) => r.data),
  create: (
    projectId: number,
    body: {
      title: string;
      description?: string;
      status?: TaskStatus;
      priority?: TaskPriority;
      assigneeId?: number | null;
      dueDate?: string | null;
    }
  ) => api.post<Task>(`/projects/${projectId}/tasks`, body).then((r) => r.data),
  update: (
    taskId: number,
    body: {
      title?: string;
      description?: string;
      priority?: TaskPriority;
      dueDate?: string | null;
      clearDueDate?: boolean;
      version: number;
    }
  ) => api.patch<Task>(`/tasks/${taskId}`, body).then((r) => r.data),
  assign: (taskId: number, assigneeId: number | null, version: number) =>
    api.put<Task>(`/tasks/${taskId}/assignee`, { assigneeId, version }).then((r) => r.data),
  move: (taskId: number, status: TaskStatus, index: number, version: number) =>
    api.post<Task>(`/tasks/${taskId}/move`, { status, index, version }).then((r) => r.data),
  remove: (taskId: number) => api.delete(`/tasks/${taskId}`),
};

export const commentsApi = {
  list: (taskId: number) =>
    api.get<Page<Comment>>(`/tasks/${taskId}/comments`, { params: { size: 100 } }).then((r) => r.data),
  add: (taskId: number, content: string) =>
    api.post<Comment>(`/tasks/${taskId}/comments`, { content }).then((r) => r.data),
  remove: (commentId: number) => api.delete(`/comments/${commentId}`),
};

export const notificationsApi = {
  list: () =>
    api.get<Page<Notification>>("/notifications", { params: { size: 20 } }).then((r) => r.data),
  unreadCount: () =>
    api.get<{ unread: number }>("/notifications/unread-count").then((r) => r.data.unread),
  markRead: (id: number) => api.post<Notification>(`/notifications/${id}/read`).then((r) => r.data),
  markAllRead: () => api.post("/notifications/read-all"),
};
