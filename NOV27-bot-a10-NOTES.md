# NOV27-bot-a10 Notes — Android Pages Viewer & Sandboxed Artifacts

**Branch:** `nov27-bot-a10`
**Plan features:** `P10-01` (Naje Pages / Canvas), `P10-02` (Artifacts in chat)

## Done

### 1. Native Compose Page JSON Block Viewer with Share / Revoke (`BotPages.kt`, `BotApi.kt`, `BotEvents.kt`)
- Added structured Page JSON models (`BotPageDocument`, `BotPageShareState`, and sealed `BotPageBlock`) supporting all `P10-01` / `bot-s19` block types natively in Jetpack Compose:
  - `Heading` (H1–H3, RTL `TextDirection.Content`), `TextBlock` (body / callout / quote / subtitle with selectable text), `TableBlock` (horizontally scrollable glass table with styled header row & alternating stripes), `ImageBlock` (validated HTTPS-only URLs via `validateSafeHttpsUrl` + tap-to-zoom dialog; `file://` / `content://` / private-IP URLs rejected), `MapLinkBlock` (glass location card with validated `https://` or `geo:lat,lng` intent via `resolveSafeMapLinkUri`), `ChecklistBlock` (interactive native checkboxes with completion counter + `BotApi.updatePageChecklistItem` sync), `CodeBlock` (LTR monospace well + copy), `DividerBlock`, and `ArtifactEmbedBlock` (launches the sandboxed artifact WebView directly).
  - Includes `parseLegacyBodyToBlocks` so existing markdown/plain `save_page` pages from `/api/bots/pages` also render natively as structured Compose blocks.
- Added **Share & Revoke** flow (`BotPageShareControlCard` in `BotPageViewerContent`):
  - Creates an unguessable read-only share link via `BotApi.sharePage` (`POST /api/bot/pages/:id/share`), displays the active share URL with one-tap copy and Android share sheet, and provides a destructive confirmation dialog to revoke the link via `BotApi.revokePageShare` (`DELETE /api/bot/pages/:id/share`, fallback `POST /api/bot/pages/:id/share/revoke`), immediately clearing the active share link in UI.
  - Fails closed to a graceful Arabic «قريباً» banner (`BotComingSoonCard`) whenever server endpoints are not yet mounted.

### 2. Locked-Down Sandboxed Artifact WebView (`BotPages.kt`)
- Built `BotArtifactViewerDialog` + `BotSandboxedArtifactWebView` applying `_report.md` §6.4 & Phase 2 sandbox hardening findings:
  - **JS gated strictly to sandboxed artifact origins (`shouldEnableArtifactWebViewJs` / `isAllowedArtifactSandboxOrigin`):** JavaScript is enabled **only** for the dedicated synthetic in-memory sandbox origin (`https://artifact-sandbox.naje.local/artifact/<id>`) or a verified server sandboxed artifact path on `*.qelvaai.com` / `*.qelva.site` (`/api/bot/artifacts/...`, `/artifact-sandbox/...`). `file://`, `content://`, `javascript:`, `data:`, `http://`, arbitrary external origins, private/loopback IPs, embedded userinfo, and path traversal are rejected with JS forced OFF.
  - **No file or storage access:** `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `domStorageEnabled = false`, `databaseEnabled = false`, `setGeolocationEnabled(false)`, `javaScriptCanOpenWindowsAutomatically = false`, `setSupportMultipleWindows(false)`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `cacheMode = LOAD_NO_CACHE`, third-party cookies disabled, and zero `addJavascriptInterface` bridges.
  - **Zero network egress & navigation lockdown:** `shouldInterceptRequest` serves the sanitized HTML document strictly in-memory for the synthetic sandbox origin with HTTP `Content-Security-Policy` (`default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; font-src data:; connect-src 'none'; form-action 'none'; frame-src 'none'; frame-ancestors 'none'; object-src 'none'; base-uri 'none';`), `X-Content-Type-Options: nosniff`, and `Referrer-Policy: no-referrer`, and blocks all external network / `file://` / `content://` subresources with HTTP `403`. `shouldOverrideUrlLoading` always returns `true`. `WebChromeClient` denies permissions, geolocation, file chooser, and JS alert/confirm/prompt dialogs.
  - **Renderer resilience & Code inspection:** Recovers cleanly from `onRenderProcessGone`, disposes WebView cleanly on exit, strips dangerous HTML constructs (`<base>`, `<iframe>`, `<object>`, `<embed>`, `<meta http-equiv="refresh">`, external `<script src>` / `<link href>`, `file://` / `content://`), renders `CHART` JSON specs into a pure offline interactive Arabic-RTL SVG chart (bar/line/area/pie/doughnut), and offers a «معاينة / الكود» (`Preview / Code`) toggle.

### 3. Open from Chat & Library (`Viewers.kt`, `Bots.kt`, `BotsDesk.kt`, `SourceLib.kt`, `BotTaskCard.kt`, `MainActivity.kt`)
- **Minimal `Viewers.kt` hook:** Extended `Viewer` with `openPage(...)`, `openArtifact(...)`, `closePage()`, `closeArtifact()`, URL-based auto-routing inside `Viewer.open(...)` when P10 flags are active, and mounted `BotPageViewerHost()` + `BotArtifactViewerHost()` in `ViewerHost()`.
- **Open from Chat (`Bots.kt`, `BotTaskCard.kt`, `BotEvents.kt`, `BotSubagents.kt`):**
  - In `Bots.kt` (`BotChat`): task links pointing to bot pages or artifacts render inline glass `BotInlinePageCard` / `BotInlineArtifactCard` and open directly in the native Page Viewer or Sandboxed Artifact WebView when `BotFeatureFlags.pagesEnabled` / `artifactsEnabled` are ON; `save_page`/`page_write`/`page_edit` steps also expose an inline open card.
  - In `BotEvents.kt` & `BotTaskCard.kt` (`BotBetaSheet`): added `page.updated` (`BotEvent.PageUpdated`) and `artifact.ready` (`BotEvent.ArtifactReady`) SSE event support so live bot chat streams surface clickable inline page & artifact cards plus `BotPagesEntryBanner`.
- **Open from Library (`BotsDesk.kt`, `SourceLib.kt`, `MainActivity.kt`):**
  - In `BotsDesk.kt` (`LibraryPanel`): tapping any saved bot page opens the native Compose `BotPageViewerDialog` when `BotFeatureFlags.pagesEnabled` is ON, alongside a flag-gated `BotPagesEntryBanner` opening `BotPagesLibrarySheet` (Pages & Artifacts tabs). Legacy behavior stays unchanged when flags are OFF.
  - In `SourceLib.kt` (`SourceLibrary`): added a flag-gated «صفحات ناجي والـ Artifacts» chip opening `BotPagesLibrarySheet` directly from the main Library.
  - In `MainActivity.kt`: added a flag-gated «الصفحات والـ Artifacts» row in Settings → Experimental.
- **Hard-rule compliance:**
  - Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `AndroidManifest.xml`, `NAJE_CAPS`, or keystore/signing config.
  - All new entry points hidden unless server reports `NAJE_BOT_*` flags (`NAJE_BOT_PAGES`, `NAJE_BOT_CANVAS`, `NAJE_BOT_ARTIFACTS`, or umbrella `NAJE_BOT_RUNTIME`, with explicit per-flag `false` overrides respected).
  - Arabic-first RTL glass UI with `Lang.en` toggle support throughout and zero AI model or vendor names in user-visible text.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` currently documents `bot-s01`..`bot-s07` (`bot-s19` is not yet landed in the server worktree). Contracts were aligned with `specs/bot-s19`, `NAJE-BOT-MASTER-PLAN.md` (`P10-01`, `P10-02`), and existing `/api/bots/pages` in `src/server/najeBots.ts`:
- **Pages (`P10-01` / `bot-s19`):**
  - `GET /api/bot/pages?botId=` (automatic fallback to legacy `GET /api/bots/pages`) → `{ pages: [{ id, title, subtitle?, botId?, botName?, blocks?: BotPageBlock[], body?, pinned?, updatedAt?, share?: { shared, shareId?, shareUrl?, sharedAt?, revokedAt? } }] }`
  - `GET /api/bot/pages/:id` → `{ page: ... }`
  - `POST /api/bot/pages/:id/share` → `{ shared: true, shareId, shareUrl, sharedAt }`
  - `DELETE /api/bot/pages/:id/share` (fallback `POST /api/bot/pages/:id/share/revoke`) → `{ shared: false, revoked: true, revokedAt }`
  - `PATCH /api/bot/pages/:id` (`{ checklistToggle: { blockId, itemId, checked } }`) → `{ page: ... }`
- **Artifacts (`P10-02` / `bot-s19`):**
  - `GET /api/bot/artifacts?botId=&conversationId=` → `{ artifacts: [{ id, title, kind, botId?, botName?, conversationId?, html?, sanitizedHtml?, code?, language?, chart?, chartJson?, sandboxUrl?, updatedAt?, version? }] }`
  - `GET /api/bot/artifacts/:id` → `{ artifact: ... }`
- **SSE Events:**
  - `page.updated` / `page.created` / `page.saved` carrying `{ page }` (or flat page fields).
  - `artifact.ready` / `artifact.created` / `artifact.updated` carrying `{ artifact }` (or flat artifact fields).

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model string scan on `BotPages.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM verification against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: p10FeatureFlagsDefaultOffAndOverrides`
  - `PASS: structuredPageBlocksShareRevokeAndLegacyFallback`
  - `PASS: artifactSandboxOriginJsGateAndCspSanitization`
  - `PASS: urlExtractorsForChatAndLibrary`
- Added `app/src/test/java/com/qelva/naje/BotPagesTest.kt` covering unit assertions and RTL Compose UI tests.

## Not Done / Blocked
- `./gradlew :app:compileDebugUnitTestKotlin --offline` / `:app:testDebugUnitTest --offline` (Robolectric / JUnit / Compose test runner for `BotPagesTest.kt`) cannot resolve uncached test-only artifacts in this offline Gradle cache (same environment constraint noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a09-NOTES.md`). Pure logic assertions were verified directly on the JVM against compiled debug bytecode.
- Live end-to-end verification against deployed `bot-s19` server routes is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` is blocked in this non-interactive environment (`fatal: could not read Username for 'https://github.com': terminal prompts disabled` — same as `nov27-bot-a01`..`nov27-bot-a09`). All commits are cleanly recorded on local branch `nov27-bot-a10` and ready to push with `git push -u origin HEAD`.
