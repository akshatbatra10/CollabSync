import { createContext, useContext, useEffect, useRef } from "react";
import type { DomainEvent } from "../api/types";

export type ConnectionState = "connecting" | "open" | "closed";
export type EventHandler = (event: DomainEvent) => void;

export interface RealtimeApi {
  state: ConnectionState;
  /** Joins a project's board room; returns an unsubscribe function. */
  watchProject: (projectId: number, handler: EventHandler) => () => void;
}

export const RealtimeContext = createContext<RealtimeApi | null>(null);

export function useRealtime(): RealtimeApi {
  const ctx = useContext(RealtimeContext);
  if (!ctx) throw new Error("useRealtime must be used inside <RealtimeProvider>");
  return ctx;
}

/** Calls handler for every live event on a project's board while the component is mounted. */
export function useProjectEvents(projectId: number | undefined, handler: EventHandler) {
  const { watchProject } = useRealtime();
  const latest = useRef(handler);
  latest.current = handler;

  useEffect(() => {
    if (!projectId) return;
    return watchProject(projectId, (e) => latest.current(e));
  }, [projectId, watchProject]);
}
