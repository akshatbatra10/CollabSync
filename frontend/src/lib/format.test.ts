import { describe, expect, it } from "vitest";
import { dueLabel, initials, timeAgo } from "./format";

describe("timeAgo", () => {
  const now = new Date("2026-11-07T12:00:00Z");
  it("formats recent and older times", () => {
    expect(timeAgo("2026-11-07T11:59:40Z", now)).toBe("just now");
    expect(timeAgo("2026-11-07T11:55:00Z", now)).toBe("5 minutes ago");
    expect(timeAgo("2026-11-06T12:00:00Z", now)).toBe("yesterday");
  });
});

describe("dueLabel", () => {
  const today = new Date(2026, 10, 7);
  it("flags past dates as overdue, not today", () => {
    expect(dueLabel("2026-11-06", today).overdue).toBe(true);
    expect(dueLabel("2026-11-07", today).overdue).toBe(false);
    expect(dueLabel("2026-11-20", today).text).toBe("20 Nov");
  });
});

describe("initials", () => {
  it("uses up to two words", () => {
    expect(initials("ada king lovelace")).toBe("AK");
    expect(initials("Cher")).toBe("C");
  });
});
