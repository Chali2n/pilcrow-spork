# Sporkdown — Handoff

## Current state

- Branch: `stage-1-explorer`. Checkpoint 1b is done (this commit); 1c is the next checkpoint.
- Repository: https://github.com/Chali2n/pilcrow-spork
- Base: PilcrowMD 1.1.7, upstream commit `19a2643644f9170b2b467356a8ec12ea17d224c2`, plus the fork README notice.
- Last pushed checkpoint before this one: `6277805` (stage-1a).
- Full Stage 1 brief: `docs/stage-1-brief.md` in this repository.

## Checkpoints

- [x] 1a — Rename + hardening
- [x] 1b — Wide access + repository
- [ ] 1c — Explorer panel
- [ ] 1d — Verification

Each checkpoint ends with its work committed and pushed to GitHub, with this file updated in the same commit. A checkpoint counts as done only once its commit is on GitHub.

## Done / verified

### Checkpoint 1a — Rename + hardening (`6277805`)

- `c898517` + `6277805`: applicationId `com.san.sporkdown`, app name "Sporkdown" in all locales and the panel title, new launcher icons, `allowBackup=false`, link-scheme confirmation dialog and strings (all locales), absolute `content://` image rejection (data: and document-relative paths, including direct-path notes, allowed), log scrubbing, debug hooks/receivers removed from main source while the debug source set still builds.
- Build fixes: escaped apostrophe in `values-it/strings.xml`; fixed swapped `render` arguments in the direct-path image test; idled the main looper after clicking the link-confirmation Open button in Robolectric; updated the large-text welcome position for the "Sporkdown" lockup (307.2 dp).
- `app/gradle.lockfile` and `gradle/verification-metadata.xml` are generated and committed.

### Checkpoint 1b — Wide access + repository (this commit)

- `AndroidManifest.xml`: `MANAGE_EXTERNAL_STORAGE` (`tools:ignore="ScopedStorage"`), `READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="29"`, `requestLegacyExternalStorage="true"`. INTERNET stays absent; Mermaid WebView lockdown untouched.
- `repository/AllFilesAccess.kt`: `isGranted(context)` uses `Environment.isExternalStorageManager()` on API 30+ and the legacy permissions on API 26–29; `settingsIntent(context)` returns `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` (package-scoped) on API 30+ and null below; `legacyPermissions` holds READ/WRITE_EXTERNAL_STORAGE.
- `LocalFileRepository` branches on `file://`:
  - read via `File` streams with the same 20 MiB cap and UTF-8 check; save truncates in place, fsyncs, and uses the same WAL slot/journal, baseline fingerprint and conflict verdict as `content://`.
  - recovery (`recoverPendingSaves`, `verdictFor`, `commitFileToTarget`, `withTargetStream`, `fingerprintOfTarget`) works over `File` for `file://`.
  - `take/releasePersistableUriPermission` succeed as no-ops; `hasPersistedPermission`/`hasPersistedWritePermission` answer from All-files access plus path readability/writability; `checkFile` and `displayName` use `File` stats.
  - `fileStatsAnswer(uri)` gives live-reload stats for `file://`; `MarkdownViewModel` allows both schemes in the change-check gate and size compare, and the factory routes `file://` to `fileStatsAnswer`.
- `FilePanelViewModel.folderNameOf`: Recent/Favorites rows for `file://` show the parent folder's name.
- `DefaultAppContainer` wires `AllFilesAccess.isGranted(appContext)` after this checkpoint (see 1c commit); the repository's default parameter already checks `Environment.isExternalStorageManager()`.
- Tests: `LocalFileRepositoryFileSchemeTest` covers read/save byte-for-byte with CRLF, non-UTF-8, 20 MiB cap, missing file/checkFile/displayName/stats, permission predicates, no-op persistable permission, crashed-save recovery, conflict preservation, and successful save slot cleanup. `FilePanelViewModelTest` covers parent-folder labels for path recents/favorites.

## Unverified

- Real-device / emulator behaviour (no emulator or device in this environment; JVM/Robolectric tests and the debug APK only).
- Clean-from-scratch build, full unit tests and merged-manifest report: checkpoint 1d.

## Known issues / blockers

- None known in code. Environment: ~4 GB RAM VM; pass the smaller Gradle heap / in-process Kotlin flags shown below.

## Decisions / placeholders awaiting owner confirmation

- App name: "Sporkdown" (repo stays `pilcrow-spork`).
- Placeholder `applicationId`: `com.san.sporkdown` — flag it in the final report as owner-confirmable.
- Code package/namespace stays as upstream (`com.pilcrowmd`).
- API 26–29 uses legacy storage permissions with `requestLegacyExternalStorage`; API 30+ uses `MANAGE_EXTERNAL_STORAGE`.

## Next concrete step

Checkpoint 1c: Explorer tab (roots, lazy listing, breadcrumbs, create-note-here, phone drawer/landscape pinning, Back intents, translations, tests), then 1d clean verification and PR.

## Build / test from a clean checkout

Requirements: JDK 21, Android SDK API 36 (minSdk 26). Build from `clean` for any result you report.

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest
```

On a machine with less than ~6 GB RAM, bound the Gradle daemon (repo default is 3 GB) and compile Kotlin in-process:

```bash
./gradlew -Dorg.gradle.jvmargs="-Xmx1200m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8" \
  -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process assembleDebug
```

Secrets (keystores, passwords, tokens) stay out of git: environment variables or gitignored local files only.
