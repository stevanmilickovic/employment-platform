# Applications

## Version 0.1

A visitor can fill out either application type without signing in. The application stays pending until they confirm their email. Confirmation creates or reuses a passwordless applicant account and links the application to its candidate profile. Full name, email, and one CV are required. Phone and cover message are optional. An open application can select active catalog positions or leave them empty, including when the preferred position is absent. A job-specific application records the listing, employer name, and position as submitted. Filled listings can stay visible but cannot receive applications. Closed and expired listings and listings of archived employers cannot receive them either.

Staff can filter applications by listing, type, and review status, download CVs, and record decisions or internal notes. The detail view flags likely related applications and candidate profiles by email or normalized phone. Staff confirm links or create a minimal candidate record. Each application retains its own documents and history.

The confirmation request is sent after intake is saved. The receipt goes out after the candidate confirms their email. Requests for information are sent after the review transaction commits. An information request requires a separate candidate-facing explanation and asks the candidate to reply with their application reference. Staff can see email status and retry pending or failed messages. Rejection is recorded without an automatic rejection email. After staff approve a linked application, the questionnaire module sends an invitation if answers are missing.

## API and deployment

- Public position search is available at `GET /api/applications/positions`. Quick application loads all pages, shows six options initially and lets visitors expand the list or filter by name without accents. Up to 20 selections remain visible across searches.
- Submit with `POST /api/applications` using the JSON multipart part `application`, the file part `cv`, and the CSRF token from `GET /api/auth/csrf`.
- Staff review, CV downloads, candidate linking, and email retries are under `/api/admin/applications`.
- CVs are stored in a private PostgreSQL table. Downloads are attachments available only to admins. The defaults accept PDF, DOC, DOCX, ODT, RTF, JPEG, PNG, WebP, and HEIC, with a 15 MB limit. Configure `app.applications.cv.max-size`, `app.applications.cv.extensions`, and `app.applications.max-request-size` together if changing upload limits. The enabled extension list selects from the validators implemented by the backend.
- Configure `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `APP_MAIL_FROM`, and any SMTP credentials and TLS flags required by the provider. Messages that could not be sent remain visible for staff retry.

## Later decisions

Confirm whether some ads should route submissions directly to employers, whether applicants need a secure document supplementation link, and whether to notify candidates automatically when rejected.
