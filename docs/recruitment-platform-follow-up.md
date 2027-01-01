# Recruitment platform follow-up plan

**Live verification pending · 1 January 2027** — Builds on the [five completed milestones](phase-one-implementation.md). The Word brief defines the recruitment workflow. The 2026 workbook shows how staff tracked people, openings, referrals and invoices. The [module notes](modules/README.md) document earlier scope decisions.

Prioritize milestones 1–4 for the client presentation. Milestones 5–8 improve daily work. Paid advertising is deferred. Contracts and invoices use manual staff entry. Historical records remain in the workbook.

## Presentation and release readiness

### 1. Connect live email

- [x] Configure local outbound SMTP and sender. Document settings in a credential-free template. Verified Gmail login over STARTTLS and backend startup on 1 January 2027. No email was sent.
- [ ] Choose the inbound mailbox or webhook provider. Configure authenticated inbound delivery, reply routing and the public HTTPS origin on the test server.
- [ ] Use controlled candidate and employer inboxes. Check that invitation and referral links open the correct site and that delivery failures are visible to staff.
- [ ] **Acceptance** — Receive real messages in both inboxes. Associate a direct reply with the right case and side, route ambiguous replies to staff, reject unauthenticated events and process a repeated event only once.

### 2. Automate contact checks after successful referrals

- [x] Use the agreed seven-day delay. Keep the initial referral notices separate from the delayed check. Schedule from each successful employer send, including a successful retry.
- [x] Send each outstanding party a separate case-specific question using their existing private link. Skip failed sends, closed cases and parties who already replied. Prevent duplicate checks across restarts and concurrent runs.
- [x] Keep the seven-day attention filter and manual reminders. Show staff when each check was sent, which side is waiting and whether delivery failed. Preserve the distinction between silence, no contact and conflicting replies.
- [x] **Acceptance** — With a shortened test delay, refer one person to three employers. Verify independent timing, an early reply, a closed case and a failed check. Retry only the failed message.

In the isolated stack, a five-second cutoff excluded a four-second-old referral and an unsent case. Repeating the queue query produced one check per side for the eligible case. Early replies and a closed case were excluded. Two staff retry requests produced one captured message for the selected failed check. Live inbox verification remains in milestone 4.

### 3. Show current candidate availability

- [x] Let candidates use their private link to mark themselves available or unavailable and reconfirm the same answer. Save the time of the latest confirmation separately from questionnaire dates and hiring outcomes.
- [x] Show the current answer and date to staff and authorized employer contacts on their existing referrals. Label missing answers as unknown.
- [x] **Acceptance** — Reopen an older employer link after the candidate changes availability. Verify the new date and status, unchanged case history and denial of access for an unrelated contact.

Availability dates are informational. Age never invalidates an answer or affects scoring. Candidate-only authorization and reconfirmation passed unit checks. Astro check and build passed. An existing employer link reflected a new answer and timestamp without changing replies. Employer writes, unknown tokens and another contact’s CV request returned 404.

### 4. Rehearse the complete workflow with real mail

- [ ] **Happy path** — Publish a listing, submit and confirm an application, approve it, complete the emailed questionnaire and approve the answers. Review matches, preview each recipient's documents and send to multiple controlled inboxes. Verify each recipient sees only the intended cases and CVs.
- [ ] **Follow-up** — Check the delayed messages and availability update. Submit one portal response and one direct email reply. Compare conflicting terms, reconcile them and record the official hire.
- [ ] **Recovery** — Repeat with a missing response and a failed delivery. Verify the attention filter, targeted reminder, retry history and absence of duplicate sends.
- [ ] **Acceptance** — Record the tested revision, environment, outcomes and unresolved defects. Rehearse the presentation with synthetic records. Keep live email and automated follow-up marked unverified until these checks pass.

## Daily agency work

### 5. Improve matching for related positions

- [x] Have staff approve related roles and any one-way substitutions. Apply them in both search directions, distinguish related matches from exact ones and explain missing role-specific answers.
- [x] Preserve mandatory requirements, questionnaire approval and staff control over sending. Avoid duplicate suggestions when several preferences match.
- [x] **Acceptance** — Check an exact match, a related role, an unrelated role and a related role with incompatible pay or hours in both directions.

Verified with unit tests and synthetic PostgreSQL records in both directions. Exact and related results appeared separately. Unrelated and below-minimum offers were excluded. No substitutions are seeded.

### 6. Add management reporting

- [x] Document date and counting rules for applications, distinct approved candidates, referrals, replies and confirmed hires. Separate outstanding replies from negative and conflicting answers.
- [x] Add period, agent, employer and position filters where applicable. Let authorized staff open the underlying records and reconcile totals with the sent-candidate register.
- [x] **Acceptance** — Verify totals for one candidate with multiple applications, three referrals, a retry and one confirmed hire. Check date boundaries and staff access.

Synthetic database check — two applications, one approved candidate, three sent cases, two waiting, one with a response and one hire. Failed and successful attempts did not inflate totals. Unit tests and frontend checks passed. All eight API totals matched their detail lists. Date filters, paging and anonymous denial passed. Confirm the counting conventions in the API notes with the agency.

### 7. Attach a CV directly from the builder

- [x] Keep print and PDF export. Let candidates preview and attach the generated PDF to an open or listing-specific application without saving and uploading it again. Allow replacement or removal before submission.
- [x] Apply existing file checks and preserve the submitted version. Avoid retaining abandoned drafts.
- [x] **Acceptance** — On mobile and desktop, compare the preview with the CV received by staff and shared with an employer. Check accented names, long experience sections and page breaks.

Chrome at 375px verified the standalone handoff, removal and a replacement from the dialog. Extracted text from a three-page PDF preserved accented names. The desktop submission, staff download and authorized employer download produced identical bytes.

### 8. Add WhatsApp and Viber shortcuts

- [x] Offer shortcuts beside valid candidate and employer contact numbers. Use international numbers, provide copy and call fallbacks and leave sending to the staff member.
- [ ] **Acceptance** — Check mobile and desktop behavior with missing numbers, unavailable apps and multiple employer contacts. Verify the selected contact opens without sharing case details automatically.

Verified generated call and messaging links in Chrome at 375px and 1280px, including local, international, missing and malformed numbers. Opening installed apps remains a device check.

## Commercial records and historical data

### 9. Deferred to a future phase — advertising prices and paid listings

- [ ] Confirm packages, prices, currency, duration and contact details. Publish prices and an enquiry action in both site languages.
- [ ] Distinguish agency-managed listings from direct applications. Verify the employer recipient and explain who receives the application and how the agency retains the CV before submission.
- [ ] **Acceptance** — Submit both types. Check that only the direct listing forwards immediately, the agency retains the submitted record, and a failed delivery can be retried without duplicating the application.

### 10. Track employer contracts

- [x] Record the employer, sent date, signed return date, agreed terms and responsible agent. Show outstanding contracts and preserve earlier agreements on renewal.
- [x] **Acceptance** — Find an overdue return using the agreed deadline, record its receipt and verify that a later agreement preserves the original terms.

Verified overdue filtering, a signed return, preservation of the original after renewal and rejection of an invalid date through the isolated admin API.

### 11. Track invoices and outstanding amounts

- [x] Use manual admin entry only. No automatic billing. Link invoices to employers and relevant placements. Capture invoice date, amount, currency, status and payment date. Keep salary separate from agency fees.
- [x] **Acceptance** — Reconcile invoice dates, statuses and amounts against a synthetic copy of the workbook register. Verify unpaid totals by currency and prevent duplicate billing on repeated actions.

The synthetic register showed 225.35 EUR and 12.99 USD outstanding. Recording payment of 225.23 EUR left 0.12 EUR and 12.99 USD. Duplicate numbers returned 409. Browser checks covered reports, contracts and invoices at 375px and 1280px, both languages and keyboard dismissal.

### 12. Retain the original workbook as a separate reference

- [x] Retain catalog-only scope. Leave historical records in the agency-controlled original. Document who should consult it and how to look up a prior placement.
- [x] **Acceptance** — Checked the source sheets and fields used in the [lookup guide](modules/legacy-import.md). No personal records were imported. Migration and reconciliation remain conditional on a future decision.

## Completion criteria

For each milestone, update affected [API documentation](frontend-api.md) and module notes, add focused JUnit Jupiter tests for changed business logic and record verification evidence here. For interface changes, check both languages, keyboard access and mobile layouts. Use synthetic records and controlled inboxes for demonstrations.

## Final checks with the mailbox owner

Verified revision e8edfc5 with 65 backend tests, Astro check, a production frontend build and a disposable local database. Tests used synthetic data and a local SMTP capture service. No messages were delivered externally. The normal local app runs at http://localhost:3000 with scheduled delivery disabled.

1. Use only controlled addresses for a candidate and employer. Submit a synthetic application and open the confirmation, questionnaire and referral links on the machine running the app. Check the private links from both inboxes.
2. Use a clean test database before enabling APP_CHECKS_ENABLED. Existing overdue cases are eligible immediately. For a short rehearsal set APP_CHECKS_DELAY=2m, recreate the backend and allow an additional minute for polling. Restore 7d and disable scheduling after the test.
3. Follow milestone 4 and verify retry history. SMTP sends mail only. Automated reply intake still requires a provider connection and authenticated delivery. Staff can record a reply manually in the meantime.
4. On a device with WhatsApp and Viber installed, confirm that each shortcut opens the intended contact. No test message is necessary.
