import { initials } from "../../lib/format";

const COLORS = [
  "bg-brand-100 text-brand-700",
  "bg-success-100 text-success-700",
  "bg-warning-100 text-warning-700",
  "bg-error-100 text-error-700",
  "bg-blue-light-100 text-blue-light-700",
  "bg-orange-100 text-orange-700",
];

/** Colour is derived from the username, so a person keeps the same colour everywhere. */
export default function Avatar({
  name,
  username,
  size = "md",
}: {
  name: string;
  username: string;
  size?: "sm" | "md";
}) {
  const hash = [...username].reduce((acc, ch) => acc + ch.charCodeAt(0), 0);
  const sizing = size === "sm" ? "size-6 text-[10px]" : "size-9 text-xs";
  return (
    <span
      title={`${name} (@${username})`}
      className={`inline-flex shrink-0 items-center justify-center rounded-full font-semibold ${sizing} ${
        COLORS[hash % COLORS.length]
      }`}
    >
      {initials(name)}
    </span>
  );
}
