import { AxiosError, AxiosHeaders } from "axios";
import { describe, expect, it } from "vitest";
import { errorMessage, isConflict } from "./errors";

function apiError(status: number, data: unknown) {
  return new AxiosError("fail", "ERR", undefined, undefined, {
    status,
    data,
    statusText: "",
    headers: {},
    config: { headers: new AxiosHeaders() },
  });
}

describe("errorMessage", () => {
  it("prefers the first field error", () => {
    expect(errorMessage(apiError(400, { detail: "Validation failed", errors: { fullName: "must not be blank" } })))
      .toBe("Full name must not be blank");
  });

  it("falls back to the problem detail", () => {
    expect(errorMessage(apiError(409, { detail: "Username is taken" }))).toBe("Username is taken");
  });

  it("explains network failures and unknown errors", () => {
    expect(errorMessage(new AxiosError("Network Error"))).toMatch(/Cannot reach the server/);
    expect(errorMessage(new Error("boom"), "Oops")).toBe("Oops");
  });
});

describe("isConflict", () => {
  it("is true only for 409", () => {
    expect(isConflict(apiError(409, {}))).toBe(true);
    expect(isConflict(apiError(400, {}))).toBe(false);
  });
});
