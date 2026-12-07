// Mirrors the core API's DTOs (backend/src/main/java/.../dto).

export type ProjectRole = "VIEWER" | "CONTRIBUTOR" | "ADMIN";
export type TaskStatus = "TODO" | "IN_PROGRESS" | "IN_REVIEW" | "DONE";
export type TaskPriority = "LOW" | "MEDIUM" | "HIGH" | "URGENT";

export const TASK_STATUSES: TaskStatus[] = ["TODO", "IN_PROGRESS", "IN_REVIEW", "DONE"];
export const TASK_PRIORITIES: TaskPriority[] = ["LOW", "MEDIUM", "HIGH", "URGENT"];

export interface UserSummary {
  id: number;
  username: string;
  fullName: string;
}

export interface User extends UserSummary {
  email: string;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  expiresInMs: number;
  user: User;
}

export interface Project {
  id: number;
  name: string;
  description: string | null;
  owner: UserSummary;
  myRole: ProjectRole;
  memberCount: number;
  openTaskCount: number;
  createdAt: string;
  updatedAt: string | null;
}

export interface Member {
  userId: number;
  username: string;
  fullName: string;
  email: string;
  role: ProjectRole;
  owner: boolean;
  joinedAt: string;
}

export interface Task {
  id: number;
  projectId: number;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  position: number;
  assignee: UserSummary | null;
  createdBy: UserSummary;
  dueDate: string | null;
  version: number;
  createdAt: string;
  updatedAt: string | null;
}

export interface Comment {
  id: number;
  taskId: number;
  author: UserSummary;
  content: string;
  createdAt: string;
}

export interface Notification {
  id: number;
  type: string;
  message: string;
  projectId: number | null;
  taskId: number | null;
  actorUsername: string | null;
  read: boolean;
  createdAt: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Event envelope pushed by the realtime gateway (same shape as the Kafka message). */
export interface DomainEvent {
  eventId: string;
  type: string;
  projectId: number;
  taskId?: number | null;
  actor: { id: number; username: string };
  recipientIds: number[];
  message: string;
  data: Record<string, unknown>;
  occurredAt: string;
}
