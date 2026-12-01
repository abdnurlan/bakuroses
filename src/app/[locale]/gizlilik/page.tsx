import type { Metadata } from 'next';
import { DEFAULT_LOCALE, isLocale, type Locale } from '@/lib/i18n';
import { SiteFooter } from '@/features/shop/SiteFooter';
import { CookieSettingsButton } from './CookieSettingsButton';

// Privacy policy (Meta requires one, linked from the footer and the cookie
// banner). The Azerbaijani text is the authoritative version; en/ru translate it.
//
// Company details still to be filled in by Baku Roses: a field left null is
// simply not shown.
const COMPANY = {
  legalName: null as string | null, // e.g. "Baku Roses" MMC
  voen: '1904432382' as string | null,
  address: { az: '50B Ənvər Qasımzadə küç., Bakı AZ1014', en: '50B Anvar Gasimzade St., Baku AZ1014', ru: 'ул. Анвара Гасымзаде, 50B, Баку AZ1014' } as Record<Locale, string> | null,
  email: 'info@bakuroses.az' as string | null,
  phone: '+994 50 705 11 15',
};

const UPDATED = '29.11.2026';

type Section = { title: string; body: (string | string[])[] };
type Content = {
  metaTitle: string;
  title: string;
  updated: string;
  intro: string;
  sections: Section[];
  cookieSettings: string;
  contact: (c: typeof COMPANY) => string;
};

const name = (c: typeof COMPANY) => c.legalName ?? 'Baku Roses';
const join = (parts: (string | null)[]) => parts.filter(Boolean).join(', ');

const CONTENT: Record<Locale, Content> = {
  az: {
    metaTitle: 'Gizlilik siyasəti | Baku Roses',
    title: 'Gizlilik siyasəti',
    updated: `Son yenilənmə: ${UPDATED}`,
    intro:
      '“Baku Roses” (“biz”) bakuroses.az saytı və sosial şəbəkə hesabları vasitəsilə gül və hədiyyə sifarişləri qəbul edir. Bu siyasət hansı məlumatları topladığımızı, onlardan necə istifadə etdiyimizi və hüquqlarınızı izah edir. Fərdi məlumatlar “Fərdi məlumatlar haqqında” Azərbaycan Respublikasının Qanununa uyğun emal olunur.',
    sections: [
      {
        title: '1. Topladığımız məlumatlar',
        body: [[
          'Sifariş zamanı: ad, soyad, telefon nömrəsi, çatdırılma ünvanı və xəritədə nöqtə, çatdırılma tarixi, hədiyyə sifarişində alıcının adı və telefonu, sifarişə əlavə etdiyiniz qeyd.',
          'Ödəniş: kart məlumatları bankın təhlükəsiz ödəniş səhifəsində daxil edilir; biz kart nömrəsini görmürük və saxlamırıq.',
          'Avtomatik: IP ünvanı, brauzer və cihaz məlumatı, baxılan səhifələr, cookie faylları.',
        ]],
      },
      {
        title: '2. Məlumatlardan istifadə məqsədi',
        body: [[
          'Sifarişi qəbul etmək, hazırlamaq və çatdırmaq;',
          'Sifariş barədə sizinlə əlaqə saxlamaq;',
          'Saytın işini və xidmətlərimizi yaxşılaşdırmaq;',
          'Razılığınız olduqda reklamlarımızın nəticəsini ölçmək və sizə uyğun reklam göstərmək.',
        ]],
      },
      {
        title: '3. Cookie faylları və Meta Pixel',
        body: [
          'Saytda zəruri cookie faylları (səbət, dil seçimi, sifariş) və razılığınız olduqda Meta Platforms-un Meta Pixel və Conversions API alətləri istifadə olunur. Bu alətlər Meta-ya saytımızda etdiyiniz hərəkətlər (səhifəyə baxma, səbətə əlavə, sifariş) barədə məlumat göndərir. Telefon nömrəsi və ad göndərilməzdən əvvəl şifrələnir (SHA-256 hash). “İmtina et” seçsəniz, nə brauzerdən, nə də serverimizdən Meta-ya heç bir məlumat göndərilmir.',
          'Cookie razılığını istənilən vaxt brauzer ayarlarından və ya saytdakı bildirişdən dəyişə bilərsiniz. Meta-nın məlumat emalı Meta-nın öz gizlilik siyasətinə tabedir.',
        ],
      },
      {
        title: '4. Məlumatların ötürülməsi',
        body: [
          'Məlumatlarınızı satmırıq. Onlar yalnız xidmətin göstərilməsi üçün lazım olan tərəflərə ötürülür: kuryer xidməti, bank və ödəniş sistemi, hosting təminatçısı, razılığınız olduqda Meta. Qanunla tələb olunduqda dövlət orqanlarına.',
        ],
      },
      {
        title: '5. Saxlama müddəti',
        body: [
          'Sifariş məlumatları mühasibat və vergi tələblərinə uyğun müddət ərzində saxlanılır, sonra silinir və ya anonimləşdirilir.',
        ],
      },
      {
        title: '6. Hüquqlarınız',
        body: [
          'Məlumatlarınızı görmək, düzəltmək, silinməsini tələb etmək və reklam məqsədli emaldan imtina etmək hüququnuz var. Müraciət: info@bakuroses.az, +994 50 705 11 15.',
        ],
      },
      {
        title: '7. Təhlükəsizlik',
        body: ['Sayt HTTPS ilə işləyir, məlumatlara yalnız səlahiyyətli əməkdaşlar çıxa bilər.'],
      },
      {
        title: '8. Dəyişikliklər',
        body: ['Bu siyasət dəyişərsə, yeni versiya bu səhifədə dərc olunur.'],
      },
    ],
    cookieSettings: 'Cookie ayarlarını dəyiş',
    contact: (c) =>
      join([name(c), c.voen && `VÖEN ${c.voen}`, c.address?.az ?? 'Bakı',
        c.email && `E-poçt: ${c.email}`, `telefon: ${c.phone}`]) + '.',
  },
  en: {
    metaTitle: 'Privacy policy | Baku Roses',
    title: 'Privacy policy',
    updated: `Last updated: ${UPDATED}`,
    intro:
      '“Baku Roses” (“we”) takes flower and gift orders through bakuroses.az and its social media accounts. This policy explains what data we collect, how we use it and what your rights are. Personal data is processed under the Law of the Republic of Azerbaijan “On Personal Data”. The Azerbaijani version of this policy prevails.',
    sections: [
      {
        title: '1. Data we collect',
        body: [[
          'When you order: name, surname, phone number, delivery address and map location, delivery date, the recipient’s name and phone for gift orders, and any note you add to the order.',
          'Payment: card details are entered on the bank’s secure payment page; we never see or store your card number.',
          'Automatically: IP address, browser and device information, pages viewed, cookies.',
        ]],
      },
      {
        title: '2. Why we use it',
        body: [[
          'To accept, prepare and deliver your order;',
          'To contact you about your order;',
          'To improve the site and our services;',
          'With your consent, to measure our ads and show you relevant ads.',
        ]],
      },
      {
        title: '3. Cookies and Meta Pixel',
        body: [
          'The site uses essential cookies (cart, language, order) and, with your consent, Meta Platforms’ Meta Pixel and Conversions API. These tools tell Meta what you do on our site (viewing pages, adding to cart, ordering). Your phone number and name are hashed (SHA-256) before they are sent. If you choose “Decline”, nothing is sent to Meta — neither from your browser nor from our server.',
          'You can change your cookie choice at any time in your browser settings or through the notice on the site. Meta’s processing is governed by Meta’s own privacy policy.',
        ],
      },
      {
        title: '4. Sharing',
        body: [
          'We do not sell your data. It is shared only with parties needed to provide the service: the courier, the bank and payment provider, the hosting provider and, with your consent, Meta — and with public authorities when the law requires it.',
        ],
      },
      {
        title: '5. Retention',
        body: [
          'Order data is kept for as long as accounting and tax rules require, then deleted or anonymised.',
        ],
      },
      {
        title: '6. Your rights',
        body: [
          'You may see, correct and ask us to delete your data, and object to its use for advertising. Contact: info@bakuroses.az, +994 50 705 11 15.',
        ],
      },
      {
        title: '7. Security',
        body: ['The site runs over HTTPS and only authorised staff can access your data.'],
      },
      {
        title: '8. Changes',
        body: ['If this policy changes, the new version is published on this page.'],
      },
    ],
    cookieSettings: 'Change cookie settings',
    contact: (c) =>
      join([name(c), c.voen && `TIN ${c.voen}`, c.address?.en ?? 'Baku',
        c.email && `Email: ${c.email}`, `phone: ${c.phone}`]) + '.',
  },
  ru: {
    metaTitle: 'Политика конфиденциальности | Baku Roses',
    title: 'Политика конфиденциальности',
    updated: `Последнее обновление: ${UPDATED}`,
    intro:
      '«Baku Roses» («мы») принимает заказы цветов и подарков через сайт bakuroses.az и аккаунты в социальных сетях. Эта политика объясняет, какие данные мы собираем, как их используем и какие у вас права. Персональные данные обрабатываются в соответствии с Законом Азербайджанской Республики «О персональных данных». Преимущественную силу имеет версия на азербайджанском языке.',
    sections: [
      {
        title: '1. Какие данные мы собираем',
        body: [[
          'При заказе: имя, фамилия, номер телефона, адрес доставки и точка на карте, дата доставки, имя и телефон получателя для подарочного заказа, ваше примечание к заказу.',
          'Оплата: данные карты вводятся на защищённой странице банка; мы не видим и не храним номер карты.',
          'Автоматически: IP-адрес, данные браузера и устройства, просмотренные страницы, файлы cookie.',
        ]],
      },
      {
        title: '2. Цели использования',
        body: [[
          'Принять, подготовить и доставить заказ;',
          'Связаться с вами по поводу заказа;',
          'Улучшать работу сайта и наши услуги;',
          'С вашего согласия — оценивать эффективность рекламы и показывать вам подходящую рекламу.',
        ]],
      },
      {
        title: '3. Файлы cookie и Meta Pixel',
        body: [
          'Сайт использует необходимые файлы cookie (корзина, язык, заказ) и, с вашего согласия, инструменты Meta Pixel и Conversions API компании Meta Platforms. Они передают Meta сведения о ваших действиях на сайте (просмотр страниц, добавление в корзину, заказ). Номер телефона и имя перед отправкой шифруются (хеш SHA-256). Если вы выберете «Отказаться», в Meta ничего не отправляется — ни из браузера, ни с нашего сервера.',
          'Вы можете изменить согласие на cookie в любое время в настройках браузера или через уведомление на сайте. Обработка данных Meta регулируется собственной политикой конфиденциальности Meta.',
        ],
      },
      {
        title: '4. Передача данных',
        body: [
          'Мы не продаём ваши данные. Они передаются только тем, кто нужен для оказания услуги: курьерской службе, банку и платёжной системе, хостинг-провайдеру и, с вашего согласия, Meta, а также государственным органам, когда этого требует закон.',
        ],
      },
      {
        title: '5. Срок хранения',
        body: [
          'Данные заказов хранятся в течение срока, требуемого правилами бухгалтерского и налогового учёта, затем удаляются или обезличиваются.',
        ],
      },
      {
        title: '6. Ваши права',
        body: [
          'Вы можете просматривать и исправлять свои данные, требовать их удаления и отказаться от их обработки в рекламных целях. Для обращения: info@bakuroses.az, +994 50 705 11 15.',
        ],
      },
      {
        title: '7. Безопасность',
        body: ['Сайт работает по HTTPS, доступ к данным есть только у уполномоченных сотрудников.'],
      },
      {
        title: '8. Изменения',
        body: ['При изменении политики новая версия публикуется на этой странице.'],
      },
    ],
    cookieSettings: 'Изменить настройки cookie',
    contact: (c) =>
      join([name(c), c.voen && `ИНН (VÖEN) ${c.voen}`, c.address?.ru ?? 'Баку',
        c.email && `E-mail: ${c.email}`, `телефон: ${c.phone}`]) + '.',
  },
};

const CONTACT_TITLE: Record<Locale, string> = { az: '9. Əlaqə', en: '9. Contact', ru: '9. Контакты' };

async function localeOf(params: Promise<{ locale: string }>): Promise<Locale> {
  const { locale } = await params;
  return isLocale(locale) ? locale : DEFAULT_LOCALE;
}

export async function generateMetadata({ params }: { params: Promise<{ locale: string }> }): Promise<Metadata> {
  const c = CONTENT[await localeOf(params)];
  return { title: c.metaTitle };
}

export default async function PrivacyPage({ params }: { params: Promise<{ locale: string }> }) {
  const locale = await localeOf(params);
  const c = CONTENT[locale];

  return (
    <main>
      <article className="legal-page">
        <h1>{c.title}</h1>
        <p className="legal-page-updated">{c.updated}</p>
        <p>{c.intro}</p>

        {c.sections.map((s) => (
          <section key={s.title}>
            <h2>{s.title}</h2>
            {s.body.map((b, i) =>
              Array.isArray(b) ? (
                <ul key={i}>
                  {b.map((li) => (
                    <li key={li}>{li}</li>
                  ))}
                </ul>
              ) : (
                <p key={i}>{b}</p>
              ),
            )}
            {s.title.startsWith('3.') && (
              <p>
                <CookieSettingsButton label={c.cookieSettings} />
              </p>
            )}
          </section>
        ))}

        <section>
          <h2>{CONTACT_TITLE[locale]}</h2>
          <p>{c.contact(COMPANY)}</p>
        </section>
      </article>
      <SiteFooter />
    </main>
  );
}
