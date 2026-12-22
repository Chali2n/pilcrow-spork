# Sporkdown — Handoff

## Current state

- Branch: `stage-1-explorer`. Checkpoint 1a is done (this commit); 1b is the next checkpoint.
- Repository: https://github.com/Chali2n/pilcrow-spork
- Base: PilcrowMD 1.1.7, upstream commit `19a2643644f9170b2b467356a8ec12ea17d224c2`, plus the fork README notice.
- Previous checkpoint commit: `c898517` ("wip: checkpoint 1a partial, builder ran out of credits").
- Full Stage 1 brief: `docs/stage-1-brief.md` in this repository.

## Checkpoints

- [x] 1a — Rename + hardening
- [ ] 1b — Wide access + repository
- [ ] 1c — Explorer panel
- [ ] 1d — Verification

Each checkpoint ends with its work committed and pushed to GitHub, with this file updated in the same commit. A checkpoint counts as done only once its commit is on GitHub.

## Done / verified

### Checkpoint 1a — Rename + hardening

- `c898517` already carried: applicationId `com.san.sporkdown`, app name "Sporkdown" in all locales and panel title, launcher icons, `allowBackup=false`, link-scheme confirmation dialog and strings, absolute `content://` image rejection (data: and document-relative paths allowed), log scrubbing, and removal of debug receivers/hooks from main source while the debug source set still builds.
- Finished in this commit:
  - Fixed the 1a resource failure: escaped the apostrophe in `values-it/strings.xml` (`un\'altra app`), which had blocked `mergeDebugResources`.
  - Fixed the partial commit's test compile error in `MarkdownImagesTest` (arguments to `render` were swapped in the direct-path image test).
  - Made the 1a link-confirmation Robolectric tests idle the main looper after clicking the dialog's Open button (`ReaderLinkResolverTest`).
  - Updated `WelcomeOpenButtonPositionTest` for the "Sporkdown" wordmark at font scale 2.0 (Open button top 307.2 dp; the pre-rename lockup measured 309.7 dp).
  - Generated and committed `app/gradle.lockfile` and `gradle/verification-metadata.xml` (RSA/SHA-256 verification, SHA-256 checksums) with `--write-locks --write-verification-metadata sha256`.
- Verified: `assembleDebug` succeeded (see "Build / test from a clean checkout" for the exact command; the daemon's default 3 GB heap exceeds this VM's memory, so the command passes a smaller `-Dorg.gradle.jvmargs` and in-process Kotlin compilation).
- Full unit-test results for 1a are recorded in the 1d handoff after the final clean run.

## Unverified

- Real-device / emulator behaviour. No emulator or device is available in this environment; only JVM/Robolectric tests and the debug APK build have run.
- Clean-from-scratch build, full unit tests, merged-manifest contents: checkpoint 1d.

## Known issues / blockers

- None known in the code. Environment limit: the VM has ~4 GB RAM, so Gradle needs a smaller heap than the repo's 3 GB default; run with the memory override shown below.

## Decisions / placeholders awaiting owner confirmation

- App name: "Sporkdown" (repo stays `pilcrow-spork`).
- Placeholder `applicationId`: `com.san.sporkdown` — flag it in the final report as owner-confirmable.
- Code package/namespace stays as upstream (`com.pilcrowmd`) to avoid import churn.

## Next concrete step

Continue on `stage-1-explorer` with checkpoint 1b (All-files access + `file://` repository branch), then 1c (Explorer panel) and 1d (clean verification + final handoff + PR).

## Build / test from a clean checkout

Requirements: JDK 21, Android SDK API 36 (minSdk 26). Build from `clean` for any result you report.

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest
```

On a machine with less than ~6 GB RAM, bound the Gradle daemon (the repo default is 3 GB) and compile Kotlin in-process:

```bash
./gradlew -Dorg.gradle.jvmargs="-Xmx1200m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8" \
  -Dorg.gradle.workers.max=1 -Pkotlin.compiler.execution.strategy=in-process assembleDebug
```

Secrets (keystores, passwords, tokens) stay out of git: environment variables or gitignored local files only.
