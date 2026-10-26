# Voice to Docs

A small Android gift: sign in with **your own Google account**. Home is the day list — yesterday’s recordings and a few email summaries, plus what’s first today. Recordings never require searching Drive.

Tap **Record a note**, speak, and the app writes a Google Doc (full transcript in the spoken language, executive summary in English or Spanish). The **main points** also appear on Home so a bunch of voice notes stay in one place.

The app never sends email and does not write Calendar.

There is no Apps Script backend. Processing runs on the phone with Gemini (`gemini-3.6-flash`).

## What you need

- Android Studio (or the Android SDK) and JDK 17+
- A Google Cloud project you control, with Drive, Docs, Gmail, Calendar, and Generative Language APIs enabled
- A Gemini API key from [Google AI Studio](https://aistudio.google.com/apikey)
- A phone or emulator with Google Play (Sign-In needs Play services)

## First run on Ian’s own phone (Connecticut)

`assembleDebug` is only for Ian’s phone or an emulator. A debug-signed APK is not something to send to Kentucky. The debug keystore is public.

1. Clone the repo and open it in Android Studio (or use `./gradlew`).
2. Copy secrets (never commit `local.properties` or `keystore.properties`):

```bash
cp local.properties.example local.properties
```

Keep Android Studio’s `sdk.dir=...` line. Fill in:

```
GEMINI_API_KEY=your_gemini_api_key_here
WEB_CLIENT_ID=YOUR_WEB_CLIENT_ID.apps.googleusercontent.com
```

Use the real **Web application** client ID from Cloud Console. Do not put a client secret in this file. The Android OAuth client is not a string in the app. Cloud Console binds it to package `com.voicetodocs.cos` plus the signing certificate SHA-1.

`GEMINI_API_KEY` is compiled into the APK (`BuildConfig`). Anyone who has the APK can read it. That fails the security gate for her phone. See below.

3. OAuth for a debug build: add this machine’s **debug** SHA-1 to the Android client. Consent screen is External / Testing. Add only the Google account that will sign in as a test user.
4. Run `./gradlew assembleDebug testDebugUnitTest` (or Run in Android Studio).
5. Choose **English** or **Español**. Sign in with the account that owns the Drive, Gmail, and Calendar you want.
6. Grant Drive / Docs / Gmail read / Calendar read. The app creates a `Voice notes` folder and one Google Doc on **that** account (`drive.file` — it cannot see the rest of Drive).
7. Home shows **Yesterday** (recordings with main points + 2–3 primary inbox summaries) and **What’s first today** (next calendar item + anything still open).
8. Tap **Choose people**. The list starts empty — type 4–5 email addresses yourself. Allow notifications in plain language if asked.
9. About every 30 minutes, 7am–9pm America/New_York, all week, the app checks **those** senders with her Gmail token. If nothing new, no notification. If there is new mail, Gemini pulls main points (same in-app key), Home shows one digest, and the phone fires **one** notification.
10. Tap **Record a note**. Use the large button, speak, tap **Stop**. Status stays on screen. If Gemini, Drive, Gmail, calendar, or the digest fails, the error stays with **Try again**.

## Release APK for her phone (Kentucky)

She will not use Android Studio or a USB cable. Ian builds a release-signed APK in Connecticut and sends that file. Do not send it while the security gate below is NO.

1. Create a keystore on Ian’s machine and keep the file offline. Losing it means she has to uninstall before a later build will install. Do not commit the keystore.

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias voicetodocs \
  -keyalg RSA -keysize 2048 -validity 10000
```

2. Copy `keystore.properties.example` to `keystore.properties` and set `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Those four names are required. The repo does not contain their values.
3. `./gradlew assembleRelease` writes `app/build/outputs/apk/release/app-release.apk` when `keystore.properties` is present and the APK is signed. Without that file the task still compiles, but the output is `app-release-unsigned.apk`. Do not install the unsigned file.
4. Print the cert and add **SHA-1 and SHA-256** to the **Android** OAuth client (package `com.voicetodocs.cos`). Debug SHA-1 does not work for this APK.

```bash
keytool -list -v -keystore release.keystore -alias voicetodocs
```

5. Put her Google account on the OAuth consent screen as a test user before she opens the app. Enable Drive, Docs, Gmail, Calendar, and Generative Language APIs on the same Cloud project.
6. In Google Cloud Console, restrict the Gemini key to Android apps (`com.voicetodocs.cos` + this release SHA-1) and to the Generative Language API. Restriction does not remove the key from the APK.
7. Install this same signed APK on Ian’s phone first. Sign in, record one note, and confirm the Doc appears. Then send her that APK (Drive or another channel you already use). She opens it from Files or Chrome and allows that app to install unknown apps. Play Protect will warn. The phone needs Google Play services.

Upgrade installs only work if the next APK is signed with the same keystore. Bump `versionCode` when you replace an install.

## Security gate

Safe to sideload only if every item below is true for the APK you send. The Gemini key item is not true today.

| Check | What has to be true |
|---|---|
| Gemini key | The key must not be readable from the APK. `BuildConfig.GEMINI_API_KEY` does not meet this. A backend proxy would. This app does not have one. |
| OAuth | Web client ID only (public). No client secret in the repo or APK. Android client type in Cloud Console, package + release SHA-1 / SHA-256. |
| Scopes | `drive.file`, `gmail.readonly`, `calendar.readonly`. No full Drive, no `documents`, no send. |
| Network | HTTPS only, cleartext off, system CAs. No certificate pins (Google rotates those certs). |
| Signing | Release keystore from `keystore.properties`. Not the debug keystore. Not an unsigned APK. |
| R8 | `minifyEnabled` and `shrinkResources` on release. |
| Backup | Cloud backup and device-to-device transfer disabled. |
| Logs | No Logcat of tokens, mail, or transcripts. HTTP errors keep the status code only. |

## Scopes (plain language)

- Gmail read — a few important primary-inbox threads, plus mail from people she typed (no send)
- Calendar read — what is first today (no writes)
- Drive file / Docs — create the notes folder and write the Doc
- Not requested: Gmail send

## Libraries

| Need | Library |
|---|---|
| Sign in with Google | Credential Manager + `googleid` |
| Gmail / Calendar / Drive tokens | AuthorizationClient (`play-services-auth`) |
| REST | OkHttp (Drive, Docs, Gmail, Calendar, Gemini) |
| UI | Jetpack Compose + Material 3 |
| Background digest | WorkManager (30 minutes, 7am–9pm Eastern) |
| Settings | DataStore (language, Drive ids, day-list notes, people list, digest watermark) |

## Out of scope

- Apps Script
- Sending email, calendar writes, action registers, daily briefs
- Play Store / public listing
