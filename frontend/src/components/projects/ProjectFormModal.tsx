import { useForm } from "react-hook-form";
import { Modal } from "../ui/modal";
import Label from "../form/Label";
import Input from "../form/input/InputField";
import Button from "../ui/button/Button";
import { FieldError, TextArea } from "../common/Fields";

export interface ProjectFormValues {
  name: string;
  description: string;
}

export default function ProjectFormModal({
  isOpen,
  title,
  submitLabel,
  initial,
  onClose,
  onSubmit,
  onDelete,
}: {
  isOpen: boolean;
  title: string;
  submitLabel: string;
  initial?: ProjectFormValues;
  onClose: () => void;
  onSubmit: (values: ProjectFormValues) => Promise<unknown>;
  /** Shown only to the project owner. */
  onDelete?: () => void;
}) {
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ProjectFormValues>({ values: initial ?? { name: "", description: "" } });

  const close = () => {
    reset();
    onClose();
  };

  return (
    <Modal isOpen={isOpen} onClose={close} className="m-4 max-w-[520px] p-6 lg:p-8">
      <h2 className="mb-6 text-xl font-semibold text-gray-800 dark:text-white/90">{title}</h2>
      <form
        className="space-y-5"
        onSubmit={handleSubmit(async (values) => {
          await onSubmit(values);
          close();
        })}
      >
        <div>
          <Label htmlFor="project-name">Name</Label>
          <Input
            id="project-name"
            placeholder="e.g. Website relaunch"
            error={!!errors.name}
            {...register("name", {
              required: "Name is required",
              maxLength: { value: 120, message: "At most 120 characters" },
            })}
          />
          <FieldError message={errors.name?.message} />
        </div>
        <div>
          <Label htmlFor="project-description">Description</Label>
          <TextArea id="project-description" rows={4} placeholder="What is this project about?"
            {...register("description")} />
        </div>
        <div className="flex items-center justify-end gap-3">
          {onDelete && (
            <button type="button" onClick={onDelete} className="mr-auto text-sm text-error-500 hover:text-error-600">
              Delete project
            </button>
          )}
          <Button variant="outline" size="sm" onClick={close}>
            Cancel
          </Button>
          <Button type="submit" size="sm" disabled={isSubmitting}>
            {isSubmitting ? "Saving…" : submitLabel}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
