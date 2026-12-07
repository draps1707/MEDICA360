# MEDICA360 (v1.2.0 — Personal Bedside Clinical Companion)

Offline-first, doctor-crafted Android app for Indian OPD, Ward, Pediatric, OBG, ER, and ICU practice.
Uses your permanent release keystore (`app/medica360-signing.jks`) so v1.2.0 installs directly over v1.0.0/v1.1.0 without losing your saved notes, favorites, or custom vault.

## How to Build Your Signed Release APK (GitHub Actions)
1. Replace the files in your private `MEDICA360` GitHub repository and push.
2. Open the **Actions** tab — GitHub automatically runs all clinical calculator unit tests and builds `MEDICA360-v1.2.0-Release-APK`.
3. Download and install the APK directly over your existing version.
