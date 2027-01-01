# Frontend API reference

Backend version **0.2**. For business rules, see the [module documentation](modules/README.md).

## Conventions

- Routes are relative to the backend origin. Prefer same-origin requests or a frontend proxy for `/api`. Admin routes use the Spring session cookie. Use `credentials: 'same-origin'` for same-origin requests.
- Before a browser `POST` or `PUT`, get `/api/auth/csrf` and send the returned `token` in the returned `headerName`. Fetch a new token after sign-in or sign-out. This applies to public forms as well.
- Send JSON unless the route specifies form encoding or multipart. A `204` response has no body. Tables show `200` by default and list other successful statuses explicitly.
- Send UUIDs as strings, timestamps as ISO 8601 strings, and dates as `YYYY-MM-DD`. Enums are case-sensitive. In schemas, `?` marks optional input, `?` after a type means a nullable response value, and `[]` means an array.
- Paged routes start at `page=0`, with `size=20` by default and a maximum of 100 unless noted. `Page<T>` returns `{content: T[], page, size, totalElements, totalPages}`. `Slice<T>` returns `{content: T[], hasNext}`.
- Handle `400` for invalid inputs, `401` for unauthenticated sessions, `403` for denied requests including missing CSRF, `404` for missing or inaccessible records, and `409` for business-rule conflicts. Uploads can also return `413` or `415`. Use the status code even if there is no response body.

Admin collection endpoints accept `sort=NEWEST|OLDEST|NAME_ASC|NAME_DESC` and default to `NEWEST`. Name sorting uses the primary display field, such as listing title, account email, or referral candidate name. Existing records without a historical creation timestamp share the migration timestamp, with ID as the stable tie-breaker.

## Session and accounts

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/auth/csrf` | — | `{headerName, parameterName, token}` |
| `POST /api/auth/login` | URL-encoded `email`, `password` | `204`, session cookie |
| `POST /api/auth/logout` | — | `204` |
| `GET /api/auth/me` | — | `{email, authorities: string[]}`, e.g. `ROLE_ADMIN` |
| `GET /api/admin/accounts` | — | `Account[]` |
| `POST /api/admin/accounts` | `{email, password}` | `201 Account` |
| `POST /api/admin/accounts/{id}/disable` | — | `204` |

`Account = {id, email, enabled}`. Passwords must be at least 12 characters and at most 72 UTF-8 bytes. The last enabled admin cannot be disabled.

## Employers and contacts

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/admin/employers` | Query `name?`, `archived=false`, `page`, `size` | `Page<Employer>` |
| `GET /api/admin/employers/possible-duplicates` | Query `name`, `city?`, `country?`, `page`, `size` | `Page<Employer>` |
| `GET /api/admin/employers/{id}` | — | `Employer` |
| `POST /api/admin/employers` | `EmployerInput` | `201 Employer` |
| `PUT /api/admin/employers/{id}` | `EmployerInput` | `Employer` |
| `PUT /api/admin/employers/{id}/internal-notes` | `{notes?}` | `204` |
| `POST /api/admin/employers/{id}/archive` | — | `204` |
| `GET /api/admin/employers/{id}/contacts` | — | `Contact[]` |
| `POST /api/admin/employers/{id}/contacts` | `ContactInput` | `201 Contact` |
| `PUT /api/admin/employers/{id}/contacts/{contactId}` | `ContactInput` | `Contact` |
| `PUT /api/admin/employers/{id}/default-contact/{contactId}` | — | `204` |

- `EmployerInput = {name, workplaceTypeId?, locationId?, websiteUrl?, workplaceType?, city?, country?}`. Use catalog IDs for new selections. Employer locations can be a city or country. The text fields support legacy labels. Websites use absolute HTTP(S) URLs.
- `Employer = {id, name, workplaceType, city, country, archived, defaultContactId, websiteUrl, internalNotes, workplaceTypeId, locationId}`. Optional values can be null.
- `ContactInput = {name, email?, phone?}`. Supply email, phone, or both. `Contact = {id, name, email, phone}`. The first contact becomes the default. Referrals need a contact with email.
- Duplicate search compares name and any supplied location labels and includes archived records. Clear notes with `{ "notes": null }`.

## Job listings and matching catalogs

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/jobs` | Query `page`, `size` | `Page<PublicListing>` |
| `GET /api/jobs/{id}` | — | `PublicListing` |
| `GET /api/admin/job-listings` | Query `title?`, `filled?`, `employerId?`, `page`, `size` | `Page<AdminListing>` |
| `GET /api/admin/job-listings/{id}` | — | `AdminListing` |
| `POST /api/admin/job-listings` | `{employerId, listing: ListingInput}` | `201 AdminListing` |
| `PUT /api/admin/job-listings/{id}` | `ListingInput` | `AdminListing` |
| `POST /api/admin/job-listings/{id}/publish` | — | `204` |
| `POST /api/admin/job-listings/{id}/close` | — | `204` |
| `PUT /api/admin/job-listings/{id}/internal-notes` | `{notes?}` | `204` |
| `PUT /api/admin/job-listings/{id}/filled` | `{filled: boolean}` | `204` |
| `GET /api/admin/job-positions` | — | `Position[]` |
| `POST /api/admin/job-positions` | `{name}` | `201 Position` |
| `GET /api/admin/catalogs` | Query `q?`, `includeRetired=false`, `page`, `size` max 50 | `{content: CatalogEntry[], page, hasNext}` |
| `GET /api/admin/catalogs/{kind}` | Query `q?`, `parentId?`, `includeRetired=false`, `page`, `size` max 50 | `{content: CatalogEntry[], page, hasNext}` |
| `GET /api/admin/catalogs/selection` | Query `ids` (up to 100 comma-separated UUIDs) | `CatalogEntry[]` |
| `POST /api/admin/catalogs/{kind}` | `{name, parentId?}` | `201 CatalogEntry` |
| `PUT /api/admin/catalogs/{kind}/{id}` | `{name, retired: boolean}` | `CatalogEntry` |

- `Position = {id, name}`. `CatalogEntry = {id, kind, name, parentId, parentName, retired, selectable}`. A city's `parentId` is its country ID. Retired entries (and cities in retired countries) stay attached to existing records.
- `kind` is `JOB_POSITION`, `WORKPLACE_TYPE`, `COUNTRY`, `CITY`, `LANGUAGE`, or `SKILL`. Use catalog search for dropdowns. It ignores case and common local diacritics. Filter cities by `parentId`. Creating a city requires a country ID, and other kinds omit it.
- `ListingInput = {positionId, locationId?, details: ListingDetails, showEmployerName?}`. Use a city as `locationId`. Without it, supply `details.city` and `details.country`. Employer name display defaults to false.
- `ListingDetails = {title, description, headcount, city?, country?, applicationInstructions?, applicationDeadline?, startDate?, endDate?, minimumPay?, maximumPay?, currency?, payPeriod?, workingHours?, daysOff?, meals?, accommodation?}`. Headcount is a positive integer. Supply currency and pay period with any pay amount. `payPeriod` is `HOURLY`, `DAILY`, `WEEKLY`, or `MONTHLY`.
- `PublicListing = {id, employerName, position: Position, details: ListingDetails, publishedAt, acceptingApplications}`. Employer name is nullable. Use `acceptingApplications` to control the Apply button. A filled listing can remain visible.
- `AdminListing = {id, employerId, employerName, position: Position, locationId, details: ListingDetails, status, filled, showEmployerName, createdAt, publishedAt, internalNotes}`. Status is `DRAFT`, `PUBLISHED`, or `CLOSED`. Public results hide closed or expired listings and listings for archived employers.

## Applications

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/applications/positions` | Query `q?`, `page`, `size` max 50 | `Slice<Position>` |
| `POST /api/applications` | Multipart `application` JSON part and `cv` file part | `201 {id}` |
| `POST /api/applications/confirm` | `{token}` | `{id}` |
| `GET /api/admin/applications` | Query `q?` (name, email, or ID), `status?`, `listingId?`, `open?`, `page`, `size` | `Slice<Application>` |
| `GET /api/admin/applications/{id}` | — | `ApplicationDetail` |
| `GET /api/admin/applications/{id}/cv` | — | File attachment |
| `POST /api/admin/applications/{id}/reviews` | `{status?, note?, requestDetails?}` | `204` |
| `PUT /api/admin/applications/{id}/candidate` | `{candidateId?}` | `{candidateId}` |
| `POST /api/admin/applications/{id}/emails/{emailId}/retry` | — | `204` |

- Intake JSON is `{name, email, phone?, coverMessage?, listingId?, preferredPositionIds?: UUID[]}`. With a listing ID, omit preferred positions. Open applications can specify up to 20 active positions or skip the selection.
- Append the JSON as a `Blob` with type `application/json` to `FormData` under `application`, then append the file under `cv`. Let the browser set the multipart boundary. Default CV limit is 15 MB. Accepted extensions are PDF, DOC, DOCX, ODT, RTF, JPG/JPEG, PNG, WebP, and HEIC.
- A successful upload is pending email confirmation. The frontend route `/confirm-application#token=…` takes the fragment token and posts it to the confirm endpoint. Confirmation links last 24 hours. Confirmed submissions appear in the normal staff queue. Use explicit `status=PENDING_CONFIRMATION` to find pending applications.
- `Application = {id, listingId, submittedPosition, submittedListingTitle, submittedEmployerName, candidateId, name, email, phone, coverMessage, status, submittedAt}`.
- `ApplicationDetail = {application: Application, preferredPositions: Position[], reviews: ApplicationReview[], deliveries: ApplicationDelivery[], possibleCandidates: Candidate[], possibleApplications: PriorApplication[]}`.
- `ApplicationReview = {id, reviewerId, status, note, recordedAt}`. `ApplicationDelivery = {id, subject, body, status, attemptedAt}`. `Candidate = {id, name, email}`. `PriorApplication = {id, candidateId, name, submittedAt}`.
- Statuses are `PENDING_CONFIRMATION`, `NEW`, `IN_REVIEW`, `NEEDS_INFORMATION`, `APPROVED`, and `REJECTED`. For a note only, omit status. `NEEDS_INFORMATION` requires a candidate-facing `requestDetails`. To link manually, send an existing candidate ID or omit it to create a profile if none is linked.

## Candidates and questionnaires

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/admin/candidates` | Query `q?`, `position?`, `location?`, `language?`, `experience?`, `availableBy?, questionnaireStatus?`, `page`, `size` | `Slice<Candidate>` |
| `GET /api/admin/candidates/{id}` | — | `Profile` |
| `GET /api/admin/candidates/{id}/questionnaires/{formId}` | — | `QuestionnaireDetail` |
| `POST /api/admin/candidates/{id}/questionnaires/invite` | `{refreshQuestions?: UUID[], resend?: boolean}` | `204` |
| `POST /api/admin/candidates/{id}/questionnaires/{formId}/review` | `{approve: boolean, feedback?}` | `204` |
| `GET /api/admin/questionnaires/sections` | — | `Section[]` |
| `POST /api/admin/questionnaires/sections` | `SectionInput` | `201 {id}` |
| `PUT /api/admin/questionnaires/sections/{id}` | `SectionInput` | `{id}` |
| `POST /api/admin/questionnaires/sections/editor` | `{id?, section: SectionInput, questions: {id?, question: QuestionInput}[]}` | `{id}` |
| `GET /api/admin/questionnaires/sections/{id}/questions` | — | `Question[]` |
| `POST /api/admin/questionnaires/sections/{id}/questions` | `QuestionInput` | `201 {id}` |
| `PUT /api/admin/questionnaires/sections/{id}/questions/{questionId}` | `QuestionInput` | `{id}` |
| `POST /api/questionnaire/access` | `{email}` | `202`, empty |
| `GET /api/questionnaire` | Questionnaire token header | `QuestionnairePortal` |
| `GET /api/questionnaire/options/{kind}` | Token, query `q?`, `parentId?`, `page`, fixed page size 20 | `Slice<CatalogEntry>` |
| `POST /api/questionnaire/updates` | Token and `{questions: UUID[]}` | `{id}` for the open form |
| `POST /api/questionnaire/{id}/submit` | Token and `{answers: Record<UUID, string[]>}` | `204` |

- The frontend route `/questionnaire#token=…` sends the fragment token as `X-Questionnaire-Token`. These links last 30 days. The access endpoint always accepts a valid email-shaped request and only sends a link if eligible.
- Candidate `q` searches name, email, or ID. Position, location, and language filters are catalog UUIDs. `experience` is minimum years, and `availableBy` is a date. Filters use approved answers. A review requesting corrections requires feedback. An empty invite body `{}` requests missing questions.
- The questionnaire editor saves the section and supplied question changes in one transaction. Send only new or edited questions. Existing questions omitted from the request stay unchanged.
- `SectionInput = {positionId?, titleEn, titleSr, active: boolean}`. Omit the position for a common section. `Section = SectionInput + {id}`.
- `QuestionInput = {labelEn, labelSr, kind, required: boolean, sortOrder: number, active: boolean}`. `Question = QuestionInput + {id, sectionId, versionId, version, fieldKey}`. A custom question can have a null field key.
- `Profile = {candidate: Candidate, approvedAnswers: ApprovedAnswer[], questionnaires: Form[], applications: Application[], editableQuestions: Question[]}`.
- `QuestionnairePortal = {active: QuestionnaireDetail?, answers: ApprovedAnswer[], editableQuestions: Question[]}`.
- `QuestionnaireDetail = {questionnaire: Form, items: QuestionItem[]}`. `Form = {id, candidateId, applicationId, status, createdAt, submittedAt, reviewedAt, reviewerId, feedback?}`. Form status is `OPEN`, `SUBMITTED`, `APPROVED`, or `CHANGES_REQUESTED`.
- `QuestionItem = {questionId, versionId, sectionId, sectionTitleEn, sectionTitleSr, labelEn, labelSr, kind, required, answer: string[]?}`. Render and submit using the issued items and their `questionId` values. `ApprovedAnswer = {questionId, versionId, fieldKey, labelEn, labelSr, kind, answer: string[]?, approvedAt}`.

| Question kind | Value in the answer array |
| --- | --- |
| `TEXT` | One string |
| `NUMBER` | One integer string, 0–999 |
| `BOOLEAN` | `"true"` or `"false"` |
| `DATE`, `AVAILABILITY` | One date. Availability also accepts `"unsure"`. |
| `POSITIONS`, `LOCATIONS`, `LANGUAGES`, `SKILLS`, `WORKPLACE_TYPES` | Catalog UUID strings. Locations can contain country or city IDs. |
| `PAY_AMOUNT` | One nonnegative decimal string with up to two decimal places |
| `CURRENCY`, `PAY_PERIOD` | One currency code or one pay-period enum value |
| `WEEKLY_HOURS`, `WEEKLY_DAYS_OFF` | One integer string, 1–168 hours or 0–7 days |

Use `[]` to clear an optional answer. Omitting an answer retains a prefilled value if present. Approved answers remain visible until a replacement is approved.

## Matching

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/admin/candidates/{id}/matches` | Query `page`, `size` | `Slice<Recommendation>` |
| `GET /api/admin/job-listings/{id}/matches` | Query `page`, `size` | `Slice<Recommendation>` |
| `GET /api/admin/job-listings/{id}/matching-requirements` | — | `Requirements` |
| `PUT /api/admin/job-listings/{id}/matching-requirements` | `Requirements`, fields optional on write | `Requirements` |

- `Recommendation = {listingId, listingTitle, employerName, candidateId, candidateName, positionId, positionName, needsReview, score, reasons: string[]}`. The score counts confirmed matches. Display reason codes such as `POSITION_MATCH`, `PAY_UNKNOWN`, and `HOURS_MISMATCH` as translated UI labels.
- `Requirements = {weeklyHours, weeklyDaysOff, minimumExperience, requiredLanguages: UUID[], requiredSkills: UUID[]}`. Numeric limits are 1–168 hours, 0–7 days, and 0–999 years. Null means unset. Missing arrays on write become empty.

## Referrals and follow-up

| Method and route | Input | Response |
| --- | --- | --- |
| `GET /api/admin/referrals` | Query `q?`, `agentId?`, `employerId?`, `candidateId?`, `outcome?`, `attention?`, `deliveryStatus?`, `page`, `size` | `Slice<ReferralQueueItem>` |
| `POST /api/admin/referrals/inbound` | `{messageId, sender, receivedAt, body, reference?, multipleCases?}` | `Inbound` |
| `GET /api/admin/referrals/inbound` | `q?, resolved?, sort?, page, size` | `Slice<Inbound>` |
| `POST /api/admin/referrals/inbound/{id}/resolve` | `{referralId, side, status, note?, terms?}` | `204` or conflict if processed |
| `GET /api/admin/referrals/{id}` | — | `ReferralDetail` |
| `POST /api/admin/referrals` | `{applicationId, listingId, contactId?, agentId?, shareEmail?, sharePhone?, shareMessage?, summary?, allowRepeat?, requestId?}` | `201 ReferralDetail` |
| `POST /api/admin/referrals/{id}/send` | — | `204` |
| `POST /api/admin/referrals/{id}/emails/{emailId}/retry` | — | `204` |
| `POST /api/admin/referrals/{id}/reminders/{side}` | Side in path | `204` |
| `POST /api/admin/referrals/{id}/links/{side}/replace` | Side in path | `204` |
| `POST /api/admin/referrals/{id}/replies` | `{side, status, source, note?, terms?}` | `204` |
| `POST /api/admin/referrals/{id}/notes` | `{text}` | `204` |
| `PUT /api/admin/referrals/{id}/case` | `{agentId, outcome, nextAction?, reason?, confirmationDate?, startDate?, salary?, currency?, payPeriod?}` | `204` |
| `GET /api/referrals` | Referral token, query `page`, `size` | `{side, content: PortalCase[], hasNext}` |
| `GET /api/referrals/{id}/cv` | Employer referral token | File attachment |
| `POST /api/referrals/{id}/replies` | Referral token and `{status, note?, terms?}` | `204` |

The frontend route `/referrals#token=…` sends the fragment token as `X-Referral-Token`. The employer contact can download the shared CV. Each party sees their own reply. Creating a referral prepares a draft. Use the linked application CV endpoint for staff preview. After sending, retrying, or reminding, reload the detail and show recorded delivery status. A `204` only confirms that the action was handled.

- `Inbound` includes the original input plus `id, referralId?, side?, replyId?`. Until replyId is set, the assignment is only a suggestion. The path uses the internal id. Use a stable messageId for provider retries, and the outbound delivery UUID in the STAR subject tag as reference.
- `ReferralQueueItem = {id, referral: ReferralQueueRow, comparison}`. `ReferralQueueRow = {id, candidateId, candidateName, employerId, employerName, listingId, listingTitle, recipientName, agentId, outcome, sentAt, nextAction, candidateReply, employerReply, termsDiffer, deliveryStatus, needsAttention}`.
- `ReferralDetail = {referral: ReferralCase, comparison, replies: ReferralReply[], timeline: ReferralEvent[], deliveries: ReferralDelivery[], attempts: Attempt[], messages: Inbound[]}`.
- `ReferralCase = {id, candidateId, applicationId, listingId, employerId, contactId, candidateName, listingTitle, employerName, recipientName, candidateEmail, recipientEmail, sharedEmail, sharedPhone, sharedSummary, sharedMessage, agentId, sentBy, createdAt, sentAt, employerPortalId, candidatePortalId, outcome, nextAction, confirmationDate, startDate, salary, currency, payPeriod}`.
- `ReferralReply = {id, side, status, source, note, recordedBy, recordedAt, startDate, salary, currency, payPeriod}`. `ReferralEvent = {id, kind, staffId, note, outcome, nextAction, confirmationDate, startDate, salary, currency, payPeriod, recordedAt}`.
- `ReferralDelivery = {id, kind, status, requestedBy, createdAt}`. `Attempt = {id, emailId, status, staffId, attemptedAt}`. `PortalCase = {id, listingTitle, employerName, candidateName, sharedEmail, sharedPhone, sharedSummary, sharedMessage, sentAt, reply, cvAvailable, repliedAt, startDate, salary, currency, payPeriod}`. Unshared fields can be null.
- Sides are `CANDIDATE` and `EMPLOYER`. Reply statuses are `NO_CONTACT`, `CONTACT_MADE`, `IN_NEGOTIATION`, `HIRED`, and `NOT_PROCEEDING`. Staff reply sources are `EMAIL`, `PHONE`, and `OTHER`. The API records portal replies as `PORTAL`.
- Official outcomes are `OPEN`, `FOLLOW_UP_NEEDED`, `IN_NEGOTIATION`, `HIRE_CONFIRMED`, and `CLOSED_WITHOUT_PLACEMENT`. Hiring terms only apply to `HIRE_CONFIRMED`. Salary, currency, and pay period are supplied together or left unset.
- Reply comparisons are `AWAITING_BOTH`, `AWAITING_CANDIDATE`, `AWAITING_EMPLOYER`, `AGREE`, and `DISAGREE`. Delivery filter values are `DRAFT`, `PENDING`, `SENT`, and `FAILED`. Delivery kinds are `DOCUMENTS`, `CANDIDATE_LINK`, `EMPLOYER_REMINDER`, and `CANDIDATE_REMINDER`.

Referral replies accept optional `terms: {startDate?, salary?, currency?, payPeriod?}` only for HIRED. Provide all three pay fields together. Reply history returns these fields at the top level.

Automatic contact checks use CANDIDATE_CHECK and EMPLOYER_CHECK delivery kinds. System actions have null requestedBy or staffId. SKIPPED indicates that a queued check was no longer needed.

POST /api/referrals/availability accepts {"available":true} or false with the candidate referral token and CSRF header. Returns 204. PortalCase includes available and availabilityConfirmedAt. Staff referral detail exposes the same pair as availability. Null means unconfirmed.

GET /api/admin/catalogs/JOB_POSITION/{id}/related returns target IDs. PUT on the existing position accepts optional relatedPositions (up to 100 IDs). Omission retains existing rules, [] clears them. POSITION_RELATED requires review.

## Recruitment reports

Admin GET /api/admin/reports returns metric IDs, counts and applied filters. Append /{metric} for paged records with id, name and occurredAt. Optional from and to dates include the entire local day in Europe/Podgorica. Filter by agentId, employerId and positionId. Applications use submission date and any reviewer, distinct candidates use profile approval date and reviewer, and hires use official confirmation date. Other rows use the referral send date, assigned agent and latest responses. A case with a single reply counts in both replies and waiting if still open. Retries do not add referrals.

## Employer contracts

Admin GET /api/admin/contracts supports employerId, agentId, status (OUTSTANDING, OVERDUE or RETURNED), sort, page and size. POST creates a separate agreement. PUT /api/admin/contracts/{id} updates it for the same employer. Send employerId, agentId, sentDate, terms and optional dueDate and returnedDate. Each write returns the record ID.

## Agency invoices

Admin GET /api/admin/invoices returns paged content, hasNext and outstanding balances per currency across all pages for the chosen employer, regardless of the paid filter. Filters are employerId, paid, sort, page and size. POST records an existing invoice. PUT /api/admin/invoices/{id} updates it. Fields are employerId, optional referralId for a confirmed placement, number, issuedOn, positive amount (up to two decimals), currency and optional paidOn. Payment date determines status. Repeating a number for the same employer returns 409.
