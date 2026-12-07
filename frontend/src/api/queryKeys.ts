import type { TaskFilters } from "./endpoints";

/** One place for cache keys, so invalidation from realtime events stays consistent. */
export const queryKeys = {
  me: ["me"] as const,
  projects: ["projects"] as const,
  project: (id: number) => ["projects", id] as const,
  members: (id: number) => ["projects", id, "members"] as const,
  boardAll: (projectId: number) => ["board", projectId] as const,
  board: (projectId: number, filters: TaskFilters) => ["board", projectId, filters] as const,
  comments: (taskId: number) => ["comments", taskId] as const,
  notifications: ["notifications"] as const,
  unreadCount: ["notifications", "unread"] as const,
};
