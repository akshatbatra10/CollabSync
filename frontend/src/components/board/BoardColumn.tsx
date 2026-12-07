import { Draggable, Droppable } from "@hello-pangea/dnd";
import type { Task, TaskStatus } from "../../api/types";
import { STATUS_LABEL } from "../../lib/format";
import TaskCard from "./TaskCard";

const DOT: Record<TaskStatus, string> = {
  TODO: "bg-gray-400",
  IN_PROGRESS: "bg-brand-500",
  IN_REVIEW: "bg-warning-500",
  DONE: "bg-success-500",
};

export default function BoardColumn({
  status,
  tasks,
  canEdit,
  onOpen,
  onAdd,
}: {
  status: TaskStatus;
  tasks: Task[];
  canEdit: boolean;
  onOpen: (task: Task) => void;
  onAdd: (status: TaskStatus) => void;
}) {
  return (
    <section className="flex min-w-[250px] flex-1 flex-col rounded-2xl bg-gray-100 p-3 dark:bg-white/[0.03]">
      <header className="mb-3 flex items-center gap-2 px-1">
        <span className={`size-2 rounded-full ${DOT[status]}`} />
        <h2 className="text-sm font-semibold text-gray-700 dark:text-gray-300">{STATUS_LABEL[status]}</h2>
        <span className="rounded-full bg-white px-2 text-theme-xs text-gray-500 dark:bg-gray-800 dark:text-gray-400">
          {tasks.length}
        </span>
        {canEdit && (
          <button
            type="button"
            onClick={() => onAdd(status)}
            aria-label={`Add task to ${STATUS_LABEL[status]}`}
            className="ml-auto rounded-md px-2 text-lg leading-none text-gray-500 hover:bg-white hover:text-brand-500 dark:hover:bg-gray-800"
          >
            +
          </button>
        )}
      </header>
      <Droppable droppableId={status} isDropDisabled={!canEdit}>
        {(drop, snapshot) => (
          <div
            ref={drop.innerRef}
            {...drop.droppableProps}
            className={`flex min-h-24 flex-1 flex-col gap-3 rounded-xl transition ${
              snapshot.isDraggingOver ? "bg-brand-50/60 dark:bg-brand-500/5" : ""
            }`}
          >
            {tasks.map((task, index) => (
              <Draggable key={task.id} draggableId={String(task.id)} index={index} isDragDisabled={!canEdit}>
                {(drag) => (
                  <div
                    ref={drag.innerRef}
                    {...drag.draggableProps}
                    {...drag.dragHandleProps}
                    aria-label={`${task.title}. Press Enter to open, space to drag.`}
                    onKeyDown={(e) => e.key === "Enter" && onOpen(task)}
                    className="rounded-xl focus-visible:outline-2 focus-visible:outline-brand-500"
                  >
                    <TaskCard task={task} onOpen={onOpen} />
                  </div>
                )}
              </Draggable>
            ))}
            {drop.placeholder}
          </div>
        )}
      </Droppable>
    </section>
  );
}
