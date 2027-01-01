import { button, element } from './admin-controls';
import { translate as t } from './language';

export function contactActions(phone?: string) {
  const group = element('div', '', 'contact-actions');
  const original = phone?.trim();
  if (!original) return group;
  group.append(element('span', original));
  const copy = button(t('Copy number', 'Kopiraj broj'), async () => {
    try {
      await navigator.clipboard.writeText(original);
      copy.textContent = t('Copied', 'Kopirano');
    } catch {
      copy.textContent = t('Select and copy the number above', 'Označi i kopiraj broj iznad');
    }
  });
  group.append(copy);

  // A local number is safe for the dialer, but messaging links need an explicit country code.
  const number = original.replace(/[\s().-]/g, '').replace(/^00/, '+');
  if (!/^\+?\d{6,15}$/.test(number)) return group;
  function shortcut(label: string, url: string) {
    const link = element('a', label);
    link.href = url;
    link.rel = 'noreferrer';
    if (url.startsWith('https:')) link.target = '_blank';
    group.append(link);
  }
  shortcut(t('Call', 'Pozovi'), 'tel:' + number);
  if (/^\+[1-9]\d{6,14}$/.test(number)) {
    shortcut('WhatsApp', 'https://wa.me/' + number.slice(1));
    shortcut('Viber', 'viber://chat?number=' + encodeURIComponent(number));
  } else {
    group.append(element('small', t('Include the country code for messaging.', 'Za poruke unesi međunarodni pozivni broj.')));
  }
  return group;
}
