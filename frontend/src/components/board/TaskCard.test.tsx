import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { Task } from "../../api/types";
import TaskCard from "./TaskCard";

const base: Task = {
  id: 7,
  projectId: 1,
  title: "Ship the release",
  description: null,
  status: "TODO",
  priority: "URGENT",
  position: 1,
  assignee: { id: 2, username: "bob", fullName: "Bob Stone" },
  createdBy: { id: 1, username: "alice", fullName: "Alice" },
  dueDate: "2000-01-01",
  version: 0,
  createdAt: "2026-01-01T00:00:00Z",
  updatedAt: null,
};

describe("TaskCard", () => {
  it("shows title, priority, assignee and an overdue due date", () => {
    render(<TaskCard task={base} onOpen={() => {}} />);
    expect(screen.getByText("Ship the release")).toBeInTheDocument();
    expect(screen.getByText("Urgent")).toBeInTheDocument();
    expect(screen.getByTitle("Bob Stone (@bob)")).toHaveTextContent("BS");
    expect(screen.getByText(/Overdue/)).toBeInTheDocument();
  });

  it("does not call finished tasks overdue", () => {
    render(<TaskCard task={{ ...base, status: "DONE", assignee: null }} onOpen={() => {}} />);
    expect(screen.queryByText(/Overdue/)).not.toBeInTheDocument();
    expect(screen.getByText("Unassigned")).toBeInTheDocument();
  });

  it("opens the task when clicked", async () => {
    const onOpen = vi.fn();
    render(<TaskCard task={base} onOpen={onOpen} />);
    await userEvent.click(screen.getByText("Ship the release"));
    expect(onOpen).toHaveBeenCalledWith(base);
  });
});
