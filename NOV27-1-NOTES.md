# NOV27-1 Notes: Separate Naje Build / Naje Agent / Naje Developer / UI Design

## Website Reference Mapping Table (Source of Truth: `/workspace/naje-wt-1122`)

| # | Web File | Purpose | Endpoint(s) |
|---|---|---|---|
| 1 | `src/pages/NajeAgent.tsx` (`/naje-agent-core`) | Autonomous multi-step agent & missions (Chat / Results / Sources tabs, memory, mission plans) | `/api/agent/chat-turn`, `/api/agent/execute-tool-stream`, `/api/agent/execute-tool`, `/api/agent/missions/:id/cancel`, `/api/agent/memory`, `/api/create/stream` |
| 2 | `src/pages/NajeDeveloper.tsx` (`/naje-developer`) | Code/dev workspace (ZIP unpack, file tree, code viewer, snapshots, rollback, sandbox run, ZIP export) | `/api/developer/chat`, `/api/developer/unpack`, `/api/developer/workspace/:id`, `/api/developer/file`, `/api/developer/export`, `/api/developer/snapshots`, `/api/developer/rollback`, `/api/developer/run-sandbox` |
| 3 | `src/components/developer/NajeSkillsStudio.tsx` | Skills catalog discovery, manifest validation, sandbox library budget & verification suite | Client-side skills platform + sandbox verification (`skillsPlatform.ts`, `najePlatformVerification.ts`) |
| 4 | `src/pages/Chat.tsx` (build chat `type==='ui'`) | Naje Build chat header (Hammer icon), Chat / Preview / Files / Settings tabs, Next.js project builder | `/api/generate` (`type:'ui'`, routed to `runChatBuild`), `/v1/build/projects/*` |
| 5 | `src/api/chatBuild.ts` | Server router sending Naje Build chat turns to Next.js App Router builder (`wantsProjectBuild` skips `stack:'html'`) | `/api/generate` -> `runChatBuild`, `/v1/build/projects`, `/v1/build/projects/:pid/messages` |
| 6 | `src/components/build/NajeBuildSettings.tsx` | Naje Build settings (Overview, Design, Publish & Domain, SEO, Env/Secrets, GitHub, Versions, Analytics, AI rules) | `/v1/build/projects/:pid`, `/v1/build/projects/:pid/*`, `/v1/github/*` |
| 7 | `src/components/build/NajeBuildPublishPanel.tsx` | Publish project/workspace to `<slug>.qelva.site`, slug availability check, sealed secrets & GitHub push | `/v1/build/projects`, `/v1/build/slugs/:slug`, `/v1/build/projects/:pid/files`, `/v1/build/projects/:pid/publish`, `/v1/build/projects/:pid/secrets`, `/v1/github/status` |
| 8 | `src/lib/buildStages/*` (`index.ts`, `nextKit.ts`, `nextExport.ts`, `motionKit.ts`, `siteConfig.ts`, `designDirective.ts`) | Server-side Next.js build pipeline stages (skills, Context7 docs, codemap, 21st components, GSAP/Lenis motion, static `out/` export to `*.qelva.site`) | Server-side build stages invoked by `/v1/build/*` and `runChatBuild` |
| 9 | `src/components/chat/UiChatPanel.tsx` + `src/components/NajeUiPreview.tsx` | Interactive UI Designer (Chat / Live Preview / Code tabs, device frames, element selection, auto-repair, templates) | `/api/generate` (`type:'ui'`, `stack:'html'` for pure HTML UI design) + `/api/ui/sandbox-validate` |
| 10 | `src/pages/NajeBot.tsx` (`/naje-bot`) | Naje Bot autonomous desktop helpers, channels, routines, files & shared computer view | `/api/bots`, `/api/bots/:id/*`, `/api/bots/channels/*`, `/api/bots/computer/*` |
| 11 | `src/components/creatively/CreativeAiProChat.tsx` (`/creative-ai-pro`) | Naje Pro / Creative AI Pro multi-mode creative assistant (Thinking, Search, Image, Video, Brand, Copy) | `/api/creatively/generate`, `/api/generate`, `/api/creatively/video-status`, `/api/creatively/video-download` |
| 12 | `src/pages/CreativelyAI.tsx` (`/creative-studio`) | Standalone Creatively design studio (Logo, Identity, Video Ad, Brand Kit, Doodle) | `/api/creatively/generate`, `/api/creatively/designs/rate`, `/api/creatively/video-status` |
| 13 | `src/pages/NajeBrand.tsx` (`/naje-brand`) | Conversational Naje Brand identity & ad designer with embedded studio form | `/v1/brand/brief`, `/v1/brand/brief/answer`, `/v1/brand/quote`, `/v1/brand/jobs` |
| 14 | `src/components/icons/SuiteIcons.tsx` & `src/pages/Chat.tsx:3477` | Suite brand marks (`NajeAdIcon`, `NajeIdentIcon`, `NajeCvIcon`, `CreativeStudioIcon`) + Build Hammer icon (`Hammer`) | Static assets / Lucide icons |
| 15 | `src/components/chat/ChatModeSwitcherPills.tsx` & `src/pages/Dashboard.tsx` | Composer shortcut chips (`بناء المواقع والتطبيقات`, `وكيل ناجي`, `طور مشروع الحالي`) & sidebar routes | Navigation to `/naje-build`, `/naje-agent-core`, `/naje-developer`, `/ui-design`, `/naje-bot`, `/creative-studio`, `/creative-ai-pro` |

---

## Summary of What Was Done

1. **Separated 4 distinct studios (`build`, `agent`, `developer`, `uidesign`) + `pro` & `creative`**:
   - Removed shared `Prefs.buildMode` / `Prefs.setBuildMode` and `BuildSwitch` toggle across `Local.kt`, `Studios.kt`, `MainActivity.kt`, `Chat.kt`, `NewSpace.kt`.
   - Added distinct entries in `Studios.kt` (`STUDIOS`, `STUDIO_MIN_TIER`, `studioFeatureKeys`) and `NewSpace.kt` (`SPACE_TYPES`):
     - `build` — **ناجي بيلد / Naje Build** (`LuHammer` icon matching website `src/pages/Chat.tsx:3477`), dedicated `BuildMenu`, `BuildEmptyHome`, `BuildTemplateStrip`, `PublishedAppCard`, `PublishHost` (`*.qelva.site`), GitHub import; hits `POST /api/generate` (`type="ui"`, routed server-side via `runChatBuild` to `/v1/build/projects`).
     - `agent` — **ناجي إيجنت / Naje Agent** (`LuBotIcon`), dedicated `AgentMenu`, `AgentSubTabBar` (Chat / Results / Sources), `AgentSourcesTabView`, `AgentResultsTabView`, `AgentMemorySheet`, mission polling (`autonoma_missions`); hits `POST /api/agent/chat-turn`.
     - `developer` — **ناجي المطور / Naje Developer** (`LuCode2`), dedicated `DeveloperMenu`, `DEV_WEB_TABS`, ZIP unpack (`/api/developer/unpack`), sandbox run (`/api/developer/run-sandbox`), snapshots, rollback, export ZIP, `NajeModelThinkingSheet`; always hits `POST /api/developer/chat` (never falls back to `/api/agent/chat-turn`).
     - `uidesign` — **تصميم الواجهات / UI Design** (`LuLayoutPanel`), dedicated `UI_WEB_TABS` (Preview / Code) and empty state; hits `POST /api/generate` (`type="ui"`, `stack="html"`) + `/api/ui/sandbox-validate`.
     - `pro` — **ناجي برو / Naje Pro** (`Icons.Outlined.AutoAwesome`), opens `CreativeAiProChat` directly from the drawer & spaces sheet.
     - `creative` — **ناجي كريتفلي / Creatively** (`LuSparkles`), restored as a standalone studio in `NajeDrawer.kt` and `StudiosHub`.
2. **Deep links & composer shortcuts**:
   - `MainActivity.kt` (`DeepLink.studioFromPath`, `DeepLink.resolveChat`, `resolveStudio`) maps `naje-build`/`build` -> `build`; `naje-agent`/`agent` -> `agent`; `dev`/`naje-developer`/`developer` -> `developer`; `ui`/`ui-design` -> `uidesign`; `pro`/`creative-ai-pro` -> `pro`; `creative`/`creative-studio` -> `creative`.
   - Composer mode chip **"بناء تطبيقات ومواقع"** (`AiStudio.kt`, `Prompt.kt`, `SourceLib.kt`) now opens `build` with `LuHammer` (not `agent`), and UI Design chip opens `uidesign`.
3. **Drawer & visibility restoration (`NajeDrawer.kt`, `Bots.kt`, `ChatsSheet.kt`)**:
   - `NajeDrawer.kt` renders Build (with fixed Hammer `BuildMark`), Agent, Developer, UI Design, Brand, Ad By Naje, Creatively, Naje Pro, and Naje Bot (`BotsSection`) separately.
   - Removed the client-side `if (Caps.bots)` hide gate in `MainActivity.kt` and `ChatsSheet.kt` and removed `Caps.markBotsOffline()` hiding behavior in `Bots.kt` so **Naje Bot** stays visible in the drawer.
4. **Embedded Creative inside Brand (`Creatively.kt`, `BrandStudio.kt`)**:
   - Inside Brand's embedded Creative tab (`embed != null`), the primary button is labeled **"إنشاء"** / **"Create"** and pushes all formatted text details and selected reference images into Brand's chat composer (`input` + `attachments`) for the user to review and manually send (no auto-send).
5. **Legacy saved-chat migration (`Local.kt`, `MainActivity.kt`)**:
   - Added one-time `Prefs.migrateLegacyBuildRecords(ctx)` (run from `Prefs.hydrate(ctx)`) migrating stored `naje_last_chat`, `naje_threads`, and `recent_studio` entries that used `"agent"` + `build_mode` (`dev` -> `"developer"`, else -> `"build"`), and `openSaved` routes legacy `"agent"` chats with a `BuildPub` project id into `"build"`.
6. **Build verification**:
   - `./gradlew :app:compileDebugKotlin -q --offline` passed.
   - `./gradlew :app:assembleDebug -q --offline` passed.

## Notes / Items Not Changed

- **`NAJE_CAPS` untouched (per hard rule)**: On the backend (`server.ts`), `NAJE_CAPS` defaults to `'live,askForms,build'` (without `bots`), which previously caused `/api/capabilities` to return `bots: false` and hid `BotsSection` on Android via `if (Caps.bots)`. Per hard rules, `NAJE_CAPS` was not modified; the Android hide gate was removed so Naje Bot is always visible in the drawer, and if `/api/bots` returns `503 bots_offline`, `BotsSection` displays a calm status label rather than hiding itself. Enabling live Naje Bot compute endpoints server-side requires `bots` in `NAJE_CAPS` on the server deployment.
- **No secrets/signing modified**: Local build used the gitignored `app/google-services.json` only (not committed).
- **`git push -u origin HEAD` blocked by missing credentials**: Running `git push -u origin HEAD` fails with `fatal: could not read Username for 'https://github.com': terminal prompts disabled` (`gh auth status` is not logged in, no git credential helper / `.git-credentials` / `.netrc` / SSH keys / `GITHUB_TOKEN` configured in this environment). All commits are cleanly committed on local branch `nov27-1` and ready to push once authenticated.

