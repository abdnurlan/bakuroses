'use client';

import { reopenConsentBanner } from '@/lib/consent';

export function CookieSettingsButton({ label }: { label: string }) {
  return (
    <button type="button" className="legal-page-settings" onClick={reopenConsentBanner}>
      {label}
    </button>
  );
}
