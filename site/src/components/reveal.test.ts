import { describe, expect, it } from "vitest";
import { REVEAL_BOOT, revealDelay } from "./reveal";

describe("revealDelay", () => {
  it("staggers the cards of a grid by 80 ms", () => {
    expect([0, 1, 2].map(revealDelay)).toEqual([0, 80, 160]);
  });

  it("caps the wait so a long list never lags behind the scroll", () => {
    expect(revealDelay(12)).toBe(400);
  });
});

describe("REVEAL_BOOT", () => {
  it("only hides content when motion is allowed and the browser can reveal it again", () => {
    expect(REVEAL_BOOT).toContain("prefers-reduced-motion: reduce");
    expect(REVEAL_BOOT).toContain("IntersectionObserver");
  });
});
