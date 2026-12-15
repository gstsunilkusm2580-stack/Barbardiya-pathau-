# BARBARDIYA PATHAO (बाराबर्दिया पठाओ) — Setup & Deployment Guide

## 1. Firebase Backend Configuration (Already Provisioned)
Firebase Authentication (Google Sign-In) and Cloud Firestore are pre-configured via `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, and `firestore.rules`.

- **Project ID**: `gen-lang-client-0756729231`
- **Named Firestore Database**: `ai-studio-android-barbardi-25bd2e64-808c-4530-95cc-0fc849dda6b8`
- **Authorized Company Admin Gmail**: `gstsunilkusm2580@gmail.com`

### Deploying Updated Firestore Security Rules
```bash
firebase deploy --only firestore:rules
```

## 2. Optional Google Maps SDK API Key
The app ships with an interactive OpenStreetMap + Barabardiya Municipality polygon vector map (`BarabardiyaMapView`) and OSRM/Nominatim routing/search so mapping works immediately with zero external key setup.

If you later upgrade to the Google Maps Compose SDK:
1. Obtain a Google Maps Android API key in Google Cloud Console and enable **Maps SDK for Android**.
2. Open the **Secrets** panel in AI Studio and add `MAPS_API_KEY=<your-key>`.
3. Never hardcode API keys in Kotlin files or `local.properties`.

## 3. Barabardiya Municipality Geofencing
All pickups, drop-offs, driver availability, and ride requests are strictly validated against the Barabardiya Municipality boundary (`MunicipalityGeofence.OFFICIAL_BOUNDARY_POLYGON` on client + bounding-box coordinates in `firestore.rules`). Locations outside Barabardiya Municipality (such as Gulariya, Bansgadhi, Nepalgunj, or Kathmandu) are automatically rejected with a clear user warning.

## 4. Generating Release APK / AAB
Ensure signing credentials (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) are configured in the build environment, then run:
```bash
./gradlew :app:assembleRelease
```
Or build a debug APK for testing:
```bash
./gradlew :app:assembleDebug
```

## 5. eSewa / Khalti Digital Payment Verification & Wallets
Customers can settle rides via Cash, Wallet balance, eSewa, or Khalti:
- When a customer submits an eSewa/Khalti transaction reference (`paymentReference`), the ride enters `PENDING_VERIFICATION` and appears in the Company Admin **Finance** tab for settlement approval (`adminVerifyRidePayment`).
- Customers can also submit Wallet Top-Up or Refund requests, and Drivers can submit Earnings Withdrawal requests (`payout_requests` collection), which are atomically settled inside Firestore transactions by verified Company Admins.
- For automated live server-side eSewa/Khalti merchant webhooks in production, deploy a Firebase Cloud Function verifying the merchant secret against eSewa/Khalti transaction verification endpoints and updating `rides/{rideId}.paymentStatus = "PAID"`.

## 6. Exporting Receipts & Company Financial Reports (PDF / Excel / CSV)
All ride receipts and Company Admin financial settlement reports (`ReportExporter.kt`) are generated on-device in app cache (`cacheDir/exports/`) and shared securely via `FileProvider` (`${applicationId}.fileprovider`) with zero broad storage permissions (`READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` are not required).

## 7. Multi-Admin Governance & Audit Logs
- Initial Super Admin: `gstsunilkusm2580@gmail.com`.
- Additional staff (`OPERATOR`, `FINANCE`, `SUPPORT`, `SUPER_ADMIN`) can be authorized by an existing Super Admin in the Admin **Ops -> RBAC & Logs** section.
- Every approval, suspension, configuration edit, payout decision, and financial export writes an immutable record to `admin_audit_logs`.
