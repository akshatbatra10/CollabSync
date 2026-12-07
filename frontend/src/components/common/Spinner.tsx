export default function Spinner({ className = "size-8" }: { className?: string }) {
  return (
    <div
      role="status"
      aria-label="Loading"
      className={`animate-spin rounded-full border-2 border-gray-200 border-t-brand-500 dark:border-gray-700 ${className}`}
    />
  );
}
