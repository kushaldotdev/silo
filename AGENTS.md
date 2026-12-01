# Silo — agent instructions

## Where the code lives (one copy only)

The working tree is **only** in WSL ext4:

```
WSL:     ~/projects/silo
Windows: \\wsl.localhost\Ubuntu-24.04\home\kushal\projects\silo
```

Open that UNC path in VS Code / Cursor / Explorer (Remote-WSL).

**GitHub is the only remote and the only backup.** There is one working tree (WSL ext4) and one
copy of the history (`origin` → `github.com/kushaldotdev/silo`). No bare repo on `D:`, no
`backup` remote, no second Windows tree — never sync with `cp`/`rsync`, and never re-add a
filesystem remote.

**Do not push on your own initiative.** The operator normally publishes to GitHub manually.
Pushing is allowed only when the request explicitly says to push ("push everything", "push now");
silence is not permission, and neither is a subagent brief that says to "land the fix" — a child
must commit and stop. Default behaviour: commit locally, leave the tree clean, report the commit.
When a push IS requested and it has to rewrite published history (rebasing out a commit), use
`git push --force-with-lease`, never `--force`.

**Do not copy the tree to `D:\` and build there.** Measured on this machine, from WSL, over
the same 224 source files:

| Operation | `/mnt/d` (9p) | ext4 | Factor |
| --- | --- | --- | --- |
| read every file | 2021 ms | 16 ms | 126x |
| create 300 small files | 2346 ms | 32 ms | 73x |
| stat every file | 391 ms | 7 ms | 56x |

A second Windows copy also silently caused real bugs: `rsync -a` reported hundreds of phantom
"changed" files (mode-only), and `cp` bumping a mtime defeated the build fast path. If a
Windows-side copy is ever needed, make it a **git peer**, not a file copy.

# Codebase Knowledge Graph (codebase-memory-mcp)

This project uses codebase-memory-mcp to maintain a knowledge graph of the codebase.
ALWAYS prefer MCP graph tools over grep/glob/file-search for code discovery.

## Priority Order

1. `search_graph` — find functions, classes, routes, variables by pattern
2. `trace_path` — trace who calls a function or what it calls
3. `get_code_snippet` — read specific function/class source code
4. `query_graph` — run Cypher queries for complex patterns
5. `get_architecture` — high-level project summary

## When to fall back to grep/glob

- Searching for string literals, error messages, config values
- Searching non-code files (Dockerfiles, shell scripts, configs)
- When MCP tools return insufficient results

## Examples

- Find a handler: `search_graph(name_pattern=".*OrderHandler.*")`
- Who calls it: `trace_path(function_name="OrderHandler", direction="inbound")`
- Read source: `get_code_snippet(qualified_name="pkg/orders.OrderHandler")`

## Testing the app (read before claiming it works)

If asked to **test, verify, check, or run the app**, read [`docs/TESTING.md`](docs/TESTING.md)
and the [`silo-app-testing`](.agents/skills/silo-app-testing/SKILL.md) /
[`verify-silo`](.agents/skills/verify-silo/SKILL.md) skills.

- **The bar:** "Tested" means `scripts/nest.sh up` + `scripts/ad.sh launch`, real UI controls
  driven, persisted state checked via `nest-state.sh`, screenshots inspected, and `crash-check`
  clean. Building or unit tests alone are not a UI pass.
- **Guardrails:** Debug package ID is `com.example.silo.debug` (never `com.example.silo`);
  `nest_hw` is a single emulator so **never run two agents against it in parallel**; **never run
  the emulator inside WSL** (framebuffer readback is broken — `scripts/nest.sh up` runs it on the
  Windows host and bridges ADB automatically).

## Parallel work: worktrees in, worktrees out

Every parallel or delegated change runs in its own `git worktree`, never in this checkout.
The lane is not finished when the code compiles — it is finished when the change is committed on
local `main`, the worktree is gone, and the branch is deleted. Publication is the operator's
separate step unless the request asks for it.

**Git history hygiene at session close (linear `main`, zero leftovers):**

- When a task or session finishes, **`main` must be the only local branch** (`git branch` lists
  only `* main`) and **zero worktrees** may remain (`git worktree list` shows only this
  checkout). **`main` is also the only branch on GitHub (`origin`)** — never push feature/lane
  branches to GitHub (and never push at all unless explicitly asked).
- **Check before removing existing worktrees:** Before removing any worktree that is not yours
  (or at session close), verify no other agent is actively working in it (`git -C <dir> status --porcelain`,
  active processes/subagents) so no in-progress work is lost; only remove idle/finished worktrees
  after landing or confirming they are safe to remove.
- **One clean commit per fix explaining what it fixed** — no `Merge branch '...'` commits left in
  local `main`. Cherry-pick, squash-per-fix, or `git rebase` onto the starting `main` commit (amending/linearizing only unpublished local commits) so every fix reads as a clear single commit.

**Get the change onto `main` — staging is not landing.**

`git apply --index`, `git add`, and a subagent "apply patch" step only write to the index.
`main` does not move until you commit. A dirty index with `HEAD` still on the old commit is the
usual reason a fix "does not show up". Run this before claiming anything landed:

```bash
git log --oneline -1            # must be the fix commit, not the previous one
git status --porcelain           # must be empty
git merge-base --is-ancestor <lane-branch> main && echo "lane work is on main"
```

Use `--is-ancestor`, **not** `git diff <lane-branch> main`. A subagent branch whose patch you
applied by hand still points at its original base, so `git diff` reports your own commit as
"missing from the lane" and looks like the lane has unsaved work. Ancestry answers the real
question: does `main` contain everything the lane had?

**Then clean up — untracked worktrees leak Gradle caches and disk.**

```bash
wtd <branch|dir>                        # normal path: removes worktree + drops app_wt_<slug>
git worktree remove --force --force <dir>   # when wtd refuses: branch checked out / staged changes
```

`wtd` cannot remove a worktree whose branch is checked out there and which holds staged
changes — it exits without doing anything and leaves the directory in place. In that situation
the two commands above are the working pair. Then:

```bash
git worktree prune
git branch -D <lane-branch>       # -D, not -d: lanes are never squash-merged
rmdir <parent> 2>/dev/null        # leave ~/projects/worktrees/silo/ empty, not littered
```

Verify afterwards: `git worktree list` shows only this checkout, and
`ls ~/projects/worktrees/silo/` is empty. Do not leave orphan `app_wt_*` databases either
— if the worktree had an `.env`, `wtd` drops its database; if you removed the directory by
hand, drop the database yourself.

Worktrees created by pi-subagents (`isolation: worktree`) live at
`~/projects/worktrees/silo/pi-worktree-<runid>-s0-0` on branch
`pi-subagents/<key>-<runid>-s0-t0`. They are **not** registered with `wt`, so `wtd` will not
find them by branch — pass the directory, or use `git worktree remove` directly.

## Codebase Map

| Area | Path | Key files / responsibility |
| --- | --- | --- |
| App entry | `app/src/main/java/com/example/silo/` | `MainActivity.kt` (deep links, intent routing), `SiloApp.kt` |
| Navigation & shell | `.../ui/navigation/`, `.../ui/` | `AppNavigation.kt`, `BottomNavItem.kt`, `MainScreen.kt` |
| Screens | `.../ui/screens/` | `HomeScreen.kt`, `DownloadsScreen.kt`, `LibraryScreen.kt`, `SettingsScreen.kt`, `PlayerScreen.kt`, `VideoDetailScreen.kt`, `SubscriptionsScreen.kt`, `StatisticsScreen.kt`, `NotificationsScreen.kt` |
| ViewModels | `.../ui/viewmodel/` | `HomeViewModel.kt`, `DownloadsViewModel.kt`, `LibraryViewModel.kt`, `PlayerViewModel.kt`, `VideoDetailViewModel.kt`, `SubscriptionsViewModel.kt`, `StatisticsViewModel.kt`, `NotificationsViewModel.kt`, `ExportImportViewModel.kt` |
| UI components & theme | `.../ui/components/`, `.../ui/theme/` | `UnifiedVideoCard.kt`, `SiloBottomNavigation.kt`, `Color.kt`, `Theme.kt`, `Type.kt` |
| Data, DB & sync | `.../data/` | `local/AppDatabase.kt`, `repository/*`, `preferences/*`, `backup/*`, `sync/*` |
| Extraction & services | `.../extraction/`, `.../service/` | `YouTubeExtractor.kt`, `DownloaderProvider.kt`, `DownloadService.kt`, `PlaybackService.kt`, `AudioExtractor.kt` |
| Background & updates | `.../worker/`, `.../updates/`, `.../di/` | `WorkScheduler.kt`, `SyncWorker.kt`, `UpdateManager.kt`, Hilt `*Module.kt` |
| Sync server | `sync-server/app/` | `main.py`, `database.py`, `models.py`, `schemas.py`, `routes/{devices,health,sync}.py` |

## Build & Run Commands

Build **natively in WSL** on ext4 (`~/projects/silo`). Do not shell out to
`cmd.exe`/`gradlew.bat`, and do not build from `/mnt/d` (~126x slower for Gradle's file I/O).

```bash
scripts/dev/build.sh            # incremental debug APK (skips Gradle when sources are unchanged)
scripts/dev/build.sh --abi x86_64 --offline  # fast emulator build (or NEST_ABI=x86_64)
scripts/dev/build.sh --all-abis # universal APK (required for arm64-v8a phones)
scripts/dev/build.sh --force    # always run Gradle
scripts/dev/build.sh clean      # clean then build
scripts/dev/fast-test.sh <Test> # incremental unit test loop
```

`NEST_ABI=x86_64` / `--abi <abi>` / `--all-abis` / `--offline` also work with `scripts/nest.sh up`.
Side effects to keep in mind:
- An `x86_64`-filtered APK will **not** install on an `arm64-v8a` phone without `--all-abis` or `--abi arm64-v8a`.
- `--offline` skips network dependency resolution; omit it after adding or updating a dependency.
- `scripts/dev/emulator.sh up` and `scripts/ad.sh prep-emulator` set `window_animation_scale`, `transition_animation_scale`, and `animator_duration_scale` to `0` on the emulator for faster `--settle`; set them back to `1` if you need to inspect visual animations.

Requires `JAVA_HOME` = JDK 21 (`/usr/lib/jvm/java-21-openjdk-amd64`) and `local.properties`
pointing at `sdk.dir=/home/kushal/Android/Sdk`; `build.sh` sets both and writes logs to
`~/.cache/silo/build.log`.

*(Legacy Windows scripts `build-debug.bat`, `build-release.bat`, `publish-to-github.bat`, and
`publish-to-github.ps1` remain at the repo root for manual Windows use only; do not use them
for WSL dev/test loops unless explicitly asked.)*

## Versioning & Changelog (`changelog/`)

- **Two-part versioning (`major.minor`):** Releases use two-number versions (`2.2.0` → `2.3` → `2.4`, …, `2.9` → `2.10`). `UpdateManager.isNewerVersion` pads segments with `0`, so `2.3` compares newer than `2.2.0` and `2.10` compares newer than `2.9`.
- **Per-version changelog files:** Store each release's notes in `changelog/v<version>.md` (e.g. [`changelog/v2.3.md`](changelog/v2.3.md)). `publish-to-github.ps1` auto-bumps `versionName` (`minor + 1`) and `versionCode`, commits & pushes the bump + tag, builds the release APK in WSL, reads `changelog/v<version>.md`, and creates a **draft** GitHub release (unless `-Publish` is passed). It aborts before bumping if `changelog/v<version>.md` is missing or empty.
- **How to write `changelog/v<version>.md` files** (matching `v2.0.0`–`v2.2.0` releases):
  1. Heading: `## Silo vX.Y`
  2. One short 1–2 sentence summary paragraph describing the release theme.
  3. Subheading: `### What's New Since \`vPREV\``
  4. 3–6 grouped, user-facing bullets in `- **Bold Topic:** Clear explanation of what changed and why it matters.` format. Reference exact **UI labels** in bold (e.g. **Import Backup**, **Continue watching**, **Auto-download**), not raw commit hashes or internal variable names. Keep the next unreleased `changelog/vX.Y.md` file updated as features/fixes land.
