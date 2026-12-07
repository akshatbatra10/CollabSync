import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { notificationsApi } from "../../api/endpoints";
import { queryKeys } from "../../api/queryKeys";
import type { Notification } from "../../api/types";
import { timeAgo } from "../../lib/format";
import { Dropdown } from "../ui/dropdown/Dropdown";

export default function NotificationDropdown() {
  const [isOpen, setIsOpen] = useState(false);
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  // New notifications arrive over WebSocket and invalidate these queries; polling is a fallback.
  const unread = useQuery({
    queryKey: queryKeys.unreadCount,
    queryFn: notificationsApi.unreadCount,
    refetchInterval: 60_000,
  });
  const list = useQuery({ queryKey: queryKeys.notifications, queryFn: notificationsApi.list, enabled: isOpen });

  const invalidate = () => queryClient.invalidateQueries({ queryKey: queryKeys.notifications });
  const markRead = useMutation({ mutationFn: notificationsApi.markRead, onSuccess: invalidate });
  const markAll = useMutation({ mutationFn: notificationsApi.markAllRead, onSuccess: invalidate });

  const open = (n: Notification) => {
    if (!n.read) markRead.mutate(n.id);
    setIsOpen(false);
    if (n.projectId && n.type !== "PROJECT_DELETED" && n.type !== "MEMBER_REMOVED") {
      navigate(n.taskId ? `/projects/${n.projectId}?task=${n.taskId}` : `/projects/${n.projectId}`);
    }
  };

  const count = unread.data ?? 0;

  return (
    <div className="relative">
      <button
        className="dropdown-toggle relative flex size-11 items-center justify-center rounded-full border border-gray-200 bg-white text-gray-500 hover:bg-gray-100 dark:border-gray-800 dark:bg-gray-900 dark:text-gray-400 dark:hover:bg-gray-800"
        onClick={() => setIsOpen((v) => !v)}
        aria-label={`Notifications${count ? ` (${count} unread)` : ""}`}
      >
        {count > 0 && (
          <span className="absolute -top-0.5 -right-0.5 flex min-w-5 items-center justify-center rounded-full bg-error-500 px-1 text-[10px] font-semibold text-white">
            {count > 99 ? "99+" : count}
          </span>
        )}
        <svg className="fill-current" width="20" height="20" viewBox="0 0 20 20" aria-hidden>
          <path
            fillRule="evenodd"
            clipRule="evenodd"
            d="M10.75 2.29a.75.75 0 0 0-1.5 0v.55A5.95 5.95 0 0 0 4.05 8.75v5.25H3.9a.75.75 0 0 0 0 1.5h12.2a.75.75 0 0 0 0-1.5h-.15V8.75a5.95 5.95 0 0 0-5.2-5.91v-.55ZM14.45 14V8.75a4.45 4.45 0 1 0-8.9 0V14h8.9ZM8 17.46a.75.75 0 0 1 .75-.75h2.5a.75.75 0 0 1 0 1.5h-2.5a.75.75 0 0 1-.75-.75Z"
          />
        </svg>
      </button>
      <Dropdown
        isOpen={isOpen}
        onClose={() => setIsOpen(false)}
        className="flex max-h-[480px] w-[340px] flex-col p-3 sm:w-[380px]"
      >
        <div className="mb-2 flex items-center justify-between border-b border-gray-100 px-2 pb-3 dark:border-gray-700">
          <h5 className="font-semibold text-gray-800 dark:text-white/90">Notifications</h5>
          {count > 0 && (
            <button className="text-theme-xs text-brand-500 hover:text-brand-600" onClick={() => markAll.mutate()}>
              Mark all read
            </button>
          )}
        </div>
        <ul className="custom-scrollbar flex flex-col overflow-y-auto">
          {list.data?.content.length === 0 && (
            <li className="px-2 py-8 text-center text-sm text-gray-500">You're all caught up.</li>
          )}
          {list.data?.content.map((n) => (
            <li key={n.id}>
              <button
                onClick={() => open(n)}
                className="flex w-full gap-3 rounded-lg px-2 py-3 text-left hover:bg-gray-100 dark:hover:bg-white/5"
              >
                <span className={`mt-1.5 size-2 shrink-0 rounded-full ${n.read ? "bg-transparent" : "bg-brand-500"}`} />
                <span className="flex-1">
                  <span className={`block text-sm ${n.read ? "text-gray-500" : "text-gray-800 dark:text-white/90"}`}>
                    {n.message}
                  </span>
                  <span className="text-theme-xs text-gray-400">{timeAgo(n.createdAt)}</span>
                </span>
              </button>
            </li>
          ))}
        </ul>
      </Dropdown>
    </div>
  );
}
