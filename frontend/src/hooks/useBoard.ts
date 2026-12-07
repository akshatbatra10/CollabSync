import { useEffect, useMemo, useRef } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import toast from "react-hot-toast";
import { tasksApi, type TaskFilters } from "../api/endpoints";
import { queryKeys } from "../api/queryKeys";
import type { Page, Task, TaskStatus } from "../api/types";
import { useAuth } from "../context/auth";
import { useProjectEvents } from "../context/realtime";
import { groupByStatus, moveCard } from "../lib/board";
import { errorMessage, isConflict } from "../lib/errors";

const REFRESH_DEBOUNCE_MS = 250;

/**
 * Board data for one project: tasks grouped into columns, an optimistic move mutation, and
 * live refresh when teammates change the board.
 */
export function useBoard(projectId: number, filters: TaskFilters) {
  const queryClient = useQueryClient();
  const { user } = useAuth();
  const key = queryKeys.board(projectId, filters);

  const query = useQuery({ queryKey: key, queryFn: () => tasksApi.board(projectId, filters) });
  const columns = useMemo(() => groupByStatus(query.data?.content ?? []), [query.data]);

  const move = useMutation({
    mutationFn: (args: { task: Task; status: TaskStatus; index: number }) =>
      tasksApi.move(args.task.id, args.status, args.index, args.task.version),
    onMutate: async ({ task, status, index }) => {
      await queryClient.cancelQueries({ queryKey: key });
      const previous = queryClient.getQueryData<Page<Task>>(key);
      if (previous) {
        const moved = moveCard(groupByStatus(previous.content), task.id, status, index);
        // Re-number locally so the optimistic order survives grouping until the server replies.
        const content = Object.values(moved).flatMap((col) => col.map((t, i) => ({ ...t, position: i })));
        queryClient.setQueryData<Page<Task>>(key, { ...previous, content });
      }
      return { previous };
    },
    onError: (error, _vars, context) => {
      if (context?.previous) queryClient.setQueryData(key, context.previous);
      toast.error(isConflict(error) ? "Someone else just changed this card. Board refreshed." : errorMessage(error));
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.boardAll(projectId) }),
  });

  // Coalesce bursts of events (e.g. a teammate dragging several cards) into one refetch.
  const timer = useRef<ReturnType<typeof setTimeout>>();
  useEffect(() => () => clearTimeout(timer.current), []);
  useProjectEvents(projectId, (event) => {
    if (event.actor.id === user?.id) return; // Our own changes are already applied.
    clearTimeout(timer.current);
    timer.current = setTimeout(() => {
      queryClient.invalidateQueries({ queryKey: queryKeys.boardAll(projectId) });
      if (event.taskId) queryClient.invalidateQueries({ queryKey: queryKeys.comments(event.taskId) });
      if (event.type.startsWith("MEMBER_") || event.type === "PROJECT_UPDATED") {
        queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
        queryClient.invalidateQueries({ queryKey: queryKeys.members(projectId) });
      }
    }, REFRESH_DEBOUNCE_MS);
  });

  return { query, columns, tasks: query.data?.content ?? [], move };
}
