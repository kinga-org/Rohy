"use client";

import { useEffect } from "react";
import { revealDelay } from "./reveal";

/** Shows each [data-reveal] block as it enters the screen; does nothing when motion is reduced. */
export function ScrollReveal() {
  useEffect(() => {
    const root = document.documentElement;
    if (!root.classList.contains("reveal-on")) return;
    const blocks = Array.from(document.querySelectorAll<HTMLElement>("[data-reveal]"));
    for (const group of Array.from(document.querySelectorAll<HTMLElement>("[data-reveal-group]"))) {
      Array.from(group.children).forEach((child, i) => {
        if (child instanceof HTMLElement && child.hasAttribute("data-reveal")) {
          child.style.setProperty("--reveal-delay", `${revealDelay(i)}ms`);
        }
      });
    }
    const observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue;
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      },
      { rootMargin: "0px 0px -8% 0px", threshold: 0 },
    );
    blocks.forEach((block) => observer.observe(block));
    return () => observer.disconnect();
  }, []);
  return null;
}
