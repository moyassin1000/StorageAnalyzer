# Storage Analyzer V1.5 Build 6
Development preview for Android 8+; target SDK 36.
- Multi-folder SAF scan with duplicate detection across selected folders, identity deduplication, persisted grants and revocation.
- Optional media overview (MediaStore read permissions) and Android system trash/restore on supported Android 11+ providers with system confirmation.
- WorkManager background read-only scan of saved readable folders, configurable 6–168 hour interval, charging/battery constraints, seven-minute scan timeout. Background scans save summaries, not file lists. No automatic deletion.
- Room scan snapshots (last 180), DataStore scan and appearance preferences, configurable low-storage/findings/completion notices, manual scan completion notice, themes/accent/reduced motion.
- Existing local image review, compression, gallery, file manager, ZIP, private recoverable trash, reports, ads test controls and billing/consent preparation.
- All-files access and unrestricted application visibility deliberately not requested. MediaStore access can be partial. No private app data or system-file analysis. Google Play media permission declaration/review may be required for distribution.
- Development ads only. Real ad IDs, production consent gate, verified purchases, signing secrets, published privacy URL, Play review and on-device tests remain release gates.
- Build produces debug APK and unsigned AAB. Run unit tests and verify on actual Android devices before commercial release. 

- Language choice: device, Arabic or English; Arabic RTL, translated startup/categories/history/errors/units/date and notifications, Arabic-digit entry, Arabic CSV/PDF report output. Names/paths, MIME and system dialogs may keep their original language.
- Search history (explicit save and clear), min/max size filters, select filtered results, categorized cleanup suggestions with review.

- Redesigned quick tools dashboard, bilingual help center, icon file rows and dropdown tool navigation. Central AdMob controller for consent, adaptive banner, native, capped interstitial and optional rewarded pause. See ADMOB_SETUP.md. Release ad IDs are build-time environment variables; debug remains test-only.
