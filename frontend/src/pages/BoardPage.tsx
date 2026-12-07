import { useMemo, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { DragDropContext, type DropResult } from "@hello-pangea/dnd";
import toast from "react-hot-toast";
import PageMeta from "../components/common/PageMeta";
import Spinner from "../components/common/Spinner";
import Avatar from "../components/common/Avatar";
import { Select } from "../components/common/Fields";
import Button from "../components/ui/button/Button";
import Input from "../components/form/input/InputField";
import BoardColumn from "../components/board/BoardColumn";
import CreateTaskModal from "../components/board/CreateTaskModal";
import TaskDrawer from "../components/board/TaskDrawer";
import MembersModal from "../components/board/MembersModal";
import ProjectFormModal from "../components/projects/ProjectFormModal";
import { projectsApi, type TaskFilters } from "../api/endpoints";
import { queryKeys } from "../api/queryKeys";
import { TASK_PRIORITIES, TASK_STATUSES, type TaskPriority, type TaskStatus } from "../api/types";
import { useAuth } from "../context/auth";
import { useRealtime } from "../context/realtime";
import { useBoard } from "../hooks/useBoard";
import { useDebounce } from "../hooks/useDebounce";
import { errorMessage } from "../lib/errors";
import { PRIORITY_LABEL } from "../lib/format";
import NotFound from "./OtherPage/NotFound";

export default function BoardPage() {
  const projectId = Number(useParams().projectId);
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { user } = useAuth();
  const { state: connection } = useRealtime();

  const [search, setSearch] = useState("");
  const [assignee, setAssignee] = useState("");
  const [priority, setPriority] = useState("");
  const [creatingIn, setCreatingIn] = useState<TaskStatus | null>(null);
  const [showMembers, setShowMembers] = useState(false);
  const [editing, setEditing] = useState(false);
  const q = useDebounce(search.trim(), 300);

  const filters = useMemo<TaskFilters>(
    () => ({
      q: q || undefined,
      assigneeId: assignee ? Number(assignee) : undefined,
      priority: (priority || undefined) as TaskPriority | undefined,
    }),
    [q, assignee, priority]
  );

  const project = useQuery({ queryKey: queryKeys.project(projectId), queryFn: () => projectsApi.get(projectId) });
  const members = useQuery({
    queryKey: queryKeys.members(projectId),
    queryFn: () => projectsApi.members(projectId),
    enabled: project.isSuccess,
  });
  const { query: board, columns, tasks, move } = useBoard(projectId, filters);

  const update = useMutation({
    mutationFn: (values: { name: string; description: string }) => projectsApi.update(projectId, values),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
      queryClient.invalidateQueries({ queryKey: queryKeys.projects });
    },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const remove = useMutation({
    mutationFn: () => projectsApi.remove(projectId),
    onSuccess: () => {
      toast.success("Project deleted");
      queryClient.invalidateQueries({ queryKey: queryKeys.projects });
      navigate("/");
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  if (project.isError) return <NotFound />;
  if (project.isPending) {
    return (
      <div className="flex justify-center py-20">
        <Spinner />
      </div>
    );
  }

  const role = project.data.myRole;
  const canEdit = role !== "VIEWER";
  const isAdmin = role === "ADMIN";
  const isOwner = project.data.owner.id === user?.id;
  const openTaskId = Number(params.get("task"));
  const openTask = tasks.find((t) => t.id === openTaskId);

  const onDragEnd = ({ draggableId, source, destination }: DropResult) => {
    if (!destination) return;
    if (destination.droppableId === source.droppableId && destination.index === source.index) return;
    const task = tasks.find((t) => t.id === Number(draggableId));
    if (task) move.mutate({ task, status: destination.droppableId as TaskStatus, index: destination.index });
  };

  return (
    <>
      <PageMeta title={`${project.data.name} | CollabSync`} description={project.data.description ?? ""} />

      <div className="mb-5 flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-semibold text-gray-800 dark:text-white/90">{project.data.name}</h1>
            <span
              title={connection === "open" ? "Live updates on" : "Reconnecting to live updates…"}
              className={`size-2 rounded-full ${connection === "open" ? "bg-success-500" : "bg-warning-500"}`}
            />
          </div>
          {project.data.description && (
            <p className="mt-1 max-w-2xl text-sm text-gray-500 dark:text-gray-400">{project.data.description}</p>
          )}
        </div>
        <div className="flex items-center gap-3">
          <button type="button" onClick={() => setShowMembers(true)} className="flex -space-x-2"
            aria-label="Show members">
            {members.data?.slice(0, 5).map((m) => (
              <span key={m.userId} className="rounded-full ring-2 ring-white dark:ring-gray-900">
                <Avatar name={m.fullName} username={m.username} />
              </span>
            ))}
          </button>
          <Button variant="outline" size="sm" onClick={() => setShowMembers(true)}>Members</Button>
          {isAdmin && <Button variant="outline" size="sm" onClick={() => setEditing(true)}>Edit</Button>}
          {canEdit && <Button size="sm" onClick={() => setCreatingIn("TODO")}>+ New task</Button>}
        </div>
      </div>

      <div className="mb-5 flex flex-wrap gap-3">
        <div className="w-full sm:w-72">
          <Input placeholder="Search tasks" value={search} onChange={(e) => setSearch(e.target.value)}
            aria-label="Search tasks" />
        </div>
        <Select className="!w-48" value={assignee} onChange={(e) => setAssignee(e.target.value)}
          aria-label="Filter by assignee">
          <option value="">All assignees</option>
          {user && <option value={user.id}>Assigned to me</option>}
          {members.data?.filter((m) => m.userId !== user?.id).map((m) => (
            <option key={m.userId} value={m.userId}>{m.fullName}</option>
          ))}
        </Select>
        <Select className="!w-40" value={priority} onChange={(e) => setPriority(e.target.value)}
          aria-label="Filter by priority">
          <option value="">Any priority</option>
          {TASK_PRIORITIES.map((p) => <option key={p} value={p}>{PRIORITY_LABEL[p]}</option>)}
        </Select>
        {board.isFetching && <Spinner className="size-5 self-center" />}
      </div>

      <DragDropContext onDragEnd={onDragEnd}>
        <div className="flex gap-4 overflow-x-auto pb-4">
          {TASK_STATUSES.map((status) => (
            <BoardColumn
              key={status}
              status={status}
              tasks={columns[status]}
              canEdit={canEdit}
              onOpen={(t) => setParams({ task: String(t.id) })}
              onAdd={setCreatingIn}
            />
          ))}
        </div>
      </DragDropContext>
      {!canEdit && (
        <p className="mt-2 text-theme-xs text-gray-500">You have view-only access to this project.</p>
      )}

      <CreateTaskModal
        projectId={projectId}
        members={members.data ?? []}
        initialStatus={creatingIn}
        onClose={() => setCreatingIn(null)}
      />
      {openTask && (
        <TaskDrawer
          task={openTask}
          members={members.data ?? []}
          canEdit={canEdit}
          isAdmin={isAdmin}
          onClose={() => setParams({})}
        />
      )}
      <MembersModal
        projectId={projectId}
        members={members.data ?? []}
        isAdmin={isAdmin}
        isOpen={showMembers}
        onClose={() => setShowMembers(false)}
        onLeft={() => navigate("/")}
      />
      <ProjectFormModal
        isOpen={editing}
        title="Edit project"
        submitLabel="Save"
        initial={{ name: project.data.name, description: project.data.description ?? "" }}
        onClose={() => setEditing(false)}
        onSubmit={(values) => update.mutateAsync(values)}
        onDelete={
          isOwner
            ? () => window.confirm("Delete this project and all its tasks?") && remove.mutate()
            : undefined
        }
      />
    </>
  );
}
