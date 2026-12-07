import type { Task, TaskStatus } from "../api/types";
import { TASK_STATUSES } from "../api/types";

export type Columns = Record<TaskStatus, Task[]>;

export function groupByStatus(tasks: Task[]): Columns {
  const columns = Object.fromEntries(TASK_STATUSES.map((s) => [s, [] as Task[]])) as Columns;
  for (const task of tasks) {
    columns[task.status].push(task);
  }
  for (const status of TASK_STATUSES) {
    columns[status].sort((a, b) => a.position - b.position);
  }
  return columns;
}

/**
 * Optimistic drag-and-drop: returns new columns with the card moved. The server computes the
 * real position; this only has to look right until its response arrives.
 */
export function moveCard(
  columns: Columns,
  taskId: number,
  to: TaskStatus,
  index: number
): Columns {
  const from = TASK_STATUSES.find((s) => columns[s].some((t) => t.id === taskId));
  if (!from) return columns;
  const task = columns[from].find((t) => t.id === taskId)!;
  const next: Columns = { ...columns, [from]: columns[from].filter((t) => t.id !== taskId) };
  const target = [...next[to]];
  target.splice(Math.max(0, Math.min(index, target.length)), 0, { ...task, status: to });
  next[to] = target;
  return next;
}
