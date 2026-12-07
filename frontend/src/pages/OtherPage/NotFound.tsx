import { Link } from "react-router-dom";
import PageMeta from "../../components/common/PageMeta";

export default function NotFound() {
  return (
    <>
      <PageMeta title="Not found | CollabSync" description="This page does not exist" />
      <div className="flex min-h-[60vh] flex-col items-center justify-center p-6 text-center">
        <p className="text-title-md font-bold text-brand-500">404</p>
        <h1 className="mt-2 text-xl font-semibold text-gray-800 dark:text-white/90">Page not found</h1>
        <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
          It may have been deleted, or you may not have access to it.
        </p>
        <Link
          to="/"
          className="mt-6 rounded-lg bg-brand-500 px-5 py-3 text-sm font-medium text-white hover:bg-brand-600"
        >
          Back to projects
        </Link>
      </div>
    </>
  );
}
