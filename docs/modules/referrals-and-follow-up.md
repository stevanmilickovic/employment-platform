# Referrals and follow-up

## Version 0.1

A referral is an administrative case for one candidate and one opening. Staff choose an approved, linked application as the CV source, select the employer contact, and prepare a preview. They can opt in to sharing the applicant's submitted email or phone and include a staff-written summary approved for sharing. Confirmation emails the contact a link to the documents. The original application and CV are preserved even when the referral is for a different opening. A duplicate warning requires explicit acknowledgment before staff prepare a repeat referral.

The admin queue supports searches by case ID, candidate, employer, and opening title, and filters by agent, employer, candidate, outcome, delivery, and whether a case needs attention. Case details show what staff agreed to share, the assigned agent, send confirmation, delivery attempts, separate reply histories, internal notes, and changes to the official outcome. Staff can retry an individual failed email. A successful SMTP submission records the time the employer referral was sent.

## Replies and outcomes

Each candidate and selected employer contact receives a reusable link. Employer links are scoped to the contact and email that received the referral, so contacts at the same employer can have different access. Links show only successfully sent referrals addressed to the recipient. Employers can download the CV for those cases and see the explicitly shared details. Candidates can see where they were sent and their own reply. Both sides can report no contact, contact, negotiation, a hire, or that they are not proceeding.

Staff can record a reply received by phone, email, or another channel, preserving the source and the staff member. The case comparison shows when replies agree, disagree, or are missing. It does not change the official outcome. Staff set the outcome and next action. For a confirmed hire they can record the confirmation date, start date, salary, currency, and pay period. Subsequent replies leave that official decision intact.

A first candidate notice is sent after a successful employer send. Later referrals to the same candidate address appear at the existing link. Cases with a missing reply after seven days appear in the attention filter. Set APP_CHECKS_ENABLED=true to schedule one contact question per outstanding side after APP_CHECKS_DELAY (7d by default). This includes overdue open cases. Keep disabled until addresses are controlled. Each minute the worker queues due checks, rechecks eligibility under the case lock and skips answered or closed cases. Staff retry failures and can still trigger reminders manually. The database prevents duplicate scheduling. If SMTP accepts a message immediately before a transaction failure, check the mailbox for its reference before retrying. Staff can replace a shared link if needed, which invalidates the old link across that recipient's cases.

## API and deployment

Admin operations are under `/api/admin/referrals`. The public pages use `GET /api/referrals`, `GET /api/referrals/{id}/cv`, and `POST /api/referrals/{id}/replies` with the `X-Referral-Token` header. Browser mutations use the existing CSRF token. Referral email links point to the frontend's `referrals` page at `APP_PUBLIC_BASE_URL`, with the token in the URL fragment.

The workbook's `POSLATI KAND` register is the baseline for staff tracking. Invoice records are later scope. Candidates can confirm or reconfirm availability on their private link. Only staff and recipients with a sent case see the answer and confirmation time. This does not alter case replies or outcomes.

For a hire, both parties may independently report a start date and an agreed amount with currency and period. Unknown terms stay empty. Differences between known values require staff review. The portal excludes internal notes and the other party’s report.

## Incoming email

Staff can record replies manually or review the inbox. The admin intake endpoint accepts normalized plain text events with a stable, unique message ID and timestamp. A future provider adapter should extract the STAR reference from the subject, leave it empty for ambiguous threads and flag messages about multiple cases. The reference grants no portal access.

A matching sent delivery and sender suggest a case and side. A general candidate link spanning multiple cases, an unknown reference, an unexpected sender or a multi-case flag leaves the message unassigned. Staff verify the original, choose a sent case and confirm a structured reply. Confirmation adds one EMAIL history entry and links the original in the same transaction. Duplicate intake returns the original record. Repeated confirmation fails without adding history. No provider or SMTP configuration is included.
