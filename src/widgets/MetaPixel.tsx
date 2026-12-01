'use client';

import { useEffect, useRef } from 'react';
import { usePathname, useSearchParams } from 'next/navigation';
import { isMetaTrackingEnabled, trackMeta } from '@/lib/metaPixel';

const CONTACT_HREF = /^(tel:|https?:\/\/(wa\.me|api\.whatsapp\.com|(www\.)?whatsapp\.com)\/)/i;

// Meta (Facebook) Pixel. Public site only — rendered from the [locale] layout so
// admin sessions are not tracked, and silent on any host but bakuroses.az (see
// lib/metaPixel). Sends:
//   - PageView on the first load, on every client-side route change and when the
//     shop category (?category=) changes. Search/price/sort edits rewrite the
//     URL too, but they are filter tweaks, not new pages, so they do not count.
//   - Contact when a phone or WhatsApp link is clicked anywhere on the site
// Shop events (ViewContent, AddToCart, InitiateCheckout, Purchase) are sent
// where they happen.
export function MetaPixel() {
  const pathname = usePathname();
  const category = useSearchParams().get('category') ?? '';
  const pageKey = `${pathname}?${category}`;
  const lastTracked = useRef<string | null>(null);

  // Keyed on the page, so the first load sends one PageView (not two) and
  // re-renders send none. The pixel reads location.href at call time, so each
  // event carries the URL of the page the customer is on.
  useEffect(() => {
    if (lastTracked.current === pageKey) return;
    lastTracked.current = pageKey;
    trackMeta('PageView');
  }, [pageKey]);

  useEffect(() => {
    if (!isMetaTrackingEnabled()) return;
    const onClick = (e: MouseEvent) => {
      const link = (e.target as Element | null)?.closest?.('a[href]');
      const href = link?.getAttribute('href');
      if (href && CONTACT_HREF.test(href)) trackMeta('Contact');
    };
    document.addEventListener('click', onClick, { capture: true });
    return () => document.removeEventListener('click', onClick, { capture: true });
  }, []);

  return null;
}
