import { Link, useLocation } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import GridIcon from "../icons/grid.svg?react";
import FolderIcon from "../icons/folder.svg?react";
import HorizontalDots from "../icons/horizontal-dots.svg?react";
import { projectsApi } from "../api/endpoints";
import { queryKeys } from "../api/queryKeys";
import { useSidebar } from "../hooks/useSidebar";

const AppSidebar: React.FC = () => {
  const { isExpanded, isMobileOpen, isHovered, setIsHovered } = useSidebar();
  const { pathname } = useLocation();
  const projects = useQuery({ queryKey: queryKeys.projects, queryFn: projectsApi.list });
  const wide = isExpanded || isHovered || isMobileOpen;

  const item = (to: string, label: string, icon: React.ReactNode, active: boolean) => (
    <li key={to}>
      <Link to={to} className={`menu-item group ${active ? "menu-item-active" : "menu-item-inactive"}`}>
        <span className={active ? "menu-item-icon-active" : "menu-item-icon-inactive"}>{icon}</span>
        {wide && <span className="menu-item-text truncate">{label}</span>}
      </Link>
    </li>
  );

  return (
    <aside
      className={`fixed top-0 left-0 z-50 mt-16 flex h-screen flex-col border-r border-gray-200 bg-white px-5 text-gray-900 transition-all duration-300 ease-in-out dark:border-gray-800 dark:bg-gray-900 lg:mt-0
        ${wide ? "w-[290px]" : "w-[90px]"}
        ${isMobileOpen ? "translate-x-0" : "-translate-x-full"} lg:translate-x-0`}
      onMouseEnter={() => !isExpanded && setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
    >
      <div className={`flex py-8 ${wide ? "justify-start" : "lg:justify-center"}`}>
        <Link to="/" className="flex items-center gap-2">
          <img src="/logo_without_text.png" alt="CollabSync" width={wide ? 48 : 40} height={40} />
          {wide && <span className="text-2xl font-semibold text-gray-800 dark:text-white">CollabSync</span>}
        </Link>
      </div>
      <nav className="no-scrollbar flex flex-col overflow-y-auto">
        <ul className="mb-6 flex flex-col gap-4">{item("/", "Projects", <GridIcon />, pathname === "/")}</ul>
        <h2 className={`mb-4 flex text-xs uppercase leading-[20px] text-gray-400 ${wide ? "" : "lg:justify-center"}`}>
          {wide ? "Your projects" : <HorizontalDots className="size-6" />}
        </h2>
        <ul className="flex flex-col gap-2">
          {projects.data?.map((p) =>
            item(`/projects/${p.id}`, p.name, <FolderIcon />, pathname === `/projects/${p.id}`)
          )}
        </ul>
      </nav>
    </aside>
  );
};

export default AppSidebar;
