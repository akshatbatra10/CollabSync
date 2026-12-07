import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import toast from "react-hot-toast";
import type { DomainEvent } from "../api/types";
import { queryKeys } from "../api/queryKeys";
import { useAuth } from "./auth";
import { RealtimeContext, type ConnectionState, type EventHandler, type RealtimeApi } from "./realtime";

const WS_URL =
  import.meta.env.VITE_WS_URL ??
  `${window.location.protocol === "https:" ? "wss" : "ws"}://${window.location.host}/ws`;

const MAX_BACKOFF_MS = 30_000;
const INBOX_RECONCILE_DELAY_MS = 1_000;

interface Frame {
  type: "event" | "notification" | "subscribed" | "unsubscribed" | "error";
  projectId?: number;
  event?: DomainEvent;
  message?: string;
}

/**
 * One WebSocket per tab to the Go realtime gateway. Reconnects with exponential backoff and
 * re-joins every watched project, so pages never deal with connection state themselves.
 */
export function RealtimeProvider({ children }: { children: ReactNode }) {
  const { token } = useAuth();
  const queryClient = useQueryClient();
  const [state, setState] = useState<ConnectionState>("closed");
  const socket = useRef<WebSocket | null>(null);
  const watchers = useRef(new Map<number, Set<EventHandler>>());

  const send = useCallback((action: "subscribe" | "unsubscribe", projectId: number) => {
    if (socket.current?.readyState === WebSocket.OPEN) {
      socket.current.send(JSON.stringify({ action, projectId }));
    }
  }, []);

  useEffect(() => {
    if (!token) return;
    let attempt = 0;
    let retryTimer: ReturnType<typeof setTimeout> | undefined;
    let stopped = false;

    const connect = () => {
      setState("connecting");
      const ws = new WebSocket(`${WS_URL}?token=${encodeURIComponent(token)}`);
      socket.current = ws;

      ws.onopen = () => {
        attempt = 0;
        setState("open");
        watchers.current.forEach((_, projectId) => send("subscribe", projectId));
      };

      ws.onmessage = (msg) => {
        const frame = JSON.parse(msg.data) as Frame;
        if (frame.type === "event" && frame.event) {
          watchers.current.get(frame.event.projectId)?.forEach((handler) => handler(frame.event!));
        } else if (frame.type === "notification" && frame.event) {
          toast(frame.event.message, { icon: "🔔" });
          // The gateway and the API's notification consumer read the same event independently,
          // so the push can arrive before the inbox row is committed. Show it now, then
          // reconcile with the server shortly after.
          queryClient.setQueryData<number>(queryKeys.unreadCount, (n) => (n ?? 0) + 1);
          setTimeout(
            () => queryClient.invalidateQueries({ queryKey: queryKeys.notifications }),
            INBOX_RECONCILE_DELAY_MS
          );
          if (["MEMBER_ADDED", "MEMBER_REMOVED", "PROJECT_DELETED"].includes(frame.event.type)) {
            queryClient.invalidateQueries({ queryKey: queryKeys.projects });
          }
        }
      };

      ws.onclose = (e) => {
        setState("closed");
        socket.current = null;
        if (stopped || e.code === 4001) return; // 4001: token expired; the API will log us out.
        const delay = Math.min(MAX_BACKOFF_MS, 1000 * 2 ** attempt) * (0.5 + Math.random() / 2);
        attempt += 1;
        retryTimer = setTimeout(connect, delay);
      };
    };

    connect();
    return () => {
      stopped = true;
      clearTimeout(retryTimer);
      socket.current?.close(1000);
      socket.current = null;
    };
  }, [token, send, queryClient]);

  const watchProject = useCallback(
    (projectId: number, handler: EventHandler) => {
      let handlers = watchers.current.get(projectId);
      if (!handlers) {
        handlers = new Set();
        watchers.current.set(projectId, handlers);
        send("subscribe", projectId);
      }
      handlers.add(handler);
      return () => {
        handlers!.delete(handler);
        if (handlers!.size === 0) {
          watchers.current.delete(projectId);
          send("unsubscribe", projectId);
        }
      };
    },
    [send]
  );

  const value = useMemo<RealtimeApi>(() => ({ state, watchProject }), [state, watchProject]);
  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>;
}
