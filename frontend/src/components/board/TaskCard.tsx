import type { Task } from "../../api/types";
import { dueLabel } from "../../lib/format";
import Avatar from "../common/Avatar";
import PriorityBadge from "../common/PriorityBadge";

/**
 * Display-only card. On the board it sits inside the drag handle, which is already the
 * focusable, keyboard-operable element, so the card itself is not a button.
 */
export default function TaskCard({ task, onOpen }: { task: Task; onOpen: (task: Task) => void }) {
  const due = task.dueDate ? dueLabel(task.dueDate) : null;
  const overdue = due?.overdue && task.status !== "DONE";
  return (
    <div
      onClick={() => onOpen(task)}
      className="w-full cursor-pointer rounded-xl border border-gray-200 bg-white p-4 text-left shadow-theme-xs transition hover:border-brand-300 dark:border-gray-800 dark:bg-gray-900 dark:hover:border-brand-800"
    >
      <p className="text-sm font-medium text-gray-800 dark:text-white/90">{task.title}</p>
      <div className="mt-3 flex items-center gap-2">
        <PriorityBadge priority={task.priority} />
        {due && (
          <span
            className={`text-theme-xs ${overdue ? "font-medium text-error-500" : "text-gray-500 dark:text-gray-400"}`}
          >
            {overdue ? "Overdue · " : "Due "}
            {due.text}
          </span>
        )}
        <span className="ml-auto">
          {task.assignee ? (
            <Avatar name={task.assignee.fullName} username={task.assignee.username} size="sm" />
          ) : (
            <span className="text-theme-xs text-gray-400">Unassigned</span>
          )}
        </span>
      </div>
    </div>
  );
}
