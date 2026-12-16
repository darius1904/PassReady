# PassReady: Development Log

This file records **how the app was built**, the decisions made along the way and **what comes next**. For a description of every file and class, see [`PROJECT_OVERVIEW.md`](PROJECT_OVERVIEW.md).

> The project isn't under git yet, so earlier steps have no exact dates. They are listed in the order they were built. New entries should get a date.

---

## 1. How we work

These rules were followed for every feature:

1. **One feature at a time, always runnable.** Each step ends with an app that builds and works, before the next one starts.
2. **Layered structure.** `UI (Compose) → ViewModel (StateFlow) → Repository (interface) → data source (API / assets / files)`. Hilt connects the layers.
3. **Route + Screen split.** `XxxRoute` gets the ViewModel and handles navigation. `XxxScreen` is stateless, so it can be previewed in light/dark/large-font and tested.
4. **Interfaces before implementations.** Every data source sits behind an interface (`VisaRepository`, `VisaPolicyRepository`, `LocationRepository`, …). Tests use fakes, and a source can be swapped by changing one `@Binds` line. This is what makes the Firebase plan (section 4) cheap.
5. **Test with real data, not live calls.** Real API answers are saved as fixtures (`app/src/test/resources/visa/`), and the tests never call the network.
6. **Save the API quota.** The free plan allows 120 requests a month, so every answer is cached in memory and the app works without a key everywhere except the Visa check result.
7. **Check the data, not only the code.** Wrong entries in the sources file were fixed when found (Algeria, Australia; see 2.8).
8. **Keep the docs current.** `PROJECT_OVERVIEW.md` is updated whenever a feature lands; this log records why.

---

## 2. What was built, in order

### 2.1 Home screen (Visa check tab)
- A passport picker and an optional destination, based on the "Select your main passport" card on entryconditions.com.
- **Decision:** the API key is only needed on **View requirements**. Without it a dialog explains what's missing instead of the app crashing.

### 2.2 Requirements screen (RapidAPI *Travel Buddy*)
- `POST /v2/visa/check` mapped into the app's own models (`VisaRequirement`), so the UI doesn't depend on the API's JSON.
- A coloured status card, plus eVisa/eTA link, stay length, passport validity and arrival card, each shown **only if the API returns it**.
- **Problem found:** the API uses the same blue for eVisa and visa on arrival. **Fix:** the category comes from the **rule name first**, the colour second (tested with Austria → Lebanon).

### 2.3 Passport overview
- With no destination picked, every destination for one passport is listed, grouped by status (`/v2/visa/map`).

### 2.4 Bottom bar with 5 tabs
- Visa check, Sources, **Map** (raised round button), More, Profile.
- Each tab keeps its own history (`saveState` / `restoreState`).

### 2.5 World map
- Natural Earth borders, simplified and projected to Equal Earth ahead of time, bundled as `world_map.json`. The phone does no projection work for the borders.
- Drawn on a Compose `Canvas`, with pinch-zoom, pan and a maximum zoom.
- Tiny countries get fixed-size circle markers so they can be tapped.

### 2.6 Sources tab
- Same flow as Visa check, but reads the hand-collected `visa_policies.json` with official links.
- **Decision:** a passport can be in several groups, and the app shows the **easiest option first**.
- A friendly "no data yet" screen lists the destinations that do have data.

### 2.7 Colouring the map
- **Visa API:** one cached request.
- **Sources:** works offline and leaves countries without data gray.
- A legend with counts, and tapping a country shows its status.

### 2.8 Data updates
- The sources file grew from 20 to 30 to 40 destinations.
- **Algeria** was corrected to *visa required*: visa on arrival only applies to pre-arranged tours.
- **Australia** was split into *eVisitor only* / *ETA only* / *eVisitor or ETA* through a new optional `"name"` field on groups.
- Country-name aliases were added (Czechia, Russia, Turkey, United States, …).

### 2.9 Admin panel
- Profile → Admin login (`123admin`), then the More tab becomes a CRUD editor for the sources data.
- Edits are saved to a private copy of the JSON. Writes go to a temp file first and are then renamed, so a crash can't corrupt the file, and a `Mutex` keeps saves from overlapping.
- Export through the share sheet (`FileProvider`) and "reset to original".
- New destinations in a newer bundled file are merged into an edited copy; deleted ones are not brought back.
- **Known limits:** the password is in the code, and edits exist on one phone only (lost on uninstall). Section 4 addresses both.

### 2.10 Brown theme
- Leather/coffee brown, caramel and cream, serif headings and a warm dark mode. Wallpaper colours are off so the brand stays consistent.
- The visa status colours were deliberately **left unchanged**, because they carry meaning.

### 2.11 Location pin
- Runtime permission for *approximate* location.
- The country is found on the app's own map (point-in-polygon, works offline), with Android's Geocoder as a fallback.
- If permission is denied, a message with a button that opens the app's Settings page appears.

### 2.12 App icon
- An adaptive vector icon (brown passport, gold globe, green check) plus a monochrome version for themed icons.

### 2.13 Tests
- 34 unit tests (JUnit, coroutines-test, fakes) covering API mapping, the map, the sources parser, the editor logic and the ViewModels. All pass.

---

## 3. Session log

### 2026-11-30: project requirements and the Firebase plan
- **Clarified "2 functional end-to-end flows":** two complete user journeys that go through every layer (UI → ViewModel → repository → real data source → UI), with nothing faked. The existing candidates are *Visa check via API* and *Admin edit → visible in Sources and on the map*.
- **Open question for the teacher:** whether "end-to-end" also means **automated UI tests** in `app/src/androidTest/` (Compose UI Test). There is only the template test there today.
- **Evaluated Firebase** for the app. Chosen: **Firestore** (live data) + **Authentication** (anonymous for users, email/password for admin).
- **New feature idea:** users suggest edits, the admin approves them or edits directly, and every device updates live **without an app update**.
- The plan was written into `PROJECT_OVERVIEW.md`, **section 8** (data model, flows, code changes, security rules, setup).
- Created this log.
- **No app code was changed in this session.**

### 2026-11-30 (later): Firebase setup and admin login (steps 1–2)
- **Firebase Console (done by the team):** project `passready-c70b6`, Android app `com.example.passready`, `app/google-services.json` in place.
- **Gradle:** `google-services` plugin 4.6.0, Firebase BoM, `firebase-auth`, `firebase-firestore`, `kotlinx-coroutines-play-services`.
  - **Problem:** the newest BoM (35.2.0) is compiled with Kotlin 2.4, and the project uses Kotlin 2.2.10 (`incompatible version of Kotlin … metadata is 2.4.0`).
  - **Decision:** use **BoM 34.19.0** instead of upgrading Kotlin, because a Kotlin upgrade would also drag along the Compose compiler plugin and KSP.
- **New `di/FirebaseModule.kt`:** provides `FirebaseAuth` and `FirebaseFirestore`, and binds `AdminAuth` → `FirebaseAdminAuth`.
- **Admin login moved to Firebase Authentication:**
  - New `data/admin/AdminAuth.kt` (interface + Firebase implementation + `AdminLoginException` with user-friendly messages).
  - `AdminSession.login(email, password)` is now `suspend`; the hardcoded `123admin` is gone. The login survives closing the app.
  - The login screen got an email field, a loading spinner on **Log in** and Firebase error messages; `ProfileViewModel` has a `LoginUiState`.
- **Tests:** the old `admin password` test was replaced by `AdminSessionTest` (3 tests, with a fake `AdminAuth`). All 3 pass, and the app builds.
- **Found, not fixed:** `assets/visa_policies.json` was replaced earlier the same day (70 destinations, up to India). The new file **lost the Algeria and Australia fixes** from 2.8, so 2 tests in `PolicyEditingTest` fail:
  - `draft shows the current rules…`: Algeria → Romania is *visa on arrival* again (should be *visa required*).
  - `adding a new destination…`: the test adds France, which now already exists in the file. The test needs a destination that isn't in the data.

### 2026-11-30 (later): 122-destination data with the fixes restored
- **Data:** `assets/visa_policies.json` is the 122-destination file (`122_Destinations_Visa_Policies_Guyana_Corrected.json`). This is the file that will seed Firestore (`destinations/{code}`).
- **Algeria fix restored:** the visa-on-arrival group (pre-arranged southern tours only) moved to *visa required*; its duration text explains the tour exception.
- **Australia fix restored:** the eVisitor 651 group (in `evisa`) and the ETA 601 group were replaced by three labelled `eta` groups: *eVisitor only* (12), *ETA only* (9), *eVisitor or ETA* (24). Visitor 600 (`evisa`) and New Zealand are unchanged.
- **Tests:** `VisaPoliciesTest` again checks Algeria = visa required and the three Australia labels (they had been changed to match the unfixed data). `PolicyEditingTest` adds Vietnam instead of France. **All 43 tests pass.**

### 2026-11-30 (later): Firestore live data (steps 3–5)
- **Firebase Console (done by the team):** Email/Password + Anonymous sign-in, admin user, Firestore database, `admins/{uid}`, security rules.
- **New `data/sources/CloudPolicySource.kt`:** `CloudState` (Connecting / Empty / Unavailable / Live) and `FirestorePolicySource`.
  - Collection `destinations/{code}`, one document per destination, **same field names as the JSON file**.
  - A snapshot listener (`callbackFlow`) sends every change; it runs off the main thread.
  - `save(before, after)` writes only changed destinations and deletes removed ones, in one batch.
  - **Decision:** documents are converted through `JsonElement`, so the existing `@Serializable` classes are reused instead of mapping every field by hand.
  - Offline, a save is kept by Firestore and sent later.
  - **Bug found on a real phone:** the first upload worked but showed "No internet", because the app stopped waiting after 10 s and the 122-destination upload took longer. **Fix:** the app checks the network (`ConnectivityManager`, new `ACCESS_NETWORK_STATE` permission). Offline it doesn't wait; online it waits for Firebase's answer (2-minute safety limit).
- **`VisaPolicyStore`:** uses Firebase data when it has some, otherwise the bundled file or the phone's edited copy (offline fallback). `update()` returns a `SaveResult` (`SavedToCloud`, `WaitingForInternet`, `SavedOnPhone`).
- **`VisaPolicyRepository` now returns `Flow`s** (`observeAvailableDestinations`, `observeEasiestOptionsFor`, `observeRequirement`). `LocalVisaPolicyRepository` was renamed `DefaultVisaPolicyRepository`. The Sources screens, the map's Sources colours and the admin panel update by themselves.
- **Admin panel:** new **Firebase** card with the status and an **Upload data to Firebase** button (shown while Firebase is empty). With live data, **Reset to original data** puts the bundled file back in Firebase for every phone.
- **Tests:** new `FirestoreFormatTest` (all 122 destinations survive the trip to Firestore and back; field names; unknown fields ignored). `MapViewModelTest` fake updated. **All 46 tests pass**; the app builds and starts on a phone.
- **Not tested yet:** the upload and live updates with the real admin account (needs the admin's password).

### 2026-11-30 (later): user suggestions, approved by the admin
- **Profile → Suggest a change** (any user): pick a trip, see what the app says now, propose a rule (or "not sure, just a comment"), length of stay, official link and comment. Below it, **Your suggestions** with a live status (waiting / approved / rejected).
- **More → Suggestions (N)** (admin): every suggestion next to the current data. **Approve and update the data** applies it for every phone (reuses `draftFor` + `withDraft`), **Reject**, **Open editor** to adjust it by hand, then **Mark as approved**. The pending count updates live.
- **Data:** new `data/suggestions/` with `Suggestions.kt` (models, validation, `withSuggestion`, review order, Firestore format) and `SuggestionRepository.kt` (`FirestoreSuggestionRepository`, `CurrentUser`).
  - Normal users are signed in **anonymously** when they send their first suggestion, so each suggestion has an `authorUid`.
  - Firestore collection `suggestions`: `passport`, `destination`, `category`, `duration`, `source_url`, `comment`, `authorUid`, `status` (`pending`/`approved`/`rejected`), `createdAt`.
  - **Decision:** lists are sorted on the phone, because a `where` plus `orderBy` on another field would need a Firestore index.
  - **Decision (open question 4.1):** suggestions are visible only to their author and the admin. The security rules already enforce this.
- **Tests:** `SuggestionsTest` (5) and `SuggestViewModelTest` (2). **All 53 tests pass**; the new screen was checked on a phone.

---

## 4. Next steps

### 4.1 Decisions needed first
- [x] **Unapproved suggestions:** visible only to the admin and the author.
- [ ] **Ask the teacher** whether automated end-to-end UI tests are expected.
- [x] **Restore the Algeria and Australia fixes** in the new `visa_policies.json`, and update the France test.
- [ ] **Put the project under git** so the next changes have history and dates.

### 4.2 Firebase setup (Firebase Console; done by the team)
- [x] Create the Firebase project and add the Android app `com.example.passready`.
- [x] Put `google-services.json` in `app/` (keep it out of a public git repo).
- [x] Enable Anonymous and Email/Password auth and create the admin user.
- [x] Create Firestore and add the admin's `uid` under `admins/`, and publish the security rules.

### 4.3 Implementation, in order
Each step leaves the app working, as before.

1. [x] **Gradle + Hilt:** the google-services plugin, Firebase BoM, auth, firestore, coroutines-play-services; a new `di/FirebaseModule.kt`.
2. [x] **Admin login with Firebase Auth:** `AdminSession.login(email, password)`, an email field on the login screen, removal of `123admin`.
3. [x] **Move the sources data to Firestore:** an admin "Upload bundled data" action that seeds `destinations/` from `visa_policies.json`.
4. [x] **Live reads:** `VisaPolicyRepository` exposes a `Flow` (`callbackFlow` + snapshot listener); `FirestoreVisaPolicyRepository` is bound in `RepositoryModule`; ViewModels use `stateIn`.
5. [x] **Admin editor writes to Firestore,** reusing `withDraft` / `withoutDestination` from `PolicyEditing.kt`.
6. [x] **Suggestions:** `SuggestionRepository`, Profile → **Suggest a change** (its own form instead of the editor in suggestion mode), and a "Your suggestions" list with live status.
7. [x] **Admin review:** "Suggestions (N)" in the More tab, a current-vs-proposed view, and Approve/Reject (approve = data update, then status update; not one batch).
8. [x] **Security rules** from `PROJECT_OVERVIEW.md` §8.5, published in the Console (testing them in the Rules Playground is still to do).
9. [ ] **Tests:** fakes for the new repositories; ViewModel tests for submit/approve; optionally Compose UI tests for the two end-to-end flows.
10. [ ] **Docs:** move Firebase from "Planned" to the real sections of `PROJECT_OVERVIEW.md` and add an entry to this log.

### 4.4 Demo plan
Use two phones or emulators side by side. A user sends a suggestion on one, and it appears in the admin's list on the other. The admin approves it, and the Sources tab and map update on both devices.
