/**
 * Browser full-screen helpers for exam screens. Browsers only allow entering full screen right after a user action
 * (a click), so call {@link enterFullscreen} from the click handler itself. Leaving is always possible (Esc), so pages
 * must react to `fullscreenchange` rather than assume the student stays in full screen.
 */
export function fullscreenSupported(): boolean {
  return typeof document !== 'undefined' && !!document.fullscreenEnabled && typeof document.documentElement.requestFullscreen === 'function';
}

export function isFullscreen(): boolean {
  return typeof document !== 'undefined' && !!document.fullscreenElement;
}

/** Resolves true when full screen is on. Never throws (blocked or unsupported resolves false). */
export async function enterFullscreen(): Promise<boolean> {
  if (!fullscreenSupported()) return false;
  if (isFullscreen()) return true;
  try {
    await document.documentElement.requestFullscreen({ navigationUI: 'hide' });
    lockEscape();
    return true;
  } catch {
    return false;
  }
}

export function exitFullscreen(): void {
  unlockEscape();
  if (isFullscreen()) document.exitFullscreen().catch(() => undefined);
}

type KeyboardApi = { lock?: (codes?: string[]) => Promise<void>; unlock?: () => void };

function keyboard(): KeyboardApi | undefined {
  return typeof navigator === 'undefined' ? undefined : (navigator as unknown as { keyboard?: KeyboardApi }).keyboard;
}

/**
 * Keyboard Lock (Chrome/Edge over https): while full screen is on, a quick Esc press is passed to the page instead of
 * leaving full screen; the browser leaves only when Esc is held for about two seconds. Where the API is missing
 * (Firefox, Safari) or refuses, Esc works as usual and the full-screen warning still counts it. Never throws.
 */
function lockEscape(): void {
  try { keyboard()?.lock?.(['Escape'])?.catch(() => undefined); } catch { /* unsupported */ }
}

function unlockEscape(): void {
  try { keyboard()?.unlock?.(); } catch { /* unsupported */ }
}
