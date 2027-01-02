import { query, rows, type Row } from './admin-api';
import { translate as t } from './language';

export function element<K extends keyof HTMLElementTagNameMap>(tag: K, text = '', className = '') {
  const node = document.createElement(tag);
  node.textContent = text;
  node.className = className;
  return node;
}

export function button(text: string, action?: () => void, className = '') {
  const control = element('button', text, className);
  control.type = 'button';
  if (action) control.addEventListener('click', action);
  return control;
}

export type Options = Record<string, string>;
export interface Lookup {
  path: string;
  search?: string;
  label: (row: Row) => string;
  create?: {
    label: (category?: string) => string;
    run: (category?: string) => Promise<Row | undefined>;
  };
  choices?: Options;
  multiple?: boolean;
  source?: () => string | undefined;
  onPick?: (row?: Row) => void;
  resolve?: (ids: string[]) => Promise<Row[]>;
}

export interface Field {
  key: string;
  label: string;
  type?: 'text' | 'email' | 'password' | 'url' | 'date' | 'datetime-local' | 'number' | 'checkbox' | 'textarea';
  required?: boolean;
  options?: Options;
  lookup?: Lookup;
  value?: string | number | boolean | string[] | null;
  display?: string;
  min?: number;
  step?: string;
  maxLength?: number;
  readOnly?: boolean;
}

export type Values = Record<string, string | boolean | number | string[] | null>;

function select(options: Options, selected: string) {
  const control = element('select');
  for (const [value, label] of Object.entries(options)) {
    const option = element('option', label);
    option.value = value;
    control.append(option);
  }
  control.value = selected;
  return control;
}

let lookupId = 0;

function lookupField(field: Field, lookup: Lookup) {
  const wrapper = element('div', '', 'admin-field admin-lookup');
  const label = element('label', field.label);
  const panel = element('div', '', 'admin-lookup-panel');
  const list = element('div', '', 'admin-options');
  const input = element('input');
  const id = 'admin-lookup-' + ++lookupId;
  input.id = id;
  input.type = 'text';
  input.autocomplete = 'off';
  input.placeholder = t('Search and choose', 'Pretraži i izaberi');
  input.setAttribute('role', 'combobox');
  input.setAttribute('aria-autocomplete', 'list');
  input.setAttribute('aria-expanded', 'false');
  input.setAttribute('aria-controls', id + '-results');
  label.htmlFor = id;
  list.id = id + '-results';
  list.setAttribute('role', 'listbox');
  list.setAttribute('aria-label', field.label);
  if (lookup.multiple) list.setAttribute('aria-multiselectable', 'true');
  panel.hidden = true;

  const selected = new Map<string, string>();
  if (Array.isArray(field.value)) {
    for (const id of field.value) selected.set(id, id);
  } else if (field.value) {
    selected.set(String(field.value), field.display || String(field.value));
  }

  const category = lookup.choices ? select(lookup.choices, Object.keys(lookup.choices)[0]) : undefined;
  if (category) category.setAttribute('aria-label', t('Type', 'Vrsta'));
  const pageControls = element('div', '', 'admin-option-actions');
  const feedback = element('div', '', 'admin-lookup-feedback');
  feedback.setAttribute('role', 'status');
  let source = lookup.source ? lookup.source() : lookup.path;
  let page = 0;
  let request = 0;
  let pending: ReturnType<typeof setTimeout>;
  let searching = false;
  let activeIndex = -1;
  let choices: Row[] = [];

  function showSelection() {
    const display = [...selected.values()].join(', ');
    if (lookup.multiple) input.placeholder = display || t('Search and choose', 'Pretraži i izaberi');
    else if (!searching) input.value = display;
  }

  function syncSource() {
    const next = lookup.source ? lookup.source() : lookup.path;
    if (next !== source) {
      source = next;
      selected.clear();
      showSelection();
    }
  }

  function highlight(index: number) {
    activeIndex = index;
    const options = [...list.querySelectorAll<HTMLElement>('[role="option"]')];
    for (const [position, option] of options.entries()) option.toggleAttribute('data-current', position === index);
    const current = options[index];
    if (current) {
      input.setAttribute('aria-activedescendant', current.id);
      current.scrollIntoView({ block: 'nearest' });
    } else input.removeAttribute('aria-activedescendant');
  }

  function close(allowClear = false) {
    if (allowClear && searching && !input.value.trim() && !field.required && !lookup.multiple) {
      selected.clear();
      lookup.onPick?.();
    }
    clearTimeout(pending);
    request++;
    highlight(-1);
    panel.hidden = true;
    wrapper.removeAttribute('data-open');
    input.setAttribute('aria-expanded', 'false');
    if (lookup.multiple) input.value = '';
    searching = false;
    showSelection();
  }

  function choose(row: Row) {
    if (lookup.multiple && selected.has(row.id)) selected.delete(row.id);
    else {
      if (!lookup.multiple) selected.clear();
      selected.set(row.id, lookup.label(row));
    }
    lookup.onPick?.(row);
    if (lookup.multiple) {
      showSelection();
      for (const [index, option] of [...list.children].entries()) {
        option.setAttribute('aria-selected', String(selected.has(choices[index].id)));
      }
    } else {
      close();
      input.focus();
      input.select();
    }
  }

  async function load() {
    const current = ++request;
    syncSource();
    highlight(-1);
    choices = [];
    list.replaceChildren();
    pageControls.replaceChildren();
    if (!source) {
      feedback.textContent = t('Choose the related record first.', 'Prvo izaberite povezani zapis.');
      return;
    }
    feedback.textContent = t('Loading…', 'Učitavanje…');
    try {
      const path = category ? source + '/' + category.value : source;
      const term = searching ? input.value.trim() : '';
      const data = await rows(query(path, { [lookup.search ?? 'q']: term, page, size: 20, sort: 'NAME_ASC' }));
      if (current !== request || !wrapper.isConnected) return;
      choices = lookup.search === '' && term
        ? data.content.filter(row => lookup.label(row).toLocaleLowerCase().includes(term.toLocaleLowerCase()))
        : data.content;
      list.replaceChildren(...choices.map((row, index) => {
        if (selected.has(row.id)) selected.set(row.id, lookup.label(row));
        const option = element('div', lookup.label(row), 'admin-option');
        option.id = id + '-option-' + index;
        option.setAttribute('role', 'option');
        option.setAttribute('aria-selected', String(selected.has(row.id)));
        option.addEventListener('pointerdown', event => event.preventDefault());
        option.addEventListener('click', () => choose(row));
        return option;
      }));
      showSelection();
      feedback.textContent = choices.length ? '' : t('No results', 'Nema rezultata');
      const previous = button(t('Previous', 'Prethodna'), () => { page--; input.focus(); void load(); });
      const next = button(t('Next', 'Sljedeća'), () => { page++; input.focus(); void load(); });
      previous.disabled = page === 0;
      next.disabled = !(data.hasNext ?? (page + 1 < (data.totalPages ?? 1)));
      if (!previous.disabled || !next.disabled) pageControls.append(previous, next);
    } catch (error) {
      if (current === request) feedback.textContent = (error as Error).message;
    }
  }

  function open() {
    if (!panel.hidden) return;
    panel.hidden = false;
    wrapper.setAttribute('data-open', '');
    input.setAttribute('aria-expanded', 'true');
    page = 0;
    void load();
  }

  input.addEventListener('focus', () => { if (!searching && !lookup.multiple) input.select(); });
  input.addEventListener('click', () => {
    if (panel.hidden && !lookup.multiple && !searching) input.select();
    open();
  });
  input.addEventListener('input', () => {
    searching = true;
    if (panel.hidden) {
      open();
      return;
    }
    clearTimeout(pending);
    request++;
    page = 0;
    highlight(-1);
    choices = [];
    list.replaceChildren();
    pageControls.replaceChildren();
    feedback.textContent = t('Loading…', 'Učitavanje…');
    pending = setTimeout(load, 180);
  });
  input.addEventListener('keydown', event => {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (panel.hidden) open();
      else if (choices.length) {
        const offset = event.key === 'ArrowDown' ? 1 : -1;
        highlight(activeIndex === -1 ? (offset > 0 ? 0 : choices.length - 1)
          : (activeIndex + offset + choices.length) % choices.length);
      }
    } else if (event.key === 'Enter' && !panel.hidden) {
      event.preventDefault();
      if (choices[activeIndex]) choose(choices[activeIndex]);
    }
  });
  wrapper.addEventListener('keydown', event => {
    if (event.key === 'Escape' && !panel.hidden) {
      event.preventDefault();
      event.stopPropagation();
      close();
      input.focus();
    }
  });
  wrapper.addEventListener('focusout', event => {
    if (event.relatedTarget instanceof Node && !wrapper.contains(event.relatedTarget)) close(true);
  });
  wrapper.addEventListener('admin:close-picker', () => close(true));
  const create = lookup.create;
  const createButton = create && button(create.label(category?.value), async () => {
    syncSource();
    if (!source) return;
    const row = await create.run(category?.value);
    if (row) choose(row);
  });
  category?.addEventListener('change', () => {
    if (createButton && create) createButton.textContent = create.label(category.value);
    page = 0;
    void load();
  });

  showSelection();
  if (category) panel.append(category);
  panel.append(feedback, list, pageControls);
  if (createButton) panel.append(createButton);
  wrapper.append(label, input, panel);
  if (lookup.resolve && selected.size && !field.display) {
    void lookup.resolve([...selected.keys()]).then(records => {
      for (const row of records) if (selected.has(row.id)) selected.set(row.id, lookup.label(row));
      showSelection();
    }).catch(() => {
      // Keep the saved selection available if its display label cannot be loaded.
    });
  }
  return { node: wrapper, value: () => {
    syncSource();
    return lookup.multiple ? [...selected.keys()] : selected.keys().next().value ?? null;
  } };
}

export function control(field: Field) {
  if (field.lookup) return lookupField(field, field.lookup);
  const input = field.options ? select(field.options, String(field.value ?? Object.keys(field.options)[0]))
    : field.type === 'textarea' ? element('textarea') : element('input');
  if (input instanceof HTMLInputElement) {
    input.type = field.type ?? 'text';
    input.checked = field.value === true;
    if (field.min !== undefined) input.min = String(field.min);
    if (field.step) input.step = field.step;
  }
  input.required = !!field.required;
  input.disabled = !!field.readOnly;
  if (field.maxLength && (input instanceof HTMLInputElement || input instanceof HTMLTextAreaElement)) {
    input.maxLength = field.maxLength;
  }
  if (!field.options) input.value = String(field.value ?? '');
  if (field.type === 'datetime-local' && field.value) {
    const date = new Date(String(field.value));
    input.value = new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
  }
  const label = element('label', '', field.type === 'checkbox' ? 'admin-check' : 'admin-field');
  label.append(element('span', field.label), input);
  return {
    node: label,
    value: () => field.type === 'checkbox' && input instanceof HTMLInputElement ? input.checked
      : input.value === '' ? null : field.type === 'number' ? Number(input.value)
        : field.type === 'datetime-local' ? new Date(input.value).toISOString() : input.value,
  };
}

export interface RecordPanel {
  summary: HTMLElement;
  tools?: HTMLElement[];
  actions?: { label: string; run: () => Promise<void>; danger?: boolean }[];
}

let editorId = 0;

export function editor(dialogHost: HTMLElement, title: string, fields: Field[],
                       save?: (values: Values) => Promise<Row | void>, content?: HTMLElement,
                       extraSnapshot?: () => unknown, panel?: RecordPanel) {
  return new Promise<Row | undefined>(resolve => {
    const current = dialogHost.querySelector<HTMLDialogElement>('dialog[open]');
    const dialog = current ?? element('dialog', '', 'admin-dialog');
    const previous = dialog.querySelector<HTMLElement>('.admin-modal-view:not([hidden])');
    const previousTitle = dialog.getAttribute('aria-label');
    const returnFocus = document.activeElement;
    const view = element('div', '', 'admin-modal-view');
    dialog.setAttribute('aria-label', title);
    const form = element('form');
    form.id = 'admin-editor-' + ++editorId;
    const heading = element('header', '', 'admin-modal-heading');
    const headingText = element('h2', title);
    headingText.tabIndex = -1;
    heading.append(headingText);
    const body = element('div', '', 'admin-modal-body');
    const controls = fields.map(field => ({ field, ...control(field) }));
    const feedback = element('p', '', 'admin-error');
    feedback.setAttribute('role', 'alert');
    const actions = element('div', '', 'admin-modal-actions');
    const cancel = button(save ? t('Cancel', 'Otkaži') : t('Close', 'Zatvori'), () => { void requestClose(); });
    const proceed = button(fields.length ? t('Save', 'Sačuvaj') : t('Confirm', 'Potvrdi'), undefined, 'admin-primary');
    proceed.setAttribute('form', form.id);
    proceed.type = 'submit';
    actions.append(cancel);
    if (save) actions.append(proceed);
    form.append(...controls.map(({ node }) => node));
    if (content) form.append(content);
    body.append(form);
    view.append(heading, body, feedback, actions);
    if (previous) previous.hidden = true;
    dialog.append(view);

    const values = () => Object.fromEntries(controls.map(item => [item.field.key, item.value()]));
    const snapshot = () => JSON.stringify([values(), extraSnapshot?.()]);
    const initial = snapshot();

    let cancelAction: HTMLButtonElement | undefined;
    const listeners = new AbortController();
    document.addEventListener('astro:before-swap', () => listeners.abort(), { once: true, signal: listeners.signal });

    function finish(result?: Row) {
      listeners.abort();
      if (previous) {
        view.remove();
        previous.hidden = false;
        dialog.setAttribute('aria-label', previousTitle!);
        if (returnFocus instanceof HTMLElement) returnFocus.focus({ preventScroll: true });
        if (!previous.contains(document.activeElement)) dialog.focus({ preventScroll: true });
      } else {
        dialog.close();
        dialog.remove();
      }
      resolve(result);
    }

    if (panel) addRecordPanel(panel);

    function addRecordPanel(panel: RecordPanel) {
      const rail = element('aside', '', 'admin-record-panel');
      rail.append(panel.summary);
      const tools = element('div', '', 'admin-record-tools');
      const confirmation = element('div', '', 'admin-confirm');
      confirmation.hidden = true;
      const destructive: HTMLButtonElement[] = [];
      for (const action of panel.actions ?? []) {
        const trigger = button(action.label, () => {
          feedback.textContent = '';
          if (snapshot() !== initial) {
            feedback.textContent = t('Save your edits before changing the status.', 'Sačuvaj izmjene prije promjene statusa.');
            return;
          }
          tools.hidden = true;
          confirmation.hidden = false;
          form.inert = actions.inert = true;
          const back = button(t('Cancel', 'Otkaži'), () => {
            feedback.textContent = '';
            cancelAction = undefined;
            tools.hidden = false;
            form.inert = actions.inert = false;
            confirmation.hidden = true;
            trigger.focus();
          });
          cancelAction = back;
          const apply = button(t('Confirm', 'Potvrdi'), async () => {
            apply.disabled = back.disabled = true;
            feedback.textContent = '';
            try {
              await action.run();
              finish();
            } catch (error) {
              feedback.textContent = (error as Error).message;
              apply.disabled = back.disabled = false;
              back.focus();
            }
          }, action.danger ? 'admin-danger' : 'admin-primary');
          confirmation.replaceChildren(element('strong', action.label + '?'), back, apply);
          back.focus();
        }, action.danger ? 'admin-danger' : '');
        if (action.danger) destructive.push(trigger);
        else tools.append(trigger);
      }
      tools.append(...(panel.tools ?? []), ...destructive);
      if (tools.childElementCount && form.childElementCount) {
        const menu = element('details');
        menu.open = matchMedia('(min-width: 800px)').matches;
        menu.append(element('summary', t('Actions', 'Radnje')), tools);
        rail.append(menu);
      } else {
        rail.append(tools);
      }
      rail.append(confirmation);
      body.append(rail);
    }

    async function requestClose() {
      if (proceed.disabled) return;
      if (cancelAction) {
        cancelAction.click();
        return;
      }
      if (save && snapshot() !== initial) {
        let discard = false;
        await editor(dialogHost, t('Discard changes?', 'Odbaciti izmjene?'), [], async () => {
          discard = true;
        }, element('p', t('Any unsaved changes will be lost.', 'Sve nesačuvane izmjene biće izgubljene.')));
        if (!discard) return;
      }
      finish();
    }

    function closeView(event: Event) {
      if (view.hidden) return;
      event.preventDefault();
      void requestClose();
    }
    document.addEventListener('keydown', event => {
      if (dialog.isConnected && event.key === 'Escape' && !event.defaultPrevented) closeView(event);
    }, { signal: listeners.signal });
    dialog.addEventListener('cancel', closeView, { signal: listeners.signal });
    dialog.addEventListener('admin:backdrop', closeView, { signal: listeners.signal });

    form.addEventListener('submit', async event => {
      event.preventDefault();
      if (!save || proceed.disabled || cancelAction) return;
      const missing = controls.find(item => item.field.required && !item.value() && item.value() !== 0);
      if (missing) {
        feedback.textContent = missing.field.label + ' · ' + t('Required', 'Obavezno');
        missing.node.querySelector<HTMLElement>('summary, input, select, textarea')?.focus();
        return;
      }

      body.inert = proceed.disabled = cancel.disabled = true;
      feedback.textContent = '';
      try {
        finish(await save(values()) || undefined);
      } catch (error) {
        feedback.textContent = (error as Error).message;
        body.inert = proceed.disabled = cancel.disabled = false;
      }
    });
    const firstField = form.querySelector<HTMLElement>('input:enabled, select:enabled, textarea:enabled');
    const focusTarget = firstField && matchMedia('(pointer: fine)').matches ? firstField : headingText;
    if (current) {
      focusTarget.focus({ preventScroll: true });
    } else {
      focusTarget.autofocus = true;
      dialogHost.append(dialog);
      dialog.showModal();
    }
  });
}

function backdropDialog(target: EventTarget | null) {
  if (!(target instanceof Node)) return;
  const dialog = [...document.querySelectorAll<HTMLDialogElement>('dialog.admin-dialog:modal')].at(-1);
  return dialog && !dialog.querySelector('.admin-modal-view:not([hidden])')?.contains(target) ? dialog : undefined;
}

let pressedBackdrop: HTMLDialogElement | undefined;
document.addEventListener('pointerdown', event => {
  if (!(event.target instanceof Node)) return;
  pressedBackdrop = backdropDialog(event.target);
  for (const menu of document.querySelectorAll('.admin-lookup[data-open]')) {
    if (!menu.contains(event.target)) menu.dispatchEvent(new Event('admin:close-picker'));
  }
  for (const menu of document.querySelectorAll<HTMLDetailsElement>('details.admin-add-menu[open]')) {
    if (!menu.contains(event.target)) menu.open = false;
  }
});
document.addEventListener('click', event => {
  const dialog = backdropDialog(event.target);
  if (dialog && dialog === pressedBackdrop) dialog.dispatchEvent(new Event('admin:backdrop'));
  pressedBackdrop = undefined;
});
