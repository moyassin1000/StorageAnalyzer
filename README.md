# Storage Analyzer V1.2 Build 3
Commercial-development preview, not production-ready. Native Android / Kotlin / Compose.
- User-selected folders via SAF, storage totals, categories, size/search, SHA-256 duplicates.
- Animated startup with layered icons, Arabic/English, dark/light.
- Advanced review: perceptual dHash, low-resolution/dark/low-edge suggestions, folder and social-media path summaries.
- Copy/move with digest verification, rename, create folder, ZIP creation/extraction with limits and traversal protection, sharing, favorites.
- Local image conversion/compression and video resolution export through Media3. Original files kept. Actual size reduction is not guaranteed.
- Media preview, visible launchable app statistics via optional Usage Access, application settings.
- Private recoverable backups and explicit restore/purge. Backups use space and are lost on uninstall. Default permanent deletion still requires confirmation.
- Local history, CSV/PDF summary, daily storage reminder; no background scan or mandatory login.
- Grid thumbnails, side-by-side photo comparison, EXIF metadata, folder size map, additional search filters, daily/weekly/monthly local history summaries.
- Read-only Billing catalogue and UMP privacy entry points; production purchases disabled.
- Optional AdMob sample banner and test interstitial/rewarded/native; commercial IDs, production consent, billing products, signing and store review remain outstanding.
- No MANAGE_EXTERNAL_STORAGE or QUERY_ALL_PACKAGES; results are limited to granted locations and visible apps. The system may forbid root and Download selection.
- Build CI uses JDK 17, Gradle 8.13, SDK 36; debug APK and unsigned release AAB. Build and device validation required.
- Not fully implemented: automatic whole-device scan, true area-proportional treemap, media bitrate control, system trash, persistent database via Room/DataStore, true background scan, all notification types, production consent configuration and verified purchase flow, store assets. Do not publish as final until tests pass.
