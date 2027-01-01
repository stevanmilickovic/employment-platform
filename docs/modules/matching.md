# Matching

## Version 0.1

Staff can request opening recommendations for a candidate or candidate recommendations for an opening. Both endpoints use the same rules. Recommendations carry reason codes and indicate when a result needs review. Staff decide which results to use. Matching does not send documents.

A candidate needs a reviewed questionnaire and approved answers to all required common questions and the active questions for the relevant role. Optional role questions can be left blank in a reviewed questionnaire. A pending questionnaire for a different role does not remove eligibility for an already approved role. Position matching uses approved preferences and applications. Staff can edit a job position in Catalogs and select other jobs to suggest to candidates for that position. These rules start empty, work in one direction and do not chain. Exact matches take precedence. Related roles require review and the same approved answers for the target role. Eligible openings are published, unfilled, within their application deadline, and attached to an active employer.

## Workbook rules

- An approved city preference matches that city, and a country preference covers cities in that country. Leaving location preferences blank does not restrict the search.
- Compare candidate minimum pay with listing maximum pay only when currency and pay period agree. Pay below a directly comparable minimum excludes the pair.
- Compare maximum weekly hours and minimum weekly days off with the structured listing terms. A known mismatch excludes the pair when the candidate marked the preference as required. The same rule applies to location.
- Use workplace type and availability to explain how well a listing fits. An explicit listing experience, language, or skill requirement excludes a known mismatch. An unknown value or unmet preference remains visible for staff review.
- Keep free-text pay and schedule answers. If there is text without comparable structured terms, mark it for review. Existing approved answers do not expire or require automatic reapproval.

Results without review flags appear first, followed by the number of matching criteria and a stable tie-breaker. The score counts confirmed matches. It does not represent a probability.

## Admin API

Use `GET /api/admin/candidates/{id}/matches` for openings and `GET /api/admin/job-listings/{id}/matches` for candidates. Both accept `page` and `size`. Staff can view or edit structured weekly hours, weekly days off, minimum experience, and required language and skill IDs under `/api/admin/job-listings/{id}/matching-requirements`. Structured candidate fields are available in the editable bilingual common questionnaire. Staff can request them for an existing profile when needed.

Pay conversion remains outside scope.

Both directions include employer names, reasons and review flags. Staff can prepare multiple saved drafts, review each recipient and confirm the selected cases together. Each preparation uses a stable UUID for retries. Removing a case from the selection leaves its draft in the queue. Successful sends leave the selection. Check the case history after an interrupted request.
