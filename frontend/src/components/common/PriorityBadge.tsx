import type { TaskPriority } from "../../api/types";
import { PRIORITY_LABEL } from "../../lib/format";

const STYLES: Record<TaskPriority, string> = {
  LOW: "bg-gray-100 text-gray-600 dark:bg-white/5 dark:text-gray-400",
  MEDIUM: "bg-blue-light-50 text-blue-light-700 dark:bg-blue-light-500/15 dark:text-blue-light-400",
  HIGH: "bg-warning-50 text-warning-700 dark:bg-warning-500/15 dark:text-warning-400",
  URGENT: "bg-error-50 text-error-700 dark:bg-error-500/15 dark:text-error-400",
};

export default function PriorityBadge({ priority }: { priority: TaskPriority }) {
  return (
    <span className={`inline-flex rounded-full px-2 py-0.5 text-theme-xs font-medium ${STYLES[priority]}`}>
      {PRIORITY_LABEL[priority]}
    </span>
  );
}
