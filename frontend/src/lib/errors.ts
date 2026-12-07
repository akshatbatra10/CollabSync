import axios from "axios";

/** Turns an API error (RFC 7807 problem+json) into a sentence for the user. */
export function errorMessage(error: unknown, fallback = "Something went wrong"): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as
      | { detail?: string; errors?: Record<string, string> }
      | undefined;
    if (data?.errors) {
      const [field, message] = Object.entries(data.errors)[0] ?? [];
      if (field) return `${humanize(field)} ${message}`;
    }
    if (data?.detail) return data.detail;
    if (!error.response) return "Cannot reach the server. Check your connection.";
  }
  return fallback;
}

export function isConflict(error: unknown): boolean {
  return axios.isAxiosError(error) && error.response?.status === 409;
}

function humanize(field: string): string {
  const spaced = field.replace(/([A-Z])/g, " $1").toLowerCase();
  return spaced.charAt(0).toUpperCase() + spaced.slice(1);
}
