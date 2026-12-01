'use client';

import { useEffect, useState } from 'react';
import Image from 'next/image';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { CaretLeft, Check, LinkSimple, ShoppingBag } from '@phosphor-icons/react';
import toast from 'react-hot-toast';

import type { Product } from '@/entities/product/types';
import { useAppStore } from '@/shared/store';
import { useLang } from '@/providers/LanguageProvider';
import { useLocalePath } from '@/hooks/useLocalePath';
import { getCategoryName } from '@/lib/i18n';
import { trackMeta } from '@/lib/metaPixel';

export function ProductDetail({ product }: { product: Product }) {
  const { locale, t } = useLang();
  const lp = useLocalePath();
  const router = useRouter();
  const addToCart = useAppStore((s) => s.addToCart);
  const [added, setAdded] = useState(false);

  const images = [product.imageUrl, ...(product.galleryImages ?? []).filter((img) => img !== product.imageUrl)];
  const [active, setActive] = useState(0);

  const metaProduct = {
    content_ids: [product.id],
    content_type: 'product' as const,
    value: product.price,
    currency: 'AZN' as const,
  };

  useEffect(() => {
    trackMeta('ViewContent', metaProduct);
    // once per product
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [product.id]);

  const add = () => {
    addToCart(product);
    trackMeta('AddToCart', { ...metaProduct, contents: [{ id: product.id, quantity: 1 }] });
  };

  const handleAdd = () => {
    add();
    setAdded(true);
    setTimeout(() => setAdded(false), 1800);
  };

  const handleOrderNow = () => {
    // don't stack a second one if the visitor already put it in the cart here
    if (!useAppStore.getState().cartItems.some((i) => i.product.id === product.id)) add();
    router.push(lp('/order'));
  };

  const handleShare = async () => {
    const url = window.location.href.split('?')[0];
    if (navigator.share) {
      try {
        await navigator.share({ title: product.name, url });
        return;
      } catch (e) {
        if ((e as Error).name === 'AbortError') return;
      }
    }
    try {
      await navigator.clipboard.writeText(url);
      toast.success(t('product_link_copied'));
    } catch {
      window.prompt(t('product_share'), url);
    }
  };

  const categoryName = getCategoryName(locale, product.categorySlug, product.category);

  return (
    <div className="pd-layout">
      <Link href={lp('/shop')} className="shop-home-link pd-back">
        <CaretLeft size={15} weight="bold" />
        <span>{t('product_back_shop')}</span>
      </Link>

      <div className="pd-grid">
        <div className="pd-gallery">
          <div className="pd-main-img">
            <Image
              key={images[active]}
              src={images[active]}
              alt={product.name}
              fill
              priority
              sizes="(max-width: 860px) 100vw, 50vw"
              className="pd-img"
            />
          </div>
          {images.length > 1 && (
            <div className="pd-thumbs">
              {images.map((img, i) => (
                <button
                  key={img}
                  type="button"
                  className={`pd-thumb ${i === active ? 'is-active' : ''}`}
                  onClick={() => setActive(i)}
                  aria-label={`${product.name} ${i + 1}`}
                  aria-pressed={i === active}
                >
                  <Image src={img} alt="" fill sizes="80px" className="pd-img" />
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="pd-info">
          {categoryName && <p className="section-kicker">{categoryName}</p>}
          <h1 className="pd-title">{product.name}</h1>
          {product.subtitle && <p className="pd-sub">{product.subtitle}</p>}
          <p className="pd-price">{product.price.toFixed(0)}&nbsp;₼</p>
          {product.stemNote && <p className="pd-note">{product.stemNote}</p>}

          <div className="pd-actions">
            <button type="button" className="pd-btn pd-btn-primary" onClick={handleOrderNow}>
              {t('product_order_now')}
            </button>
            <button
              type="button"
              className={`pd-btn pd-btn-secondary ${added ? 'is-added' : ''}`}
              onClick={handleAdd}
            >
              {added ? <Check size={16} weight="bold" /> : <ShoppingBag size={16} weight="bold" />}
              <span>{added ? t('product_added') : t('product_add')}</span>
            </button>
          </div>

          <button type="button" className="pd-share" onClick={handleShare}>
            <LinkSimple size={16} weight="bold" />
            <span>{t('product_share')}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
