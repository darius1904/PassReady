# PassReady: Project Overview

PassReady is an Android app that tells travellers what they need to enter a country with their passport: visa-free, eTA, eVisa, visa on arrival or visa required. It also shows how long they can stay, any entry/exit forms, and links to official sources. It is modelled on [entryconditions.com](https://entryconditions.com/).

The project is meant to be **beginner–intermediate**. It uses the course topics (Labs 2–6) and a few extras:

| Topic | Where it's used |
|---|---|
| Jetpack Compose UI + Material 3 theme | Every screen, `ui/theme/` |
| ViewModel + `StateFlow` + sealed `UiState` | Every `*ViewModel` |
| Navigation with type-safe routes + Hilt | `ui/navigation/`, `di/AppModule.kt` |
| Lifecycle (`collectAsStateWithLifecycle`), `SavedStateHandle` | All routes and ViewModels |
| Intents (open links, share a file, open settings) | `Common.kt`, `AdminPanelScreen.kt`, `MapScreen.kt` |
| Runtime permissions | Location pin on the map (`MapScreen.kt`) |
| Networking (Retrofit + kotlinx.serialization) | Visa check tab, map "Visa API" button |
| Firebase (Authentication; Firestore planned) | Admin login (`data/admin/`, `di/FirebaseModule.kt`) |
| Local files (assets, private storage, FileProvider) | Sources data, admin editing, export |
| Unit tests (JUnit, coroutines-test, fakes) | `app/src/test/` (34 tests) |

---

## 1. What was built, in order

1. **Home screen (Visa check tab).** A passport picker plus an optional destination, based on the site's "Select your main passport" card. It works without an API key. The key is only needed when you press **View requirements**.
2. **Requirements screen.** Shows the result from the RapidAPI *Travel Buddy Visa Requirement API* (`POST /v2/visa/check`):
   - a coloured status card (green visa-free, red visa required, yellow visa on arrival, blue eTA, light blue eVisa);
   - the eVisa/eTA link, length of stay, passport validity, and arrival card with its link.
   Each of these appears **only if the API returns it**. Four real API answers are saved as test fixtures.
3. **Passport overview.** When no destination is picked, it lists every destination for one passport, grouped by status (`/v2/visa/map`).
4. **Bottom bar with 5 tabs:** Visa check, Sources, **Map** (a raised round button in the middle), More, Profile.
5. **World map.**
   - Country borders from Natural Earth, simplified and bundled as `world_map.json`.
   - Countries are gray. Tiny countries get small circle markers so you can tap them.
   - Pinch to zoom and pan, with a maximum zoom.
   - Tap a country to fill it and show its name in a box.
   - The map fills the full width.
   - A passport field labelled "Add your passport" sits at the top.
6. **Sources tab.** Works like Visa check, but reads the local `visa_policies.json` file (official sources collected by hand) instead of the API. It shows:
   - every way in for the passport;
   - length of stay, entry/exit forms, official source links and Wikipedia;
   - a friendly "no data yet" screen when there's nothing for that destination.
7. **Colouring the map** with two small buttons under the passport field:
   - **Visa API:** one request to `/v2/visa/map`, cached in memory.
   - **Sources:** uses the local JSON, needs no key, and leaves countries without data gray.
   A legend shows counts for each colour. Tapping a country shows its status.
8. **Data updates.**
   - The file grew from 20 to 30 to 40 and now 122 destinations.
   - **Algeria** was fixed: visa on arrival only applies to pre-arranged tours, so it is visa required.
   - **Australia** was split into *eVisitor only*, *ETA only* and *eVisitor or ETA*. This uses a new optional `"name"` label on groups.
9. **Admin panel.**
   - **Profile → Admin login** with the admin's email and password, checked by **Firebase Authentication** (the account is created in the Firebase Console; no password is stored in the app).
   - After logging in, the **More** tab becomes an editor for the sources data. You can create, read, update and delete:
     - rules, length of stay and labels;
     - entry/exit forms, sources and Wikipedia links;
     - whole destinations (add new ones or delete existing ones).
   - There's also export (share sheet) and "reset to original".
   - Edits are saved to an editable copy of the JSON in the app's private storage.
10. **Brown theme.**
    - Leather/coffee brown, caramel and cream colours, with serif headings and a warm dark mode.
    - The map was restyled to match.
    - The visa colours stayed the same.
11. **Location pin** next to "Add your passport…" on the map.
    - It asks for the *approximate location* permission.
    - It then finds your country on the app's own world map, with Android's Geocoder as a fallback.
    - That country becomes your passport and is highlighted on the map.
12. **App icon.** An adaptive vector icon: a brown passport with a gold globe and a green "ready" check on a cream background, plus a single-colour version for themed icons.

---

## 2. Project root

| File / folder | What it is |
|---|---|
| `build.gradle.kts` | Top-level build file. Declares plugins (Android, Kotlin serialization, Hilt, KSP) without applying them. |
| `settings.gradle.kts` | Project name and the `:app` module. |
| `gradle/libs.versions.toml` | **Version catalog.** Every library and plugin version in one place (AGP 9.5.1, Kotlin 2.2.10, Compose BOM 2026.02.01, Hilt 2.60.1, Navigation 2.10.2, Retrofit 3.0.0, kotlinx-serialization 1.9.0, coroutines 1.10.2). |
| `gradle.properties` | Gradle/JVM settings. |
| `gradle/wrapper/` | Gradle wrapper, so everyone builds with the same Gradle version. |
| `local.properties` | **Not shared.** Contains the SDK path and `RAPIDAPI_KEY=...`. The key never goes into code or git. |
| `app/google-services.json` | **Not shared publicly.** Firebase config for project `passready-c70b6`, downloaded from the Firebase Console and read by the `google-services` Gradle plugin. |
| `PROJECT_OVERVIEW.md` | This document. |
| `DEVELOPMENT_LOG.md` | How the app was built, session by session, and the next steps. |

## 3. `app/` module

| File | What it is |
|---|---|
| `app/build.gradle.kts` | Module build: `compileSdk 37`, `minSdk 31`. Enables Compose and `buildConfig`, reads `RAPIDAPI_KEY` from `local.properties` into `BuildConfig.RAPIDAPI_KEY`, and lists all dependencies. |
| `app/src/main/AndroidManifest.xml` | Declares the `INTERNET` and `ACCESS_COARSE_LOCATION` permissions, the `PassReadyApp` application class, `MainActivity`, and a `FileProvider` (used by **Export JSON**). |
| `app/src/main/keepRules/rules.keep` | Shrinker keep rules (from the template). |

### 3.1 `app/src/main/assets/`: bundled data

| File | Contents |
|---|---|
| `world_map.json` (~634 KB) | 244 countries from Natural Earth 1:50m, simplified, without Antarctica. Each entry has a code, name, polygon rings (already projected to Equal Earth x/y), a label position and an `isSmall` flag. Small countries get a circle marker. |
| `visa_policies.json` (~700 KB) | Official-sources data for **122 destinations**, with the Algeria and Australia fixes. Details below. This file seeds Firestore. |

**Format of `visa_policies.json`.** It's a list, with one object per **destination**:

```json
{
  "country": "Australia",
  "visa_free":       [ { "countries": ["..."], "duration_of_stay": "..." } ],
  "visa_on_arrival": [ ... ],
  "evisa":           [ ... ],
  "eta":             [ { "name": "eVisitor only", "countries": ["Romania", "..."], "duration_of_stay": "..." } ],
  "visa_required":   [ ... ],
  "official_sources": ["https://..."],
  "wikipedia": "https://...",
  "entry_exit_forms": [ { "name": "...", "url": "https://..." } ]
}
```

- A passport can appear in several groups. The app shows the easiest one first.
- `"name"` is optional. When present, the app shows it instead of the category name.
- Some country names in the file differ from the app's names, e.g. *Czechia*, *Russia*, *Turkey* and *United States*. An alias map matches them. *Cook Islands*, *Niue* and *Sahrawi Arab Democratic Republic* aren't in the app's country list, so they are skipped.

### 3.2 `app/src/main/res/`: resources

| File | Purpose |
|---|---|
| `drawable/ic_launcher_background.xml` | Icon background: cream → light-tan gradient. |
| `drawable/ic_launcher_foreground.xml` | Icon artwork: brown passport, gold globe and lettering, green check badge. Scaled 1.1× inside a `<group>`. |
| `drawable/ic_launcher_monochrome.xml` | One-colour outline version for Android 13+ themed icons. |
| `mipmap-anydpi/ic_launcher.xml`, `ic_launcher_round.xml` | Adaptive icon definitions (background + foreground + monochrome). The old `.webp` icons were removed because minSdk 31 always uses these. |
| `values/colors.xml`, `values-night/colors.xml` | `window_background`: cream (light) and espresso (dark), so the app doesn't flash white on start. |
| `values/themes.xml`, `values-night/themes.xml` | The XML `Theme.PassReady`. It only sets the window background; Compose draws everything else. |
| `values/strings.xml` | App name. |
| `xml/file_paths.xml` | Folders the FileProvider may share: only `cache/export/`. |
| `xml/backup_rules.xml`, `xml/data_extraction_rules.xml` | Backup rules from the template. |

---

## 4. Kotlin source: `app/src/main/java/com/example/passready/`

The code follows a simple layered structure:

```
ui/   (screens + ViewModels)  →  data/ (repositories)  →  network / assets / files
di/   (Hilt wires the repositories into the ViewModels)
```

Each screen is split in two:
- **`XxxRoute`** gets the ViewModel from Hilt, collects its state and handles navigation.
- **`XxxScreen`** is *stateless*: it receives state and callbacks. That makes it easy to preview and test.

### 4.1 Top level

**`PassReadyApp.kt`**
- `class PassReadyApp : Application()` is marked `@HiltAndroidApp`, which starts Hilt dependency injection.

**`MainActivity.kt`**
- `class MainActivity` is marked `@AndroidEntryPoint`.
- `onCreate()` turns on edge-to-edge and calls `setContent { PassReadyTheme { PassReadyApp() } }`.

### 4.2 `di/`: dependency injection

**`AppModule.kt`**
- `object NetworkModule`:
  - `provideApiKey()` returns `BuildConfig.RAPIDAPI_KEY`, named `RAPIDAPI_KEY`. It is empty when there's no key.
  - `provideJson()` returns a shared `Json { ignoreUnknownKeys = true }`.
  - `provideOkHttpClient(apiKey)` builds an OkHttp client with an interceptor that adds the `x-rapidapi-key` and `x-rapidapi-host` headers.
  - `provideVisaApi(client, json)` builds the Retrofit `VisaApi` for `https://visa-requirement.p.rapidapi.com/`.
- (Firebase lives in `di/FirebaseModule.kt`: `FirebaseModule` provides `FirebaseAuth` and `FirebaseFirestore`; `FirebaseBindingsModule` binds `AdminAuth` → `FirebaseAdminAuth`.)
- `abstract class RepositoryModule` uses `@Binds` to tell Hilt which class to use for each interface:
  - `CountryRepository` → `LocalCountryRepository`
  - `VisaRepository` → `RemoteVisaRepository`
  - `WorldMapRepository` → `AssetWorldMapRepository`
  - `LocationRepository` → `DeviceLocationRepository`
  - `VisaPolicyRepository` → `DefaultVisaPolicyRepository`
  - (`FirebaseBindingsModule` binds `CloudPolicySource` → `FirestorePolicySource`.)

### 4.3 `data/`: models and repositories

**`model/Country.kt`**
- `data class Country(code, name)`: an ISO-2 code and a name.
- `flag` turns the code into a flag emoji, e.g. `"RO"` → 🇷🇴.

**`model/VisaRequirement.kt`**: the app's own models, independent of the API.
- `enum class VisaCategory(label)`: `VisaFree`, `Eta`, `EVisa`, `VisaOnArrival`, `VisaRequired`, `NotAdmitted`, `Other`.
  - `from(ruleName, apiColor)` picks the category. It looks at the **rule name first**, because the API uses the same colour (blue) for eVisa and visa on arrival.
- `VisaRule` (name, category, duration, link, note).
- `VisaException`, `Registration` (arrival card and similar), `DestinationFacts` (capital, currency, embassy link, …).
- `VisaRequirement` is everything for one trip.
- `OverviewGroup` is one status group in the passport overview.

**`Countries.kt`**
- `val AllCountries` lists the 213 countries the API supports, sorted by name. It is bundled, so the pickers work offline and without a key.

**`CountryRepository.kt`**
- `interface CountryRepository { getCountries() }`
- `LocalCountryRepository` returns `AllCountries`.

**`remote/VisaApi.kt`**: the Retrofit interface and DTOs.
- `checkVisa(VisaCheckRequest)` → `POST v2/visa/check`.
- `visaMap(VisaMapRequest)` → `POST v2/visa/map`.
- `@Serializable` DTOs that mirror the JSON exactly: `VisaCheckResponse`, `VisaCheckData`, `PassportDto`, `DestinationDto`, `RegistrationDto`, `VisaRulesDto`, `RuleDto`, `ExceptionRuleDto`, `VisaMapResponse`, `VisaMapData`.

**`VisaRepository.kt`**
- `interface VisaRepository`:
  - `getRequirement(passport, destination)`: the full result for one trip.
  - `getOverview(passport)`: every destination for one passport, grouped.
  - `getVisaColors(passport)`: country code → `"green" | "yellow" | "blue" | "red"`, used to colour the map.
- `RemoteVisaRepository` calls the API and **caches every answer in memory** to save the free-plan quota (120 requests a month).
- `VisaApiException`: thrown when the API answers HTTP 200 but with `error: true`, e.g. for an unsupported pair.
- Mapping functions:
  - `VisaCheckData.toRequirement()` turns API DTOs into a `VisaRequirement`.
  - `VisaMapData.toColorMap()` turns `"AD,AE,…"` strings into a per-country map.
  - `VisaMapData.toOverview()` builds the grouped list for the overview screen.
  - `String.cleanHtml()` strips HTML tags from API text.
  - `Throwable.toUserMessage()` turns errors (no internet, bad key, quota reached, …) into friendly text.

**`map/WorldMap.kt`**
- `class MapCountry`: one country on the map, with code, name, polygon rings, a label point, `isSmall` and a bounding box.
  - `contains(x, y)` is a point-in-polygon test (even-odd rule) with a quick bounding-box check first.
- `class WorldMap(countries)`:
  - `countryAt(x, y)` returns the country under a point.
  - `WIDTH` is the map's width; x runs from 0 to `WIDTH` and y from 0 (north) to 1 (south).
- `MapCountryDto` + `toMapCountry()` hold the JSON shape and turn it into `MapCountry`.
- `object EqualEarth`:
  - `project(lon, lat)` turns longitude/latitude into map x/y using the Equal Earth projection.
  - Used by the location pin to find which country you're in.

**`map/WorldMapRepository.kt`**
- `interface WorldMapRepository { getWorldMap() }`
- `AssetWorldMapRepository` reads `world_map.json` once, in the background on `Dispatchers.Default`, and caches it.

**`sources/VisaPolicies.kt`**: the shape of `visa_policies.json` and how it's parsed.
- DTOs: `DestinationPolicyDto`, `PolicyGroupDto` (optional `name`, `countries`, `durationOfStay`), `EntryFormDto`.
- App models:
  - `PolicyGroup` (category, name, durationOfStay, passport codes)
  - `EntryForm`
  - `DestinationPolicy`: its `optionsFor(passport)` returns every way in for that passport, **easiest first** (visa-free → eTA → visa on arrival → eVisa → visa required).
  - `SourcedRequirement`: what the result screen shows.
- `CountryNameMatcher.codeOf(name)` turns a country name from the file into a code, using the alias map (Czechia → CZ, Russia → RU, United States → US, …).
- `parseVisaPolicies(text, countries, json)` and `List<DestinationPolicyDto>.toPolicies(countries)` turn raw JSON into `Map<destinationCode, DestinationPolicy>`.

**`sources/VisaPolicyStore.kt`**: where the sources data lives.
- **Bundled data:** reads `assets/visa_policies.json`, which is read-only.
- **After the admin's first save:** uses `files/visa_policies_edited.json` in private storage instead.
- `policies()` returns the current list, loaded once and cached.
  - When an edited copy exists, **new destinations from a newer bundled file are merged in** (`withNewBundled`). Destinations the admin deleted are not brought back; they're listed in `visa_policies_deleted.json`.
- `update(change)` applies a change and saves it. It writes to a temp file first and then renames it, so a crash can't leave half a file. It also keeps the deleted list up to date.
- `resetToBundled()` deletes the edited copy and the deleted list.
- `exportFile()` writes the current data to `cache/export/visa_policies.json` for sharing.
- `isEdited` is true when an edited copy exists.
- A `Mutex` makes sure two saves can't run at the same time.

**`sources/VisaPolicyRepository.kt`**
- `interface VisaPolicyRepository`:
  - Every function returns a **`Flow`** that sends a new value when the data changes (on this or any phone):
  - `observeAvailableDestinations()`: codes of the destinations that have data.
  - `observeEasiestOptionsFor(passport)`: destination → easiest `PolicyGroup`. Used to colour the map from sources.
  - `observeRequirement(passport, destination)`: a `SourcedRequirement`, or `null` when there's no data.
- `DefaultVisaPolicyRepository` reads from `VisaPolicyStore` and parses again **only when the data changed**.
- `VisaPolicyStore` uses **Firestore** (`destinations/`, through `CloudPolicySource`) when it has data, otherwise the bundled file or the phone's edited copy. Admin saves go to Firestore and reach every phone.

**`sources/PolicyEditing.kt`**: pure functions behind the admin editor, all unit-tested.
- `EditableCategories`: the five categories the admin can pick.
- `RuleDraft`, `FormDraft` and `PolicyDraft` hold what the editor form shows.
  - `PolicyDraft.problems()` lists what blocks saving: bad links, a form without a name, and so on.
- `String.isWebUrl()` checks that a link starts with `http(s)://`.
- `List<DestinationPolicyDto>.draftFor(destination, passport, countries)` reads the current data into a draft.
- `withDraft(destination, passport, draft, countries)` saves a draft back:
  1. it removes the passport from every group of that destination;
  2. it adds the passport to the group matching each rule (same category, label and stay), or creates a new group;
  3. it replaces the destination's sources, forms and Wikipedia link.
  A destination that doesn't exist yet is created, and the list stays alphabetical.
- `withoutDestination(code, countries)` deletes a destination.
- `destinationKey(name, matcher)` returns a stable key for a destination (its code, or its name).
- `withNewBundled(bundled, deletedKeys, countries)` adds new bundled destinations to an edited copy.
- `groupsOf()` / `withGroups()` are private helpers that read or replace one category's list.

**`admin/AdminAuth.kt`**
- `interface AdminAuth`: `isAdminSignedIn()`, `suspend signIn(email, password)`, `signOut()`. An interface so tests use a fake instead of Firebase.
- `FirebaseAdminAuth`: signs in with `FirebaseAuth.signInWithEmailAndPassword(...).await()`. Anonymous users don't count as admin.
- `AdminLoginException(message)`: thrown on failure, with a message ready for the user (wrong email or password, no internet, too many attempts).

**`admin/AdminSession.kt`**
- `AdminSession` is a singleton holding `isAdmin: StateFlow<Boolean>`.
- `suspend login(email, password)` trims the email and signs in through `AdminAuth`, or throws `AdminLoginException`.
- `logout()` signs out.
- Firebase remembers the login, so the admin **stays logged in after the app is closed**.

**`location/LocationRepository.kt`**
- `interface LocationRepository { currentCountryCode() }`
- `LocationException` carries a message for the user, e.g. "Turn on Location…".
- `DeviceLocationRepository`:
  - `currentCountryCode()`: checks the permission and that Location is on, gets a position, projects it with `EqualEarth`, and finds the country with `WorldMap.countryAt`. This works offline. If that misses, it falls back to `geocodeCountry()`.
  - `currentLocation()`: a fresh *approximate* fix from the fused or network provider, with a 15-second timeout. Otherwise it uses the most recent saved location.
  - `geocodeCountry()`: Android's `Geocoder`. It uses the async API on Android 13+ and the old blocking API on Android 12.

### 4.4 `ui/theme/`: look and feel

**`Color.kt`**: all colours.
- **Brand:** `Brown700` (main), `Brown900`, `Brown300` (main in dark mode), `Brown100`, `BrownDeep`.
- **Accent:** `Caramel*`.
- **Light neutrals:** `Cream` (background), `CreamCard`, `Parchment`, `Espresso` (text), `Mocha` (secondary text), `Sand`/`SandStrong` (borders).
- **Dark neutrals:** `Night*`, `Latte*`.
- **Visa status colours:** `StatusGreen`, `StatusRed`, `StatusYellow`, `StatusBlue`, `StatusLightBlue`, `StatusGray`, each with a `…Soft` background. These stay the same in every theme because they carry meaning.

**`Theme.kt`**
- `LightColorScheme` and `DarkColorScheme` map the colours above onto Material 3 roles (primary, surface, outline, …).
- `PassReadyTheme(darkTheme, dynamicColor = false, content)` applies them. Wallpaper (dynamic) colours are off so the brown brand is always used.

**`Type.kt`**
- `Typography`: serif `headlineLarge/Medium` and `titleLarge` for a passport feel; everything else is sans-serif.
- `Shapes`: corner radii of 10, 14 and 24 dp.

### 4.5 `ui/components/`: reusable pieces

**`Common.kt`**
- `Context.openUrl(url)` opens a link in the browser with an `ACTION_VIEW` intent, and shows a toast if no app can open it.
- `BackBar(title, onBack)`: a back arrow and a title.
- `SectionCard(emoji, title) { … }`: the rounded card used for every section.
- `LinkButton(text, url)`: an outlined button that opens an official page.
- `LoadingState(text)` and `ErrorState(message, onRetry)`: full-width loading and error views.
- `UnofficialDataNote()`: the disclaimer under API results.

**`CountryPickerField.kt`**
- `CountryPickerField(label, countries, selected, onSelected, placeholder, clearable)` is a searchable dropdown with flags.
- Tapping it clears the text so you can type to filter. Dismissing it restores the selection. With `clearable`, an ✕ is shown.
- It's used on every screen that picks a country.

**`VisaStatus.kt`**
- `VisaCategory.colors()` returns `StatusColors(accent, onAccent, soft)` for a category, with dark-mode-aware soft backgrounds.
- `StatusChip(category)`: a small coloured pill such as "Visa-free".

### 4.6 `ui/navigation/`

**`BottomBar.kt`**
- `enum class TopLevelTab(label, selectedIcon, unselectedIcon, route)` lists the 5 tabs: VisaCheck, Sources, Map, More, Profile.
- `PassReadyBottomBar(selectedTab, onTabSelected)`: the bar, with an indicator line over the selected tab.
- `TabItem`: one normal tab.
- `CenterButton` / `CenterLabel`: the raised round **Map** button that sticks out above the bar (`CenterOverhang = 22.dp`).

**`PassReadyNavHost.kt`**
- **Routes** are `@Serializable` objects and classes, so arguments are type-safe:
  - Tabs: `VisaCheckTab`, `SourcesTab`, `MapTab`, `MoreTab`, `ProfileTab`.
  - Visa check: `Home`, `PassportOverview(passportCode)`, `Requirements(passportCode, destinationCode)`.
  - Sources: `SourcesForm`, `SourcesResult(passportCode, destinationCode)`.
  - More (admin): `AdminPanel`, `PolicyEditor(passportCode, destinationCode)`, `AdminPreview(…)`.
  - Profile: `ProfileHome`, `AdminLogin`.
- `PassReadyApp()` builds the `Scaffold` with the bottom bar and the NavHost. It works out which tab is selected from the back stack, and trims the bottom padding so content runs under the strip around the Map button.
- `NavHostController.navigateToTab(tab)` switches tab **while keeping each tab's own history** (`saveState`/`restoreState`, `launchSingleTop`).
- `PassReadyNavHost()` builds the navigation graph, with one nested graph per tab. A screen's route arguments reach its ViewModel through `SavedStateHandle["passportCode"]` and similar keys.

### 4.7 `ui/home/`: Visa check tab, start screen

**`HomeViewModel.kt`**
- `HomeUiState(countries, passport, destination, showMissingKeyDialog)`; `destinations` is every country except the passport.
- `HomeViewModel`:
  - Keeps the selection in `SavedStateHandle`, so it survives rotation and process death.
  - The default passport comes from the phone's region.
  - `onPassportSelected` and `onDestinationSelected` update the selection.
  - `onViewRequirements(navigate)` shows the "missing API key" dialog when there's no key, and otherwise navigates.
  - `onDismissMissingKeyDialog()` closes the dialog.

**`HomeScreen.kt`**
- `HomeRoute` wires the ViewModel; `HomeScreen` draws the UI.
- Private parts:
  - `BrandBar`: logo and name.
  - `HeroHeader`: "Where can you travel?".
  - `PassportForm`: the card with two pickers and the button.
  - `MissingApiKeyDialog`
  - `Disclaimer`
  - Previews in light, dark, large font, and with the dialog open.

### 4.8 `ui/requirements/`: result from the API

**`RequirementsViewModel.kt`**
- `RequirementsUiState`: `Loading` / `Error(message)` / `Success(requirement)`.
- `load()` calls `VisaRepository.getRequirement()` using the codes from `SavedStateHandle`. It is also used by the Retry button.

**`RequirementsScreen.kt`**
- `RequirementsRoute` / `RequirementsScreen` show the right view for each state.
- `RequirementContent` lays out the sections.
- Parts the Sources tab reuses (marked `internal`):
  - `TripHeader`: the passport and destination flags.
  - `StatusCard`: the big coloured card with a side stripe.
  - `RuleLine`: one rule in a list.
- Private parts:
  - `StayDuration`: shows "Stay up to 30 days", or a full sentence as written.
  - `NoteText`
  - `applyText`: the button text, e.g. "Apply for eVisa".
  - `ArrivalCardSection`
  - `DestinationFactsSection`
  - Previews

### 4.9 `ui/overview/`: all destinations for one passport

**`PassportOverviewViewModel.kt`**
- `OverviewUiState`: Loading / Error / Success(groups).
- `load()` calls `getOverview()`.

**`PassportOverviewScreen.kt`**
- A list grouped by status:
  - `Header`, `Summary` (counts), `GroupHeader`.
  - `CountryRow`: tapping a row opens that destination's requirements.

### 4.10 `ui/sources/`: Sources tab, from the local JSON

**`SourcesViewModels.kt`**
- `SourcesFormState(countries, passport, destination, availableDestinations)`, with `destinations` and `canSubmit`.
- `SourcesFormViewModel`: picks the passport and destination, saved in `SavedStateHandle`, and loads which destinations have data. It has `onPassportSelected` and `onDestinationSelected`.
- `SourcesResultState`: `Loading` / `NoData(destination, available)` / `Success(requirement)`.
- `SourcesResultViewModel` loads one `SourcedRequirement` from `VisaPolicyRepository`.

**`SourcesFormScreen.kt`**
- `SourcesFormRoute` / `SourcesFormScreen`: the header, the "Plan your trip" card with two pickers and **Get requirements →**.
- `AvailableDestinations`: tappable chips for the destinations that have data.

**`SourcesResultScreen.kt`**
- `SourcesResultRoute` / `SourcesResultScreen`: shows each state.
- `RequirementContent` shows:
  - the trip header;
  - the status card for the easiest option, titled with the group's label if it has one;
  - "Other ways in";
  - `FormsSection`;
  - official sources (each button shows the website's host, from `hostLabel()`);
  - Wikipedia;
  - a disclaimer.
- `NoDataContent`: "No data for X yet" plus the list of destinations that do have data.
- `PolicyGroup.toRule()`: turns a group into a `VisaRule` so the API screen's components can be reused. It shows "Freedom of movement" for EU-style entries.

### 4.11 `ui/map/`: Map tab

**`MapViewModel.kt`**
- `MapUiState`: Loading / Error / Success(map, selected).
- `MapStatus`: what one country is coloured as (VisaFree, Eta, EVisa, VisaOnArrival, EVisaOrOnArrival, VisaRequired).
  - `fromApiColor()`: the API's 4 colours. Its "blue" can't be split, so it maps to EVisaOrOnArrival.
  - `fromCategory()`: from the sources file.
- `ColorSource` (VisaApi, Sources) and `ColoringState`: None / Loading / Colored(colors, labels) / Message.
- `LocateState`: Idle / Locating / Failed(message, canOpenSettings).
- `MapViewModel` functions:
  - `load()`: loads the world map.
  - `onCountryTapped(code)`: selects a country. Tapping it again, or tapping the sea, clears the selection.
  - `onPassportSelected(country)`: changes the passport and goes back to a gray map.
  - `colorWithVisaApi()`: one cached API request. It needs the key.
  - `colorWithSources()`: colours from the local JSON; countries without data stay gray.
  - `locateMe()`: uses `LocationRepository`, then sets that country as the passport and selects it.
  - `onLocationPermissionDenied()`: shows a message with a Settings button.
  - `clearColors()` and `clearSelection()`.
  - `countryFor()`: gets the display name for a map code.
- Saved in `SavedStateHandle`: the selected country (`selectedCountry`) and the passport (`mapPassport`).

**`WorldMapCanvas.kt`**
- `MapViewState(zoom, panX, panY)` holds zoom and pan:
  - `zoomBy(factor, focus)`: zooms around a point.
  - `toScreen`/`toMap`: convert between map and screen coordinates.
  - `reset()`: shows the whole world.
  - `clampPan()`: stops you panning the map off-screen.
  - A `Saver`, so zoom and pan survive rotation.
  - On first open it zooms so the map fills the screen height.
  - Zoom limits: `MIN_ZOOM = 1`, `MAX_ZOOM = 24`.
- `rememberMapViewState()`
- `MapColors(ocean, land, border, marker, selected, selectedBorder)`
- `WorldMapCanvas(map, state, colors, selectedCode, onCountryTap, fills)` draws the map on a Compose `Canvas`:
  - every country, filled with its visa colour from `fills` or gray;
  - borders that stay thin at any zoom;
  - small-country circles (4 dp) that **don't grow when zooming**;
  - the selected country's outline.
- Gestures:
  - pinch to zoom and drag to pan (`detectTransformGestures`);
  - taps (`detectTapGestures`) pick the nearest marker within 18 dp first, then the polygon under your finger.

**`MapScreen.kt`**
- `MapRoute`:
  - collects all state;
  - creates the **runtime permission launcher** for approximate location;
  - `onLocate` checks the permission, then either locates you or asks for it.
- `MapScreen`: the passport bar on top and the map below.
- Private parts:
  - `PassportBar`:
    - "Add your passport" picker.
    - With no passport: a hint plus the 📍 `LocateButton`, and an error or Settings row underneath.
    - With a passport: the two `ColorButton`s, **Visa API** and **Sources**.
  - `LocateButton`: a round tonal button that shows a spinner while locating.
  - `Context.openAppSettings()`: opens the app's page in phone Settings with an intent.
  - `ColorButton`: a small pill button with a loading state, filled when it's the active source.
  - `MapArea`: the edge-to-edge map, the zoom buttons (`MapButton`), the `SelectionBanner` and the `Legend`.
  - `Legend`: which colours are on the map, with counts, plus ✕ to remove the colours.
  - `visaColors()`: `MapStatus` → app colour.
  - `SelectionBanner` / `SelectedCountryBox`: an animated box with the flag, name and status (e.g. "eTA · eVisitor only", or "No data yet").
  - `mapColors()`: gray land on a soft sage sea, cream borders and a brown selection outline, with a darker version in dark mode.

### 4.12 `ui/profile/`: Profile tab

**`ProfileScreens.kt`**
- `LoginUiState(isLoading, error)`: the state of the login form.
- `ProfileViewModel`: exposes `isAdmin` and `loginState`, plus `login(email, password)` (runs in `viewModelScope`), `onInputChanged()` (hides the error) and `logout()`.
- `ProfileRoute` / `ProfileScreen`:
  - an avatar with "Guest traveller" or "Administrator";
  - an **Admin** card with either **Admin login**, or **Open admin panel** and **Log out**.
- `AdminLoginRoute` / `AdminLoginScreen`:
  - an email field and a password field with a show/hide toggle; errors from Firebase are shown under the password;
  - **Log in** shows a spinner while Firebase checks the account; when `isAdmin` becomes true the route opens the admin panel;
  - the password is kept in plain `remember`, so it's never written to saved state.
- `ScreenColumn`: a private scrolling layout helper.

### 4.13 `ui/admin/`: admin panel (More tab)

**`AdminViewModels.kt`**
- `AdminPanelState(isAdmin, countries, passport, destination, withData, isEdited)`, with `destinations`, `canEdit` and `destinationHasData`.
- `AdminPanelViewModel`:
  - `refresh()`: reloads which destinations have data and whether the data has been edited.
  - `onPassportSelected` / `onDestinationSelected`: saved in `SavedStateHandle`.
  - `logout()`
  - `resetToOriginal()`
  - `export(onReady)`: writes the file, then the screen shares it.
- `PolicyEditorState(passport, destination, draft, original, isSaving, message, closed)`, with `hasChanges`, `problems` and `canSave`.
- `interface PolicyEditorActions` lists every editor action, so the screen can be previewed with a no-op object.
- `PolicyEditorViewModel` (implements `PolicyEditorActions`):
  - Loading: `load()` builds a draft from the store.
  - Editing: `updateRule`/`addRule`/`removeRule`, `updateSource`/`addSource`/`removeSource`, `updateForm`/`addForm`/`removeForm`, `updateWikipedia`.
  - `save()`: runs `withDraft` through the store, then reloads.
  - `discardChanges()`
  - `deleteDestination()`
  - `onMessageShown()`
- Helpers `replaced()` and `without()` return a changed copy of a list (an immutable update).

**`AdminPanelScreen.kt`**
- `AdminPanelRoute`: shows `LockedScreen` ("Log in from Profile") when not admin, and `AdminPanelScreen` otherwise.
- `AdminPanelScreen` contains:
  - a header with **Log out**;
  - a "Choose a trip" card with two pickers and **Edit requirements** / **Add requirements**;
  - chips for destinations with data;
  - a "Data file" card with **Export JSON** and **Reset to original data** (which asks you to confirm).
- `Context.shareJsonFile(file)`: shares the export through `FileProvider` and an `ACTION_SEND` chooser intent.

**`PolicyEditorScreen.kt`**
- `PolicyEditorRoute`:
  - shows toasts;
  - leaves the screen after a delete or a logout (only once);
  - opens the preview.
- `PolicyEditorScreen`:
  - a back bar that shows "• unsaved";
  - a `BackHandler` that asks "Discard changes?";
  - a delete confirmation dialog.
- `EditorContent` contains:
  - the trip header, plus a note when the destination is new;
  - **Rules** (one `RuleEditor` each);
  - **Entry & exit forms**, **Official sources** and **Wikipedia**;
  - the list of problems;
  - **Save changes**, **Undo all changes** and **Preview as a traveller**;
  - **Delete destination**.
- `RuleEditor`:
  - category `FilterChip`s in the visa colours;
  - a length-of-stay field and an optional label field.
- Small helpers: `ItemBox` (a bordered item with a delete button), `UrlField`, `AddButton`, `Hint`, `InfoNote`.
- `NoActions` + a preview.

### 4.14 `ui/placeholder/`

**`ComingSoonScreen.kt`**
- `ComingSoonScreen(icon, title, description)`: a friendly "Coming soon" page.
- It's no longer used by any tab, but kept for future features.

---

## 5. Tests: `app/src/test/` (34 unit tests, all passing)

Run them with `./gradlew :app:testDebugUnitTest`. They use **fakes** instead of the real network or files where possible, and **no real API calls**.

| File | What it checks |
|---|---|
| `ExampleUnitTest.kt` | Template sanity test. |
| `data/VisaMappingTest.kt` (4) | Real saved API answers (`resources/visa/DE-TD.json`, `RO-CN.json`, `HU-RS.json`, `AT-LB.json`): Germany → Chad is an eVisa with its link; Romania → China is visa-free with an arrival card; Austria → Lebanon is visa on arrival even though the API colour is blue; rule names map to the right category. |
| `data/map/WorldMapTest.kt` (3) | The projection puts (0°, 0°) in the middle and the edges at the edges; every country the visa API knows is on the map; tapping a city's coordinates finds the right country. |
| `data/sources/VisaPoliciesTest.kt` (9) | All 122 destinations load; alias names match (e.g. *United States*); easiest option first; entry forms; Algeria is visa required; Australia eVisitor/ETA labels; destinations 31–40 present; no data for others. |
| `data/sources/PolicyEditingTest.kt` (6) | Editor logic: reading a draft; editing one passport leaves others alone; adding a new destination; removing rules or deleting; merging new bundled destinations into an edited copy; bad links block saving. |
| `data/admin/AdminSessionTest.kt` (3) | Admin login with a fake `AdminAuth`: wrong password, trimmed email, logout; an earlier login is remembered; the login form's loading → error → success states. |
| `ui/home/HomeViewModelTest.kt` (3) | Picking the passport as destination clears the destination; without a key the button shows the dialog; with a key it navigates with the chosen codes. |
| `ui/requirements/RequirementsViewModelTest.kt` (2) | Loading → Success / Error with a fake repository. |
| `ui/map/MapViewModelTest.kt` (5) | Visa API colouring from one request (uses a real Vietnam `/visa/map` answer); Sources colouring keeps missing countries gray and never calls the API; no key → no request; changing passport clears the colours; the location pin sets the passport. |

`app/src/androidTest/ExampleInstrumentedTest.kt` is the template's on-device test.

---

## 6. How things fit together (examples)

**Checking a trip with the API (Visa check tab)**
1. `HomeScreen` → `HomeViewModel.onViewRequirements`.
2. The NavHost navigates to `Requirements("RO", "CN")`.
3. `RequirementsViewModel` reads the codes from `SavedStateHandle` and calls `RemoteVisaRepository.getRequirement`.
4. Retrofit sends the request; the answer is mapped and cached.
5. `RequirementsScreen` draws the `Success` state.

**Colouring the map from sources**
1. Map tab → **Sources** button → `MapViewModel.colorWithSources()`.
2. `DefaultVisaPolicyRepository.observeEasiestOptionsFor(passport)` reads from `VisaPolicyStore` (Firestore, or the asset / edited copy offline) and keeps the colours up to date.
3. The result becomes a map of country code → `MapStatus`.
4. `WorldMapCanvas` fills those countries; all others stay gray.

**Editing data as admin**
1. Profile → Admin login → `AdminSession.login(email, password)` → Firebase Authentication.
2. More tab → choose a trip → `PolicyEditor`.
3. Edit the fields and tap **Save**, which runs `PolicyEditing.withDraft`.
4. `VisaPolicyStore.update` writes `files/visa_policies_edited.json`.
5. The Sources tab and the map use the new data straight away.

---

## 7. Practical notes

- **API key:** add `RAPIDAPI_KEY=your_key` to `local.properties`. Without it, everything except the Visa check result and the map's **Visa API** button still works.
- **Free API quota:** 120 requests a month. Answers are cached per app session.
- **Updating the sources data:**
  - Replace `app/src/main/assets/visa_policies.json` and rebuild.
  - The Algeria and Australia fixes live only in the app's copy, so make the same fixes in your own master file.
  - If the phone has an edited copy, new destinations from the bundled file are merged in automatically.
- **Getting edits off the phone:** More → **Export JSON**. With USB debugging you can also run `adb shell run-as com.example.passready cat files/visa_policies_edited.json`.
- **Uninstalling the app deletes edits made on the phone.** Export them first.

---

## 8. Live data with Firebase (in progress)

> **Status:** steps 1–5 are done: admin login (Firebase Authentication), the sources data in Firestore (`destinations/`), live updates on every screen, and admin edits saved to Firestore. User suggestions are built too: Profile → Suggest a change, and More → Suggestions for the admin. See `DEVELOPMENT_LOG.md`.

**Goal:** a user can suggest an edit, and the admin can approve it or add/delete conditions directly. Every device sees the change within seconds, **without an app update**. This also fixes two current weak points: the admin password written in code, and edits that only live on one phone.

It fits the current architecture: the UI and ViewModels talk to repository **interfaces** bound by Hilt, so Firebase is a new implementation behind them.

### 8.1 Firebase services

| Service | Used for |
|---|---|
| **Cloud Firestore** | Sources data and suggestions. **Real-time listeners** push changes to every device; the built-in offline cache keeps the app working without internet. |
| **Authentication: Anonymous** | Every normal user gets a silent `uid` (no account), so suggestions have an author and can be rate-limited. |
| **Authentication: Email/Password** | Admin login. Replaces the hardcoded `123admin`. |

### 8.2 Data in Firestore

- **`destinations/{code}`**: one document per destination, same fields as `DestinationPolicyDto` (`visa_free`, `eta`, `official_sources`, `entry_exit_forms`, …). Seeded once from `visa_policies.json` with an admin-only "Upload bundled data" action.
- **`suggestions/{id}`**: `destination`, `passport`, `draft` (the proposed rules/forms/sources), `comment`, `authorUid`, `status` (`pending` / `approved` / `rejected`), `createdAt`.
- **`admins/{uid}`**: empty documents marking which accounts are admins (used by the security rules).

```
User   ──suggests──▶  suggestions/{id}  (status: pending)
                              │  (live)
                              ▼
Admin  ──approve / reject──▶  destinations/{code}  ──live──▶  all devices
Admin  ──add / delete directly──────┘
```

### 8.3 The two end-to-end flows

**Flow 1: a user suggests an edit**
1. Sources → a trip result → **Suggest a change**.
2. The existing `PolicyEditorScreen` opens in *suggestion mode*, with an extra comment field. **Send** writes to `suggestions`.
3. The user sees their suggestions and their status (pending / approved / rejected), updated live.

**Flow 2: the admin reviews or edits, and every device updates**
1. More tab shows **Suggestions (N)**; the count grows live when someone sends one from another phone.
2. The admin opens a suggestion, sees the current vs. proposed values and taps **Approve**. One Firestore `batch` updates `destinations/{code}` and sets the status to `approved`.
3. The admin can still add or delete conditions and destinations directly, as now. The difference is that the editor writes to Firestore instead of the local file.
4. Every device on the Sources tab or the map updates by itself.

Demo: two phones or emulators side by side; a change made on one appears on the other.

### 8.4 Code changes

- **Gradle:** the `google-services` plugin, the Firebase BoM, `firebase-auth`, `firebase-firestore`, and `kotlinx-coroutines-play-services` (for `.await()`). Put `google-services.json` in `app/` (keep it out of git).
- **`di/FirebaseModule.kt`:** provides `FirebaseAuth` and `FirebaseFirestore` as singletons.
- **`VisaPolicyRepository`:** changes from one-shot `suspend` reads to a **`Flow`**, so screens react to changes:

  ```kotlin
  fun observePolicies(): Flow<List<DestinationPolicyDto>> = callbackFlow {
      val reg = db.collection("destinations").addSnapshotListener { snap, err ->
          if (err != null) { close(err); return@addSnapshotListener }
          trySend(snap!!.documents.map { it.toDto() })
      }
      awaitClose { reg.remove() }   // stops listening when nobody collects
  }
  ```

  ViewModels turn it into `StateFlow` with `stateIn(...)`. Screens already use `collectAsStateWithLifecycle`, so they redraw automatically.
- **Built as:** `FirestorePolicySource` behind a `CloudPolicySource` interface, used by `VisaPolicyStore`; the repository is `DefaultVisaPolicyRepository`.
- **`SuggestionRepository`** (new): `submit(draft, comment)`, `observeMine()`, `observePending()` (admin), `approve(id)`, `reject(id)`.
- **`AdminSession`:** `login(email, password)` uses `signInWithEmailAndPassword(...).await()`. The session survives app restarts. The login screen gets an email field.
- **`PolicyEditing.kt` stays the same:** `withDraft` and `withoutDestination` still compute the new data; only where it is saved changes.
- **Serialization:** Firestore's `toObject()` doesn't understand `@Serializable` classes, so documents are mapped by hand from `Map` (or each destination is stored as a JSON string and parsed with the existing `parseVisaPolicies`).
- **Tests:** existing unit tests keep working because they use fakes behind the interfaces; add fakes for `SuggestionRepository`.

### 8.5 Security rules

```
function isAdmin() {
  return exists(/databases/$(database)/documents/admins/$(request.auth.uid));
}

match /destinations/{id} {
  allow read: if true;
  allow write: if isAdmin();
}

match /suggestions/{id} {
  allow create: if request.auth != null
                && request.resource.data.authorUid == request.auth.uid
                && request.resource.data.status == "pending";
  allow read:   if isAdmin() || resource.data.authorUid == request.auth.uid;
  allow update, delete: if isAdmin();
}
```

### 8.6 Open decision

**Should other users see a suggestion before it's approved?** Recommended: no. Only the admin and the author see it, so travellers never read unverified visa data. The alternative is to show it to everyone, labelled "unverified suggestion".

### 8.7 Setup steps (Firebase Console)

1. Create a project and add an Android app with package `com.example.passready`.
2. Download `google-services.json` into `app/`.
3. Enable **Authentication → Anonymous** and **Email/Password**, and create the admin user.
4. Create the **Firestore** database, paste the rules above, and add the admin's `uid` under `admins/`.
