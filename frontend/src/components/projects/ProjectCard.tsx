import { Link } from "react-router-dom";
import type { Project } from "../../api/types";
import { timeAgo } from "../../lib/format";

const ROLE_STYLE = {
  ADMIN: "bg-brand-50 text-brand-600 dark:bg-brand-500/15 dark:text-brand-400",
  CONTRIBUTOR: "bg-success-50 text-success-700 dark:bg-success-500/15 dark:text-success-500",
  VIEWER: "bg-gray-100 text-gray-600 dark:bg-white/5 dark:text-gray-400",
};

export default function ProjectCard({ project }: { project: Project }) {
  return (
    <Link
      to={`/projects/${project.id}`}
      className="group flex flex-col rounded-2xl border border-gray-200 bg-white p-5 transition hover:border-brand-300 hover:shadow-theme-md dark:border-gray-800 dark:bg-white/[0.03] dark:hover:border-brand-800"
    >
      <div className="flex items-start justify-between gap-3">
        <h3 className="font-semibold text-gray-800 group-hover:text-brand-600 dark:text-white/90">
          {project.name}
        </h3>
        <span className={`shrink-0 rounded-full px-2 py-0.5 text-theme-xs font-medium ${ROLE_STYLE[project.myRole]}`}>
          {project.myRole.toLowerCase()}
        </span>
      </div>
      <p className="mt-2 line-clamp-2 min-h-10 text-sm text-gray-500 dark:text-gray-400">
        {project.description || "No description"}
      </p>
      <div className="mt-5 flex items-center gap-4 text-theme-xs text-gray-500 dark:text-gray-400">
        <span>
          <strong className="text-gray-800 dark:text-white/90">{project.openTaskCount}</strong> open tasks
        </span>
        <span>
          <strong className="text-gray-800 dark:text-white/90">{project.memberCount}</strong>{" "}
          {project.memberCount === 1 ? "member" : "members"}
        </span>
        <span className="ml-auto">{timeAgo(project.updatedAt ?? project.createdAt)}</span>
      </div>
    </Link>
  );
}
