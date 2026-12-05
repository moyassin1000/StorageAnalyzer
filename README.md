# Storage Analyzer
Android V1.0 Build 1 — initial functional MVP.
Local folder scanning via Android's Storage Access Framework, storage statistics, category and size analysis, SHA-256 duplicates, search, preview/open via system apps, explicit confirmed deletion, animated startup, Arabic/English UI and optional AdMob test banner.
No all-files permission. Only user-selected accessible folders are scanned; device totals do not imply full-device scan. Deletion via the document provider may be permanent; backups are advised.
Build: JDK 17, Gradle 8.13, Android SDK 36. GitHub Actions produces debug APK and unsigned release AAB. The AAB requires production signing before Google Play upload.
Ad IDs are Google's sample IDs. Ads are off by default; consent, production IDs, privacy policy and Data Safety review are required before commercial publication.
Not yet implemented: image similarity, compression, app statistics, persistent reports, premium billing, dedicated social media analysis, native/rewarded/interstitial ads.
