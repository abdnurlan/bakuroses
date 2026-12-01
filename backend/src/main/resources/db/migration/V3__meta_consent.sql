-- Cookie consent from the banner, captured with the order. The Conversions API
-- Purchase is sent only for orders placed with consent granted; existing orders
-- default to false (no consent was ever asked for them).
ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "metaConsent" BOOLEAN NOT NULL DEFAULT false;
