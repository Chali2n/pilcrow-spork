# Sporkdown — Handoff

## Current state

- Stage 1 has not started. No checkpoint work has been done yet.
- Repository: https://github.com/Chali2n/pilcrow-spork
- Base: PilcrowMD 1.1.7, upstream commit `19a2643644f9170b2b467356a8ec12ea17d224c2`, plus the fork README notice.
- Working branch for Stage 1: `stage-1-explorer` (create it from `main` if it does not exist; continue it if it does).
- Full Stage 1 brief: `docs/stage-1-brief.md` in this repository. Read it before starting.

## Checkpoints

- [ ] 1a — Rename + hardening
- [ ] 1b — Wide access + repository
- [ ] 1c — Explorer panel
- [ ] 1d — Verification

Each checkpoint ends with its work committed and pushed to GitHub, with this file updated in the same commit. A checkpoint counts as done only once its commit is on GitHub.

## Done / verified

- Fork created from the pinned upstream commit above; fork README notice added.
- Upstream source was statically vetted before forking (no INTERNET permission, no network/analytics code, locked-down Mermaid WebView, crash-safe save journal). Nothing was built or executed during that vet.

## Unverified

- Clean build, unit tests, and merged-manifest contents — first fork build is the verification gate (checkpoint 1d, with early checks welcome sooner).
- Runtime behaviour on a device.

## Known issues / blockers

- None known. If push access is unavailable in your environment, say so plainly in your report, name the branch and local commits, and deliver a patch/archive the owner can push.

## Decisions / placeholders awaiting owner confirmation

- App name: "Sporkdown" (repo stays `pilcrow-spork`).
- Placeholder `applicationId`: `com.san.sporkdown` — flag it in your report as owner-confirmable.
- Code package/namespace stays as upstream to avoid import churn.

## Next concrete step

Create/continue `stage-1-explorer`, then checkpoint 1a (rename + hardening) exactly as specified in `docs/stage-1-brief.md`. Update this file with what was done, the exact commands run and their results, what remains unverified, and the next step — then commit and push.

## Build / test from a clean checkout

Requirements: JDK 21, Android SDK API 36 (minSdk 26). Build from `clean` for any result you report.

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest
```

Secrets (keystores, passwords, tokens) stay out of git: environment variables or gitignored local files only.
