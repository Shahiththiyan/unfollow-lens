# UnfollowLens 🔍

**UnfollowLens** is a fast, 100% offline-first Android app built in **Kotlin** and **Jetpack Compose (Material 3)** that imports your official Instagram Data Export `.zip` file locally on-device and shows which accounts you follow do not follow you back.

> **Strict Privacy Guarantee:** `AndroidManifest.xml` does **not** declare `android.permission.INTERNET`. You never sign in with your Instagram credentials, and your data never leaves your phone.

---

## 📥 Download

**[⬇️ Download the latest APK](https://github.com/Shahiththiyan/unfollow-lens/releases/latest)** (Android 8.0+)

1. Open the link on your Android phone and download `UnfollowLens-v*.apk`.
2. Tap the file and allow **Install unknown apps** when prompted.
3. Follow the in-app 6-step guide to export your Instagram data, then pick the downloaded `.zip`.

> The APK is signed with the project's own release key. Because it's installed from outside the Play Store, Android may ask you to allow **Install unknown apps** and Play Protect may offer to scan it—this is normal for sideloaded apps.

---

## ✨ Features

- **Direct `.zip` Import (`OpenDocument`):** Pick the original Instagram export `.zip` straight from your `Downloads` folder—no manual unzipping needed.
- **Beginner-Friendly 6-Step In-App Guide:** Clear step-by-step instructions for requesting your data in Meta Accounts Center (*Followers and following only* • *All time* • *JSON or HTML*), plus a one-tap shortcut to open Instagram.
- **Supports Both JSON & HTML Exports (Classic + 2025–2026 Schemas):**
  - **JSON:** Supports classic root arrays (`string_list_data[0].value`) and newer `relationships_following` wrapper objects (`title` + `/_u/{username}` `href`), including Meta's Latin-1 byte-escaped UTF-8 string decoding.
  - **HTML:** Supports classic and 2025–2026 `followers_*.html` / `following.html` cards with follow timestamps and HTML entity decoding.
  - Automatically merges multi-part `followers_1`, `followers_2`, … files, normalizes usernames (`trim().lowercase()`), and ignores Threads data and `following_hashtags`.
- **Material 3 Comparison Dashboard (120Hz Smooth Scrolling):**
  - Summary cards for **Not Following Back**, **Following**, **Followers**, **Mutuals**, and **Fans**.
  - Instant search + sorting (**A → Z**, **Z → A**, **Newest first**, **Oldest first**).
  - Persistent **Ignored / Whitelist** tab (with Undo snackbar) so brands and creators you intentionally follow stay hidden across future imports.
  - Tap any row to open `https://www.instagram.com/{username}/` directly in the Instagram app.
- **Snapshot History & Unfollower Diffs (Room Database):**
  - Saves every imported snapshot locally in Room and calculates **New Unfollowers** and **New Followers** compared with your previous snapshot.

---

## 🛠️ Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material 3, Custom lightweight `ImageVector` icons, Compose ART Baseline Profiles
- **Architecture:** MVVM + Repository, Kotlin Coroutines & `StateFlow`
- **Local Storage:** Room (`snapshots`, `snapshot_accounts`, `whitelisted_accounts`) via KSP
- **Parsing:** `kotlinx.serialization` + streaming `java.util.zip.ZipInputStream` (zero third-party ZIP or HTML parser bloat)

---

## 🚀 Build & Run

`gradle.properties` is tuned for low-memory development machines (`-Xmx2048m`, single-daemon, non-parallel workers).

```powershell
# 1. Run local JVM unit tests (JSON, HTML, ZIP edge cases, and diff calculator)
.\gradlew.bat testDebugUnitTest

# 2. Build debug APK
.\gradlew.bat assembleDebug

# 3. Build release APK
#    Signed with your own key if keystore.properties exists (see below), otherwise the debug key
.\gradlew.bat assembleRelease

# 4. Install onto a connected Android device via ADB
adb install -r app\build\outputs\apk\release\app-release.apk
```

### Release signing

Create a `keystore.properties` file in the project root (it's gitignored—never commit it or your `.jks`):

```properties
storeFile=C:\\path\\to\\your-release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```
