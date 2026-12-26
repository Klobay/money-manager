# Money Manager

Offline-first Android money manager built around Money Envelopes (allocations): money received from someone for specific purchases, tracked against the expenses made from it.

## Status

| Area | State |
|---|---|
| `:domain` engines: allocations, ledger, debts, budgets, goals, people, periods, formatting, currency conversion, transaction filter/search, daily/calendar/trend/category insights, default categories | Done. Compiled, 56 unit tests passing on a JVM |
| Backup format: JSON with SHA-256 checksum, version check, reference validation | Done and tested (round trip preserves balances) |
| Excel export (`.xlsx` writer + report builder) | Done. Opened with openpyxl and LibreOffice |
| `:app` Room schema, DAOs, repository (atomic multi-record writes, idempotent inserts, snapshot/restore with rollback), default category/account seeding | Written, **not compiled** |
| `:app` UI: allocations (create, list, detail, add expense with overspend confirm, add money, complete / return / transfer, archive, delete), quick income/expense entry, transactions list with search and daily subtotals, Export to Excel screen (Storage Access Framework), Backup and restore screen, Settings (theme, default currency via DataStore), first-run onboarding and feature tour | Written, **Android module not compiled or run** |
| `:app` People, Debts (create, repay/receive, overpay guard, history, filters, archive), Budgets (weekly/monthly/custom, thresholds, entrusted excluded by default), Goals (contribute, withdraw, pause, complete, archive), Reports (month summary, category share, month-over-month, 6-month trend), Categories (add, reorder, archive, icon and colour) | Written, **not compiled or run** |
| Not built | Calendar/monthly/total views, filter UI beyond search, notes UI, accounts management, edit screens for debts/budgets/goals, person detail screen, app lock, receipts, reminders, exchange-rate UI; localization remains partial |

## Build

Open the folder in Android Studio (JDK 17), let Gradle sync, run the `app` configuration. Dependency versions are pinned from memory and have not been resolved; bump them if sync complains.

Domain tests only (no Android needed): `./gradlew :domain:test` (generate a wrapper first with `gradle wrapper`).

## Architecture

- `:domain` is pure Kotlin/JVM: no Android classes, `BigDecimal` for all money, `LocalDate`/`LocalDateTime` for time. Everything displayed is derived from transactions.
- `:app` holds Room entities (amounts stored as plain-decimal strings, dates as ISO strings), DAOs, `FinanceRepository` (multi-record writes in Room transactions, idempotent inserts by client-generated UUID), and Compose UI.
- Excel is written by a small dependency-free OOXML writer instead of Apache POI: POI is heavy and awkward on Android, and this keeps the export testable on a plain JVM.

## First-run experience and visual direction

- New installs see a guided welcome and setup flow for language, default currency, Home balance currencies, and bottom-bar shortcuts, followed by short tours of Quick labels, Categories, Excel export, and backup/restore.
- The walkthrough saves preferences to the existing DataStore settings and does not alter financial records. Existing installs with saved settings or user data bypass it.
- The refreshed UI uses a charcoal/navy dark theme with mint accents by default, layered rounded cards, and retains the selectable light theme and accent colors.
- Backup files are not encrypted; the onboarding and backup screens warn users to store exported files privately.

## Financial rules

- Allocation original amount is stored once and never overwritten. `remaining = original + funding + transfers in − spent − returned − transfers out`.
- Allocation kind decides behaviour. `PERSONAL_INCOME` counts as income and its spending is personal spending. `ENTRUSTED` and `REIMBURSEMENT` never touch personal income/expenses. `BORROWED`/`OTHER` money is personal cash but not income.
- Returns and transfers between allocations are separate transaction types, never expenses. Account transfers and debt principal movements affect neither income nor expenses.
- Refund reduces spending (net of the original expense).
- Available balance is per currency: personal income and personal allocations' remaining, plus debt borrowed/repayments received, minus personal expenses, repayments, money lent and goal contributions (earmarked).
- Currencies are never added together. Every total is a per-currency map. No conversion is implemented.
- Date filters use the transaction's own local date, inclusive on both ends. Weeks start Monday.

## Known limitations

- Debt interest rate is stored but not applied.
- Transfers between a personal and an entrusted allocation affect cash only through each allocation's remaining balance.
- Amount formatting uses fixed `en-US` grouping.
- Excel summary uses calculated values rather than live formulas.
