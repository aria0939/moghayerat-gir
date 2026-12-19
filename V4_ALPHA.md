# 4.0.0-alpha06 — experimental prerelease

Separate application ID: com.damdarangha.moghayerat.alpha. Not a production update. Use test data; the existing production APK is not replaced. Debug signing keys may vary by CI runner; export a backup before replacing a previous alpha. Do not uninstall production data.

## Implemented
- Reduced navigation transitions and preserved tab state, single-tap navigation, lazy home list, batched reactive dashboard loading and date selection.
- Non-destructive schema 8→9→10→11 migrations, default warehouse, scoped workflow uniqueness and warehouse-aware product creation.
- Independent start/end locking, transactional saves, common closing-variance arithmetic, audit on edit/unlock/delete, draft flush on navigation.
- Backup v3 includes all five Room tables and DataStore preferences, validates imported JSON, creates a pre-restore snapshot, supports older formats conservatively. Preferences restore separately from the Room transaction.
- 1/7/30-day analytics with warehouse/date filters, RTL XLSX summary/detail worksheets, paginated PDF, and audit history.
- Unit regression tests; Android migration and stage-isolation tests included and compiled by CI, not executed unless run on an emulator/device.

## Release gate and limitations
This alpha is published only after CI unit tests and APK compilation pass. Instrumented tests, real-device frame timing and a signed in-place production update remain unverified. Missing legacy migrations before DB 6 fail closed rather than wipe data. No claim of guaranteed lossless production migration. Full calendar-week/month reports beyond rolling windows, secure encrypted backups, and complete redesign of every legacy screen are not part of this alpha. Do not merge main.
