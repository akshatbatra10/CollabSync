import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import toast from "react-hot-toast";
import { projectsApi, usersApi } from "../../api/endpoints";
import { queryKeys } from "../../api/queryKeys";
import type { Member, ProjectRole } from "../../api/types";
import { useAuth } from "../../context/auth";
import { errorMessage } from "../../lib/errors";
import { useDebounce } from "../../hooks/useDebounce";
import Avatar from "../common/Avatar";
import { Select } from "../common/Fields";
import Input from "../form/input/InputField";
import Button from "../ui/button/Button";
import { Modal } from "../ui/modal";

const ROLES: ProjectRole[] = ["VIEWER", "CONTRIBUTOR", "ADMIN"];

export default function MembersModal({
  projectId,
  members,
  isAdmin,
  isOpen,
  onClose,
  onLeft,
}: {
  projectId: number;
  members: Member[];
  isAdmin: boolean;
  isOpen: boolean;
  onClose: () => void;
  onLeft: () => void;
}) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [query, setQuery] = useState("");
  const [role, setRole] = useState<ProjectRole>("CONTRIBUTOR");
  const debounced = useDebounce(query.trim(), 250);

  const suggestions = useQuery({
    queryKey: ["user-search", debounced],
    queryFn: () => usersApi.search(debounced),
    enabled: isAdmin && debounced.length >= 2,
  });
  const memberIds = new Set(members.map((m) => m.userId));

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: queryKeys.members(projectId) });
    queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
  };

  const add = useMutation({
    mutationFn: (username: string) => projectsApi.addMember(projectId, { username, role }),
    onSuccess: (m) => {
      toast.success(`Added @${m.username}`);
      setQuery("");
      refresh();
    },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const changeRole = useMutation({
    mutationFn: (args: { userId: number; role: ProjectRole }) =>
      projectsApi.changeRole(projectId, args.userId, args.role),
    onSuccess: refresh,
    onError: (e) => toast.error(errorMessage(e)),
  });
  const remove = useMutation({
    mutationFn: (userId: number) => projectsApi.removeMember(projectId, userId),
    onSuccess: (_d, userId) => {
      if (userId === user?.id) {
        queryClient.invalidateQueries({ queryKey: queryKeys.projects });
        onLeft();
      } else {
        refresh();
      }
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  return (
    <Modal isOpen={isOpen} onClose={onClose} className="m-4 max-w-[560px] p-6 lg:p-8">
      <h2 className="mb-6 text-xl font-semibold text-gray-800 dark:text-white/90">Members</h2>

      {isAdmin && (
        <div className="relative mb-6">
          <div className="flex gap-2">
            <Input
              placeholder="Search by username or name"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              aria-label="Find a user to add"
            />
            <Select className="!w-40" value={role} onChange={(e) => setRole(e.target.value as ProjectRole)}
              aria-label="Role for new member">
              {ROLES.map((r) => <option key={r} value={r}>{r.toLowerCase()}</option>)}
            </Select>
          </div>
          {!!suggestions.data?.length && debounced.length >= 2 && (
            <ul className="absolute z-10 mt-1 w-full rounded-lg border border-gray-200 bg-white shadow-theme-lg dark:border-gray-800 dark:bg-gray-900">
              {suggestions.data.map((u) => (
                <li key={u.id}>
                  <button
                    type="button"
                    disabled={memberIds.has(u.id) || add.isPending}
                    onClick={() => add.mutate(u.username)}
                    className="flex w-full items-center gap-3 px-4 py-2 text-left text-sm hover:bg-gray-50 disabled:opacity-50 dark:hover:bg-white/5"
                  >
                    <Avatar name={u.fullName} username={u.username} size="sm" />
                    <span className="text-gray-800 dark:text-white/90">{u.fullName}</span>
                    <span className="text-gray-500">@{u.username}</span>
                    {memberIds.has(u.id) && <span className="ml-auto text-theme-xs text-gray-400">member</span>}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      <ul className="divide-y divide-gray-100 dark:divide-gray-800">
        {members.map((m) => (
          <li key={m.userId} className="flex items-center gap-3 py-3">
            <Avatar name={m.fullName} username={m.username} />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-gray-800 dark:text-white/90">
                {m.fullName} {m.userId === user?.id && <span className="text-gray-400">(you)</span>}
              </p>
              <p className="truncate text-theme-xs text-gray-500">@{m.username} · {m.email}</p>
            </div>
            {m.owner ? (
              <span className="text-theme-xs font-medium text-brand-500">owner</span>
            ) : isAdmin ? (
              <Select
                className="!h-9 !w-36 !py-1"
                value={m.role}
                aria-label={`Role of ${m.username}`}
                onChange={(e) => changeRole.mutate({ userId: m.userId, role: e.target.value as ProjectRole })}
              >
                {ROLES.map((r) => <option key={r} value={r}>{r.toLowerCase()}</option>)}
              </Select>
            ) : (
              <span className="text-theme-xs text-gray-500">{m.role.toLowerCase()}</span>
            )}
            {!m.owner && (isAdmin || m.userId === user?.id) && (
              <button
                type="button"
                className="text-theme-xs text-error-500 hover:text-error-600"
                onClick={() =>
                  window.confirm(m.userId === user?.id ? "Leave this project?" : `Remove @${m.username}?`) &&
                  remove.mutate(m.userId)
                }
              >
                {m.userId === user?.id ? "Leave" : "Remove"}
              </button>
            )}
          </li>
        ))}
      </ul>
      <div className="mt-6 flex justify-end">
        <Button variant="outline" size="sm" onClick={onClose}>Done</Button>
      </div>
    </Modal>
  );
}
