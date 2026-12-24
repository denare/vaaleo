# Decisions for the Android pilot

## Local ownership

Jetpack Compose, Navigation, a lifecycle ViewModel and Room own the app. The initial schema is checked into android/app/schemas. Version 1 has no predecessor. Add explicit migrations and upgrade fixtures before changing it. Piece holds tags, availability and an app-private JPEG filename. Plan holds local civil time, end date and user-selected context. Record contains confirmed wear or rejection history. Generated looks are transient. Stable IDs are UUIDs generated on-device. A day plus a canonical ID set deduplicates wear logs. Insertion checks current availability and deletion scrubs associated logs in Room transactions. There is no relational join table or permanent outfit snapshot. Removing an item also removes the corresponding outfit history.

The minimum is Android 10 (API 29) as requested. The small set of device preferences uses private SharedPreferences (via `androidx.core.content.edit`) so the boot receiver can read the alarm setting synchronously. Automatic backup and device-to-device transfer are disabled (`allowBackup="false"`, `fullBackupContent="false"`, `dataExtractionRules="@xml/transfer"`). The app uses inexact AlarmManager scheduling for a wall-clock hour, recalculated on reboot or clock change. Explicit dependency construction keeps the database out of the ranking engine.

Image intake decodes selected photos using `ImageDecoder.setTargetSize` capped at 960 px on the longest edge (guaranteeing compatibility with the backend's 1024 px validation guard across non-power-of-2 dimensions), strips EXIF by re-encoding JPEG into app-private storage, and recycles bitmaps promptly.

Optional on-device Android calendar import (`CalendarImport.kt`) reads only `TITLE` and `BEGIN` for up to 30 upcoming non-canceled, non-all-day events over 30 days via `CalendarContract.Instances`, populates the plan form for manual review before local save, and never transmits calendar titles to any backend or LLM. It is enabled in `debug` (`BuildConfig.CALENDAR = true`, `READ_CALENDAR` in `src/debug/AndroidManifest.xml`) for emulator verification and strictly disabled in `release` (`BuildConfig.CALENDAR = false`, permission absent from release AAB) until verified on a physical Android device.

## Decisions and bounds

A valid base is a one-piece or a top and bottom, plus shoes. A wrap can be entered in its worn role. An explicit dress code and coverage exclude missing tags that cannot satisfy those requirements. Occasion defaults are soft ranking targets. Layers and accessories can be pinned. The app requires footwear. The engine includes an indoor-only barefoot option for a future explicit preference.

After filtering, each category considers up to 16 choices ordered by locks, recency, tag fit and ID. There are at most 4,352 base combinations. Ranking rewards matching formality, pattern balance, repeated colours, favourite colour, light clothing at 26°C or above and warm clothing below 20°C. The last eight records affect recent-use penalties. Scores are ordering heuristics. Shopping pins the draft in each counted combination. Similarity requires matching category and colour plus matching known pattern or name. An item completes a gap only if the current filtered wardrobe had no complete outfit. Plans rotate valid options and deduplicate packing by garment. They do not promise forecast coverage.

## Online options

The separate Java 21 Spring Boot service keeps keys off the device. No persistence or account is required. HTTPS is mandatory on Android, with an explicit debug-only `127.0.0.1:18647` exception (`-PlocalGateway` + `src/debug/res/xml/debug_network.xml`) that is absent from release builds and default debug builds. Text and image actions classify a single slot. The local engine selects all actual IDs. No provider can call tools, modify data, purchase items or return an actionable outfit. System prompt V1 and the parser are in `Providers.java`; upstream base URLs are hardcoded in production and only injectable via a package-private test constructor for loopback HTTP contract tests.

`Providers.java` abstracts AI providers behind a shared `AiAdapter` interface (`AI_PROVIDER=auto|gemini|openai`) with zero duplicated prompt, JPEG validation, HTTP timeout/size cap, or `[0-59]` parsing logic:
- **Google Gemini 3.5 Flash-Lite** (`gemini-3.5-flash-lite`, `GEMINI_API_KEY` via `x-goog-api-key` header, `inline_data` JPEG, `maxOutputTokens: 8`, `temperature: 0`) — currently active in local `infra/.env` and live-verified.
- **OpenAI GPT-4.1 mini** (`gpt-4.1-mini`, `OPENAI_API_KEY` via `Authorization: Bearer`, `image_url` data URI with `detail: low`, `store: false`, `max_completion_tokens: 8`) — contract-tested via loopback HTTP; live completion previously returned OpenAI `429 insufficient_quota` (`credit_balance_exhausted`).

**Privacy boundary**: Under [Gemini API Additional Terms of Service](https://ai.google.dev/gemini-api/terms), Free Tier inputs may be reviewed by humans and used by Google to improve products/models. Free Tier is acceptable only for synthetic/local development QA; before inviting real pilot users, switch to Gemini API Paid Tier (or a funded OpenAI account with `store: false`) and complete owner privacy sign-off. [Open-Meteo](https://open-meteo.com/en/docs) provides current temperature for four Tanzanian city centres without GPS. Display attribution, verify [terms](https://open-meteo.com/en/terms) and obtain a commercial plan before commercial use.

System typography and project-drawn vector icons avoid third-party artwork. Review transitive library notices and distribution licenses before release. AndroidX, Kotlin and Spring projects use Apache 2.0. Build tool versions and direct dependencies are pinned in the Gradle and Maven projects.

## Source handoff on 25 December 2026

The owner authorized a GitHub push of the project history. Use a private repository for this source handoff. Push only `main`, which includes the shared engineering branch. Local checkpoints, credentials, device settings, signing material and generated packages stay on the development machine. Deployment and release signing still require separate authorization.
