import { translate as t } from './language';

export function portalRequest(path: 'questionnaire' | 'referrals') {
  const token = new URLSearchParams(location.hash.slice(1)).get('token');
  const header = path === 'questionnaire' ? 'X-Questionnaire-Token' : 'X-Referral-Token';
  return async (suffix = '', data?: object) => {
    const headers = new Headers();
    if (token && suffix !== '/access') headers.set(header, token);
    if (data) {
      const csrf = await fetch('/api/auth/csrf', { cache: 'no-store' });
      if (!csrf.ok) throw new Error(t('Refresh the page.', 'Osvježi stranicu.'));
      const key = await csrf.json();
      headers.set(key.headerName, key.token);
      headers.set('Content-Type', 'application/json');
    }
    const response = await fetch('/api/' + path + suffix, {
      cache: 'no-store', headers, method: data ? 'POST' : 'GET',
      body: data ? JSON.stringify(data) : undefined,
    });
    if (!response.ok) {
      if ([400, 409].includes(response.status) && data) {
        throw new Error(t('Check your answers and the current status.', 'Provjeri odgovore i trenutni status.'));
      }
      throw new Error(t('Unable to open this request. Check the link or try again.', 'Zahtjev nije dostupan. Provjeri link ili pokušaj ponovo.'));
    }
    return response;
  };
}

export function node<K extends keyof HTMLElementTagNameMap>(tag: K, text = '') {
  const item = document.createElement(tag);
  item.textContent = text;
  return item;
}

export function submitForm(form: HTMLFormElement, label: string, action: (data: FormData) => Promise<void>) {
  const button = node('button', label);
  const feedback = node('p');
  feedback.setAttribute('role', 'alert');
  form.append(button, feedback);
  form.onsubmit = async event => {
    event.preventDefault();
    if (button.disabled) return;
    button.disabled = true;
    feedback.textContent = '';
    try {
      await action(new FormData(form));
    } catch (error) {
      feedback.textContent = (error as Error).message;
    } finally {
      button.disabled = false;
    }
  };
}
