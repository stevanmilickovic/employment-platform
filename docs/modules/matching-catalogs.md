# Matching catalogs

Use shared, administrator-managed values for job positions, locations, workplace types, languages, and skills. A candidate can have multiple positions, including a primary and secondary preference. An opening can use these same catalogs for classification and requirements.

Database migrations define catalog tables and relationships. Staff can add values as the agency expands. Store pay, availability dates, experience, hours, and days-off requirements as typed fields on the candidate or opening where they apply. Vocabulary such as the role-specific technical skills in the workbook can belong to catalogs. Questionnaire prompts and their answers belong to the questionnaire workflow.

## Version 0.1

The initial catalogs are seeded with reviewed workbook values for job positions, workplace types, countries, cities, languages, and skills. Administrators can add, rename, retire, or restore an entry. Names are unique without regard to case within a catalog, or within a country for cities. Renaming preserves the ID. A retired entry remains linked to existing records. Retiring a country also removes its cities from new selections.

The admin frontend can search with `GET /api/admin/catalogs/{kind}?q=...`. Searches ignore case and common local diacritics, support paging, and omit retired entries by default. Pass `parentId` to filter cities by country or `includeRetired=true` to manage retired values. Supported kinds are `JOB_POSITION`, `WORKPLACE_TYPE`, `COUNTRY`, `CITY`, `LANGUAGE`, and `SKILL`.

Employers can select a workplace type and either a country or a city. Listings can select a city independently of the employer. The migration links existing text where it matches a seeded value exactly apart from capitalization and surrounding spaces. Unmatched text remains readable and can be replaced with a catalog selection by staff.

## Open decisions

Confirm any additional aliases or duplicate merges with staff. Language proficiency and role-specific candidate answers will be defined with questionnaires and matching.
