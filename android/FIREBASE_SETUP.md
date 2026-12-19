# CloseBy — Firebase Live Setup & Sideload Guide

## Current Status (Configured & Deployed)
- **Firebase Project**: `boredlemon-couple-app`
- **Android Package Name (`applicationId`)**: `boredlemon.couple_app`
- **Config File**: `android/app/google-services.json` (compiled in via `com.google.gms.google-services`)
- **Cloud Firestore**: `(default)` Standard (`FIRESTORE_NATIVE`) database provisioned in **`asia-southeast1`** (Singapore)
- **Security Rules**: Hardened [firestore.rules](firestore.rules) deployed (default deny, 6-digit pairing lookup without listing, couple membership checks, owner-only profile/event writes, schema & bounds validation)
- **Authentication**: **Anonymous** sign-in enabled and deployed
- **Firebase MCP Server**: Configured in `C:\Users\Serenio\.gemini\antigravity\mcp_config.json` (activates automatically after restarting Antigravity)

---

## 1. Sideload the Live APK on Both Android Phones
The ready-to-install APK is located at:
`android/app/build/outputs/apk/debug/app-debug.apk`

1. Transfer `app-debug.apk` to both Android phones (USB, Drive, or `adb install -r app-debug.apk`).
2. Tap the APK to install (allow **Install unknown apps** for your file manager).
3. Add both home-screen widgets from your Android launcher:
   - **CloseBy • Distance & Battery (4×2)**
   - **CloseBy • Anniversary Countdown (2×2)**

---

## 2. Pair Both Phones (Live Sync)
1. **Phone 1**: Open CloseBy → Settings (gear icon in top-right of Room) → Choose your avatar & name → Save Profile → **Generate 6-Digit Code**.
2. **Phone 2**: Open CloseBy → Settings → Choose your avatar & name → Save Profile → Enter the 6-digit code → **Join**.
3. Once paired, Demo Mode switches off automatically and both phones sync in real time through Firestore (fridge note, statuses, poke/heart reactions, milestones, battery, and GPS location).

---

## 3. Android Permissions Checklist (Both Phones)
For reliable 15-minute background updates, low-battery alerts (`<= 20%`), and fresh widgets:
- **Location**: Settings → Apps → CloseBy → Permissions → Location → **Allow all the time** (+ Use precise location).
- **Notifications**: Allow notifications so Poke, Heart, Low Battery, and Anniversary alerts appear.
- **Battery**: Open **Us → Battery Settings** inside the app and set CloseBy to **Unrestricted**.

---

## 4. Re-deploying Rules or Rebuilding Later
From `android/`:
```powershell
# Deploy updated Firestore rules
npx -y firebase-tools@latest deploy --only firestore:rules --project boredlemon-couple-app

# Rebuild debug APK
$env:JAVA_HOME="C:\Users\Serenio\.jdks\corretto-17.0.4.1"
.\gradlew.bat testDebugUnitTest assembleDebug
```
