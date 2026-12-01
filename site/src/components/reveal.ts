/** Scroll reveal: blocks marked data-reveal rise into place when they enter the screen. */

const STEP_MS = 80;
const MAX_STEPS = 5;

/** Wait before the card at this position in its group starts, so a grid fills in one card after another. */
export function revealDelay(index: number): number {
  return Math.min(index, MAX_STEPS) * STEP_MS;
}

/**
 * Runs in <head> before the first paint. It hides the blocks only when they can be shown again:
 * motion allowed and IntersectionObserver available. Without JavaScript, everything stays visible.
 */
export const REVEAL_BOOT =
  "if('IntersectionObserver' in window&&!matchMedia('(prefers-reduced-motion: reduce)').matches)document.documentElement.classList.add('reveal-on')";
