<div align="center">

<img src="docs/assets/app_icon.png" alt="GoGit App Icon" width="110" height="110" />

# GoGit for Android

**A Smarter Way to Browse GitHub**

[![Google Play](https://img.shields.io/badge/Google%20Play-Download-238636?style=for-the-badge&logo=google-play&logoColor=white)](https://play.google.com/store/apps/details?id=com.jk.gogit)
[![Website](https://img.shields.io/badge/Website-jk2pr.github.io-1F6FEB?style=for-the-badge&logo=githubpages&logoColor=white)](https://jk2pr.github.io/GoGit-Android/)
[![Android CI](https://img.shields.io/github/actions/workflow/status/jk2pr/GoGit-Android/android.yml?style=for-the-badge&logo=github&label=Android%20CI)](https://github.com/jk2pr/GoGit-Android/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-8957E5?style=for-the-badge)](https://github.com/jk2pr/GoGit-Android)

<br />

<img src="docs/assets/feature_graphic.png" alt="GoGit Feature Graphic" width="100%" />

</div>

---

## Overview

**GoGit** is a fast, native Android client for GitHub built with **Jetpack Compose** and **Material 3** around GitHub Primer Dark & Light themes. Browse repositories, inspect source code and unified diffs, review pull requests, and manage issues directly from your phone.

👉 **[Download on Google Play](https://play.google.com/store/apps/details?id=com.jk.gogit)** &nbsp;•&nbsp; **[Visit Landing Page](https://jk2pr.github.io/GoGit-Android/)** &nbsp;•&nbsp; **[Privacy Policy](https://jk2pr.github.io/GoGit-Android/privacy.html)**

---

## Features

- **My Work Dashboard:** Jump directly to open issues and pull requests involving you, your repositories, and starred projects.
- **Repositories & READMEs:** Explore repository stats, branches, commits, file trees, and rendered Markdown READMEs.
- **Mobile Code Viewer:** Read repository files with crisp monospace typography, line numbers, and smooth horizontal scrolling.
- **Commits & Unified Diffs:** Inspect commit verification badges, changed file summaries, and line-by-line additions and deletions.
- **Pull Requests & Issue Tracker:** Filter open, closed, and merged PRs, view PR details and checks, and create issues with live Markdown preview, assignees, and labels.
- **GitHub Primer Dark & Light Themes:** Adaptive Material 3 color palettes for daylight and dark-mode coding sessions.
- **Secure GitHub OAuth:** Encrypted local session storage via `EncryptedSharedPreferences`.

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/01_home_dashboard.png" alt="Home Dashboard" width="210" /></td>
    <td align="center"><img src="docs/assets/screenshots/02_repository_readme.png" alt="Repositories & READMEs" width="210" /></td>
    <td align="center"><img src="docs/assets/screenshots/03_code_viewer.png" alt="Code Viewer" width="210" /></td>
    <td align="center"><img src="docs/assets/screenshots/04_commit_diffs.png" alt="Commit Diffs" width="210" /></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/05_pull_requests.png" alt="Pull Requests" width="210" /></td>
    <td align="center"><img src="docs/assets/screenshots/06_create_issue.png" alt="Create Issue" width="210" /></td>
    <td align="center"><img src="docs/assets/screenshots/07_dark_light_themes.png" alt="Dark & Light Themes" width="210" /></td>
    <td align="center"><b>Get GoGit on Android</b><br /><br /><a href="https://play.google.com/store/apps/details?id=com.jk.gogit">Google Play Store</a><br /><a href="https://jk2pr.github.io/GoGit-Android/">Product Website</a></td>
  </tr>
</table>

---

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Navigation Compose, Coil, Multiplatform Markdown Renderer
- **Architecture & DI:** MVVM, Kotlin Coroutines & StateFlow, Koin
- **Networking & Auth:** Apollo GraphQL, Ktor Client, Firebase Auth (GitHub OAuth), EncryptedSharedPreferences
- **Quality & Tooling:** Kotlin, ktlint, JUnit4, Turbine, Firebase Crashlytics, Google Play In-App Review

---

## Local Development Setup

### Prerequisites
- Android Studio (latest stable)
- JDK 21 (configured in CI) / Android SDK (`compileSdk = 37`, `minSdk = 29`)

### Setup Steps
1. **Clone the repository:**
   ```bash
   git clone https://github.com/jk2pr/GoGit-Android.git
   ```
2. **Add Firebase configuration:**
   - Create or open your project in the [Firebase Console](https://console.firebase.google.com/).
   - Enable **GitHub** as a Sign-in provider under **Authentication**.
   - Download `google-services.json` for `com.jk.gogit` and place it at `app/google-services.json`.
3. **Optional release signing:**
   - Add a `keystore.properties` file at the project root for release builds (ignored from Git).
4. **Build & run tests:**
   ```bash
   ./gradlew :app:ktlintCheck :app:testDebugUnitTest :app:assembleDebug
   ```

---

## Contributing

Contributions are welcome!

1. Fork the repository
2. Create your feature branch (`git checkout -b feat/my-feature`)
3. Run `./gradlew :app:ktlintCheck :app:testDebugUnitTest`
4. Commit your changes and open a Pull Request

---

## License

This project is licensed under the **MIT License**.
