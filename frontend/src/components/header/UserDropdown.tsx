import { useState } from "react";
import { useAuth } from "../../context/auth";
import Avatar from "../common/Avatar";
import { Dropdown } from "../ui/dropdown/Dropdown";

export default function UserDropdown() {
  const { user, logout } = useAuth();
  const [isOpen, setIsOpen] = useState(false);
  if (!user) return null;

  return (
    <div className="relative">
      <button
        onClick={() => setIsOpen((v) => !v)}
        className="dropdown-toggle flex items-center gap-2 text-gray-700 dark:text-gray-400"
        aria-label="Account menu"
      >
        <Avatar name={user.fullName} username={user.username} />
        <span className="hidden text-theme-sm font-medium sm:block">{user.fullName.split(" ")[0]}</span>
      </button>
      <Dropdown isOpen={isOpen} onClose={() => setIsOpen(false)} className="w-[260px] p-3">
        <div className="border-b border-gray-200 px-2 pb-3 dark:border-gray-800">
          <p className="text-theme-sm font-medium text-gray-700 dark:text-gray-300">{user.fullName}</p>
          <p className="text-theme-xs text-gray-500">@{user.username} · {user.email}</p>
        </div>
        <button
          onClick={logout}
          className="mt-2 w-full rounded-lg px-3 py-2 text-left text-theme-sm text-gray-700 hover:bg-gray-100 dark:text-gray-400 dark:hover:bg-white/5"
        >
          Sign out
        </button>
      </Dropdown>
    </div>
  );
}
