# Commercial release checklist
1. Verify a successful Android build; install on API 26, 30, 33, 34 and 36 or representative physical devices.
2. Test with disposable files: duplicate detection, grant revocation, copy/move, restore, permanent deletion, compression, ZIP path traversal rejection and background scan constraints.
3. Create a Google Play app using the existing application ID. Create a protected GitHub environment called production-signing. Restrict to main and add approval if available.
4. Generate and back up an Android upload keystore outside the repository. Set environment secrets ANDROID_UPLOAD_KEYSTORE_BASE64, ANDROID_UPLOAD_STORE_PASSWORD, ANDROID_UPLOAD_KEY_PASSWORD, ANDROID_UPLOAD_KEY_ALIAS. Never put them into a commit. Run Sign release bundle manually only after review. This prepares a signed upload AAB, not Google Play publication.
5. AdMob: test IDs only now. Set up real app/ad-unit IDs, consent messages and privacy options, and require canRequestAds before real ad requests. Verify ads frequency and placement; no ad while deleting.
6. Billing: create storage_premium product and implement purchase verification and acknowledgment before enabling checkout; the current read-only catalogue does not sell products.
7. Run Store graphics manually to create 512px icon and 1024x500 feature PNGs from source artwork. Capture real application screenshots on a device with synthetic files and no personal data. These artwork files are not screenshots.
8. Review the photo/video permission declaration and scoped storage policy, publish privacy URL and support contact, complete Data Safety, content rating and closed testing requirements if applicable. No all-files access claimed.
