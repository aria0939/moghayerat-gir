# 4.0.0-alpha01 — experimental safety bootstrap

Not a production upgrade. Application ID is com.damdarangha.moghayerat.alpha, separate from the existing installed app. No production data is migrated. Use dummy data only. Main remains unchanged.

Implemented: fail-closed missing migrations; transactional Room backup/restore with emergency snapshot, all four Room tables and structural validation; transactional stats and audit insertion; shared closing variance arithmetic; autosave preference and error handling; checked overflow; regression tests. Settings backup, independent finalized stages, warehouse model, UI/dashboard, weekly/monthly reports, and production migration verification remain outstanding. Prior standalone math tests passed; Android tests/build must pass before publishing.

Release is an experimental prerelease only, never the latest stable release.

## Alpha03
Lightweight navigation and restored tab state; schema 9 with independent stage locks; rolling 1/7/30-day analytics, historical audit view and real XLSX/PDF export. Existing workflows are used as independent inventory scopes, not a separate warehouse hierarchy. Instrumented migration, device performance and production upgrade remain unverified.

## Alpha04
Adds separate warehouse records and warehouse-scoped workflows/analytics, non-destructive schema 10 migration, backup format 3 with warehouses and settings, validated external JSON import. Existing workflows remain in the main warehouse. DataStore preferences are restored after the transactional database restore, so a separate settings failure is explicitly reported. Full historical migration/device tests remain required.

## Alpha05
Selected business date is now shared by the product list and entry route. Dirty drafts are flushed on back navigation and backgrounding; when autosave is off, leaving requires save/discard choice. Device tests are still required.
