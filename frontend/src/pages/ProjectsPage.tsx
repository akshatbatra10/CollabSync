import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";
import toast from "react-hot-toast";
import PageMeta from "../components/common/PageMeta";
import Button from "../components/ui/button/Button";
import Spinner from "../components/common/Spinner";
import EmptyState from "../components/common/EmptyState";
import ProjectCard from "../components/projects/ProjectCard";
import ProjectFormModal from "../components/projects/ProjectFormModal";
import { projectsApi } from "../api/endpoints";
import { queryKeys } from "../api/queryKeys";
import { useAuth } from "../context/auth";
import { errorMessage } from "../lib/errors";

export default function ProjectsPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [creating, setCreating] = useState(false);

  const projects = useQuery({ queryKey: queryKeys.projects, queryFn: projectsApi.list });

  const create = useMutation({
    mutationFn: projectsApi.create,
    onSuccess: (project) => {
      queryClient.invalidateQueries({ queryKey: queryKeys.projects });
      toast.success("Project created");
      navigate(`/projects/${project.id}`);
    },
    onError: (e) => toast.error(errorMessage(e)),
  });

  return (
    <>
      <PageMeta title="Projects | CollabSync" description="Your CollabSync projects" />
      <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold text-gray-800 dark:text-white/90">
            Welcome back, {user?.fullName.split(" ")[0]}
          </h1>
          <p className="text-sm text-gray-500 dark:text-gray-400">Projects you own or collaborate on</p>
        </div>
        <Button size="sm" onClick={() => setCreating(true)}>
          + New project
        </Button>
      </div>

      {projects.isPending && (
        <div className="flex justify-center py-20">
          <Spinner />
        </div>
      )}
      {projects.isError && <p className="text-error-500">{errorMessage(projects.error)}</p>}
      {projects.data?.length === 0 && (
        <EmptyState
          title="No projects yet"
          description="Create a project, invite teammates, and track work on a shared board."
          action={<Button size="sm" onClick={() => setCreating(true)}>Create your first project</Button>}
        />
      )}
      {!!projects.data?.length && (
        <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
          {projects.data.map((p) => (
            <ProjectCard key={p.id} project={p} />
          ))}
        </div>
      )}

      <ProjectFormModal
        isOpen={creating}
        title="New project"
        submitLabel="Create project"
        onClose={() => setCreating(false)}
        onSubmit={(values) => create.mutateAsync(values)}
      />
    </>
  );
}
