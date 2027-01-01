import { language, translate as t } from './language';

export type Availability = { available?: boolean | null; availabilityConfirmedAt?: string | null };

export function availabilityLabel({ available, availabilityConfirmedAt }: Availability) {
  if (available == null || !availabilityConfirmedAt) return t('Availability unknown', 'Dostupnost nije poznata');
  const status = available ? t('Available for work', 'Dostupan za rad') : t('Unavailable for work', 'Nije dostupan za rad');
  const date = new Date(availabilityConfirmedAt).toLocaleString(language() === 'me' ? 'sr-Latn-ME' : 'en-GB');
  return status + ' · ' + t('Confirmed', 'Potvrđeno') + ' ' + date;
}
