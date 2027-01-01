# Employers

Agency staff create and maintain employer records and contacts. Record the workplace or business name, type, location, contact person, phone, and email for candidate referrals. An employer can have multiple openings and a history of candidates referred for each opening.

The workbook's `POSLODAVCI` and `POSLOD POPUNJ` sheets combine employer details with position, headcount, working conditions, and whether an ad was published. The application keeps staffing needs and working conditions on the relevant opening.

## Version 0.1

Administrators can create, view, update, search, and archive employers. Each employer has an internal ID. Name is required. Staff can select a workplace type and a city or country from the matching catalogs. Existing unmatched text stays visible until staff replace it with a catalog selection. Possible duplicates can be checked by name and, when supplied, city and country. The check includes archived records and leaves the decision to staff. Staff can save an optional employer website as an HTTP or HTTPS URL and record internal notes. Notes are editable separately from employer details and visible only to administrators.

An employer may have multiple contacts. A contact requires a name and either email or phone. The first contact becomes the default, and staff can select another contact belonging to the same employer. Archived employers and contacts stay readable, with archived employers listed through a separate search filter. Archived records are read-only.

## Open decisions

Confirm whether to support multiple sites per employer and whether a referral recipient can vary by opening. Contract tracking, agreed commercial terms, and invoicing appear in the sources as possible extensions. Confirm release scope separately.

The staff detail view links contacts to paginated opening and referral histories scoped by employer ID. Candidate detail uses the corresponding candidate ID for referrals.

Staff can copy or call application and employer contact numbers. WhatsApp and Viber shortcuts require an explicit international prefix (+ or 00). No message or case details are passed to either app.

Staff manually record contract dispatch and signed return dates, the assigned agent, terms and an optional deadline. A missing return is overdue the day after the agreed deadline in Montenegro. Record a renewal as a new agreement. No document or message is sent.

The invoice register records manually issued fees. Only staff administrators can enter and edit them. It neither generates bills nor contacts employers. Payment dates mark full settlement. No salary is copied as an agency fee. Totals are grouped by currency. The register does not handle partial payments or foreign exchange.
