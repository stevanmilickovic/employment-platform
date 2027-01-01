import { translate as t } from './language';

export interface Row {
  id: string;
  [field: string]: any;
}

export interface RowPage {
  content: Row[];
  hasNext?: boolean;
  totalPages?: number;
  outstanding?: { currency: string; total: string }[];
}

export async function api<T = Row>(path: string, method = 'GET', data?: object): Promise<T> {
  const headers = new Headers();
  if (method !== 'GET') {
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf');
    headers.set(csrf.headerName, csrf.token);
    if (data) headers.set('Content-Type', 'application/json');
  }

  const response = await fetch('/api' + path, {
    method, headers, cache: 'no-store', body: data ? JSON.stringify(data) : undefined,
  });

  if (response.status === 401) {
    location.replace('/login');
    throw new Error(t('Sign in again to continue.', 'Prijavite se ponovo da nastavite.'));
  }
  if (!response.ok) {
    const message = {
      400: t('Check the entered values and try again.', 'Provjerite unesene vrijednosti i pokušajte ponovo.'),
      403: t('Access denied. Refresh the page and try again.', 'Pristup je odbijen. Osvježite stranicu i pokušajte ponovo.'),
      404: t('This record is unavailable.', 'Ovaj zapis nije dostupan.'),
      409: t('This change conflicts with an existing record or its current status.', 'Promjena nije moguća zbog postojećeg zapisa ili trenutnog statusa.'),
    }[response.status] ?? t('The request failed. Try again.', 'Zahtjev nije uspio. Pokušajte ponovo.');
    throw new Error(message);
  }

  return response.status === 204 ? undefined as T : response.json();
}

export function query(path: string, values: Record<string, string | number | undefined>) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== undefined && value !== '') params.set(key, String(value));
  }
  return path + (path.includes('?') ? '&' : '?') + params;
}

export async function rows(path: string): Promise<RowPage> {
  const result = await api<Row[] | RowPage>(path);
  return Array.isArray(result) ? { content: result } : result;
}
