# Sporkdown — Handoff

## Current state

- Branch: `stage-1-explorer`. Checkpoints 1a, 1b and 1c are done; 1d (clean verification) is next.
- Repository: https://github.com/Chali2n/pilcrow-spork
- Base: PilcrowMD 1.1.7, upstream commit `19a2643644f9170b2b467356a8ec12ea17d224c2`, plus the fork README notice.
- Last pushed checkpoint before this one: `bf5d410` (stage-1b).
- Full Stage 1 brief: `docs/stage-1-brief.md` in this repository.

## Checkpoints

- [x] 1a — Rename + hardening
- [x] 1b — Wide access + repository
- [x] 1c — Explorer panel
- [ ] 1d — Verification

Each checkpoint ends with its work committed and pushed to GitHub, with this file updated in the same commit. A checkpoint counts as done only once its commit is on GitHub.

## Done / verified

### Checkpoint 1a — Rename + hardening

- applicationId `com.san.sporkdown`, app name "Sporkdown" in all locales and the panel title, new launcher icons, `allowBackup=false`, link-scheme confirmation dialog and strings, absolute `content://` image rejection, log scrubbing, debug hooks removed from main source, lockfile + verification metadata.
- Build fixes: escaped apostrophe in `values-it/strings.xml`; swapped `render` arguments fixed in the direct-path image test; link-confirmation Robolectric tests idle the main looper before asserting; large-text welcome position updated for the "Sporkdown" lockup.

### Checkpoint 1b — Wide access + repository

- Manifest: `MANAGE_EXTERNAL_STORAGE` (`tools:ignore="ScopedStorage"`), legacy READ/WRITE permissions with `maxSdkVersion="29"`, `requestLegacyExternalStorage="true"`; INTERNET stays absent.
- `AllFilesAccess`: `isGranted` (API 30+ `Environment.isExternalStorageManager()`, API 26–29 legacy permission check), package-scoped settings intent, legacy permission list.
- `LocalFileRepository` `file://` branch: File-stream reads/saves with the same 20 MiB cap, UTF-8 check, truncating in-place save, WAL slot, baseline fingerprint conflict check, recovery and fsync; no-op persistable permissions; predicates from All-files access plus path readability/writability; `checkFile`/`displayName` from File stats; `fileStatsAnswer` for live reload and the change-check gate open to both schemes.
- `FilePanelViewModel.folderNameOf` returns the parent folder name for path files (Recent and Favorites).
- Tests: `LocalFileRepositoryFileSchemeTest`, `FilePanelViewModelTest` additions.

### Checkpoint 1c — Explorer panel (this commit)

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
- Tests: `PathExplorerRepositoryTest` (roots, order, hidden, empty/missing/unreadable, create-note, openable names), `ExplorerViewModelTest` (access, navigation, breadcrumbs, up, hidden, create-note), `PanelLayoutTest` (phone pin threshold/width, Files button, hideable panel, pane widths), `BackNavigationTest` (Explorer up/drawer order), `TranslationsTest` and `NoHardcodedUiStringsTest` pass.

## Unverified

- Real-device / emulator behaviour (no emulator or device in this environment; JVM/Robolectric tests and the debug APK only). In particular the phone drawer gestures, system All-files settings round-trip, and removable-volume listing are tested only through fakes/unit logic.
- Clean-from-scratch build, full unit tests, merged-manifest report: checkpoint 1d.

## Known issues / blockers

- None known in code. Environment: ~4 GB RAM VM; pass the smaller Gradle heap / in-process Kotlin flags shown below.
- Test worker memory: a full `testDebugUnitTest` run should use a modest Gradle daemon heap (see below) so the 1 GB test JVM is not killed by the host OOM killer.

## Decisions / placeholders awaiting owner confirmation

- App name: "Sporkdown" (repo stays `pilcrow-spork`).
- Placeholder `applicationId`: `com.san.sporkdown` — flag it in the final report as owner-confirmable.
- Code package/namespace stays as upstream (`com.pilcrowmd`).
- API 26–29 uses legacy storage permissions with `requestLegacyExternalStorage`; API 30+ uses `MANAGE_EXTERNAL_STORAGE`.
- Explorer's Files button on phones sets the panel tab to Explorer when opening; tablets keep the upstream tab behaviour.
- `.txt` files open in the reader/editor (viewing/editing as upstream); all other non-markdown files are muted and not tappable in the Explorer.

## Next concrete step

Checkpoint 1d: clean build + full unit tests, merged-manifest report, APK, final report in this file, push, and open/update the PR from `stage-1-explorer`.

## Build / test from a clean checkout

Requirements: JDK 21, Android SDK API 36 (minSdk 26). Build from `clean` for any result you report.

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest
```

On a machine with less than ~6 GB RAM, bound the Gradle daemon (repo default is 3 GB) and compile Kotlin in-process:

```bash
./gradlew -Dorg.gradle.jvmargs="-Xmx1200m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=160m -Dfile.encoding=UTF-8" \
  -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process assembleDebug
```

Secrets (keystores, passwords, tokens) stay out of git: environment variables or gitignored local files only.
