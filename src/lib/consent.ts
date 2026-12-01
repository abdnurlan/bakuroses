// Cookie consent from the banner. Stored in localStorage so the answer survives
// visits; the banner is shown only while there is no answer yet.
//
// Meta (pixel in the browser, Conversions API on the server) runs only with
// 'granted'. 'denied' or no answer → nothing reaches Meta for this visitor.

export type ConsentState = 'granted' | 'denied' | null;

export const CONSENT_KEY = 'cookie_consent';
const CHANGE_EVENT = 'br:consent-change';
const REOPEN_EVENT = 'br:consent-reopen';

export function readConsent(): ConsentState {
  if (typeof window === 'undefined') return null;
  try {
    const v = localStorage.getItem(CONSENT_KEY);
    return v === 'granted' || v === 'denied' ? v : null;
  } catch {
    return null; // storage blocked: treat as not answered, so nothing is tracked
  }
}

export function writeConsent(state: 'granted' | 'denied'): void {
  try {
    localStorage.setItem(CONSENT_KEY, state);
  } catch {
    // storage blocked — the answer holds for this page only
  }
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

export function hasConsent(): boolean {
  return readConsent() === 'granted';
}

/** For useSyncExternalStore: fires on answers in this tab and in other tabs. */
export function subscribeConsent(onChange: () => void): () => void {
  const onStorage = (e: StorageEvent) => {
    if (e.key === CONSENT_KEY) onChange();
  };
  window.addEventListener(CHANGE_EVENT, onChange);
  window.addEventListener('storage', onStorage);
  return () => {
    window.removeEventListener(CHANGE_EVENT, onChange);
    window.removeEventListener('storage', onStorage);
  };
}

/** "Cookie settings" link: shows the banner again so the answer can be changed. */
export function reopenConsentBanner(): void {
  window.dispatchEvent(new Event(REOPEN_EVENT));
}

export function onConsentReopen(handler: () => void): () => void {
  window.addEventListener(REOPEN_EVENT, handler);
  return () => window.removeEventListener(REOPEN_EVENT, handler);
}
