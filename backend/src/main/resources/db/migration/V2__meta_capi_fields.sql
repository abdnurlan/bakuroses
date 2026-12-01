-- Meta Conversions API: browser identifiers captured at checkout (Purchase is
-- sent later from the payment callback/poller), plus a marker so each order is
-- reported to Meta at most once. IF NOT EXISTS: safe on a database where the
-- equivalent Prisma migration already ran.
ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "metaFbp" TEXT;
ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "metaFbc" TEXT;
ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "clientIp" TEXT;
ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "clientUserAgent" TEXT;
ALTER TABLE "Order" ADD COLUMN IF NOT EXISTS "metaPurchaseSentAt" TIMESTAMP(3);
