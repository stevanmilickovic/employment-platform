import { language, translate } from './language';

export interface Listing {
  id: string;
  employerName?: string | null;
  position: { name: string };
  publishedAt?: string | null;
  acceptingApplications: boolean;
  details: {
    title: string;
    description: string;
    city: string;
    country: string;
    minimumPay?: number | null;
    maximumPay?: number | null;
    currency?: string | null;
    payPeriod?: string | null;
    workingHours?: string | null;
    daysOff?: string | null;
    meals?: string | null;
    accommodation?: string | null;
    startDate?: string | null;
    endDate?: string | null;
    applicationDeadline?: string | null;
  };
}

function icon(path: string) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('stroke', 'currentColor');
  svg.setAttribute('stroke-width', '1.7');
  svg.setAttribute('stroke-linecap', 'round');
  svg.setAttribute('stroke-linejoin', 'round');
  svg.setAttribute('aria-hidden', 'true');
  const shape = document.createElementNS(svg.namespaceURI, 'path');
  shape.setAttribute('d', path);
  svg.append(shape);
  return svg;
}

const icons = {
  location: 'M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0z M15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0z',
  calendar: 'M4 6h16v15H4z M8 3v6 M16 3v6 M4 11h16',
  pay: 'M3 6h18v12H3z M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M6 12h1 M17 12h1',
  clock: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z M12 6v6l4 3',
  home: 'M3 11 12 3l9 8 M5 10v11h14V10 M9 21v-7h6v7',
  days: 'M4 6h16v15H4z M8 3v6 M16 3v6 M8 15l3 3 5-6',
};

function formatDate(value?: string | null) {
  if (!value) return '';
  const date = new Date(value.length === 10 ? value + 'T12:00:00' : value);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(language() === 'me' ? 'cnr-Latn-ME' : 'en-GB', {
    day: 'numeric', month: 'short', year: 'numeric',
  }).format(date);
}

function formatPay(job: Listing) {
  const { minimumPay, maximumPay, currency, payPeriod } = job.details;
  if (minimumPay == null && maximumPay == null) return '';
  const locale = language() === 'me' ? 'cnr-Latn-ME' : 'en-GB';
  const number = new Intl.NumberFormat(locale, { maximumFractionDigits: 2 });
  const amount = minimumPay != null && maximumPay != null && minimumPay !== maximumPay
    ? `${number.format(minimumPay)}–${number.format(maximumPay)}`
    : number.format((maximumPay ?? minimumPay)!);
  const period: Record<string, string> = {
    MONTHLY: translate('/ month', '/ mj'), WEEKLY: translate('/ week', '/ ned'),
    DAILY: translate('/ day', '/ dan'), HOURLY: translate('/ hour', '/ sat'),
  };
  return `${amount} ${currency ?? ''}${period[payPeriod ?? ''] ? ' ' + period[payPeriod ?? ''] : ''}`.trim();
}

export function createJobCard(job: Listing, action: { onApply: () => void } | { href: string }) {
  const card = document.createElement('article');
  card.className = 'listing-card';
  const cover = document.createElement('div');
  cover.className = 'listing-cover';
  const image = document.createElement('img');
  image.src = '/brand/coastal-job-cover.svg';
  image.alt = '';
  image.loading = 'lazy';
  image.decoding = 'async';
  const caption = document.createElement('span');
  caption.className = 'listing-cover-caption';
  caption.textContent = job.employerName
    ? `${job.employerName} · ${translate('illustration', 'ilustracija')}`
    : `Poslovi STAR · ${translate('illustration', 'ilustracija')}`;
  cover.append(image, caption);

  const body = document.createElement('div');
  body.className = 'listing-body';
  const top = document.createElement('div');
  top.className = 'listing-top';
  const location = document.createElement('span');
  location.className = 'listing-location';
  const place = document.createElement('span');
  place.textContent = [job.details.city, job.details.country].filter(Boolean).join(', ');
  location.append(icon(icons.location), place);
  const status = document.createElement('span');
  status.className = 'listing-status';
  status.textContent = job.acceptingApplications ? translate('Open', 'Otvoren') : translate('Closed', 'Zatvoren');
  top.append(location, status);
  const title = document.createElement('h3');
  title.textContent = job.details.title;
  const description = document.createElement('p');
  description.className = 'listing-description';
  description.textContent = job.details.description;
  body.append(top, title, description);

  const facts = document.createElement('dl');
  facts.className = 'listing-facts';
  const entries: [string, string, string][] = [
    [translate('Pay', 'Plata'), formatPay(job), icons.pay],
    [translate('Start date', 'Početak rada'), formatDate(job.details.startDate), icons.calendar],
    [translate('Published', 'Objavljen'), formatDate(job.publishedAt), icons.calendar],
    [translate('Days off', 'Slobodni dani'), job.details.daysOff ?? '', icons.days],
    [translate('Accommodation', 'Smještaj'), job.details.accommodation ?? '', icons.home],
    [translate('Working hours', 'Radno vrijeme'), job.details.workingHours ?? '', icons.clock],
  ];
  for (const [label, value, path] of entries) {
    if (!value.trim()) continue;
    const fact = document.createElement('div');
    const term = document.createElement('dt');
    term.append(icon(path), document.createTextNode(label));
    const detail = document.createElement('dd');
    detail.textContent = value;
    fact.append(term, detail);
    facts.append(fact);
  }
  if (facts.childElementCount) body.append(facts);
  const footer = document.createElement('div');
  footer.className = 'listing-footer';
  const control = 'href' in action ? document.createElement('a') : document.createElement('button');
  control.className = 'listing-apply';
  control.textContent = translate('View & apply ↗', 'Detalji i prijava ↗');
  if (control instanceof HTMLAnchorElement) {
    if (job.acceptingApplications && 'href' in action) control.href = action.href;
    else control.setAttribute('aria-disabled', 'true');
  } else {
    control.type = 'button';
    control.disabled = !job.acceptingApplications;
    if ('onApply' in action) control.addEventListener('click', action.onApply);
  }
  footer.append(control);
  body.append(footer);
  card.append(cover, body);
  return card;
}
