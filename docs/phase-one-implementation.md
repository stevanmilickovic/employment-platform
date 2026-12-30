# Phase one implementation plan

Approved scope as of 30 December 2026. Use the [module plans](modules/README.md) and [API reference](frontend-api.md) as the baseline. Track outstanding work below. Start with the candidate questionnaire. Complete each milestone by checking its acceptance scenario with synthetic data.

| Milestone | Depends on | Ready when |
| --- | --- | --- |
| 1. Questionnaire | Existing application approval and invitation APIs | Staff can review a form submitted through a link |
| 2. Admin records | 1 for reviewed answers | Staff can verify identity, documents and history in context |
| 3. Matching and sending | 2 for candidate and employer selection | Staff can preview, send and recover a partial failure |
| 4. Recipient feedback | 3 for delivered cases | Both parties can reply and staff can reconcile differences |
| 5. Email replies | 4 for shared reply rules | Portal and email replies appear in the same case history |
| 6. Mail setup and release check | 1–5 | A controlled application reaches a confirmed outcome |

Use simulated deliveries through milestone 5. The existing Excel catalog seeds are the starting data.

## 1. Complete the candidate questionnaire

- [x] **Backend** — Verify the existing token, catalog, submit, review and refresh contracts against the questionnaire page. Expose candidate-facing feedback and review state where missing. Add a questionnaire status filter to candidate search.

- [x] **Candidate UI** — Build `/questionnaire#token=…` using the existing questionnaire API. Render the issued sections, types, required questions, catalog choices and previous answers. Show the correction message, submission receipt and review state.
- [x] **Admin UI** — Give staff two actions. **Resend link** uses `resend: true` on a waiting form. **Request update** lets staff select questions and sends their IDs in `refreshQuestions`. Use the existing review action for corrections to a submitted form. Show waiting, submitted, changes requested and approved states with dates and a way to find waiting forms.
- [x] **Candidate UI** — Offer a new link by email after expiry and allow candidates to select answers to update. Keep approved values in matching until staff approve replacements.
- [x] **Acceptance** — Check an open application and a job application through confirmation, approval, resend, correction and approval again. A repeat invite must preserve the form and its answers.

Verification — Both open and listing-specific applications passed approval, resend, correction and review in the isolated stack. Checked selective updates in Chrome at 375px in both languages. Used queued messages without SMTP.

## 2. Put the relevant records together for staff

- [x] **Backend** — Add an employer ID filter to paged admin listing search. Verify the existing referral filters and application duplicate data cover the detail views.

- [x] **Admin UI** — In application review, display the submitted role, employer, position preferences and possible duplicate applications and candidates returned by the API. Let staff inspect prior records before linking. Never merge by name alone.
- [x] **Admin UI** — In the candidate detail view, group contact details, approved answers with dates, applications with their own CVs, questionnaires and referral history with replies and outcomes.
- [x] **Admin UI** — In the employer detail view, group contacts, open and historical listings and referred candidates. Reuse referral filters by candidate or employer. Load each history by page.
- [x] **Access** — Keep both records in the database. Only staff sign in. Public users see a restricted view via their link. Keep link state in memory for the active view and serve private responses with `no-store`. Avoid storing profiles, CVs or access tokens in persistent browser storage.
- [x] **Acceptance** — Check two people with the same name and one person with multiple CVs. Verify each employer history contains only its own jobs and referrals.

Verification — Checked three employer-scoped histories, two candidates with identical names and distinct CV downloads on one profile. Opened approved answers in Chrome.

## 3. Connect recommendations to document review and sending

- [x] **Backend** — Return employer names with recommendations and expose the prepared document details for each recipient. Use the same saved selection for preview and delivery.

- [x] **Admin UI** — Show translated reasons and review flags alongside scores in both matching directions. Include the employer name in listing recommendations. Allow staff to add or remove openings manually and select the recipient contact for each.
- [x] **Preview** — Preview the exact outgoing information per recipient. Include the selected application and CV, target job, recipient, explicitly shared contact fields and optional summary. Check the actual document or its download before sending. Keep agency notes private. Explain document sharing on the application form.
- [x] **Workflow** — Support one confirmation for multiple recipients. Reuse the existing single-referral rules for each candidate, opening and contact. Check eligibility and duplicates before confirmation, require explicit acknowledgement for intentional repeats and preserve the original application.
- [x] **Backend** — Track a stable request identifier per selected item, one case per referral and individual delivery results. Persist prepared cases before delivery. Retry only failed items and reconcile interrupted requests against existing cases before resubmitting.
- [x] **Acceptance** — Check sending to three employers with one simulated failure. Two successes must remain intact after retry, with no duplicate deliveries or changes to the source CV.

Verification — Verified three persisted employer drafts and idempotent retries via the API. Simulated partial failure and retry with mocked delivery. Live SMTP remains deferred.

## 4. Build the two recipient views and collect outcomes

- [x] **Backend** — Expose the recipient side in the portal response. Extend reply storage, validation and the public and staff endpoints with optional hiring terms. Preserve earlier replies with empty terms.

- [x] **Recipient UI** — Build `/referrals#token=…` on the existing referral API. Reuse one link per candidate address and one per employer contact and address. Show only successfully delivered cases for that recipient. A replaced link stops working.
- [x] **Recipient UI** — Candidates see where their CV went. Employer contacts see candidates, shared details and the corresponding CV download. Neither side sees the other party's private reply. The application questionnaire stays separate from referral feedback.
- [x] **Recipient UI** — For each case offer one status choice, an optional comment and a submit button. Use the existing five choices for no contact, contact made, negotiation, hired and not proceeding. Show the recorded reply and date after submission.
- [x] **Hiring terms** — For **Hired**, ask both parties for start date and agreed pay with currency and period. Support unknown terms. Show terms side by side in the admin comparison. Keep each party's report separate from the official outcome set by staff.
- [x] **Acceptance** — Check differing salaries, missing replies and later amendments. Show discrepancies side by side. Test separate contacts at the same employer, an invalidated link and an attempt to download another recipient's CV.

Verification — Tested three candidate cases, scoped employer access, denied CV requests, link rotation, missing replies and amended salary comparisons with simulated deliveries. Checked mobile portal layout. Separate-contact access was covered by a unit test.

## 5. Record email replies and follow up

- [x] **Admin UI** — Show incoming messages beside portal replies. Let staff resolve unmatched replies, confirm the sender side and record the reported outcome without retyping the message.

- [x] **Follow-up** — Make the generated link the primary action in each message. Keep the first candidate notification and reusable links. Add a case reference for targeted follow-ups. After seven days, flag missing replies for staff and let them send a reminder to the relevant side.
- [x] **Backend** — Keep the existing manual **Record reply → Email** action. For automated intake, define a provider-independent inbound handler. Associate replies with the outbound message, case and side using a distinct reply address or message reference. Deduplicate delivery events. Keep inbound references separate from web access tokens.
- [x] **Backend** — Record the original reply, sender, timestamp and channel. Route ambiguous, unexpected or multi-case messages to staff for assignment. Staff confirm the structured status and terms from free text. Never infer a hire from an email or overwrite a portal reply.
- [x] **Acceptance** — Check a direct reply, a duplicate delivery and an unassignable reply with simulated inbound events. Each message should be accounted for once.

Verification — Simulated matched, duplicate, unknown, unreferenced and multi-case events. Verified rollback on duplicate confirmation, retained portal history, keyboard assignment in Chrome and the seven-day filter. Only the selected side received a reminder attempt. Delivery failed as expected with SMTP disabled.

## 6. Configure mail last and verify the full workflow

- [ ] **Configuration** — Choose the inbound mailbox or webhook provider. Configure authenticated inbound delivery, sender, SMTP and public origin. Use controlled test addresses for both parties.
- [ ] **Acceptance** — Publish a listing, submit and confirm an application, approve it, complete the questionnaire via email and approve the answers. Select matches, preview and send the documents. Verify each recipient sees the right cases. Submit one portal reply and one direct email reply. Reconcile the terms and record the official hire.
- [ ] **Recovery** — Repeat with a missing response and a failed delivery. Verify the attention filter, targeted reminder, retry history and absence of duplicate sends.

## Completion checks for every milestone

- Update affected API contracts and module docs alongside the implementation.
- Cover changed business rules with focused JUnit Jupiter unit tests. Mock delivery and persistence collaborators.
- Run Astro check and build for UI changes. Verify both languages, keyboard navigation, mobile layouts and revisiting pages through the client router.
- Record the acceptance result and any remaining blocker under the milestone before marking it complete.

## Excel scope

Keep the existing catalog seeds and reusable questionnaire definitions. Add only reviewed, repeatable vocabulary when needed. Exclude historical people, employers, openings, applications and referrals from migration.
