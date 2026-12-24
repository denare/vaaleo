# VaaLeo

Know what to wear. Android-first, local development build for Tanzania. See [release evidence](docs/RELEASE_EVIDENCE.md) before sharing with testers.

## Build and run

Use a device running Android 10 or newer. Use JDK 21, Android SDK platform 37.0, build tools 36.0.0 and platform-tools. Set ANDROID_HOME to the SDK directory or create android/local.properties with sdk.dir. Gradle 9.6.0 and Maven 3.9.11 are wrapped. Initial dependency resolution requires internet.

```sh
(cd android && ./gradlew assembleDebug testDebugUnitTest lintDebug bundleRelease)
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n tz.vaaleo/.MainActivity
(cd backend && ./mvnw -B clean verify)
java -jar backend/target/gateway-0.1.jar --server.address=127.0.0.1
```

Use only a disposable emulator with an empty app profile for instrumented tests. Run `cd android && ./gradlew connectedDebugAndroidTest`. ADB offline usually means boot is incomplete. On memory-constrained hosts stop the build daemon before starting the emulator and install the two APKs with adb. Never uninstall a real tester installation to resolve a debug signature mismatch without preserving their data and getting consent.

## Try offline

Choose English or Kiswahili. Add a one-piece and shoes, or top, bottom and shoes. Type a garment name, select a category, review optional tags and save. Return to Today to choose an occasion and dress code. A specific dress code excludes unknown formality. Keep a piece to pin it or replace it. Wear logs can be undone. Search or edit an item in Wardrobe. Check a candidate in Shop Check without committing a purchase. Me includes events, reminders, privacy and export. Plans use local ISO dates and 24-hour times. Reminders use inexact local alarms.

## Private staging only

The default APK has no API host. Local HTTP health check is http://127.0.0.1:8080/health. Run `docker compose -f infra/compose.yaml up --build` after Maven packaging as an alternative to java -jar. Set the environment variables in infra/.env.example through the runtime (or gitignored `infra/.env`), never commit a secret. Select `AI_PROVIDER=auto|gemini|openai` and supply `GEMINI_API_KEY` or `OPENAI_API_KEY` with a positive `AI_HOURLY_CAP` only after cost and privacy approval (upgrade to Google Gemini API Paid Tier or OpenAI paid billing before inviting real users so prompts/images are excluded from model training). `WEATHER_ENABLED` is `false` by default. For an approved private HTTPS origin build with `./gradlew assembleDebug -PapiUrl=https://your-private-host.example` from android. Do not include a trailing slash. Enable Smart helpers in Me to allow weather and on-demand photo/assistant helpers. See [operations](docs/OPERATIONS.md).

## Release

The debug key is for local QA only. The bundle under android/app/build/outputs/bundle/release is unsigned. Confirm the application ID, increment versionCode for subsequent releases and use an owner-controlled upload key. From android, run the following only after authorization. Let jarsigner prompt for passwords. Keep backups outside the repository.

```sh
jarsigner -keystore "$UPLOAD_KEYSTORE" -signedjar /secure/vaaleo-signed.aab app/build/outputs/bundle/release/app-release.aab "$UPLOAD_ALIAS"
jarsigner -verify -verbose -certs /secure/vaaleo-signed.aab
```

No automated deployment. See [review handoff](docs/REVIEW_HANDOFF.md).
