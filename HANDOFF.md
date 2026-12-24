# Sporkdown — Handoff

## Current state

- Branch: `stage-1-explorer`. All four checkpoints (1a, 1b, 1c, 1d) are done and pushed to GitHub.
- Repository: https://github.com/Chali2n/pilcrow-spork (PR from `stage-1-explorer` into `main` carries the checkpoint checklist).
- Base: PilcrowMD 1.1.7, upstream commit `19a2643644f9170b2b467356a8ec12ea17d224c2`, plus the fork README notice.
- Pushed checkpoints: `6277805` (1a), `bf5d410` (1b), `4f0aff2` (1c); 1d is the HEAD commit of `origin/stage-1-explorer` (this handoff, verification metadata/lockfile update, and the `EmptyTabPictureTest` fix).
- Full Stage 1 brief: `docs/stage-1-brief.md`.

## Checkpoints

- [x] 1a — Rename + hardening
- [x] 1b — Wide access + repository
- [x] 1c — Explorer panel
- [x] 1d — Verification

Each checkpoint ends with its work committed and pushed to GitHub, with this file updated in the same commit. A checkpoint counts as done only once its commit is on GitHub.

## Environment used for verification

- Temurin JDK `21.0.13.1+2` (`/tmp/tools/jdk-21.0.13.1+2`).
- Android SDK at `/tmp/tools/sdk`: platform `android-36`, build-tools `36.0.0` and `34.0.0`.
- Gradle wrapper `8.11.1`; Android Gradle Plugin `8.7.3` (prints its usual compileSdk 36 "tested up to 35" warning); Kotlin `2.3.10`.
- VM with about 4 GB RAM: use the bounded daemon heaps below. A 3 GB default daemon can be OOM-killed.

## Done / verified

### Checkpoint 1a — Rename + hardening

- applicationId `com.san.sporkdown`, app name "Sporkdown" in all locales and the panel title, new launcher icons, `allowBackup=false`, link-scheme confirmation dialog and strings, absolute `content://` image rejection, log scrubbing, debug hooks removed from main source, lockfile + verification metadata.
- Issue-report link points at the fork repository (`ContactLinks.ISSUE_REPORT_URL` = `https://github.com/Chali2n/pilcrow-spork/issues/new/choose`).
- Build fixes: escaped apostrophe in `values-it/strings.xml`; swapped `render` arguments fixed in the direct-path image test; link-confirmation Robolectric tests idle the main looper before asserting; large-text welcome position updated for the "Sporkdown" lockup.

### Checkpoint 1b — Wide access + repository

- Manifest: `MANAGE_EXTERNAL_STORAGE` (`tools:ignore="ScopedStorage"`), legacy READ/WRITE permissions with `maxSdkVersion="29"`, `requestLegacyExternalStorage="true"`; INTERNET stays absent.
- `AllFilesAccess`: `isGranted` (API 30+ `Environment.isExternalStorageManager()`, API 26–29 legacy permission check), package-scoped settings intent, legacy permission list.
- `LocalFileRepository` `file://` branch: File-stream reads/saves with the same 20 MiB cap, UTF-8 check, truncating in-place save, WAL slot, baseline fingerprint conflict check, recovery and fsync; no-op persistable permissions; predicates from All-files access plus path readability/writability; `checkFile`/`displayName` from File stats; `fileStatsAnswer` for live reload and the change-check gate open to both schemes.
- `FilePanelViewModel.folderNameOf` returns the parent folder name for path files (Recent and Favorites).
- Tests: `LocalFileRepositoryFileSchemeTest`, `FilePanelViewModelTest` additions.

### Checkpoint 1c — Explorer panel

- `repository/PathExplorerRepository.kt`: `ExplorerRoot`, `ExplorerEntry`, `ExplorerListing` (`Listed`/`Unreadable`/`Missing`), `LocalPathExplorerRepository` (roots = internal storage + mounted removable volumes; lazy single-directory listing, folders first then files in natural order, hidden entries optional; `Android/data` and `Android/obb` and descendants reported Unreadable; create-note collision check case-insensitive; `.md`/`.markdown`/`.txt` openable).
- `viewmodel/ExplorerViewModel.kt`: roots view (`place == null`), `ExplorerPlace` with breadcrumbs, lazy listing off the main thread, open root/quick/folder, up, breadcrumb jump, show-hidden toggle, create-note states (`Idle`/`Creating`/`NameTaken`/`Failed`/`Created`), `refreshAccess()` re-checking All-files access, and `refresh()` called on resume, on tab selection, and when the drawer/panel shows.
- `ui/components/FilePanelExplorer.kt`: Explorer tab UI — access explanation + "Allow all files access" button when not granted; roots view with Storage and Quick access (Documents, Downloads); path bar with up and tappable breadcrumb segments; hidden-files switch; folder/file rows (size + modified date for files; non-openable files muted); highlighted open path file; empty/missing/unreadable notices; uses string resources for all visible text.
- Panel integration: `FilePanelTab.EXPLORER`, `FilePanelState.explorer`/`explorerNewFileOpen`/`openDocumentUri`, `FilePanelActions` explorer callbacks, "Create note here" button in `FilePanelButtons` (dimmed when read-only; hidden while loading/unreadable/missing), Explorer `NewFileDialog` reusing the existing form; `ExplorerViewModel` factory wired through `AppContainer`/`DefaultAppContainer`/`MainActivity`.
- Phone and tablet layout (`PanelLayout.kt`, `MainScreen.kt`):
  - Phone Files button always offered; portrait/narrow landscape opens the Explorer panel as a 300 dp left-edge slide-in drawer over the document (one drawer shared with the TOC; opening TOC resets Explorer mode). Closes on file open, scrim tap, Back, document close.
  - Phone landscape pins the panel at 300 dp beside the document when shown and `width >= 300 + 1 + 400 = 701 dp`; rotating with the drawer open pins it; Back hides the pinned panel.
  - Tablet behaviour stays upstream (360 dp panel, Files button only on tablet portrait wide enough, upstream TOC and panel rules).
- Back handling (`BackNavigation.kt`): new `ExplorerUp` and `CloseExplorerDrawer` intents; overlay order explorer-up → close explorer drawer → existing intents (Files, search, TOC drawer, Licenses, Settings, hide panel). Explorer-up is off while search is showing and while Settings/Licenses/Files cover the panel.
- Strings: 16 new Explorer keys in English, plus translations for de/es/fr/hi/it/pl/uk/zh-rCN; non-translatable path separator.
- Tests: `PathExplorerRepositoryTest`, `ExplorerViewModelTest`, `PanelLayoutTest`, `BackNavigationTest`, `TranslationsTest`, `NoHardcodedUiStringsTest`, plus existing MainScreen/FilePanel tests.

### Checkpoint 1d — Verification

- **Verification metadata fix:** the license-report POM configuration (`:app:pomsdebuglicenseDebugReport`) was not covered by the generated metadata, so a clean build failed at `:app:licenseDebugReport`. Regenerated `gradle/verification-metadata.xml` and `app/gradle.lockfile` with the license task forced to resolve (`--write-verification-metadata sha256 --write-locks :app:licenseDebugReport`), then proved a clean build passes **without** any write flags. Both files are committed in 1d.
- **Test fix:** `EmptyTabPictureTest` now checks only tabs that use `EmptyTab` (Recent, Favorites, My folders). The new Explorer tab has its own access/roots/listing states and never draws the empty-list picture.
- **Clean debug build (no write flags):**
  ```bash
  export JAVA_HOME=/tmp/tools/jdk-21.0.13.1+2
  export PATH=$JAVA_HOME/bin:$PATH
  export ANDROID_HOME=/tmp/tools/sdk ANDROID_SDK_ROOT=/tmp/tools/sdk
  export GRADLE_USER_HOME=/tmp/gradle-home
  ./gradlew -Dorg.gradle.jvmargs="-Xmx2000m -XX:MaxMetaspaceSize=768m -XX:ReservedCodeCacheSize=256m -Dfile.encoding=UTF-8" \
    -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process clean assembleDebug
  ```
  Result: `BUILD SUCCESSFUL in 2m 28s`, `42 actionable tasks: 42 executed`.
- **APK:** `app/build/outputs/apk/debug/app-debug.apk`, 28,924,909 bytes, SHA-256 `3fbafc186d44dfdc0d61e436809ea192f22df7b9c269adf1d287dff9d5f4db94`; package `com.san.sporkdown.debug`, versionName `1.1.7`, versionCode `26`, label `Sporkdown debug`.
- **Full unit/Robolectric suite:**
  ```bash
  ./gradlew -Dorg.gradle.jvmargs="-Xmx900m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8" \
    -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process testDebugUnitTest
  ```
  Result: `BUILD SUCCESSFUL in 11m 41s`; **3275 tests, 0 failures, 0 errors, 7 skipped** (396 test suite XML files). Test classes were compiled beforehand with `compileDebugUnitTestKotlin` using a 1500m daemon heap, because this 4 GB VM OOM-kills a 1500m daemon together with the 1 GB test JVM. No source file changed between that test run and the clean build (only `gradle/verification-metadata.xml` and `app/gradle.lockfile`).
- **Merged manifest report** (`app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml`, package `com.san.sporkdown.debug`). Every permission:
  - `android.permission.MANAGE_EXTERNAL_STORAGE`
  - `android.permission.READ_EXTERNAL_STORAGE` (`maxSdkVersion="29"`)
  - `android.permission.WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="29"`)
  - `com.san.sporkdown.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (package-scoped, generated for the debug applicationId)
  - `android.permission.POST_NOTIFICATIONS`
  - `android.permission.INTERNET` is **absent** from both the merged manifest and the APK (`aapt2 dump permissions` agrees).
  - Application attributes: `allowBackup="false"`, `requestLegacyExternalStorage="true"`.

## Unverified

- Real-device / emulator behaviour (no emulator or device in this environment; only JVM/Robolectric tests, the debug APK and static APK/manifest inspection).
- In particular these "Done means" flows are not exercised on a device: fresh install → All-files grant → browse shared storage; system settings round-trip on resume; real removable-volume listing; phone drawer gesture / landscape pinning on screen; opening and saving a `.md` from Downloads; kill-app draft recovery for `file://` documents; install beside upstream PilcrowMD.
- The debug APK was built and inspected with `aapt2`, not installed.

## Known issues / blockers

- None known in code.
- Environment only: ~4 GB RAM VM. Bound the Gradle daemon (3 GB repo default) and compile Kotlin in-process as shown below; keep the daemon at ~900m for full test runs so the 1 GB test worker survives.

## Decisions / placeholders awaiting owner confirmation

- **Placeholder `applicationId`: `com.san.sporkdown`** — owner-confirmable. Debug builds add the upstream `.debug` suffix (`com.san.sporkdown.debug`).
- App name "Sporkdown" (repo stays `pilcrow-spork`); code package/namespace stays upstream (`com.pilcrowmd`).
- Issue-report link uses the fork repository `https://github.com/Chali2n/pilcrow-spork/issues/new/choose`; the store-listing link follows the applicationId.
- API 26–29 uses legacy storage permissions with `requestLegacyExternalStorage`; API 30+ uses `MANAGE_EXTERNAL_STORAGE`.
- Explorer's Files button on phones switches the panel to the Explorer tab; tablets keep upstream tab behaviour.

## Deliberate upstream parity

- Tablet layout and Files-button rules match upstream (360 dp panel, no phone drawer on tablets).
- SAF routes (Recent, Favorites, My folders, open-file picker) and the My-folders overflow entry stay as upstream; Explorer is an additional path, not a replacement.
- Only `.md`, `.markdown` and `.txt` files are openable in Explorer; all other files are muted and not tappable. `.txt` opens in the existing reader/editor as upstream.
- `LocalFileRepository` keeps in-place truncating saves, 20 MiB cap, WAL journal, conflict check, draft recovery and line-ending preservation for both schemes; no Save-As detour for `file://`.
- Reader link confirmation, image restrictions, Mermaid WebView lockdown, INTERNET removal and `allowBackup=false` stay as hardened upstream.
- Stage 2 items (rename/delete/create folder, identity unification, filename/content search, explorer depth options) are not built.

## Next concrete step

Hand off to the owner: confirm the `applicationId` placeholder, then run the "Done means" acceptance pass on a device/emulator. The PR from `stage-1-explorer` into `main` lists every checkpoint as a checked item.

## Build / test from a clean checkout

Requirements: JDK 21, Android SDK API 36 (minSdk 26). Build from `clean` for any result you report.

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest
```

On a machine with less than ~6 GB RAM, bound the Gradle daemon (repo default is 3 GB) and compile Kotlin in-process:

```bash
./gradlew -Dorg.gradle.jvmargs="-Xmx2000m -XX:MaxMetaspaceSize=768m -XX:ReservedCodeCacheSize=256m -Dfile.encoding=UTF-8" \
  -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process clean assembleDebug

./gradlew -Dorg.gradle.jvmargs="-Xmx900m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8" \
  -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process testDebugUnitTest
```

Secrets (keystores, passwords, tokens) stay out of git: environment variables or gitignored local files only.
