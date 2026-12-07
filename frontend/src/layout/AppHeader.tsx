import { Link } from "react-router-dom";
import { useSidebar } from "../hooks/useSidebar";
import { ThemeToggleButton } from "../components/common/ThemeToggleButton";
import NotificationDropdown from "../components/header/NotificationDropdown";
import UserDropdown from "../components/header/UserDropdown";

const AppHeader: React.FC = () => {
  const { isMobileOpen, toggleSidebar, toggleMobileSidebar } = useSidebar();

  const handleToggle = () => {
    if (window.innerWidth >= 1024) toggleSidebar();
    else toggleMobileSidebar();
  };

  return (
    <header className="sticky top-0 z-9999 flex w-full border-gray-200 bg-white dark:border-gray-800 dark:bg-gray-900 lg:border-b">
      <div className="flex grow items-center justify-between gap-3 px-3 py-3 lg:px-6 lg:py-4">
        <div className="flex items-center gap-3">
          <button
            className="flex size-10 items-center justify-center rounded-lg border-gray-200 text-gray-500 dark:border-gray-800 dark:text-gray-400 lg:size-11 lg:border"
            onClick={handleToggle}
            aria-label="Toggle sidebar"
          >
            {isMobileOpen ? "✕" : "☰"}
          </button>
          <Link to="/" className="lg:hidden">
            <img src="/logo_without_text.png" alt="CollabSync" width={36} height={36} />
          </Link>
        </div>
        <div className="flex items-center gap-3">
          <ThemeToggleButton />
          <NotificationDropdown />
          <UserDropdown />
        </div>
      </div>
    </header>
  );
};

export default AppHeader;
