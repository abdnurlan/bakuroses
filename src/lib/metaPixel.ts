// Meta (Facebook) Pixel — browser side.
//
// Every pixel call goes through this module so four rules hold everywhere:
//   0. Nothing runs without cookie consent (lib/consent). Until the visitor
//      presses "Qəbul et", fbevents.js is not even downloaded and no _fbp/_fbc
//      cookie is written; "İmtina et" later revokes and deletes them.
//   1. Only the live site tracks. localhost, preview and test hosts never load
//      the pixel, so they cannot pollute the Baku Roses dataset.
//   2. No event is lost to lazy loading. fbevents.js is heavy and is fetched
//      after the page settles, but the fbq stub is installed on the first call
//      and queues everything until the real script arrives.
//   3. Route changes are tracked by us, not by the pixel's history listener
//      (disablePushState), so each client-side navigation is exactly one PageView.
//
// The server sends Purchase through the Conversions API with the same
// event_id (`order-<orderId>`), which is how Meta deduplicates the two.

const PIXEL_ID = process.env.NEXT_PUBLIC_META_PIXEL_ID || '29846141741676110';

/** Hosts whose traffic is real. Anything else (localhost, IPs, staging) stays silent. */
const TRACKED_HOSTS = /^(www\.)?bakuroses\.az$/;

import { hasConsent, writeConsent } from '@/lib/consent';

const FBEVENTS_SRC = 'https://connect.facebook.net/en_US/fbevents.js';

type FbqArgs = unknown[];

interface Fbq {
  (...args: FbqArgs): void;
  callMethod?: (...args: FbqArgs) => void;
  queue: FbqArgs[];
  push: Fbq;
  loaded: boolean;
  version: string;
  disablePushState?: boolean;
}

declare global {
  interface Window {
    fbq?: Fbq;
    _fbq?: Fbq;
  }
}

export type MetaEventName =
  | 'PageView'
  | 'ViewContent'
  | 'AddToCart'
  | 'InitiateCheckout'
  | 'Purchase'
  | 'Contact';

export interface MetaEventParams {
  content_ids?: string[];
  content_type?: 'product';
  contents?: { id: string; quantity: number }[];
  num_items?: number;
  value?: number;
  currency?: 'AZN';
  [key: string]: unknown;
}

let initialised = false;

export function isMetaTrackingEnabled(): boolean {
  return typeof window !== 'undefined' && TRACKED_HOSTS.test(window.location.hostname);
}

/** Installs the fbq stub and `init`s the pixel once. Returns null off the live site or without consent. */
function ensurePixel(): Fbq | null {
  if (!isMetaTrackingEnabled() || !hasConsent()) return null;

  if (!initialised) {
    initialised = true;

    if (!window.fbq) {
      // Same stub as Meta's base code, minus the script tag: calls queue up
      // until fbevents.js loads and drains them.
      const stub = function (...args: FbqArgs) {
        if (stub.callMethod) stub.callMethod(...args);
        else stub.queue.push(args);
      } as Fbq;
      stub.queue = [];
      stub.push = stub;
      stub.loaded = true;
      stub.version = '2.0';
      window.fbq = stub;
      if (!window._fbq) window._fbq = stub;
      loadFbeventsWhenIdle();
    }

    // Next.js navigates with history.pushState; the pixel would otherwise fire
    // its own PageView on top of ours.
    window.fbq!.disablePushState = true;
    rememberFbclid();
    // Consent state goes in before init, as Meta requires.
    window.fbq!('consent', 'grant');
    window.fbq!('init', PIXEL_ID);
  }

  return window.fbq ?? null;
}

function loadFbeventsWhenIdle() {
  const inject = () => {
    if (document.querySelector(`script[src="${FBEVENTS_SRC}"]`)) return;
    const s = document.createElement('script');
    s.async = true;
    s.src = FBEVENTS_SRC;
    document.head.appendChild(s);
  };
  const whenIdle = () => {
    if ('requestIdleCallback' in window) window.requestIdleCallback(inject, { timeout: 3000 });
    else setTimeout(inject, 1);
  };
  if (document.readyState === 'complete') whenIdle();
  else window.addEventListener('load', whenIdle, { once: true });
}

/**
 * fbevents.js turns ?fbclid= into the _fbc cookie, but it loads late and a
 * client-side navigation can drop the query string first. Write _fbc ourselves
 * in Meta's documented format so ad clicks stay attributable.
 */
function rememberFbclid() {
  try {
    const fbclid = new URLSearchParams(window.location.search).get('fbclid');
    if (!fbclid || readCookie('_fbc')) return;
    const value = `fb.1.${Date.now()}.${fbclid}`;
    const domain = window.location.hostname.replace(/^www\./, '');
    document.cookie = `_fbc=${value}; Max-Age=${90 * 24 * 60 * 60}; Path=/; Domain=.${domain}; SameSite=Lax; Secure`;
  } catch {
    // cookies blocked — nothing to remember
  }
}

function readCookie(name: string): string | null {
  if (typeof document === 'undefined') return null;
  const hit = document.cookie.split('; ').find((c) => c.startsWith(`${name}=`));
  return hit ? decodeURIComponent(hit.slice(name.length + 1)) : null;
}

/**
 * Sends a standard event. `eventId` is only needed when the server sends the
 * same event too (Purchase) — Meta keeps one of the pair.
 */
export function trackMeta(event: MetaEventName, params?: MetaEventParams, eventId?: string): void {
  const fbq = ensurePixel();
  if (!fbq) return;
  if (eventId) fbq('track', event, params ?? {}, { eventID: eventId });
  else if (params) fbq('track', event, params);
  else fbq('track', event);
}

/** "Qəbul et": start the pixel and count the page the visitor is on. */
export function grantMetaConsent(): void {
  writeConsent('granted');
  window.fbq?.('consent', 'grant'); // pixel already running from an earlier grant in this tab
  trackMeta('PageView');
}

/** "İmtina et": stop the pixel and drop the identifiers it left behind. */
export function revokeMetaConsent(): void {
  writeConsent('denied');
  window.fbq?.('consent', 'revoke');
  forgetPendingOrder();
  const domain = window.location.hostname.replace(/^www\./, '');
  for (const name of ['_fbp', '_fbc']) {
    document.cookie = `${name}=; Max-Age=0; Path=/`;
    document.cookie = `${name}=; Max-Age=0; Path=/; Domain=.${domain}`;
  }
}

/** Pixel cookies, forwarded with the order so the server-side Purchase can be matched. */
export function getMetaCookies(): { fbp?: string; fbc?: string } {
  if (!hasConsent()) return {};
  const fbp = readCookie('_fbp');
  const fbc = readCookie('_fbc');
  return { ...(fbp ? { fbp } : {}), ...(fbc ? { fbc } : {}) };
}

/** Shared with the backend's Conversions API call — keep both in sync. */
export function purchaseEventId(orderId: string): string {
  return `order-${orderId}`;
}

// --- Purchase hand-off across the payment gateway -------------------------
// The customer leaves for the bank page and comes back to /success, which on
// its own does not know which order was paid. The order id is parked in
// localStorage (survives the redirect, shared across tabs) right before the
// gateway redirect and read back on /success.

const PENDING_ORDER_KEY = 'br_meta_pending_order';
const SENT_PREFIX = 'br_meta_purchase_sent_';

export function rememberPendingOrder(orderId: string): void {
  try {
    localStorage.setItem(PENDING_ORDER_KEY, JSON.stringify({ orderId, at: Date.now() }));
  } catch {
    // storage blocked — the server-side Purchase still covers this order
  }
}

/** The order handed to the gateway in the last 24h, if any. */
export function readPendingOrder(): string | null {
  try {
    const raw = localStorage.getItem(PENDING_ORDER_KEY);
    if (!raw) return null;
    const { orderId, at } = JSON.parse(raw) as { orderId?: string; at?: number };
    if (!orderId || !at || Date.now() - at > 24 * 60 * 60 * 1000) {
      localStorage.removeItem(PENDING_ORDER_KEY);
      return null;
    }
    return orderId;
  } catch {
    return null;
  }
}

export function wasPurchaseSent(orderId: string): boolean {
  try {
    return localStorage.getItem(SENT_PREFIX + orderId) === '1';
  } catch {
    return false;
  }
}

export function markPurchaseSent(orderId: string): void {
  try {
    localStorage.setItem(SENT_PREFIX + orderId, '1');
    localStorage.removeItem(PENDING_ORDER_KEY);
  } catch {
    // ignore
  }
}

export function forgetPendingOrder(): void {
  try {
    localStorage.removeItem(PENDING_ORDER_KEY);
  } catch {
    // ignore
  }
}
