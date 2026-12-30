# Candidates and questionnaires

## Version 0.1

A confirmed applicant email creates or reuses a passwordless applicant account linked to one candidate. A candidate can have multiple applications, each with its own CV and submission history. Staff can still link applications manually for corrections and legacy records.

After approval of a linked application, the candidate receives a questionnaire link when there are missing questions. The system combines active common sections with sections for the candidate's approved application positions. An open application without a position uses common sections. A later approval for a different position adds the missing role questions without repeating questions that have already been reviewed. If a form is awaiting review, the remaining questions are offered after that review is completed.

Staff can create or edit common and position-specific sections, enter English and Serbian Latin titles and prompts, choose question types and order, and control which questions are required or active. Seeded role sections cover waiter, bartender, cook, grill cook, pizza cook, and receptionist. Question edits create new versions. An issued questionnaire keeps its original prompts, types, section labels, and required fields.

Staff review submitted forms before their answers replace the approved profile data. Staff can request corrections with a message or ask a candidate to refresh selected questions. Applicants can also select questions to update through their questionnaire link. Answers have no automatic expiry. The admin profile shows approval dates, questionnaire history, and linked applications. Staff can search by name, email, or candidate ID and filter approved answers by position, location, language, experience, and availability.

## API and deployment

- Staff build sections and questions under `/api/admin/questionnaires/sections`. Candidate search, profiles, invitation and refresh operations, and questionnaire review are under `/api/admin/candidates`.
- Applicants can request a fresh questionnaire link at `POST /api/questionnaire/access`. The questionnaire endpoint and its catalog options, update, and submission endpoints use the scoped token in the `X-Questionnaire-Token` header. Browser mutations use the existing CSRF token.
- Set `APP_PUBLIC_BASE_URL` to the frontend origin. Emailed links open the frontend’s `confirm-application` and `questionnaire` pages with the token in the URL fragment. The frontend sends it to the corresponding backend endpoint. Confirmation links last 24 hours and questionnaire links last 30 days. These limits apply to links. Approved answers do not expire.

Filter candidates by the latest questionnaire status. An open correction appears under changes requested. The candidate sees the feedback on the replacement form. Resend is available only for an open form.
