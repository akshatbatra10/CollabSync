import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import toast from "react-hot-toast";
import { Modal } from "../ui/modal";
import Label from "../form/Label";
import Input from "../form/input/InputField";
import Button from "../ui/button/Button";
import { FieldError, Select, TextArea } from "../common/Fields";
import { tasksApi } from "../../api/endpoints";
import { queryKeys } from "../../api/queryKeys";
import { TASK_PRIORITIES, TASK_STATUSES, type Member, type TaskPriority, type TaskStatus } from "../../api/types";
import { PRIORITY_LABEL, STATUS_LABEL } from "../../lib/format";
import { errorMessage } from "../../lib/errors";

interface FormValues {
  title: string;
  description: string;
  status: TaskStatus;
  priority: TaskPriority;
  assigneeId: string;
  dueDate: string;
}

export default function CreateTaskModal({
  projectId,
  members,
  initialStatus,
  onClose,
}: {
  projectId: number;
  members: Member[];
  initialStatus: TaskStatus | null;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>();

  // Start every new task from a blank form in the column it was opened from.
  useEffect(() => {
    if (initialStatus) {
      reset({ title: "", description: "", status: initialStatus, priority: "MEDIUM", assigneeId: "", dueDate: "" });
    }
  }, [initialStatus, reset]);

  const create = useMutation({
    mutationFn: (v: FormValues) =>
      tasksApi.create(projectId, {
        title: v.title,
        description: v.description || undefined,
        status: v.status,
        priority: v.priority,
        assigneeId: v.assigneeId ? Number(v.assigneeId) : null,
        dueDate: v.dueDate || null,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.boardAll(projectId) });
      queryClient.invalidateQueries({ queryKey: queryKeys.projects });
      toast.success("Task created");
      onClose();
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  const assignable = members.filter((m) => m.role !== "VIEWER");

  return (
    <Modal isOpen={initialStatus !== null} onClose={onClose} className="m-4 max-w-[600px] p-6 lg:p-8">
      <h2 className="mb-6 text-xl font-semibold text-gray-800 dark:text-white/90">New task</h2>
      <form className="space-y-5" onSubmit={handleSubmit((v) => create.mutateAsync(v).catch(() => {}))}>
        <div>
          <Label htmlFor="task-title">Title</Label>
          <Input
            id="task-title"
            autoFocus
            placeholder="What needs to be done?"
            error={!!errors.title}
            {...register("title", { required: "Title is required", maxLength: { value: 200, message: "Too long" } })}
          />
          <FieldError message={errors.title?.message} />
        </div>
        <div>
          <Label htmlFor="task-description">Description</Label>
          <TextArea id="task-description" rows={3} {...register("description")} />
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <Label htmlFor="task-status">Status</Label>
            <Select id="task-status" {...register("status")}>
              {TASK_STATUSES.map((s) => (
                <option key={s} value={s}>{STATUS_LABEL[s]}</option>
              ))}
            </Select>
          </div>
          <div>
            <Label htmlFor="task-priority">Priority</Label>
            <Select id="task-priority" {...register("priority")}>
              {TASK_PRIORITIES.map((p) => (
                <option key={p} value={p}>{PRIORITY_LABEL[p]}</option>
              ))}
            </Select>
          </div>
          <div>
            <Label htmlFor="task-assignee">Assignee</Label>
            <Select id="task-assignee" {...register("assigneeId")}>
              <option value="">Unassigned</option>
              {assignable.map((m) => (
                <option key={m.userId} value={m.userId}>{m.fullName} (@{m.username})</option>
              ))}
            </Select>
          </div>
          <div>
            <Label htmlFor="task-due">Due date</Label>
            <Input id="task-due" type="date" {...register("dueDate")} />
          </div>
        </div>
        <div className="flex justify-end gap-3">
          <Button variant="outline" size="sm" onClick={onClose}>Cancel</Button>
          <Button type="submit" size="sm" disabled={isSubmitting}>
            {isSubmitting ? "Creating…" : "Create task"}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
