import { forwardRef, type SelectHTMLAttributes, type TextareaHTMLAttributes } from "react";

const base =
  "w-full rounded-lg border border-gray-300 bg-transparent px-4 py-2.5 text-sm text-gray-800 shadow-theme-xs " +
  "focus:border-brand-300 focus:outline-hidden focus:ring-3 focus:ring-brand-500/20 " +
  "dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:focus:border-brand-800";

export const TextArea = forwardRef<HTMLTextAreaElement, TextareaHTMLAttributes<HTMLTextAreaElement>>(
  ({ className = "", ...props }, ref) => (
    <textarea ref={ref} className={`${base} placeholder:text-gray-400 ${className}`} {...props} />
  )
);
TextArea.displayName = "TextArea";

export const Select = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement>>(
  ({ className = "", ...props }, ref) => <select ref={ref} className={`${base} h-11 ${className}`} {...props} />
);
Select.displayName = "Select";

export function FieldError({ message }: { message?: string }) {
  return message ? <p className="mt-1.5 text-xs text-error-500">{message}</p> : null;
}
