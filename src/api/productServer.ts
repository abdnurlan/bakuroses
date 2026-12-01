import type { Product } from '@/entities/product/types';

const BACKEND_URL = process.env.BACKEND_URL ?? 'http://localhost:3002';

/**
 * Server-side lookup for the product page. The backend only looks products up by id,
 * so this reads the active catalogue (cached for a minute, shared across requests)
 * and matches the slug — or the id, for old links. Inactive products are not listed,
 * so their pages 404.
 */
export async function fetchProductBySlug(slug: string): Promise<Product | null> {
  const res = await fetch(`${BACKEND_URL}/api/products`, { next: { revalidate: 60 } });
  if (!res.ok) throw new Error(`Products request failed: ${res.status}`);
  const products = (await res.json()) as Product[];
  const key = decodeURIComponent(slug);
  return products.find((p) => p.slug === key) ?? products.find((p) => p.id === key) ?? null;
}
