import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import toast from "react-hot-toast";
import { commentsApi, tasksApi } from "../../api/endpoints";
import { queryKeys } from "../../api/queryKeys";
import { TASK_PRIORITIES, type Member, type Task, type TaskPriority } from "../../api/types";
import { useAuth } from "../../context/auth";
import { errorMessage, isConflict } from "../../lib/errors";
import { PRIORITY_LABEL, STATUS_LABEL, timeAgo } from "../../lib/format";
import Avatar from "../common/Avatar";
import { Select, TextArea } from "../common/Fields";
import Button from "../ui/button/Button";
import Label from "../form/Label";
import Input from "../form/input/InputField";

/** Side panel for one task: edit fields, reassign, delete, and discuss in comments. */
export default function TaskDrawer({
  task,
  members,
  canEdit,
  isAdmin,
  onClose,
}: {
  task: Task;
  members: Member[];
  canEdit: boolean;
  isAdmin: boolean;
  onClose: () => void;
}) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [title, setTitle] = useState(task.title);
  const [description, setDescription] = useState(task.description ?? "");
  const [comment, setComment] = useState("");

  useEffect(() => {
    setTitle(task.title);
    setDescription(task.description ?? "");
  }, [task.id, task.title, task.description]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [onClose]);

  const refreshBoard = () => queryClient.invalidateQueries({ queryKey: queryKeys.boardAll(task.projectId) });
  const onError = (e: unknown) => {
    toast.error(isConflict(e) ? "Someone else changed this task. Showing the latest version." : errorMessage(e));
    refreshBoard();
  };

  const update = useMutation({
    mutationFn: (body: Parameters<typeof tasksApi.update>[1]) => tasksApi.update(task.id, body),
    onSuccess: refreshBoard,
    onError,
  });
  const assign = useMutation({
    mutationFn: (assigneeId: number | null) => tasksApi.assign(task.id, assigneeId, task.version),
    onSuccess: refreshBoard,
    onError,
  });
  const remove = useMutation({
    mutationFn: () => tasksApi.remove(task.id),
    onSuccess: () => {
      toast.success("Task deleted");
      refreshBoard();
      queryClient.invalidateQueries({ queryKey: queryKeys.projects });
      onClose();
    },
    onError,
  });

  const comments = useQuery({ queryKey: queryKeys.comments(task.id), queryFn: () => commentsApi.list(task.id) });
  const addComment = useMutation({
    mutationFn: (content: string) => commentsApi.add(task.id, content),
    onSuccess: () => {
      setComment("");
      queryClient.invalidateQueries({ queryKey: queryKeys.comments(task.id) });
    },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const deleteComment = useMutation({
    mutationFn: commentsApi.remove,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.comments(task.id) }),
    onError: (e) => toast.error(errorMessage(e)),
  });

  const saveText = () => {
    const changes: { title?: string; description?: string } = {};
    if (title.trim() && title.trim() !== task.title) changes.title = title.trim();
    if (description !== (task.description ?? "")) changes.description = description;
    if (Object.keys(changes).length) update.mutate({ ...changes, version: task.version });
  };

  return (
    <div className="fixed inset-0 z-99999 flex justify-end">
      <div className="absolute inset-0 bg-gray-900/30" onClick={onClose} aria-hidden />
      <aside
        role="dialog"
        aria-label={task.title}
        className="relative flex h-full w-full max-w-xl flex-col overflow-y-auto bg-white p-6 shadow-theme-xl dark:bg-gray-900"
      >
        <div className="mb-4 flex items-center justify-between text-theme-xs text-gray-500 dark:text-gray-400">
          <span>
            {STATUS_LABEL[task.status]} · created by @{task.createdBy.username} {timeAgo(task.createdAt)}
          </span>
          <button type="button" onClick={onClose} aria-label="Close" className="text-xl leading-none hover:text-gray-800">
            ×
          </button>
        </div>

        <Input
          aria-label="Title"
          className="!h-auto border-transparent !px-0 text-lg font-semibold"
          value={title}
          disabled={!canEdit}
          onChange={(e) => setTitle(e.target.value)}
          onBlur={saveText}
        />
        <div className="mt-4">
          <Label>Description</Label>
          <TextArea
            rows={4}
            value={description}
            disabled={!canEdit}
            placeholder={canEdit ? "Add more detail…" : "No description"}
            onChange={(e) => setDescription(e.target.value)}
            onBlur={saveText}
          />
        </div>

        <div className="mt-4 grid gap-4 sm:grid-cols-3">
          <div>
            <Label>Assignee</Label>
            <Select
              value={task.assignee?.id ?? ""}
              disabled={!canEdit || assign.isPending}
              onChange={(e) => assign.mutate(e.target.value ? Number(e.target.value) : null)}
            >
              <option value="">Unassigned</option>
              {members.filter((m) => m.role !== "VIEWER").map((m) => (
                <option key={m.userId} value={m.userId}>{m.fullName}</option>
              ))}
            </Select>
          </div>
          <div>
            <Label>Priority</Label>
            <Select
              value={task.priority}
              disabled={!canEdit || update.isPending}
              onChange={(e) => update.mutate({ priority: e.target.value as TaskPriority, version: task.version })}
            >
              {TASK_PRIORITIES.map((p) => (
                <option key={p} value={p}>{PRIORITY_LABEL[p]}</option>
              ))}
            </Select>
          </div>
          <div>
            <Label>Due date</Label>
            <Input
              type="date"
              value={task.dueDate ?? ""}
              disabled={!canEdit || update.isPending}
              onChange={(e) =>
                update.mutate(
                  e.target.value
                    ? { dueDate: e.target.value, version: task.version }
                    : { clearDueDate: true, version: task.version }
                )
              }
            />
          </div>
        </div>

        <section className="mt-8 flex-1">
          <h3 className="mb-3 text-sm font-semibold text-gray-800 dark:text-white/90">
            Comments {comments.data ? `(${comments.data.totalElements})` : ""}
          </h3>
          <ul className="space-y-4">
            {comments.data?.content.map((c) => (
              <li key={c.id} className="flex gap-3">
                <Avatar name={c.author.fullName} username={c.author.username} size="sm" />
                <div className="min-w-0 flex-1">
                  <p className="text-theme-xs text-gray-500 dark:text-gray-400">
                    <strong className="text-gray-800 dark:text-white/90">{c.author.fullName}</strong>{" "}
                    {timeAgo(c.createdAt)}
                    {(c.author.id === user?.id || isAdmin) && (
                      <button
                        type="button"
                        className="ml-2 hover:text-error-500"
                        onClick={() => deleteComment.mutate(c.id)}
                      >
                        Delete
                      </button>
                    )}
                  </p>
                  <p className="whitespace-pre-wrap break-words text-sm text-gray-700 dark:text-gray-300">
                    {c.content}
                  </p>
                </div>
              </li>
            ))}
          </ul>
          {canEdit && (
            <form
              className="mt-4"
              onSubmit={(e) => {
                e.preventDefault();
                if (comment.trim()) addComment.mutate(comment.trim());
              }}
            >
              <TextArea
                rows={3}
                value={comment}
                placeholder="Write a comment. Type @username to notify a teammate."
                onChange={(e) => setComment(e.target.value)}
              />
              <div className="mt-2 flex justify-end">
                <Button type="submit" size="sm" disabled={addComment.isPending || !comment.trim()}>
                  Comment
                </Button>
              </div>
            </form>
          )}
        </section>

        {canEdit && (
          <div className="mt-8 border-t border-gray-200 pt-4 dark:border-gray-800">
            <button
              type="button"
              className="text-sm text-error-500 hover:text-error-600"
              onClick={() => window.confirm(`Delete "${task.title}"?`) && remove.mutate()}
            >
              Delete task
            </button>
          </div>
        )}
      </aside>
    </div>
  );
}
