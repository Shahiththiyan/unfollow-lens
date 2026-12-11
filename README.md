<p align="center">
  <img src="assets/banner.svg" alt="UnfollowLens — 100% Offline Instagram Follower Analyzer" width="100%"/>
</p>

<p align="center">
  <a href="https://github.com/Shahiththiyan/unfollow-lens/releases/latest">
    <img src="https://img.shields.io/github/v/release/Shahiththiyan/unfollow-lens?style=for-the-badge&color=D81B60&label=Release" alt="Latest Release"/>
  </a>
  <a href="https://github.com/Shahiththiyan/unfollow-lens/releases">
    <img src="https://img.shields.io/github/downloads/Shahiththiyan/unfollow-lens/total?style=for-the-badge&color=4F46E5&label=Downloads" alt="Total Downloads"/>
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+"/>
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0"/>
  <img src="https://img.shields.io/badge/Internet_Permission-None-0D9488?style=for-the-badge" alt="Zero Internet Permission"/>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-334155?style=for-the-badge" alt="MIT License"/>
  </a>
</p>

<p align="center">
  <strong>Find out who doesn't follow you back on Instagram — without ever logging in or risking your account.</strong><br/>
  Import your official Instagram Data Export <code>.zip</code> (JSON or HTML) directly on your phone. Everything runs 100% offline.
</p>

<p align="center">
  <a href="https://github.com/Shahiththiyan/unfollow-lens/releases/latest">
    <img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F_Download_Latest_APK-D81B60?style=for-the-badge" alt="Download Latest APK" height="38"/>
  </a>
</p>

---

## 🔒 Why UnfollowLens?

Most Instagram "unfollower tracker" apps ask for your Instagram password, violate Meta's Terms of Service, risk getting your account locked or banned, and show intrusive ads. **UnfollowLens takes a completely different approach:**

| Capability | Typical Unfollower Apps | **UnfollowLens** |
| :--- | :---: | :---: |
| Requires Instagram password / login | ❌ Yes (Ban risk) | ✅ **Never** |
| `INTERNET` permission in manifest | ❌ Yes | ✅ **Zero (OS-enforced offline)** |
| Reads official `.zip` without unzipping | ❌ Rarely | ✅ **Yes (`ZipInputStream`)** |
| Supports **both** JSON & HTML exports | ❌ Usually JSON only | ✅ **JSON + HTML (Classic & 2025–2026)** |
| Tracks **New Unfollowers** over time | ⚠️ Paid subscription | ✅ **Free local Room snapshots** |
| Ads, trackers, or paywalls | ❌ Yes | ✅ **100% Free & Open Source** |

---

## ✨ Features

- **📦 Direct `.zip` Import (No Unzipping):** Select your original Instagram export `.zip` straight from your phone's `Downloads` folder via Android's Storage Access Framework (`OpenDocument`).
- **📄 Universal JSON & HTML Export Parser:**
  - **JSON:** Supports classic root arrays (`string_list_data[0].value`) and 2025–2026 `relationships_following` wrapper objects (`title` + `/_u/{username}` `href`), plus Meta's Latin-1 byte-escaped UTF-8 decoding.
  - **HTML:** Supports classic and 2025–2026 `followers_*.html` / `following.html` layouts with follow timestamps and HTML entity decoding.
  - Automatically merges multi-part `followers_1`, `followers_2`, … shards, normalizes usernames (`trim().lowercase()`), and ignores Threads files & `following_hashtags`.
- **📊 Smooth Material 3 Dashboard:**
  - Instant summary cards for **Not Following Back**, **Following**, **Followers**, **Mutuals**, and **Fans**.
  - Zero-lag search + sorting (**A → Z**, **Z → A**, **Newest first**, **Oldest first**).
  - Persistent **Ignored / Whitelist** tab (with Undo) so brands and creators you intentionally follow stay hidden across future imports.
  - Tap any account to open `https://www.instagram.com/{username}/` directly in the Instagram app.
- **🕒 Snapshot History & Unfollower Diffs:**
  - Every imported `.zip` is saved locally in **Room**. Import a newer `.zip` anytime to see **New Unfollowers** and **New Followers** compared with your previous snapshot.

---

## 📥 Installation

1. Open the [**Latest Release**](https://github.com/Shahiththiyan/unfollow-lens/releases/latest) on your Android phone (Android 8.0+).
2. Download **`UnfollowLens-v*.apk`** and tap it to install (allow **Install unknown apps** if prompted).
3. Follow the built-in 6-step guide inside the app to export your Instagram data, then select the downloaded `.zip`.

> **Note:** Because the APK is installed directly from GitHub rather than Google Play, Android may prompt to allow *Install unknown apps* and Play Protect may offer to scan it—this is standard for all sideloaded open-source APKs.

<details>
<summary><strong>📖 How to Export Your Instagram Data (Beginner 6-Step Guide)</strong></summary>

1. **Open Accounts Center:** Open Instagram → **Profile** → **☰ Menu** (top-right) → **Accounts Center** *(Tip: you can also type `Export` in the Search bar at the top of Settings and activity)*.
2. **Create Export:** Tap **Your information and permissions** → **Export your information** → **Create export** → choose your **Instagram profile** → **Export to device**.
3. **Select ONLY Followers & Following:** Tap **Customize information** → **Clear all** → under **Connections**, check **only "Followers and following"** → **Save** *(skips photos/videos so Meta finishes in ~5–15 minutes)*.
4. **Date Range & Format:** Set **Date range** to **All time** → **Save**. Either **JSON** *(recommended)* or **HTML** works automatically.
5. **Download the `.zip`:** Tap **Start export** (enter your password if asked). When Meta emails/notifies you (~5–15 min), return to **Export your information** and tap **Download** *(links expire after 4 days)*.
6. **Import into UnfollowLens:** Do **not** unzip the file—open **UnfollowLens**, tap **Select Downloaded .zip File**, and pick `instagram-....zip` from your `Downloads` folder.

</details>

---

## 🏗️ Architecture

```mermaid
flowchart LR
    SAF["SAF OpenDocument\n(.zip URI)"] --> ZP["InstagramZipParser\n(ZipInputStream)"]
    ZP --> JSON["InstagramJsonDecoder\n(Classic + 2025/2026)"]
    ZP --> HTML["InstagramHtmlDecoder\n(Classic + 2025/2026)"]
    JSON --> REPO["SnapshotRepository"]
    HTML --> REPO
    REPO --> ROOM[("Room Database\nsnapshots\nsnapshot_accounts\nwhitelisted_accounts")]
    ROOM --> VM["DashboardViewModel\n(StateFlow + Diffs)"]
    VM --> UI["Jetpack Compose\nMaterial 3 UI"]
```

### Tech Stack
- **Language & UI:** Kotlin 2.0, Jetpack Compose, Material 3, Custom lightweight `ImageVector` icons, Compose ART Baseline Profiles
- **State & Concurrency:** MVVM + Repository, Kotlin Coroutines & `StateFlow`, `@Immutable` UI models
- **Persistence:** Room (KSP) with chunked batch transactions
- **Parsing:** `kotlinx.serialization` + standard `java.util.zip.ZipInputStream` (zero third-party ZIP/HTML libraries)

---

## 🛠️ Build from Source

`gradle.properties` is pre-tuned for low-memory machines (`-Xmx2048m`, single daemon, non-parallel workers).

```powershell
# 1. Run local JVM unit tests (JSON, HTML, ZIP edge cases, and diff calculator)
.\gradlew.bat testDebugUnitTest

# 2. Build debug APK
.\gradlew.bat assembleDebug

# 3. Build release APK (uses keystore.properties if present, otherwise debug key)
.\gradlew.bat assembleRelease

# 4. Install onto a connected Android device via ADB
adb install -r app\build\outputs\apk\release\app-release.apk
```

<details>
<summary><strong>🔑 Release Signing Setup (Optional)</strong></summary>

Create a `keystore.properties` file in the project root (already gitignored—never commit it or your `.jks`):

```properties
storeFile=C:\\path\\to\\your-release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

</details>

---

## 📄 License

Distributed under the **MIT License**. See [LICENSE](LICENSE) for more information.
