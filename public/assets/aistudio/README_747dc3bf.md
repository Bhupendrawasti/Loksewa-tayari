# Hamro Loksewa

Offline-first Android exam-preparation app starter built with Kotlin, Jetpack Compose, Material 3, MVVM, Room, DataStore, Retrofit/Moshi and WorkManager.

**Tagline:** Learn Today, Lead Tomorrow  
**Languages:** English + Nepali-ready (UI strings are centralized; add translations in `values-ne/strings.xml`).

## Open
1. Open this folder in Android Studio (Ladybug or newer).
2. Use JDK 17 and Android Gradle Plugin 8.7.3.
3. Let Gradle sync, then run the `app` configuration on Android 8.0+.

## Configure remote content
Edit `app/src/main/java/com/bhupendra/hamroloksewa/data/ContentApi.kt` and `SyncWorker.kt`.
The demo app seeds Room with local sample content. The sync worker is scheduled every 6 hours and is safe to run without a configured feed; configure your own Blogger base URL/feed endpoint before publishing.

## Included
- Material 3 light/dark/system theme persisted in DataStore
- Four-tab navigation: Home, Subjects, Bookmarks, Settings
- Room entities/DAOs for notes, MCQs, current affairs, riddles, bookmarks and reading history
- Offline sample data seeding and repository
- Retrofit + Moshi API boundary and HTML cleanup/image extraction utility
- WorkManager periodic sync (connected network constraint)
- Home, subject list/detail, note reader, quiz, current affairs, riddles, search, bookmarks and settings UI
- Native HTML reader and optional WebView reader mode
- Share intent, bookmark toggle, font-size setting, quiz timer and score/review

## Production checklist
This is a runnable foundation, not a claim of store-release certification. Before release:
- Replace sample content with reviewed/licensed Loksewa materials and configure your feeds/API.
- Add proper Nepali translations, privacy policy, app icon artwork, legal notices and publisher details.
- Add automated unit/UI tests, accessibility checks, crash reporting (with consent), analytics policy, backup policy and release signing.
- Validate feed terms, pagination, image hotlink rules, rate limits and Blogger response formats.
- Add robust migration tests and device testing for Android 8–15.
