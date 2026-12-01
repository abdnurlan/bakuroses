import type { Metadata } from 'next';
import { notFound } from 'next/navigation';
import { cache } from 'react';

import { fetchProductBySlug } from '@/api/productServer';
import { ProductDetail } from '@/features/shop/ProductDetail';
import { SiteFooter } from '@/features/shop/SiteFooter';
import { isLocale, DEFAULT_LOCALE, translations } from '@/lib/i18n';

type Params = Promise<{ locale: string; slug: string }>;

// generateMetadata and the page read the same product in one request.
const getProduct = cache(fetchProductBySlug);

export async function generateMetadata({ params }: { params: Params }): Promise<Metadata> {
  const { locale: rawLocale, slug } = await params;
  const locale = isLocale(rawLocale) ? rawLocale : DEFAULT_LOCALE;
  const product = await getProduct(slug);
  if (!product) return { title: translations[locale].meta_shop_title };

  const title = `${product.name} | Baku Roses`;
  const description =
    product.subtitle ?? `${product.name} — ${product.price.toFixed(0)} ₼. ${translations[locale].shop_copy}`;
  const path = `/shop/${product.slug}`;

  return {
    title,
    description,
    alternates: {
      canonical: `/${locale}${path}`,
      languages: { az: `/az${path}`, en: `/en${path}`, ru: `/ru${path}`, 'x-default': `/az${path}` },
    },
    // Instagram / WhatsApp / Facebook link previews show this photo, name and price.
    openGraph: {
      type: 'website',
      siteName: 'Baku Roses',
      title,
      description,
      url: `/${locale}${path}`,
      images: [{ url: product.imageUrl, alt: product.name }],
    },
    twitter: { card: 'summary_large_image', title, description, images: [product.imageUrl] },
  };
}

export default async function ProductPage({ params }: { params: Params }) {
  const { slug } = await params;
  const product = await getProduct(slug);
  if (!product) notFound();

  return (
    <main className="pd-page">
      <ProductDetail product={product} />
      <SiteFooter />
    </main>
  );
}
