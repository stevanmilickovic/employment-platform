import { contactActions } from './contact-actions';
import { availabilityLabel } from './availability';
import { api, query, rows, type Row } from './admin-api';
import { button, control, editor, element, type Field, type RecordPanel, type Lookup, type Options, type Values } from './admin-controls';
import { language, translate as t } from './language';

export const catalogTypes = (): Options => ({
  JOB_POSITION: t('Positions', 'Pozicije'),
  WORKPLACE_TYPE: t('Workplace types', 'Vrste objekata'),
  COUNTRY: t('Countries', 'Države'),
  CITY: t('Cities', 'Gradovi'),
  LANGUAGE: t('Languages', 'Jezici'),
  SKILL: t('Skills', 'Vještine'),
});

const catalogCreateLabels = (): Options => ({
  JOB_POSITION: t('Add job position', 'Dodaj radnu poziciju'),
  WORKPLACE_TYPE: t('Add workplace type', 'Dodaj vrstu objekta'),
  COUNTRY: t('Add country', 'Dodaj državu'),
  CITY: t('Add city', 'Dodaj grad'),
  LANGUAGE: t('Add language', 'Dodaj jezik'),
  SKILL: t('Add skill', 'Dodaj vještinu'),
});

const catalogEditLabels = (): Options => ({
  JOB_POSITION: t('Edit job position', 'Uredi radnu poziciju'),
  WORKPLACE_TYPE: t('Edit workplace type', 'Uredi vrstu objekta'),
  COUNTRY: t('Edit country', 'Uredi državu'),
  CITY: t('Edit city', 'Uredi grad'),
  LANGUAGE: t('Edit language', 'Uredi jezik'),
  SKILL: t('Edit skill', 'Uredi vještinu'),
});

const addEmployer = () => t('Add employer', 'Dodaj poslodavca');
const addContact = () => t('Add contact', 'Dodaj kontakt');
const addListing = () => t('Add job listing', 'Dodaj oglas');
const addReferral = () => t('Add referral', 'Dodaj prosljeđivanje');
const addSection = () => t('Add questionnaire section', 'Dodaj odjeljak upitnika');
const addAccount = () => t('Add admin account', 'Dodaj administratorski nalog');
const addQuestion = () => t('Add question', 'Dodaj pitanje');

export type Section = 'applications' | 'candidates' | 'employers' | 'job-listings' |
  'referrals' | 'inbox' | 'questionnaires' | 'catalogs' | 'accounts' | 'reports' | 'contracts' | 'invoices';

export interface Column {
  label: string;
  read: (row: Row) => unknown;
}

interface Table {
  label: string;
  path: string;
  columns: Column[];
  filters: Field[];
  paged?: boolean;
  open: (row: Row) => Promise<void>;
  add?: { label: string; run: (kind?: string) => Promise<void>; choices?: Options };
}

function column(label: string, key: string): Column {
  return { label, read: row => row[key] };
}

function field(key: string, label: string, value?: Field['value'], type?: Field['type'], required = false): Field {
  return { key, label, value, type, required };
}

function choice(key: string, label: string, options: Options, value?: string): Field {
  return { key, label, options, value };
}

function linked(key: string, label: string, lookup: Lookup, value?: string | string[], display?: string, required = false): Field {
  return { key, label, lookup, value, display, required };
}

const active = () => t('Active', 'Aktivno');
const name = () => t('Name', 'Naziv');
const email = () => t('Email', 'Email');
const status = () => t('Status', 'Status');
const notes = () => t('Internal notes', 'Interne napomene');
const employerLabel = () => t('Employer', 'Poslodavac');
const locationLabel = () => t('Location', 'Lokacija');
const titleLabel = () => t('Title', 'Naslov');
const positionLabel = () => t('Position', 'Pozicija');
const all = () => t('All', 'Sve');
const save = (path: string, id: string | undefined, data: object) =>
  api(id ? path + '/' + id : path, id ? 'PUT' : 'POST', data);

const applicationStatus = (): Options => ({
  PENDING_CONFIRMATION: t('Pending confirmation', 'Čeka potvrdu'),
  NEW: t('New', 'Nova'),
  IN_REVIEW: t('In review', 'U pregledu'),
  NEEDS_INFORMATION: t('Needs information', 'Potrebna dopuna'),
  APPROVED: t('Approved', 'Odobrena'),
  REJECTED: t('Rejected', 'Odbijena'),
});

const outcomes = (): Options => ({
  OPEN: t('Open', 'Otvoreno'),
  FOLLOW_UP_NEEDED: t('Follow-up needed', 'Potrebna provjera'),
  IN_NEGOTIATION: t('In negotiation', 'U pregovorima'),
  HIRE_CONFIRMED: t('Hire confirmed', 'Zaposlenje potvrđeno'),
  CLOSED_WITHOUT_PLACEMENT: t('Closed without placement', 'Zatvoreno bez zaposlenja'),
});

const payPeriods = (): Options => ({
  '': t('Unspecified', 'Nije navedeno'),
  HOURLY: t('Hourly', 'Po satu'),
  DAILY: t('Daily', 'Dnevno'),
  WEEKLY: t('Weekly', 'Nedjeljno'),
  MONTHLY: t('Monthly', 'Mjesečno'),
});

const questionKinds = (): Options => ({
  TEXT: t('Text', 'Tekst'),
  NUMBER: t('Number', 'Broj'),
  BOOLEAN: t('Yes / No', 'Da / Ne'),
  DATE: t('Date', 'Datum'),
  AVAILABILITY: t('Availability', 'Dostupnost'),
  POSITIONS: catalogTypes().JOB_POSITION,
  LOCATIONS: t('Locations', 'Lokacije'),
  LANGUAGES: catalogTypes().LANGUAGE,
  SKILLS: catalogTypes().SKILL,
  WORKPLACE_TYPES: catalogTypes().WORKPLACE_TYPE,
  PAY_AMOUNT: t('Pay amount', 'Iznos plate'),
  CURRENCY: t('Currency', 'Valuta'),
  PAY_PERIOD: t('Pay period', 'Obračunski period'),
  WEEKLY_HOURS: t('Weekly hours', 'Sati nedjeljno'),
  WEEKLY_DAYS_OFF: t('Weekly days off', 'Slobodni dani nedjeljno'),
});

function localizedTitle(row: Row) {
  return language() === 'me' ? row.titleSr : row.titleEn;
}

export function tables(host: HTMLElement): Record<Section, Table> {
  const catalogPath = '/admin/catalogs';
  const employerPath = '/admin/employers';
  const listingPath = '/admin/job-listings';
  const candidatePath = '/admin/candidates';
  const appPath = '/admin/applications';
  const referralPath = '/admin/referrals';
  const accountPath = '/admin/accounts';
  const questionnairePath = '/admin/questionnaires/sections';

  const refresh = () => host.dispatchEvent(new Event('admin:refresh'));
  const edit = (title: string, fields: Field[], submit?: (values: Values) => Promise<Row | void>,
                content?: HTMLElement, options: { snapshot?: () => unknown; panel?: RecordPanel } = {}) =>
    editor(host, title, fields, submit && (async values => {
      const result = await submit(values);
      refresh();
      return result;
    }), content, options.snapshot, options.panel);
  const confirm = async (title: string, path: string, data?: object, method = 'POST') => {
    await edit(title, [], () => api<void>(path, method, data));
  };

  function statusAction(label: string, path: string, options: { danger?: boolean; method?: string; data?: object } = {}) {
    return {
      label,
      danger: options.danger,
      async run() {
        await api<void>(path, options.method ?? 'POST', options.data);
        refresh();
      },
    };
  }

  function editNotes(row: Row, path: string) {
    return asyncButton(notes(), () => edit(notes(), [field('notes', notes(), row.internalNotes, 'textarea')],
      async values => {
        await api(path + '/internal-notes', 'PUT', values);
        row.internalNotes = values.notes;
      }));
  }

  function line(label: string, value: unknown) {
    const entry = element('p');
    entry.append(element('strong', label + ' · '), document.createTextNode(String(value ?? '—')));
    return entry;
  }

  function details(...children: HTMLElement[]) {
    const group = element('section', '', 'admin-detail');
    group.append(...children);
    return group;
  }

  function replyFields(manual: boolean, side?: string): Field[] {
    return [
      { ...choice('side', t('Party', 'Strana'), {
        '': t('Choose a party', 'Izaberi stranu'), CANDIDATE: t('Candidate', 'Kandidat'), EMPLOYER: employerLabel(),
      }, side), required: true },
      { ...choice('status', status(), {
        '': t('Choose a reply', 'Izaberi odgovor'),
        ...Object.fromEntries(['NO_CONTACT', 'CONTACT_MADE', 'IN_NEGOTIATION', 'HIRED', 'NOT_PROCEEDING']
          .map(value => [value, format(value)])),
      }), required: true },
      ...(manual ? [choice('source', t('Source', 'Izvor'), { EMAIL: email(), PHONE: t('Phone', 'Telefon'), OTHER: t('Other', 'Drugo') })] : []),
      field('note', notes(), null, 'textarea'),
      field('startDate', t('If hired · Start date', 'Za zaposlene · Datum početka'), null, 'date'),
      { ...field('salary', t('Agreed pay', 'Dogovorena plata'), null, 'number'), min: 0, step: '0.01' },
      field('currency', t('Currency code', 'Oznaka valute')),
      choice('payPeriod', t('Pay period', 'Obračunski period'), payPeriods()),
    ];
  }

  function replyData({ startDate, salary, currency, payPeriod, ...reply }: Values) {
    const terms = startDate || salary != null || currency || payPeriod
      ? { startDate, salary, currency: currency?.toString().toUpperCase(), payPeriod } : undefined;
    return { ...reply, terms };
  }

  const inboxPath = referralPath + '/inbound';
  const inboxLabel = () => t('Email replies', 'Odgovori mejlom');
  const caseLabel = (item: Row) => {
    const row = item.referral;
    return [row.candidateName, row.employerName, row.listingTitle, row.recipientName, format(row.sentAt), row.id.slice(0, 8)].filter(Boolean).join(' · ');
  };

  function original(message: Row) {
    return details(line(message.sender, format(message.receivedAt)), element('p', message.body, 'admin-message'));
  }

  async function openMessage(message: Row) {
    const item = message.referralId ? await api(referralPath + '/' + message.referralId) : null;
    const content = original(message);
    if (message.multipleCases) content.prepend(element('strong', t('Multiple cases · Verify the assignment', 'Više predmeta · Provjeri dodjelu')));
    if (item) content.append(comparison(item.replies));
    if (message.replyId && item) {
      content.prepend(element('h3', caseLabel(item)));
      await edit(inboxLabel(), [], undefined, content);
      return;
    }
    const lookup: Lookup = { path: referralPath + '?deliveryStatus=SENT', label: caseLabel };
    await edit(t('Confirm email reply', 'Potvrdi odgovor mejlom'), [
      linked('referralId', t('Referral', 'Prosljeđivanje'), lookup, message.referralId, item ? caseLabel(item) : undefined, true),
      ...replyFields(false, message.side),
    ], values => api(inboxPath + '/' + message.id + '/resolve', 'POST', replyData(values)), content);
  }

  function comparison(replies: Row[]) {
    const layout = element('div', '', 'admin-comparison');
    for (const side of ['CANDIDATE', 'EMPLOYER']) {
      const column = details(element('h3', format(side)));
      const history = replies.filter(reply => reply.side === side);
      if (!history.length) column.append(element('p', t('Awaiting reply', 'Čeka se odgovor')));
      for (const reply of history) {
        column.append(line(format(reply.status), [format(reply.recordedAt), format(reply.source)].join(' · ')));
        if (reply.status === 'HIRED') column.append(line(t('Start date', 'Početak rada'), reply.startDate),
          line(t('Pay', 'Plata'), reply.salary == null ? '—' : [reply.salary, reply.currency, payPeriods()[reply.payPeriod]].join(' · ')));
        if (reply.note) column.append(element('p', reply.note));
      }
      layout.append(column);
    }
    return layout;
  }

  function cvLink(id: string) {
    const link = element('a', t('Download CV', 'Preuzmi CV'));
    link.href = '/api' + appPath + '/' + id + '/cv';
    return link;
  }

  async function historyPage(path: string, filters: Record<string, string>, title: string, entry: (row: Row) => HTMLElement) {
    const group = details();
    async function load(page: number) {
      const data = await rows(query(path, { ...filters, page, size: 10 }));
      group.replaceChildren(element('h3', title), ...data.content.map(entry));
      if (!data.content.length) group.append(element('p', t('No records', 'Nema zapisa')));
      if (page > 0) group.append(asyncButton(t('Previous', 'Prethodna'), () => load(page - 1)));
      if (data.hasNext || page + 1 < (data.totalPages ?? 0)) {
        group.append(asyncButton(t('Next', 'Sljedeća'), () => load(page + 1)));
      }
    }
    await load(0);
    return group;
  }

  function referralHistory(filters: { employerId: string } | { candidateId: string }) {
    return historyPage(referralPath, filters, t('Referrals', 'Prosljeđivanja'), item => {
      const row = item.referral;
      return details(
        asyncButton([row.candidateName, row.employerName, row.listingTitle].join(' · '), () => sections.referrals.open(item)),
        line(format(row.sentAt), [row.deliveryStatus, row.outcome, item.comparison].map(format).join(' · ')),
        line(t('Candidate', 'Kandidat'), format(row.candidateReply)),
        line(employerLabel(), format(row.employerReply)));
    });
  }

  async function answerLines(answers: Row[]) {
    const kinds = ['LOCATIONS', 'POSITIONS', 'LANGUAGES', 'SKILLS', 'WORKPLACE_TYPES'];
    const ids = [...new Set<string>(answers.filter(answer => kinds.includes(answer.kind)).flatMap(answer => answer.answer ?? []))];
    const labels = new Map<string, string>();
    for (let index = 0; index < ids.length; index += 100) {
      const selected = await api<Row[]>(query(catalogPath + '/selection', { ids: ids.slice(index, index + 100).join(',') }));
      for (const option of selected) labels.set(option.id, [option.name, option.parentName].filter(Boolean).join(', '));
    }
    return answers.map(answer => {
      const values = answer.answer?.map((value: string) => {
        if (kinds.includes(answer.kind)) return labels.get(value) ?? value;
        if (answer.kind === 'BOOLEAN') return format(value === 'true');
        if (answer.kind === 'PAY_PERIOD') return payPeriods()[value];
        if (answer.kind === 'AVAILABILITY' && value === 'unsure') return t('Unsure', 'Neizvjesno');
        return value;
      });
      const label = language() === 'me' ? answer.labelSr : answer.labelEn;
      return line(answer.approvedAt ? label + ' (' + format(answer.approvedAt) + ')' : label, values?.join(', ') || '—');
    });
  }

  function asyncButton(label: string, action: () => Promise<unknown>) {
    const control = button(label, async () => {
      if (control.ariaDisabled === 'true') return;
      control.ariaDisabled = 'true';
      error.textContent = '';
      try { await action(); }
      catch (failure) { error.textContent = (failure as Error).message; }
      finally { control.ariaDisabled = 'false'; }
    });
    const error = element('span', '', 'admin-error');
    error.setAttribute('role', 'alert');
    const wrapper = element('div');
    wrapper.append(control, error);
    return wrapper;
  }

  function linkedCatalog(kind: string, multiple = false): Lookup {
    return {
      path: catalogPath + '/' + kind,
      label: row => row.parentName ? `${row.name}, ${row.parentName}` : row.name,
      create: { label: () => catalogCreateLabels()[kind], run: () => catalogEditor(kind) },
      resolve: ids => api<Row[]>(query(catalogPath + '/selection', { ids: ids.join(',') })),
      multiple,
    };
  }

  async function catalogEditor(kind: string, row?: Row) {
    const fields: Field[] = [{ ...field('name', name(), row?.name, 'text', true), maxLength: 100 }];
    if (!row && kind === 'CITY') {
      fields.push(linked('parentId', t('Country', 'Država'), linkedCatalog('COUNTRY'), undefined, undefined, true));
    }
    if (row && kind === 'JOB_POSITION') {
      const related = await api<string[]>(catalogPath + '/JOB_POSITION/' + row.id + '/related');
      fields.push(linked('relatedPositions', t('Also suggest these jobs to candidates for this role',
        'Kandidatima za ovu poziciju predloži i ove poslove'), linkedCatalog('JOB_POSITION', true), related));
    }
    if (row) fields.push(field('retired', t('Retired', 'Povučeno'), row.retired, 'checkbox'));
    const title = (row ? catalogEditLabels() : catalogCreateLabels())[kind];
    return edit(title, fields, values => save(catalogPath + '/' + kind, row?.id, values));
  }

  const locationLookup: Lookup = {
    ...linkedCatalog('CITY'), path: catalogPath,
    choices: { CITY: catalogTypes().CITY, COUNTRY: catalogTypes().COUNTRY },
    create: {
      label: (kind = 'CITY') => catalogCreateLabels()[kind],
      run: (kind = 'CITY') => catalogEditor(kind),
    },
  };

  function contactEditor(employerId: string, row?: Row) {
    return edit(row ? t('Edit contact', 'Uredi kontakt') : addContact(), [
      field('name', name(), row?.name, 'text', true),
      field('email', email(), row?.email, 'email'),
      field('phone', t('Phone', 'Telefon'), row?.phone),
    ], values => save(employerPath + '/' + employerId + '/contacts', row?.id, values));
  }

  function employerEditor(row?: Row, content?: HTMLElement, panel?: RecordPanel) {
    return edit(row ? row.name : addEmployer(), [
      field('name', name(), row?.name, 'text', true),
      linked('workplaceTypeId', t('Workplace type', 'Vrsta objekta'), linkedCatalog('WORKPLACE_TYPE'), row?.workplaceTypeId, row?.workplaceType),
      linked('locationId', locationLabel(), locationLookup, row?.locationId, [row?.city, row?.country].filter(Boolean).join(', ')),
      field('websiteUrl', t('Website', 'Veb-sajt'), row?.websiteUrl, 'url'),
    ], values => save(employerPath, row?.id, {
      ...values,
      workplaceType: row?.workplaceTypeId ? null : row?.workplaceType,
      city: row?.locationId ? null : row?.city,
      country: row?.locationId ? null : row?.country,
    }), content, { panel });
  }

  const employerLookup: Lookup = { path: employerPath, search: 'name', label: row => row.name, create: { label: addEmployer, run: () => employerEditor() } };
  const listingLookup: Lookup = { path: listingPath, search: 'title', label: row => row.details.title };
  const candidateLookup: Lookup = { path: candidatePath, label: row => `${row.name} · ${row.email}` };
  const applicationLookup: Lookup = { path: appPath, label: row => `${row.name} · ${row.email}` };
  const accountLookup: Lookup = {
    path: accountPath, search: '', label: row => row.email,
    resolve: async ids => (await rows(accountPath)).content.filter(row => ids.includes(row.id)),
  };

  function listingEditor(row?: Row, panel?: RecordPanel) {
    const values = row?.details ?? {};
    const fields = [
      linked('positionId', positionLabel(), linkedCatalog('JOB_POSITION'), row?.position?.id, row?.position?.name, true),
      linked('locationId', locationLabel(), linkedCatalog('CITY'), row?.locationId,
        [values.city, values.country].filter(Boolean).join(', '), !row || !!row.locationId),
      field('title', titleLabel(), values.title, 'text', true),
      field('description', t('Description', 'Opis'), values.description, 'textarea', true),
      { ...field('headcount', t('Openings', 'Broj radnih mjesta'), values.headcount ?? 1, 'number', true), min: 1 },
      field('applicationInstructions', t('Application instructions', 'Uputstva za prijavu'), values.applicationInstructions, 'textarea'),
      field('applicationDeadline', t('Application deadline', 'Rok za prijavu'), values.applicationDeadline, 'datetime-local'),
      field('startDate', t('Start date', 'Datum početka'), values.startDate, 'date'),
      field('endDate', t('End date', 'Datum završetka'), values.endDate, 'date'),
      { ...field('minimumPay', t('Minimum pay', 'Minimalna plata'), values.minimumPay, 'number'), min: 0, step: '0.01' },
      { ...field('maximumPay', t('Maximum pay', 'Maksimalna plata'), values.maximumPay, 'number'), min: 0, step: '0.01' },
      field('currency', t('Currency code', 'Oznaka valute'), values.currency),
      choice('payPeriod', t('Pay period', 'Obračunski period'), payPeriods(), values.payPeriod),
      field('workingHours', t('Working hours', 'Radno vrijeme'), values.workingHours),
      field('daysOff', t('Days off', 'Slobodni dani'), values.daysOff),
      field('meals', t('Meals', 'Obroci'), values.meals),
      field('accommodation', t('Accommodation', 'Smještaj'), values.accommodation),
      field('showEmployerName', t('Show employer publicly', 'Javno prikaži poslodavca'), row?.showEmployerName, 'checkbox'),
    ];
    if (!row) fields.unshift(linked('employerId', employerLabel(), employerLookup, undefined, undefined, true));
    return edit(row ? values.title : addListing(), fields, data => {
      const { employerId, positionId, locationId, showEmployerName, ...listingDetails } = data;
      const listing = { positionId, locationId, showEmployerName, details: { ...values, ...listingDetails } };
      return save(listingPath, row?.id, row ? listing : { employerId, listing });
    }, undefined, { panel });
  }

  function accountEditor() {
    return edit(addAccount(), [
      field('email', email(), undefined, 'email', true),
      field('password', t('Password (at least 12 characters)', 'Lozinka (najmanje 12 znakova)'), undefined, 'password', true),
    ], values => save(accountPath, undefined, values));
  }

  async function sectionEditor(row?: Row) {
    const questions = row ? (await rows(questionnairePath + '/' + row.id + '/questions')).content : [];
    const group = element('section', '', 'admin-question-editor');
    const cards = element('div', '', 'admin-question-cards');
    const changes = new Map<HTMLElement, () => { id?: string; question: Values } | undefined>();
    const heading = element('div', '', 'admin-question-heading');

    function addCard(question?: Row) {
      const card = element('fieldset', '', 'admin-question-card');
      const fields = [
        { ...field('labelEn', t('English question', 'Pitanje na engleskom'), question?.labelEn, 'text', true), maxLength: 500 },
        { ...field('labelSr', t('Montenegrin question', 'Pitanje na crnogorskom'), question?.labelSr, 'text', true), maxLength: 500 },
        { ...choice('kind', t('Answer type', 'Vrsta odgovora'), questionKinds(), question?.kind), readOnly: !!question?.fieldKey },
        { ...field('sortOrder', t('Display order', 'Redosljed prikaza'), question?.sortOrder ?? cards.children.length, 'number', true), min: 0 },
        field('required', t('Required', 'Obavezno'), question?.required, 'checkbox'),
        field('active', active(), question?.active ?? true, 'checkbox'),
      ].map(field => ({ key: field.key, ...control(field) }));
      const read = () => Object.fromEntries(fields.map(item => [item.key, item.value()]));
      const initial = JSON.stringify(read());
      changes.set(card, () => {
        const values = read();
        return !question || JSON.stringify(values) !== initial ? { id: question?.id, question: values } : undefined;
      });
      card.append(element('legend', question ? (language() === 'me' ? question.labelSr : question.labelEn) :
        t('New question', 'Novo pitanje')), ...fields.map(item => item.node));
      if (!question) card.append(button(t('Remove draft question', 'Ukloni nacrt pitanja'), () => {
        changes.delete(card);
        card.remove();
      }));
      cards.append(card);
      if (!question) card.querySelector('input')?.focus();
    }

    const payload = () => Array.from(changes.values()).flatMap(read => {
      const change = read();
      return change ? [change] : [];
    });
    heading.append(element('h3', t('Questions', 'Pitanja')),
      button('+ ' + addQuestion(), () => addCard(), 'admin-primary'));
    group.append(heading, cards);
    for (const question of questions) addCard(question);

    await edit(row ? localizedTitle(row) : addSection(), [
      linked('positionId', positionLabel(), linkedCatalog('JOB_POSITION'), row?.positionId),
      { ...field('titleEn', t('English title', 'Naslov na engleskom'), row?.titleEn, 'text', true), maxLength: 200 },
      { ...field('titleSr', t('Montenegrin title', 'Naslov na crnogorskom'), row?.titleSr, 'text', true), maxLength: 200 },
      field('active', active(), row?.active ?? true, 'checkbox'),
    ], section => api(questionnairePath + '/editor', 'POST', { id: row?.id, section, questions: payload() }), group, { snapshot: payload });
  }

  function sharedDocuments(row: Row) {
    const group = details(
      element('h3', row.candidateName + ' · ' + row.listingTitle),
      line(employerLabel(), row.employerName),
      line(t('Recipient', 'Primalac'), row.recipientName + ' · ' + row.recipientEmail),
      cvLink(row.applicationId));
    if (row.sharedEmail) group.append(line(email(), row.sharedEmail));
    if (row.sharedPhone) group.append(line(t('Phone', 'Telefon'), row.sharedPhone));
    if (row.sharedMessage) group.append(line(t('Cover message', 'Propratna poruka'), row.sharedMessage));
    if (row.sharedSummary) group.append(line(t('Summary', 'Sažetak'), row.sharedSummary));
    return group;
  }

  function matchReason(code: string) {
    if (code === 'POSITION_RELATED') return t('Related role · review qualifications', 'Srodna pozicija · provjeri kvalifikacije');
    const criteria: Options = {
      POSITION: positionLabel(), LOCATION: locationLabel(), WORKPLACE_TYPE: catalogTypes().WORKPLACE_TYPE,
      PAY: t('Pay', 'Plata'), HOURS: t('Hours', 'Radno vrijeme'), DAYS_OFF: t('Days off', 'Slobodni dani'),
      EXPERIENCE: t('Experience', 'Iskustvo'), AVAILABILITY: t('Availability', 'Dostupnost'),
      LANGUAGES: catalogTypes().LANGUAGE, SKILLS: catalogTypes().SKILL,
    };
    const results: Options = {
      MATCH: t('match', 'odgovara'), MISMATCH: t('mismatch', 'ne odgovara'),
      UNKNOWN: t('check details', 'provjeriti'), LATE: t('later start', 'kasniji početak'),
    };
    const split = code.lastIndexOf('_');
    return criteria[code.slice(0, split)] + ' · ' + results[code.slice(split + 1)];
  }

  async function openMatches(path: string, candidate?: Row) {
    const drafts = new Map<string, Row>();
    const previews = details();
    const send = asyncButton(t('Review and send', 'Pregledaj i pošalji'), async () => {
      const batch = [...drafts.values()];
      if (!batch.length) return;
      const results = details();
      const confirmed = await edit(t('Confirm sending', 'Potvrdi slanje'), [], async () => {
        for (const row of batch) {
          const url = referralPath + '/' + row.id;
          const record = details(element('h3', row.employerName + ' · ' + row.candidateName));
          results.append(record);
          try {
            await api(url + '/send', 'POST');
          } catch {
            // Delivery may have completed before the browser lost the response.
          }
          try {
            const detail = await api(url);
            for (const delivery of detail.deliveries) {
              record.append(line(format(delivery.kind), format(delivery.status)));
            }
            if (!detail.deliveries.length) record.append(element('p', t('Not sent', 'Nije poslato')));
            if (detail.referral.sentAt) drafts.delete(row.id);
          } catch {
            record.append(element('p', t('Check delivery in Referrals.', 'Provjeri slanje u prosljeđivanjima.')));
          }
          record.append(asyncButton(t('Open case', 'Otvori predmet'), () => sections.referrals.open({ id: row.id, referral: row })));
        }
        return { id: 'confirmed' };
      }, details(...batch.map(sharedDocuments)));
      if (confirmed) {
        renderPreviews();
        await edit(t('Delivery results', 'Rezultati slanja'), [], undefined, results);
      }
    });
    function renderPreviews() {
      previews.replaceChildren();
      send.hidden = !drafts.size;
      for (const row of drafts.values()) {
        previews.append(line(row.employerName, row.listingTitle + ' · ' + row.candidateName),
          button(t('Remove from send, keep draft', 'Ukloni iz slanja i zadrži nacrt'), () => {
            drafts.delete(row.id);
            renderPreviews();
          }));
      }
    }
    async function add(match?: Row) {
      const detail = await createReferral(match, candidate);
      if (detail) {
        drafts.set(detail.referral.id, detail.referral);
        renderPreviews();
      }
    }
    renderPreviews();
    const recommendations = await historyPage(path, {}, t('Recommendations', 'Predlozi'), row =>
      details(element('h3', [row.candidateName, row.listingTitle, row.employerName].join(' · ')),
        line(t('Matching criteria', 'Broj poklapanja'), row.score),
        element('p', row.reasons.map(matchReason).join(' / ')),
        ...(row.needsReview ? [element('strong', t('Review required', 'Potrebna provjera'))] : []),
        asyncButton(t('Prepare draft', 'Pripremi nacrt'), () => add(row))));
    await edit(t('Matches', 'Predlozi'), [], undefined, details(
      element('p', t('Roles with missing questionnaire approvals are excluded, including related roles.',
        'Pozicije za koje nedostaju odobreni odgovori iz upitnika nisu prikazane, uključujući srodne pozicije.')),
      asyncButton(t('Add manually', 'Dodaj ručno'), () => add()), previews, send, recommendations));
  }

  async function createReferral(match?: Row, candidate?: Row) {
    const listing = match ? await api(listingPath + '/' + match.listingId) : undefined;
    let employerId = listing?.employerId;
    const candidateId = candidate?.id ?? match?.candidateId;
    const profile = candidateId ? await api(candidatePath + '/' + candidateId) : null;
    const applications: Options = {};
    if (profile) {
      for (const application of profile.applications) {
        if (application.status === 'APPROVED') {
          applications[application.id] = [profile.candidate.name,
            application.submittedListingTitle ?? t('Open application', 'Otvorena prijava'),
            format(application.submittedAt)].join(' · ');
        }
      }
      if (!Object.keys(applications).length) throw new Error(t('No approved application.', 'Nema odobrene prijave.'));
    }
    let requestId = crypto.randomUUID();
    let previous: string | undefined;
    const contactLookup: Lookup = {
      path: '',
      source: () => employerId ? employerPath + '/' + employerId + '/contacts' : undefined,
      search: '',
      label: row => [row.name, row.email].filter(Boolean).join(' · '),
      create: { label: addContact, run: async () => employerId ? contactEditor(employerId) : undefined },
    };
    return edit(addReferral(), [
      profile ? choice('applicationId', t('Application and CV', 'Prijava i CV'), applications)
        : linked('applicationId', t('Application', 'Prijava'), applicationLookup, undefined, undefined, true),
      linked('listingId', t('Job listing', 'Oglas'), {
        ...listingLookup, onPick: row => { employerId = row?.employerId; },
      }, listing?.id, listing?.details.title, true),
      linked('contactId', t('Employer contact (optional)', 'Kontakt poslodavca (opciono)'), contactLookup),
      linked('agentId', t('Assigned admin', 'Zaduženi administrator'), accountLookup),
      field('shareEmail', t('Share email', 'Podijeli email'), false, 'checkbox'),
      field('shareMessage', t('Include cover message', 'Uključi propratnu poruku'), false, 'checkbox'),
      field('sharePhone', t('Share phone', 'Podijeli telefon'), false, 'checkbox'),
      field('summary', t('Summary', 'Sažetak'), null, 'textarea'),
      field('allowRepeat', t('Allow repeat referral', 'Dozvoli ponovno prosljeđivanje'), false, 'checkbox'),
    ], values => {
      const snapshot = JSON.stringify(values);
      if (previous && snapshot !== previous) requestId = crypto.randomUUID();
      previous = snapshot;
      return api(referralPath, 'POST', { ...values, requestId });
    });
  }

  const invoicePath = '/admin/invoices';
  function invoiceEditor(row?: Row) {
    let employerId = row?.employerId;
    const placement: Lookup = {
      path: referralPath, label: caseLabel,
      source: () => employerId ? query(referralPath, { employerId, outcome: 'HIRE_CONFIRMED' }) : undefined,
    };
    return edit(row ? t('Edit invoice', 'Uredi fakturu') : t('Record invoice', 'Evidentiraj fakturu'), [
      ...(row ? [] : [linked('employerId', employerLabel(), {
        ...employerLookup, onPick: employer => { employerId = employer?.id; },
      }, undefined, undefined, true)]),
      linked('referralId', t('Confirmed placement (optional)', 'Potvrđeno zaposlenje (opciono)'), placement,
        row?.referralId, row?.candidateName),
      { ...field('number', t('Invoice number', 'Broj fakture'), row?.number, 'text', true), maxLength: 80 },
      field('issuedOn', t('Invoice date', 'Datum fakture'), row?.issuedOn, 'date', true),
      { ...field('amount', t('Agency fee', 'Naknada agencije'), row?.amount, 'number', true), min: 0.01, step: '0.01' },
      { ...field('currency', t('Currency code', 'Oznaka valute'), row?.currency ?? 'EUR', 'text', true), maxLength: 3 },
      field('paidOn', t('Payment date (blank if unpaid)', 'Datum uplate (prazno ako nije plaćeno)'), row?.paidOn, 'date'),
    ], values => save(invoicePath, row?.id, { ...values, employerId: row?.employerId ?? values.employerId,
      currency: String(values.currency).toUpperCase() }), row ? line(employerLabel(), row.employerName) : undefined);
  }

  const contractPath = '/admin/contracts';
  const contractStates = {
    OUTSTANDING: t('Awaiting signature', 'Čeka potpis'),
    OVERDUE: t('Overdue', 'Rok istekao'),
    RETURNED: t('Signed and returned', 'Potpisan i vraćen'),
  };
  function contractEditor(row?: Row) {
    const title = row ? t('Edit contract', 'Uredi ugovor') : t('Record contract', 'Evidentiraj ugovor');
    return edit(title, [
      ...(row ? [] : [linked('employerId', employerLabel(), employerLookup, undefined, undefined, true)]),
      linked('agentId', t('Responsible agent', 'Odgovorni agent'), accountLookup, row?.agentId, row?.agentEmail, true),
      field('sentDate', t('Sent on', 'Datum slanja'), row?.sentDate, 'date', true),
      field('dueDate', t('Return deadline', 'Rok za vraćanje'), row?.dueDate, 'date'),
      field('returnedDate', t('Signed copy received', 'Primljen potpisan ugovor'), row?.returnedDate, 'date'),
      { ...field('terms', t('Agreed terms', 'Dogovoreni uslovi'), row?.terms, 'textarea', true), maxLength: 5000 },
    ], values => save(contractPath, row?.id, { ...values, employerId: row?.employerId ?? values.employerId }),
    row ? line(employerLabel(), row.employerName) : undefined);
  }

  const metrics: Options = {
    APPLICATIONS: t('Applications received', 'Primljene prijave'),
    APPROVED_CANDIDATES: t('Distinct approved candidates', 'Odobreni kandidati bez ponavljanja'),
    SENT: t('Referrals sent', 'Poslate preporuke'),
    REPLIES: t('At least one reply', 'Najmanje jedan odgovor'),
    WAITING: t('Open cases awaiting replies', 'Otvoreni predmeti bez svih odgovora'),
    NO_CONTACT: t('Both report no contact', 'Obje strane negiraju kontakt'),
    CONFLICTS: t('Conflicting replies', 'Nesaglasni odgovori'),
    HIRES: t('Confirmed hires', 'Potvrđena zaposlenja'),
  };

  const sections: Record<Section, Table> = {
    applications: {
      label: t('Applications', 'Prijave'), path: appPath, paged: true,
      columns: [column(name(), 'name'), column(email(), 'email'), column(status(), 'status'),
        column(t('Submitted', 'Podnijeto'), 'submittedAt')],
      filters: [field('q', t('Search name or email', 'Pretraži ime ili email')),
        choice('status', status(), { '': all(), ...applicationStatus() }),
        choice('open', t('Application type', 'Vrsta prijave'), { '': all(), true: t('Open', 'Otvorena'), false: t('For a listing', 'Za oglas') }),
        linked('listingId', t('Job listing', 'Oglas'), listingLookup)],
      async open(row) {
        const detail = await api(appPath + '/' + row.id);
        const cv = cvLink(row.id);
        const duplicates = details();
        if (detail.possibleCandidates.length || detail.possibleApplications.length) {
          duplicates.append(element('h3', t('Possible duplicates — verify identity', 'Mogući duplikati — provjeri identitet')));
          for (const candidate of detail.possibleCandidates) {
            duplicates.append(asyncButton(candidate.name + ' · ' + candidate.email, () => sections.candidates.open(candidate)));
          }
          for (const prior of detail.possibleApplications) {
            duplicates.append(asyncButton(prior.name + ' · ' + format(prior.submittedAt), async () => {
              const previous = await api(appPath + '/' + prior.id);
              await sections.applications.open(previous.application);
            }));
          }
        }
        const content = details(line(positionLabel(), row.submittedPosition ?? detail.preferredPositions.map((position: Row) => position.name).join(', ')),
          line(titleLabel(), row.submittedListingTitle ?? t('Open application', 'Otvorena prijava')),
          line(employerLabel(), row.submittedEmployerName),
          line(t('Cover message', 'Propratna poruka'), row.coverMessage), duplicates,
          ...detail.reviews.map((review: Row) => line(format(review.status), review.note)));
        const tools = [
          asyncButton(t('Link candidate', 'Poveži kandidata'), () => edit(t('Link candidate', 'Poveži kandidata'), [
            linked('candidateId', t('Candidate', 'Kandidat'), candidateLookup, row.candidateId, row.name),
          ], values => api(appPath + '/' + row.id + '/candidate', 'PUT', values))),
          ...detail.deliveries.filter((delivery: Row) => delivery.status === 'FAILED').map((delivery: Row) =>
            asyncButton(t('Retry email', 'Ponovi slanje mejla') + ' · ' + delivery.subject,
              () => confirm(t('Retry email', 'Ponovi slanje mejla'), appPath + '/' + row.id + '/emails/' + delivery.id + '/retry'))),
        ];
        await edit(row.name, [
          choice('status', status(), { '': t('Keep current status', 'Zadrži trenutni status'), ...applicationStatus() }),
          field('note', notes(), null, 'textarea'),
          field('requestDetails', t('Candidate-facing request', 'Poruka kandidatu za dopunu'), null, 'textarea'),
        ], values => api(appPath + '/' + row.id + '/reviews', 'POST', values), content, {
          panel: { summary: details(line(status(), format(row.status)), line(email(), row.email), contactActions(row.phone), cv), tools },
        });
      },
    },
    candidates: {
      label: t('Candidates', 'Kandidati'), path: candidatePath, paged: true,
      columns: [column(name(), 'name'), column(email(), 'email')],
      filters: [field('q', t('Search name or email', 'Pretraži ime ili email')),
        linked('position', positionLabel(), linkedCatalog('JOB_POSITION')),
        linked('location', locationLabel(), locationLookup),
        linked('language', t('Language', 'Jezik'), linkedCatalog('LANGUAGE')),
        { ...field('experience', t('Minimum experience', 'Minimalno iskustvo'), null, 'number'), min: 0 },
        field('availableBy', t('Available by', 'Dostupan do'), null, 'date'),
        choice('questionnaireStatus', t('Questionnaire', 'Upitnik'), {
          '': all(), OPEN: t('Waiting for answers', 'Čeka odgovore'), SUBMITTED: format('SUBMITTED'),
          CHANGES_REQUESTED: format('CHANGES_REQUESTED'), APPROVED: format('APPROVED'),
        })],
      async open(row) {
        const path = candidatePath + '/' + row.id;
        const profile = await api(path);
        const history = await referralHistory({ candidateId: row.id });
        const approved = await answerLines(profile.approvedAnswers);
        const waiting = profile.questionnaires.some((form: Row) => form.status === 'OPEN');
        const inReview = profile.questionnaires.some((form: Row) => form.status === 'SUBMITTED');
        const invite = path + '/questionnaires/invite';
        const tools = [
          ...inReview ? [] : [
            asyncButton(waiting ? t('Resend link', 'Pošalji link ponovo') : t('Invite for missing answers', 'Pošalji pitanja koja nedostaju'),
              () => confirm(t('Send invitation', 'Pošalji poziv'), invite, { resend: waiting })),
            asyncButton(t('Request update', 'Zatraži ažuriranje'), () =>
              edit(t('Choose questions', 'Izaberi pitanja'), profile.editableQuestions.map((question: Row) =>
                field(question.id, language() === 'me' ? question.labelSr : question.labelEn, false, 'checkbox')),
              values => {
                const refreshQuestions = Object.keys(values).filter(id => values[id]);
                if (!refreshQuestions.length) throw new Error(t('Select a question.', 'Izaberi pitanje.'));
                return api(invite, 'POST', { refreshQuestions });
              })),
          ],
          asyncButton(t('Find matching listings', 'Pronađi odgovarajuće oglase'), () => openMatches(path + '/matches', row)),
        ];
        const content = details(
          element('h3', t('Approved answers', 'Odobreni odgovori')), ...approved, history,
          element('h3', t('Application history', 'Istorija prijava')),
          ...profile.applications.map((application: Row) => details(
            asyncButton(application.submittedListingTitle ?? t('Open application', 'Otvorena prijava'),
              () => sections.applications.open(application)),
            line(format(application.submittedAt), format(application.status)),
            contactActions(application.phone), cvLink(application.id))),
          element('h3', t('Questionnaires', 'Upitnici')),
          ...profile.questionnaires.map((form: Row) => asyncButton(format(form.feedback && form.status === 'OPEN' ? 'CHANGES_REQUESTED' : form.status) + ' · ' + format(form.createdAt), async () => {
            const item = await api(path + '/questionnaires/' + form.id);
            const answers = details(...await answerLines(item.items));
            const review = form.status === 'SUBMITTED';
            await edit(t('Questionnaire', 'Upitnik'), review ? [
              choice('approve', t('Decision', 'Odluka'), { true: t('Approve', 'Odobri'), false: t('Request changes', 'Traži izmjene') }),
              field('feedback', t('Feedback', 'Povratna informacija'), null, 'textarea'),
            ] : [], review ? values => api(path + '/questionnaires/' + form.id + '/review', 'POST',
              { ...values, approve: values.approve === 'true' }) : undefined, answers);
          })));
        await edit(row.name, [], undefined, content, { panel: { summary: line(email(), row.email), tools } });
      },
    },
    employers: {
      label: t('Employers', 'Poslodavci'), path: employerPath, paged: true,
      columns: [column(name(), 'name'), column(t('Workplace type', 'Vrsta objekta'), 'workplaceType'),
        column(t('City', 'Grad'), 'city'), column(t('Country', 'Država'), 'country')],
      filters: [field('name', t('Search name', 'Pretraži naziv')),
        choice('archived', status(), { false: active(), true: t('Archived', 'Arhivirano') })],
      add: { label: addEmployer(), async run() { await employerEditor(); } },
      async open(row) {
        const path = employerPath + '/' + row.id;
        const contacts = details();
        async function loadContacts() {
          const { content } = await rows(path + '/contacts');
          contacts.replaceChildren(element('h3', t('Contacts', 'Kontakti')),
            asyncButton(addContact(), async () => { await contactEditor(row.id); await loadContacts(); }),
            ...content.map(contact => details(line(contact.name, contact.email), contactActions(contact.phone),
              asyncButton(t('Edit contact', 'Uredi kontakt'), async () => { await contactEditor(row.id, contact); await loadContacts(); }),
              asyncButton(t('Set as default', 'Postavi kao glavni'), () =>
                confirm(t('Set default contact', 'Postavi glavni kontakt'), path + '/default-contact/' + contact.id, undefined, 'PUT')))));
        }
        const [openings, history] = await Promise.all([
          historyPage(listingPath, { employerId: row.id }, t('Job listings', 'Oglasi'), listing =>
            asyncButton(listing.details.title + ' · ' + format(listing.status), () => sections['job-listings'].open(listing))),
          referralHistory({ employerId: row.id }),
          loadContacts(),
        ]);
        await employerEditor(row, details(contacts, openings, history), {
          summary: line(status(), row.archived ? t('Archived', 'Arhivirano') : active()),
          tools: [editNotes(row, path)],
          actions: row.archived ? [] : [statusAction(t('Archive employer', 'Arhiviraj poslodavca'), path + '/archive', { danger: true })],
        });
      },
    },
    'job-listings': {
      label: t('Job Listings', 'Oglasi'), path: listingPath, paged: true,
      columns: [{ label: titleLabel(), read: row => row.details.title }, column(employerLabel(), 'employerName'),
        column(status(), 'status'), column(t('Filled', 'Popunjeno'), 'filled')],
      filters: [field('title', t('Search title', 'Pretraži naslov')),
        choice('filled', t('Filled', 'Popunjeno'), { '': all(), true: t('Yes', 'Da'), false: t('No', 'Ne') })],
      add: { label: addListing(), async run() { await listingEditor(); } },
      async open(row) {
        const path = listingPath + '/' + row.id;
        await listingEditor(row, {
          summary: details(line(employerLabel(), row.employerName), line(status(), format(row.status)),
            line(t('Filled', 'Popunjeno'), row.filled ? t('Yes', 'Da') : t('No', 'Ne'))),
          actions: [
            ...(row.status === 'DRAFT' ? [statusAction(t('Publish listing', 'Objavi oglas'), path + '/publish')] : []),
            statusAction(row.filled ? t('Mark unfilled', 'Označi kao nepopunjeno') : t('Mark filled', 'Označi kao popunjeno'),
              path + '/filled', { method: 'PUT', data: { filled: !row.filled } }),
            ...(row.status === 'CLOSED' ? [] : [statusAction(t('Close listing', 'Zatvori oglas'), path + '/close', { danger: true })]),
          ],
          tools: [
            editNotes(row, path),
            asyncButton(t('Find matching candidates', 'Pronađi odgovarajuće kandidate'), () => openMatches(path + '/matches')),
            asyncButton(t('Matching requirements', 'Uslovi za uparivanje'), async () => {
              const current = await api(path + '/matching-requirements');
              await edit(t('Matching requirements', 'Uslovi za uparivanje'), [
                field('weeklyHours', t('Weekly hours', 'Sati nedjeljno'), current.weeklyHours, 'number'),
                field('weeklyDaysOff', t('Weekly days off', 'Slobodni dani nedjeljno'), current.weeklyDaysOff, 'number'),
                field('minimumExperience', t('Minimum experience', 'Minimalno iskustvo'), current.minimumExperience, 'number'),
                linked('requiredLanguages', catalogTypes().LANGUAGE, linkedCatalog('LANGUAGE', true), current.requiredLanguages),
                linked('requiredSkills', catalogTypes().SKILL, linkedCatalog('SKILL', true), current.requiredSkills),
              ], values => api(path + '/matching-requirements', 'PUT', values));
            }),
          ],
        });
      },
    },
    referrals: {
      label: t('Referrals & Follow-up', 'Prosljeđivanja i praćenje'), path: referralPath, paged: true,
      columns: [
        { label: t('Candidate', 'Kandidat'), read: row => row.referral.candidateName },
        { label: employerLabel(), read: row => row.referral.employerName },
        { label: t('Outcome', 'Ishod'), read: row => row.referral.outcome },
        { label: t('Delivery', 'Slanje'), read: row => row.referral.deliveryStatus },
      ],
      filters: [field('q', t('Search referrals', 'Pretraži prosljeđivanja')),
        choice('outcome', t('Outcome', 'Ishod'), { '': all(), ...outcomes() }),
        choice('deliveryStatus', t('Delivery', 'Slanje'), { '': all(), DRAFT: format('DRAFT'), PENDING: format('PENDING'), SENT: format('SENT'), FAILED: format('FAILED') }),
        choice('attention', t('Needs attention', 'Potrebna pažnja'), { '': all(), true: t('Yes', 'Da'), false: t('No', 'Ne') }),
        linked('employerId', employerLabel(), employerLookup), linked('candidateId', t('Candidate', 'Kandidat'), candidateLookup),
        linked('agentId', t('Assigned admin', 'Zaduženi administrator'), accountLookup)],
      add: { label: addReferral(), async run() {
        const detail = await createReferral();
        if (detail) await sections.referrals.open(detail);
      } },
      async open(item) {
        const path = referralPath + '/' + item.referral.id;
        const detail = await api(path);
        const row = detail.referral;
        const group = details(sharedDocuments(row),
          line(t('Comparison', 'Poređenje'), format(detail.comparison)),
          line(t('Case reference', 'Oznaka predmeta'), row.id),
          line(t('Candidate availability', 'Dostupnost kandidata'), availabilityLabel(detail.availability)),
          comparison(detail.replies),
          ...detail.attempts.map((attempt: Row) => {
            const email = detail.deliveries.find((item: Row) => item.id === attempt.emailId);
            return line(format(email?.kind), format(attempt.status) + ' · ' + format(attempt.attemptedAt));
          }),
          ...detail.messages.map((message: Row) => {
            const block = original(message);
            const reply = detail.replies.find((entry: Row) => entry.id === message.replyId);
            if (reply) block.append(line(format(reply.side), format(reply.status)));
            if (!message.replyId) block.append(asyncButton(t('Review email', 'Pregledaj mejl'), () => openMessage(message)));
            return block;
          }));
        const tools = [
          ...(row.sentAt ? [] : [asyncButton(t('Send referral', 'Pošalji kandidata'), () => confirm(t('Send referral', 'Pošalji kandidata'), path + '/send'))]),
          ...detail.deliveries.filter((delivery: Row) => delivery.status === 'FAILED').map((delivery: Row) =>
            asyncButton(t('Retry email', 'Ponovi slanje mejla') + ' · ' + format(delivery.kind),
              () => confirm(t('Retry email', 'Ponovi slanje mejla'), path + '/emails/' + delivery.id + '/retry'))),
          asyncButton(t('Add note', 'Dodaj napomenu'), () => edit(t('Add note', 'Dodaj napomenu'),
            [field('text', notes(), null, 'textarea', true)], values => api(path + '/notes', 'POST', values))),
        ];
        if (row.sentAt) {
          for (const side of ['CANDIDATE', 'EMPLOYER']) {
            tools.push(asyncButton(t('Send reminder', 'Pošalji podsjetnik') + ' · ' + format(side),
              () => confirm(t('Send reminder', 'Pošalji podsjetnik'), path + '/reminders/' + side)));
            tools.push(asyncButton(t('Replace access link', 'Zamijeni pristupni link') + ' · ' + format(side),
              () => confirm(t('Replace access link', 'Zamijeni pristupni link'), path + '/links/' + side + '/replace')));
          }
          tools.push(asyncButton(t('Record reply', 'Evidentiraj odgovor'), () => edit(t('Record reply', 'Evidentiraj odgovor'),
            replyFields(true), values => api(path + '/replies', 'POST', replyData(values)))));
        }
        group.append(element('h3', t('History', 'Istorija')),
          ...detail.timeline.map((event: Row) => line(format(event.recordedAt), event.note ?? format(event.kind))));
        await edit(row.candidateName, [
          linked('agentId', t('Assigned admin', 'Zaduženi administrator'), accountLookup, row.agentId, undefined, true),
          choice('outcome', t('Outcome', 'Ishod'), outcomes(), row.outcome),
          field('nextAction', t('Next action', 'Naredni korak'), row.nextAction),
          field('reason', t('Reason', 'Razlog'), null, 'textarea'),
          field('confirmationDate', t('Confirmation date', 'Datum potvrde'), row.confirmationDate, 'date'),
          field('startDate', t('Start date', 'Datum početka'), row.startDate, 'date'),
          { ...field('salary', t('Salary', 'Plata'), row.salary, 'number'), min: 0, step: '0.01' },
          field('currency', t('Currency code', 'Oznaka valute'), row.currency),
          choice('payPeriod', t('Pay period', 'Obračunski period'), payPeriods(), row.payPeriod),
        ], values => api(path + '/case', 'PUT', values), group, {
          panel: { summary: details(line(employerLabel(), row.employerName), line(status(), format(row.deliveryStatus))), tools },
        });
      },
    },
    inbox: {
      label: inboxLabel(), path: inboxPath, paged: true,
      columns: [
        { label: t('Sender', 'Pošiljalac'), read: row => row.sender },
        { label: t('Received', 'Primljeno'), read: row => row.receivedAt },
        { label: t('Party', 'Strana'), read: row => row.side },
        { label: status(), read: row => row.replyId ? t('Recorded', 'Evidentirano')
          : row.referralId ? t('Review', 'Za pregled') : t('Unassigned', 'Nedodijeljeno') },
      ],
      filters: [field('q', t('Sender or message ID', 'Pošiljalac ili ID poruke')),
        choice('resolved', status(), { '': all(), false: t('Pending', 'Na čekanju'), true: t('Recorded', 'Evidentirano') })],
      open: openMessage,
    },
    questionnaires: {
      label: t('Questionnaire Setup', 'Podešavanje upitnika'), path: questionnairePath,
      columns: [{ label: titleLabel(), read: localizedTitle }, column(active(), 'active')],
      filters: [],
      add: { label: addSection(), async run() { await sectionEditor(); } },
      async open(row) { await sectionEditor(row); },
    },
    catalogs: {
      label: t('Catalogs', 'Šifrarnici'), path: catalogPath, paged: true,
      columns: [column(name(), 'name'), { label: t('Type', 'Vrsta'), read: row => catalogTypes()[row.kind] },
        column(t('Country', 'Država'), 'parentName'), column(t('Retired', 'Povučeno'), 'retired')],
      filters: [field('q', t('Search name', 'Pretraži naziv')),
        field('includeRetired', t('Include retired', 'Prikaži povučene'), false, 'checkbox')],
      add: {
        label: t('Add catalog entry', 'Dodaj stavku šifrarnika'),
        choices: catalogCreateLabels(),
        async run(kind) { if (kind) await catalogEditor(kind); },
      },
      async open(row) { await catalogEditor(row.kind, row); },
    },
    invoices: {
      label: t('Invoices', 'Fakture'), path: invoicePath, paged: true,
      columns: [column(t('Number', 'Broj'), 'number'), column(employerLabel(), 'employerName'),
        column(t('Candidate', 'Kandidat'), 'candidateName'), column(t('Issued', 'Izdato'), 'issuedOn'),
        { label: t('Agency fee', 'Naknada agencije'), read: row => row.amount.toFixed(2) + ' ' + row.currency },
        { label: status(), read: row => row.paidOn ? t('Paid', 'Plaćeno') + ' · ' + row.paidOn : t('Unpaid', 'Neplaćeno') }],
      filters: [linked('employerId', employerLabel(), employerLookup),
        choice('paid', status(), { '': all(), true: t('Paid', 'Plaćeno'), false: t('Unpaid', 'Neplaćeno') })],
      add: { label: t('Record invoice', 'Evidentiraj fakturu'), async run() { await invoiceEditor(); } },
      async open(row) { await invoiceEditor(row); },
    },
    contracts: {
      label: t('Contracts', 'Ugovori'), path: contractPath, paged: true,
      columns: [column(employerLabel(), 'employerName'), column(t('Agent', 'Agent'), 'agentEmail'),
        column(t('Sent', 'Poslato'), 'sentDate'), column(t('Deadline', 'Rok'), 'dueDate'),
        { label: status(), read: row => row.returnedDate ? contractStates.RETURNED + ' · ' + row.returnedDate
          : row.overdue ? contractStates.OVERDUE : contractStates.OUTSTANDING }],
      filters: [linked('employerId', employerLabel(), employerLookup), linked('agentId', t('Agent', 'Agent'), accountLookup),
        choice('status', status(), { '': all(), ...contractStates })],
      add: { label: t('Record contract', 'Evidentiraj ugovor'), async run() { await contractEditor(); } },
      async open(row) { await contractEditor(row); },
    },
    reports: {
      label: t('Reports', 'Izvještaji'), path: '/admin/reports',
      columns: [
        { label: t('Metric', 'Pokazatelj'), read: row => metrics[row.id] },
        column(t('Total', 'Ukupno'), 'count'),
        { label: t('Counted by', 'Po datumu'), read: row => {
          if (row.id === 'APPLICATIONS') return t('Submission', 'Prijava');
          if (row.id === 'APPROVED_CANDIDATES') return t('Profile approval', 'Odobrenje profila');
          return row.id === 'HIRES' ? t('Hire confirmation', 'Potvrda zaposlenja') : t('Referral sent', 'Slanje preporuke');
        } },
      ],
      filters: [field('from', t('From', 'Od'), null, 'date'), field('to', t('Through', 'Do'), null, 'date'),
        linked('agentId', t('Agent', 'Agent'), accountLookup), linked('employerId', employerLabel(), employerLookup),
        linked('positionId', positionLabel(), linkedCatalog('JOB_POSITION'))],
      async open(row) {
        const filters = Object.fromEntries(Object.entries(row.filters).filter(([, value]) => value != null)) as Record<string, string>;
        const entries = await historyPage('/admin/reports/' + row.id, filters, metrics[row.id], item =>
          asyncButton(item.name + ' · ' + format(item.occurredAt), async () => {
            if (row.id === 'APPLICATIONS') return sections.applications.open((await api(appPath + '/' + item.id)).application);
            if (row.id === 'APPROVED_CANDIDATES') return sections.candidates.open((await api(candidatePath + '/' + item.id)).candidate);
            return sections.referrals.open({ id: item.id, referral: item });
          }));
        await edit(metrics[row.id], [], undefined, entries);
      },
    },
    accounts: {
      label: t('Admin Accounts', 'Administratorski nalozi'), path: accountPath,
      columns: [column(email(), 'email'), column(active(), 'enabled')], filters: [],
      add: { label: addAccount(), async run() { await accountEditor(); } },
      async open(row) {
        await edit(row.email, [], undefined, undefined, { panel: {
          summary: line(status(), row.enabled ? active() : t('Disabled', 'Onemogućen')),
          actions: row.enabled ? [statusAction(t('Disable admin account', 'Onemogući administratorski nalog'),
            accountPath + '/' + row.id + '/disable', { danger: true })] : [],
        } });
      },
    },
  };
  return sections;
}

export function format(value: unknown): string {
  if (value === null || value === undefined || value === '') return '—';
  if (typeof value === 'boolean') return value ? t('Yes', 'Da') : t('No', 'Ne');
  if (typeof value !== 'string') return String(value);
  if (/^\d{4}-\d\d-\d\dT/.test(value)) return new Date(value).toLocaleString(language() === 'me' ? 'cnr-Latn-ME' : 'en');
  return ({
    ...applicationStatus(), ...outcomes(),
    DRAFT: t('Draft', 'Nacrt'), PUBLISHED: t('Published', 'Objavljen'), CLOSED: t('Closed', 'Zatvoren'),
    SENT: t('Sent', 'Poslato'), FAILED: t('Failed', 'Neuspjelo'), PENDING: t('Pending', 'Na čekanju'),
    SUBMITTED: t('Submitted', 'Podnijet'), CHANGES_REQUESTED: t('Changes requested', 'Tražena dopuna'),
    CANDIDATE: t('Candidate', 'Kandidat'), EMPLOYER: employerLabel(),
    AWAITING_BOTH: t('Awaiting both', 'Čeka oba odgovora'),
    AWAITING_CANDIDATE: t('Awaiting candidate', 'Čeka kandidata'),
    AWAITING_EMPLOYER: t('Awaiting employer', 'Čeka poslodavca'),
    AGREE: t('Agree', 'Slažu se'), DISAGREE: t('Disagree', 'Ne slažu se'),
    CONTACT_MADE: t('Contact made', 'Kontakt ostvaren'), NO_CONTACT: t('No contact', 'Nema kontakta'),
    PORTAL: 'Portal', PHONE: t('Phone', 'Telefon'), EMAIL: 'Email', OTHER: t('Other', 'Drugo'),
    HIRED: t('Hired', 'Zaposlen'), NOT_PROCEEDING: t('Not proceeding', 'Bez nastavka'),
    DOCUMENTS: t('Documents', 'Dokumentacija'), CANDIDATE_LINK: t('Candidate link', 'Link za kandidata'),
    EMPLOYER_CHECK: t('Employer contact check', 'Provjera kontakta sa poslodavcem'),
    CANDIDATE_CHECK: t('Candidate contact check', 'Provjera kontakta sa kandidatom'),
    SKIPPED: t('Skipped', 'Preskočeno'),
    EMPLOYER_REMINDER: t('Employer reminder', 'Podsjetnik za poslodavca'),
    CANDIDATE_REMINDER: t('Candidate reminder', 'Podsjetnik za kandidata'),
  } as Options)[value] ?? value;
}
