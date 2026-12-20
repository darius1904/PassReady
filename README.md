# PassReady

PassReady helps travellers check entry requirements for their passport. Pick a destination to see visa options, stay limits, entry forms and official links, or explore a colour-coded world map.

## Try the Android demo

[Download the demo APK](https://github.com/darius1904/PassReady/releases/tag/v1.0-demo) for Android 12 or later. Open **Sources**, choose a passport and destination, then check **Map → Sources** to compare destinations. Grey countries have no matching data.

The demo uses bundled policies for 122 destinations. It has no RapidAPI key or working Firebase connection. Live checks, sign-in, cloud updates and suggestions require a configured build. Always confirm current requirements with the destination's authorities before travelling.

## How it works

- **Visa check** queries Travel Buddy through RapidAPI for one destination or a whole passport. Results distinguish visa-free travel, eTA, eVisa, visa on arrival and visa required.
- **Sources** reads curated policies from Firestore and falls back to local data. A destination can offer several entry options.
- **Map** displays either dataset. The optional location button uses approximate location to preselect a country. Check that it matches your passport.
- **Profile** lets travellers suggest corrections and track their status. Admins can review suggestions and edit policies in **More**.

## Explore the source

| Question | Start here |
| --- | --- |
| Which rules are bundled with the demo? | [Visa policies](app/src/main/assets/visa_policies.json) |
| How are countries drawn? | [World map data](app/src/main/assets/world_map.json) and [map tests](app/src/test/java/com/example/passready/data/map/WorldMapTest.kt) |
| How are policy changes checked? | [Policy editing tests](app/src/test/java/com/example/passready/data/sources/PolicyEditingTest.kt) and [suggestion tests](app/src/test/java/com/example/passready/data/suggestions/SuggestionsTest.kt) |

## Build from source

1. Open the project in Android Studio with Android SDK 37. The Gradle wrapper requests a Java 25 daemon.
2. Register `com.example.passready` in your own Firebase project and place its `google-services.json` in `app/`. The Google Services plugin requires this file.
3. For cloud features, enable anonymous and email/password authentication, create the admin account and configure Firestore. Review the [project overview](PROJECT_OVERVIEW.md) section 8 for the data model and example rules. Restrict writes to authorised administrators and test your rules before deploying.
4. For live visa checks, add `RAPIDAPI_KEY=your_key_here` to the root `local.properties`. Leave it out for public builds. Gradle embeds the value in the APK.
5. Run `.\gradlew.bat testDebugUnitTest assembleDebug` on Windows or `./gradlew testDebugUnitTest assembleDebug` on macOS and Linux. The APK appears in `app/build/outputs/apk/debug/`.

The app uses Kotlin, Jetpack Compose, Material 3, Hilt, StateFlow and Retrofit. The [project overview](PROJECT_OVERVIEW.md) and [development log](DEVELOPMENT_LOG.md) describe the implementation history. Some earlier sections describe Firestore and suggestions as planned. Both are now implemented.
