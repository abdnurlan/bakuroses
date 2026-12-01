'use client';

import { useEffect, useState, useSyncExternalStore } from 'react';
import Link from 'next/link';
import { useLang } from '@/providers/LanguageProvider';
import { useLocalePath } from '@/hooks/useLocalePath';
import { onConsentReopen, readConsent, subscribeConsent } from '@/lib/consent';
import { grantMetaConsent, revokeMetaConsent } from '@/lib/metaPixel';

// Server render and first client render: "answered", so the banner never
// flashes in the static HTML and then disappears for returning visitors.
const serverSnapshot = () => 'answered' as const;

/**
 * Cookie notice. Shown at the bottom until the visitor answers; the footer's
 * "Cookie settings" link brings it back so the answer can be changed. Meta
 * runs only after "Qəbul et" (see lib/consent, lib/metaPixel).
 */
export function CookieBanner() {
  const { t } = useLang();
  const lp = useLocalePath();
  const answered = useSyncExternalStore(
    subscribeConsent,
    () => (readConsent() === null ? 'open' : 'answered'),
    serverSnapshot,
  );
  const [reopened, setReopened] = useState(false);

  useEffect(() => onConsentReopen(() => setReopened(true)), []);

  if (answered === 'answered' && !reopened) return null;

  const accept = () => {
    grantMetaConsent();
    setReopened(false);
  };
  const decline = () => {
    revokeMetaConsent();
    setReopened(false);
  };

  return (
    <div className="cookie-banner" role="region" aria-label="Cookie">
      <p className="cookie-banner-text">
        {t('cookie_text')} {t('cookie_more')}{' '}
        <Link href={lp('/gizlilik')} className="cookie-banner-link">
          {t('footer_privacy')}
        </Link>
        .
      </p>
      <div className="cookie-banner-actions">
        <button type="button" className="cookie-banner-btn cookie-banner-btn--ghost" onClick={decline}>
          {t('cookie_decline')}
        </button>
        <button type="button" className="cookie-banner-btn" onClick={accept}>
          {t('cookie_accept')}
        </button>
      </div>
    </div>
  );
}
