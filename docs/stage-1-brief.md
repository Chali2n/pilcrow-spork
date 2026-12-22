# PilcrowMD Fork — Stage 1 Build Brief

## TL;DR / Scope

Fork PilcrowMD (open-source Android Markdown reader/editor, GPL-3.0-or-later) and add two things: **wide filesystem access** and a **file-explorer side panel on phones**. Everything Pilcrow already does — rendered reading view, source editor, themes, folders, favorites, recents, PDF export, Mermaid diagrams, crash-safe saving — stays working as it is.

Deliver Stage 1 as defined below: a buildable project, an installable APK, build instructions, and a short report of what was actually tested. Stage 2 items are listed at the end as design context so Stage 1 choices leave room for them; Stage 1 is the deliverable.

## Base

- Upstream: https://github.com/pilcrowmd/pilcrow — pin the fork base to commit `19a2643644f9170b2b467356a8ec12ea17d224c2` (versionName 1.1.7). Report the environment you find (JDK, Android SDK, Gradle) in your final report.
- Stack as upstream: Kotlin, Jetpack Compose, single activity, minSdk 26, targetSdk 36, JDK 21. Build from `clean` for any result you report (upstream pins Kotlin to match its editor dependency; incremental builds can report phantom errors).
- License: the fork is GPL-3.0-or-later like upstream. Keep all license files, the EPL exception file, in-app license notices, and upstream attribution intact. Publish-ready source is part of the deliverable.

## Working in GitHub — checkpoints and handoff

This build may change hands between agents, so the repository is the memory. Work in the fork repository https://github.com/Chali2n/pilcrow-spork, on a branch named `stage-1-explorer` (continue that branch if it already exists).

- **First action:** read `HANDOFF.md` in the repo root if present, plus the latest commits on the branch, and resume from the state they describe. In your first checkpoint, copy this brief into the repo as `docs/stage-1-brief.md` so the next agent finds it in-tree.
- **Checkpoints:** work in these checkpoints, in order, each ending in a commit pushed to GitHub:
  1. **1a — Rename + hardening:** applicationId/name/icons, backup fix, link-scheme confirmation, image destination restriction, log scrubbing, debug-hook removal, dependency lockfile.
  2. **1b — Wide access + repository:** All-files access flow, `file://` scheme branch in the repository and permission predicates, live-reload for path documents, scheme-branch tests.
  3. **1c — Explorer panel:** Explorer tab, lazy listing, breadcrumbs, create-note-here, phone drawer + landscape pinning, back-intent wiring, layout tests.
  4. **1d — Verification:** clean build, full unit tests, merged-manifest report, APK, final handoff update.
- **After every checkpoint:** update `HANDOFF.md`, commit it with the checkpoint's work, and push. A checkpoint counts as done when its commit is on GitHub. Commit messages name the checkpoint, e.g. `stage-1b: file:// repository branch + All-files access flow`.
- **`HANDOFF.md` contents, kept current:** current checkpoint and branch; last pushed commit; what is done and verified (with the exact commands run and their results); what is unverified; known issues/blockers; decisions made and placeholder values awaiting owner confirmation; the next concrete step; how to build and test from a clean checkout. Write it for a capable stranger picking the work up cold.
- **Pull request:** open or update a PR from `stage-1-explorer` when your tooling allows it, with the checkpoint list as a checklist in the PR body. The pushed branch + `HANDOFF.md` are the essential handoff either way.
- **Secrets stay out of git:** signing keystores, passwords, and tokens live in environment variables or gitignored local files only. Release signing reads from those, as upstream already does.
- **If push access is unavailable** in your environment, say so plainly in your final report, name the branch and local commits, and deliver the work as a patch or archive the owner can push — and still write `HANDOFF.md` so it travels with the code.

## Rename (Stage 0, small)

- New `applicationId` so the fork installs beside PilcrowMD (working placeholder: `com.san.sporkdown` — flag it in your report as owner-confirmable). Keep the code package/namespace as upstream to avoid import churn.
- New app name "Sporkdown" (repo stays `pilcrow-spork`) in `app_name` / `file_panel_title` and launcher icons replaced with a simple distinct icon.
- The About/contact links point to the fork's own issue tracker placeholder; the store-listing link follows the new applicationId automatically.

## Wide filesystem access

- Add Android **All files access** (`MANAGE_EXTERNAL_STORAGE`): manifest declaration, an in-app explanation screen/state with a button to the system settings page (`ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`), and a re-check of `Environment.isExternalStorageManager()` on resume.
- With access granted, the explorer browses shared storage by direct path — Documents, Downloads, and every other folder on the volume, plus removable volumes where present. No folder picking needed for this route.
- With access not granted, the existing SAF routes (Recent, Favorites, My folders, open-file picker) keep working exactly as upstream, and the explorer tab shows the explanation + settings button.
- Directories Android keeps private (other apps' `Android/data/`) appear as an unreadable state with a plain explanation, distinct from an empty folder.

## File identity and repository

- File identity stays `android.net.Uri` throughout the app, as upstream. A direct-path file is represented as a `file://` Uri and flows through recents, favorites, scroll positions, drafts, and the save journal in that form.
- `LocalFileRepository` branches on Uri scheme: `content://` keeps the existing ContentResolver path; `file://` reads/writes via `java.io.File` streams. The write-ahead save journal, fingerprint conflict check, draft recovery, line-ending preservation, UTF-8 save refusal, and 20 MiB read cap apply identically to both schemes. Save truncates in place, matching upstream behaviour.
- Permission predicates (`hasPersistedPermission`, `hasPersistedWritePermission`) answer for `file://` from All-files access state plus path readability/writability, so path documents open as fully editable (no transient/read-only routing, no Save-As detour). Persistable-permission take/release calls succeed as no-ops for `file://`.
- `checkFile`, `displayName`, and the open-file change check (live reload) work for `file://` via `File` stats; the change check's scheme gate opens to both schemes.
- Recents/favorites rows for path files show the parent folder name as their label.

## Explorer side panel

- A new **Explorer** tab in the existing file panel, alongside Recent, Favorites, and My folders.
- Listing is lazy, one directory at a time: folders first, then files, natural sort; each row shows name, and for files size + modified date. Breadcrumb/path bar shows the current location; tapping a breadcrumb segment jumps there; Back goes up one level before it closes anything.
- Roots view lists the shared-storage root and any removable volumes, with quick entries for Documents and Downloads.
- All files are listed. Markdown/text files (`.md`, `.markdown`, `.txt`) open in the reader/editor on tap; other files are visually muted. Dotfiles/dotfolders are hidden by default with a show-hidden toggle in the explorer.
- The currently open file is highlighted in the listing. The listing refreshes on return to the panel and on app resume.
- **Create note here:** a button in the explorer creates a new empty `.md` file in the current folder (name prompt, collision check) and opens it.
- On phones in portrait, the panel opens as a slide-in drawer over the open document via a toolbar Files button (and closes on file open, scrim tap, or Back). In landscape, the panel pins beside the document at a narrower explorer width (~300dp) when the window is wide enough for panel + readable document; otherwise the drawer form applies. Tablet behaviour stays as upstream.
- Back handling integrates with the existing back-intent resolver: explorer-up, then drawer-close, then existing intents, with only one left-edge drawer (explorer or table-of-contents) open at a time.

## Hardening carried into the fork

- Manifest keeps the INTERNET permission removal exactly as upstream, and the Mermaid WebView lockdown (no JS bridge, request allowlist, CSP) stays byte-for-byte in behaviour.
- `allowBackup` is set to `false` (or equivalent exclusion rules covering the DataStores), so recents/favorites/folder metadata stays on-device. Drafts and the save journal already live in `noBackupFilesDir`.
- Reader link taps open externally for http, https, mailto, and tel schemes; other schemes show a confirmation naming the destination app/scheme before opening.
- Images load from `data:` URIs and paths relative to the open document (granted folder or direct path); absolute `content://` image destinations in a document show the placeholder.
- Log lines carry exception classes and counts, with document URIs and document text kept out of logs.
- Debug fault-injection hooks are removed from main source; the debug source set keeps working without them.
- A Gradle dependency lockfile and verification metadata are generated and committed; the Mermaid build-time download keeps its pinned version and SHA-256 verification.

## Done means

- Fresh install → explorer tab explains All files access → grant it in system settings → return to the app → shared storage is browsable by path, Documents/Downloads reachable in two taps, no folder picking.
- Open a `.md` from Downloads in the explorer → rendered view and editor both work → edit → save → the file on disk has the new text, line endings preserved.
- With a document open on a phone, the Files button slides the explorer over it; opening another note from the drawer swaps documents (dirty-document prompt behaves as upstream); landscape pins the panel beside the document.
- Create a note in an explorer folder, type, save, reopen from the explorer — text is there.
- Edit the open file in another app → live reload notices as upstream (clean reload / dirty banner).
- Kill the app mid-edit → draft recovery offers the unsaved text on reopen, for path documents too.
- Revoke All files access → SAF routes (Recent/Favorites/My folders/picker) still work; explorer shows the grant explanation.
- Merged manifest report in your final message: every permission in the built APK listed, INTERNET absent, `MANAGE_EXTERNAL_STORAGE` present.
- Clean build passes, unit tests pass (new scheme-branch and layout tests included), APK installs beside upstream PilcrowMD.
- Final report: environment found, what was built, what was actually tested (and on what — emulator/device/none), placeholder values needing owner confirmation, and any place Stage 1 behaviour deliberately matches upstream instead of improving on it.
- Handoff complete on GitHub: every checkpoint committed and pushed on `stage-1-explorer`, `HANDOFF.md` current, PR open/updated where tooling allows, and your final report links the branch/PR and names the head commit.

## Stage 2 context (design for it, build it later)

- File operations in the explorer: rename, delete (with confirm and open-document/draft/recents fix-ups), create folder, MediaStore visibility after mutations.
- Identity unification: the same physical file reached by path and by SAF presents as one recent/favorite/draft/scroll position.
- Note-to-note links and relative images resolve by direct path for path documents, bounded at the storage root.
- Filename search across shared storage (bounded, cancellable); content search as its own later decision.
- Explorer depth: sort options, live directory refresh, save-as into explorer locations without a picker.
