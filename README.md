# MEDICA360 (v1.0.0 — Personal Bedside Clinical Companion)

Offline-first, doctor-crafted Android app for Indian OPD, Ward, Pediatric, OBG, and ER/ICU practice.

## How to Build Your Signed Release APK (GitHub Actions — Zero PC Setup)
1. Create a new **private** repository on GitHub (e.g., `MEDICA360`).
2. Upload all files inside this folder (including the `.github` folder and `app/medica360-signing.jks`).
3. Open the **Actions** tab on GitHub — the workflow automatically runs all clinical calculator unit tests (`gradle testDebugUnitTest`) and builds your signed APK (`MEDICA360-v1.0.0-Release-APK`).
4. Download and install the APK on your Android phone. All future versions using the same `app/medica360-signing.jks` will update seamlessly in place without losing your saved drugs or notes.
