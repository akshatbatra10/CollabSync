import { describe, expect, it } from "vitest";
import type { Task, TaskStatus } from "../api/types";
import { groupByStatus, moveCard } from "./board";

const task = (id: number, status: TaskStatus, position: number): Task => ({
  id,
  projectId: 1,
  title: `T${id}`,
  description: null,
  status,
  priority: "MEDIUM",
  position,
  assignee: null,
  createdBy: { id: 1, username: "a", fullName: "A" },
  dueDate: null,
  version: 0,
  createdAt: "2026-01-01T00:00:00Z",
  updatedAt: null,
});

const ids = (tasks: Task[]) => tasks.map((t) => t.id);

describe("groupByStatus", () => {
  it("puts every task in its column ordered by position", () => {
    const columns = groupByStatus([task(1, "TODO", 3), task(2, "DONE", 1), task(3, "TODO", 1)]);
    expect(ids(columns.TODO)).toEqual([3, 1]);
    expect(ids(columns.DONE)).toEqual([2]);
    expect(columns.IN_PROGRESS).toEqual([]);
  });
});

describe("moveCard", () => {
  const columns = groupByStatus([task(1, "TODO", 1), task(2, "TODO", 2), task(3, "IN_PROGRESS", 1)]);

  it("moves a card to another column at the drop index", () => {
    const next = moveCard(columns, 1, "IN_PROGRESS", 0);
    expect(ids(next.TODO)).toEqual([2]);
    expect(ids(next.IN_PROGRESS)).toEqual([1, 3]);
    expect(next.IN_PROGRESS[0].status).toBe("IN_PROGRESS");
  });

  it("reorders within the same column", () => {
    expect(ids(moveCard(columns, 2, "TODO", 0).TODO)).toEqual([2, 1]);
  });

  it("does not mutate its input and ignores unknown cards", () => {
    moveCard(columns, 1, "DONE", 0);
    expect(ids(columns.TODO)).toEqual([1, 2]);
    expect(moveCard(columns, 999, "DONE", 0)).toBe(columns);
  });
});
