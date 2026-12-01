'use client';

import { useEffect } from 'react';
import { fetchOrder, fetchOrderStatus } from '@/api/orders';
import { hasConsent } from '@/lib/consent';
import {
  forgetPendingOrder,
  isMetaTrackingEnabled,
  markPurchaseSent,
  purchaseEventId,
  readPendingOrder,
  trackMeta,
  wasPurchaseSent,
} from '@/lib/metaPixel';

const PAID_STATUSES = new Set(['CONFIRMED', 'PREPARING', 'ON_THE_WAY', 'DELIVERED']);
const POLL_MS = 3000;
const MAX_POLLS = 40; // ~2 minutes: the gateway confirms by callback / poller, not by this redirect

/**
 * Browser half of the Purchase event. /success is reached by every gateway
 * redirect — paid or not — so the order is polled until the backend has
 * settled it, and an unpaid order is never reported as a sale. The backend
 * sends the same event through the Conversions API with the same event_id,
 * and Meta keeps one of the two.
 */
export function MetaPurchaseTracker() {
  useEffect(() => {
    if (!isMetaTrackingEnabled() || !hasConsent()) return;
    const orderId = readPendingOrder();
    if (!orderId) return;
    if (wasPurchaseSent(orderId)) {
      forgetPendingOrder();
      return;
    }

    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;
    let polls = 0;

    const check = async () => {
      polls += 1;
      try {
        const { status } = await fetchOrderStatus(orderId);
        if (cancelled) return;

        if (status === 'CANCELLED') {
          forgetPendingOrder();
          return;
        }

        if (PAID_STATUSES.has(status)) {
          const order = await fetchOrder(orderId);
          if (cancelled || wasPurchaseSent(orderId)) return;
          trackMeta(
            'Purchase',
            {
              content_ids: order.items.map((i) => i.product.id),
              contents: order.items.map((i) => ({ id: i.product.id, quantity: i.quantity })),
              content_type: 'product',
              num_items: order.items.reduce((n, i) => n + i.quantity, 0),
              value: order.total, // amount charged: delivery included, discount applied
              currency: 'AZN',
              order_id: order.code,
            },
            purchaseEventId(order.id),
          );
          markPurchaseSent(orderId);
          return;
        }
      } catch {
        // network blip — try again on the next tick
      }

      if (!cancelled && polls < MAX_POLLS) timer = setTimeout(check, POLL_MS);
    };

    void check();

    return () => {
      cancelled = true;
      if (timer) clearTimeout(timer);
    };
  }, []);

  return null;
}
