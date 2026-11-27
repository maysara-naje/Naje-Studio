# NOV27-3a Notes — Android Naje Build Screen

## Summary of Changes

All 5 acceptance items for `nov27-3a` have been implemented and verified with `./gradlew :app:compileDebugKotlin -q --offline` and `./gradlew :app:assembleDebug -q --offline`.

| # | Item | Status | Commit | Files |
|---|---|---|---|---|
| 1 | Gate & enrich Build black preview card (`PublishedAppCard`) | Done | `0932ba1` | `Publish.kt`, `Chat.kt` |
| 2 | Fix preview device switcher (phone 390 / tablet 820 / laptop 1280 with scaling) | Done | `640938a` | `BuildWebChrome.kt`, `NewSpace.kt`, `Chat.kt` |
| 3 | Previous projects lists in Build chat & Brand chat as horizontal `LazyRow` cards | Done | `575ad0a` | `BuildHome.kt`, `BrandStudio.kt` |
| 4 | Build real code edit flow: send `projectId` + `currentVersion`, show real server errors, never mark done without changed files | Done | `e35d7be` | `Publish.kt`, `Chat.kt`, `WebChat.kt`, `ChatExtras.kt`, `Api.kt` |
| 5 | Motion ad inside Build: never render `"null"`, real stage text, backoff polling, cancel & retry | Done | `7f57d2f` | `BuildSettingsOverview.kt` |

### Not done / Blocked
- **Git push (`git push -u origin HEAD`)**: Blocked in this environment because HTTPS credentials for `https://github.com` are not configured (`fatal: could not read Username for 'https://github.com': terminal prompts disabled`). All commits are clean on local branch `nov27-3a` ready to push once credentials are available.
- Server-side improvements to match the contract below are tracked in the server lane (`nov27-3s`).

---

## Details & Root Causes Found

1. **Item 1 — Black preview card gating & enrichment**:
   - Previously `Chat.kt` rendered `PublishedAppCard` whenever `BuildPub.html != null || BuildPub.project != null`, so the card remained visible mid-chat while a build/edit was running or while the user was composing/requesting an edit.
   - Now gated on `!busy && !detached && !BuildPub.working && input.isBlank() && lastMsg?.role == "assistant" && lastMsg.kind !in {error, insufficient, progress} && BuildPub.lastBuildFinished`.
   - Enriched `PublishedAppCard` with: project name, last change summary, files changed count, version badge (`vN`), published URL, publish state pill (`منشور` / `تحديث غير منشور` / `مسودة · غير منشور`), formatted timestamp, and **Preview**, **Open/Publish**, **Copy link**, **Share**, and **More** (`⋮`) actions.

2. **Item 2 — Preview device switcher**:
   - Previously `NajeUiPreviewPane` only applied `Modifier.widthIn(max = 390.dp / 600.dp)` without resizing the WebView viewport or scaling, so on phones (<412dp) Phone / Tablet / Laptop were visually identical.
   - Fixed via `PreviewViewportStage`, `applyWebViewViewport`, and `applyHtmlViewport` across `BuildWebChrome.kt`, `NewSpace.kt`, and `Chat.kt`:
     - Viewport widths: **phone = 390px**, **tablet = 820px**, **laptop = 1280px**.
     - Computes container-fit scale from `BoxWithConstraints`, sets `useWideViewPort = true`, `loadWithOverviewMode = true`, `setInitialScale(scalePct)`, and updates `<meta name="viewport">` + `resize` event on load/switch.
     - Loads `ProjectShell.preview` directly in `BuildPreviewPane` when available (avoiding double-iframe nesting) and keeps the switcher working in fullscreen preview too.

3. **Item 3 — Horizontal previous projects lists**:
   - `BuildEmptyHome` (`BuildHome.kt`) and `BrandMyProjects` (`BrandStudio.kt`) converted from vertical `Column` lists to horizontal `LazyRow` card strips (`212dp` / `216dp` cards) with cover/icon header, status/kind metadata, and tap-to-open.

4. **Item 5 — Motion ad inside Build (`BsMotionAdCard`)**:
   - Root cause of `"null"` rendering: `org.json.JSONObject.optString("error")` / `optString("video_url")` returns the literal string `"null"` when JSON fields are explicitly `null` (which `brandMotion.ts:jobOut` emits for `error: null`, `video_url: null`, `plan: null`).
   - Fixed with `JSONObject?.cleanStr(key)` (checks `!isNull(key)` and rejects `"null"`), added localized Arabic/English stage labels (`motionStageLabel`), progress bar, friendly error formatting for `Page.captureScreenshot timed out` (`formatMotionAdError`), polling with gentle idle backoff (`2s -> 8s`, resetting on progress) + exponential error backoff (`3s -> 15s` with resume button), Cancel action, and Retry button.

---

## Client Contract for Server Lane (`nov27-3s`)

### Root cause trace of the Build edit bug
1. When a user opened a previous project (via `BuildEmptyHome` or GitHub import), `BuildPub.html` was `null` while `BuildPub.project` held `{ id: "bp_...", current_version }`. Android previously only sent `previousHtml` (empty!) and NEVER sent `projectId` or `currentVersion` on `POST /api/generate`, causing `chatBuild.ts:projectMetaOf(previousContent)` to return `null` and either create a duplicate project or fall back to an HTML/text turn.
2. When `src/api/build.ts:808` threw `"NAJE could not write the files. Try rephrasing the request."`, `server.ts:12174` wrote it as plain `{ "text": "..." }` SSE (not `{ "error": "..." }`) followed by `[DONE]`. Android treated it as a normal reply and still showed the previous `PublishedAppCard`.
3. `Api.kt` SSE parser used `ev.optString("error")` without `!ev.isNull("error")` and passed JSON error objects through `humanError`, which replaced them with a generic fallback.
4. `Publish.kt` published `ProjectShell.of(BuildPub.html)?.version` instead of `maxOf(BuildPub.currentVersion(), project.current_version)`, so if the local HTML wasn't updated, republishing re-published the old version.

### 1. Android Request Contract (`POST /api/generate`, `type: "ui"`, `mode: "build"`)
On every Build edit request (and `WebChat.kt` `type == "ui"`), Android now sends:

```json
{
  "chatId": "<chat-id>",
  "prompt": "<user edit instruction>",
  "type": "ui",
  "mode": "build",
  "model": "core | max",
  "projectId": "bp_...",
  "project_id": "bp_...",
  "buildProjectId": "bp_...",
  "currentVersion": 4,
  "current_version": 4,
  "baseVersion": 4,
  "isEdit": true,
  "previousHtml": "<latest HTML or synthetic <meta name=\"naje-project\"> shell carrying pid & version>",
  "history": [...],
  "files": [...]
}
```

And on Agent `fullstack_engineer` tool calls (`Chat.kt`):
```json
{
  "inputParams": {
    "buildProjectId": "bp_...",
    "projectId": "bp_...",
    "project_id": "bp_...",
    "currentVersion": 4,
    "current_version": 4,
    "chatId": "<chat-id>"
  }
}
```

**Ask for `nov27-3s` (`server.ts` + `src/api/chatBuild.ts`):**
- Accept explicit `req.body.projectId || req.body.project_id || req.body.buildProjectId` in `runChatBuild(...)` BEFORE falling back to `projectMetaOf(previousContent)`.
- Validate `currentVersion` / `baseVersion` against the project's latest version so edits always load the latest server files for `pid`.

### 2. Android SSE Response Contract (`POST /api/generate`)
Android treats a Build/edit turn as **succeeded** ONLY when there is NO error AND the server reports changed files via at least one of:
1. `buildEvent` SSE frames:
   ```json
   { "buildEvent": { "type": "file", "status": "done", "ar": "تم app/page.tsx", "en": "Wrote app/page.tsx", "data": { "path": "app/page.tsx" } } }
   ```
2. Final `buildProject` SSE frame (strongly recommended for `nov27-3s`):
   ```json
   {
     "modeConfirmed": "build",
     "buildProject": {
       "id": "bp_...",
       "version": 5,
       "preview_url": "https://.../v1/build/preview/...",
       "stack": "nextjs",
       "files": ["app/page.tsx", "app/layout.tsx"],
       "changedFiles": ["app/page.tsx"],
       "files_changed": ["app/page.tsx"],
       "changedFilesCount": 1,
       "summary": "تم تحديث ألوان الهيدر وإضافة زر الطلب السريع"
     }
   }
   ```
3. On error (`cbOut.error` or 0 files written):
   - **Ask for `nov27-3s`**: Emit a structured SSE error frame `{ "error": "<human-readable message without vendor/model names>" }` (or `{ "buildEvent": { "type": "error", "status": "failed", "ar": "...", "en": "..." } }`) instead of only `{ "text": "..." }` so clients can cleanly distinguish errors from normal chat replies.
   - Android already handles both structured `error` frames AND plain-text failure responses without changed files — in both cases Android marks the message `kind = "error"`, shows the real server message (scrubbing vendor names), clears `BuildPub.lastBuildFinished`, and NEVER shows "done" or `PublishedAppCard`.

### 3. Publish Contract (`POST /v1/build/projects/:pid/publish`)
- Android sends `{ "slug": "<slug>", "version": <latestVersion> }` using `maxOf(BuildPub.currentVersion(), project.current_version)`.
- Server should publish that exact `version` (defaulting to `project.currentVersion` if omitted) and return the updated project object including `current_version`, `updated_at`, `published: { slug, url, open_url, version, at }`, and optionally `last_change_summary` / `files_changed_count`.

### 4. Motion Ad inside Build (`POST /v1/brand/motion/from-build` & `GET /v1/brand/motion/jobs/:id`)
- Android safely ignores JSON `null` fields and formats `Page.captureScreenshot timed out` cleanly with a Retry button.
- Server lane (`nov27-3s` / motion backend) may also want to increase/stabilize headless Chromium screenshot capture timeout/fallback (`captureBuildSiteScreenshots`) and ensure stage events update past 40% during screenshot capture.
