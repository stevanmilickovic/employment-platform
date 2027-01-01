# Workbook data

The 2026 workbook informs the [matching catalogs](matching-catalogs.md), reusable role questions and matching rules.

## Phase one scope

Keep the existing seeds for positions, workplace types, locations, languages and skills. Review any additional recurring values against existing entries before adding them. Historical candidates, employers, openings, applications, referrals and invoices are outside the migration scope.

## Historical lookup

Keep the 2026 workbook separate from the live platform. The agency retains custody of its original file and limits access to staff who already have permission to consult these records. The app does not serve, synchronize or modify the file. The local copy is excluded from Git. A Git ignore rule does not restrict filesystem access.

| Staff question | Where to look in the original workbook |
| --- | --- |
| Did we work with this person before? | Search RADNICI by email or phone. Use the role sheets to check position-specific answers. Confirm identity before relying on a name match. |
| Which employers received their CV? | Filter POSLATI KAND by phone and employer. Check the send date, both statuses, agent and confirmation date. |
| What was the original offer? | Check POSLODAVCI and POSLOD POPUNJ by business name, town and contact. Compare the position, dates and terms. |
| Was the placement invoiced? | In POSLATI KAND, compare invoice date, status and amount with the placement. Salary is a separate field. |

Reports cover records in the platform only. If migration is approved later, retain source sheet and row references, flag ambiguous identities, reconcile totals by currency and test rollback with delivery disabled.
