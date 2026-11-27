# NOV27-bot-a05 Notes — Android Skills Catalog & SkillCreator Upgrade

**Branch:** `nov27-bot-a05`
**Plan features:** `P05-03`, `P05-04`, `P05-07`

## Done

### 1. Official + User Skills Catalog with Enable/Disable (`BotSkills.kt`, `BotApi.kt`, `Skills.kt`, `BotTaskCard.kt`, `MainActivity.kt`)
- Added `BotFeatureFlags.skillsEnabled` / `isSkillsEnabled()` checking `NAJE_BOT_SKILLS`, `NAJE_BOT_SKILLS_CATALOG`, and `NAJE_BOT_SKILL_GATE` (default OFF; respects explicit `false` overrides and falls back to umbrella `NAJE_BOT_*`).
- Added `BotCatalogSkill`, `BotSkillSource` (`official` / «رسمية», `user` / «مهاراتي»), `BotSkillCatalogFilter` (`الكل`, `رسمية`, `مهاراتي`, `مفعّلة`), `BotSkillQuarantineStatus`, `BotSkillQuarantineReport`, and `BotSkillVersion`, with vendor-name scrubbing (`sanitizeBotCopy`) on all parsed copy.
- Added `BotApi.listBotSkillsCatalog()`, `setBotSkillEnabled()`, `getBotSkillDetail()`, `listSkillVersions()`, `rollbackSkillVersion()`, and `getSkillQuarantineStatus()` in `BotApi.kt` with fail-closed `BotApiResult.ComingSoon` («قريباً») handling whenever server routes are missing or disabled — never crashing.
- Built glass RTL `BotSkillsCatalogSheet` and pure Compose-testable `BotSkillsCatalogContent`:
  - Search input + filter pills with live counts (`الكل`, `رسمية`, `مهاراتي`, `مفعّلة`).
  - Official and user skill cards with source pill, version badge, quarantine status badge, `when` trigger summary, localized tool pills, enable/disable `Switch` (blocked cleanly for quarantined/rejected skills with an Arabic explanation), inspect dialog with `SKILL.md` preview, one-tap attach to chat (`ActiveSkill`), and quick edit in `SkillCreator`.
  - Explicit Arabic «قريباً» card (`BotComingSoonCard`) when endpoints are not yet mounted.
- Wired minimal flag-gated entry points in `Skills.kt` (`BotSkillsEntryBanner` inside `SkillsSheet`), `BotTaskCard.kt` (`BotBetaSheet`), and `MainActivity.kt` (Settings Experimental card). All new entries stay completely hidden unless `BotFeatureFlags.skillsEnabled` is reported true by the server.
- Zero edits to `Chat.kt`, `WebChat.kt`, `Api.kt`, `NajeComputer.kt`, `NAJE_CAPS`, or `AndroidManifest.xml` (no new permissions).

### 2. SkillCreator Upgrade: `SKILL.md` Fields, Quarantine Status, Versions & Rollback (`SkillCreator.kt`, `BotSkills.kt`, `BotApi.kt`)
- Added `formatBotSkillMarkdown()`, `parseBotSkillMarkdown()`, `validateBotSkillFields()`, `sanitizeSkillSlug()`, and `parseSkillToolsInput()` for canonical `SKILL.md` YAML frontmatter (`name`, `title`, `when`, `description`, `tools`, `version`) + Markdown body.
- Upgraded `SkillCreator.kt`:
  - Added direct «كتابة SKILL.md» («Write SKILL.md») creation mode alongside «من وصف قصير» and «من هالمحادثة», plus shared `SkcSkillMdEditorForm` so both manual creation and AI draft review write `name`, `when` (synced with `description`), optional `tools`, `body`, and `skill_md` with live collapsible LTR-monospace `BotSkillMdPreviewBox` + one-tap copy and client-side validation.
  - Added `SkillCreator.showSkill(skillId, ...)` so user skills can be opened directly from the catalog.
  - Added quarantine badges (`BotSkillQuarantineBadge`) in `SkcList` rows and full `BotSkillQuarantineCard` in `SkcBody` showing quarantine status (`published`, `quarantined`, `rejected`, `security_issue`, `imported`, `draft`), security findings/threats, and live status refresh via `BotApi.getSkillQuarantineStatus()` (graceful «قريباً» fallback).
  - Upgraded `SkcBody` with `BotSkillVersionsCard`: displays version history, timestamps, changelog notes, expandable snapshot previews, and one-tap **«استرجاع» (Rollback)** with confirmation dialog calling `BotApi.rollbackSkillVersion()` (`POST /api/skills/:id/rollback/:version`, with safe fallbacks and Arabic «قريباً» handling).
  - Scrubbed all error messages via `sanitizeBotCopy()` so zero vendor/model names can surface.

### 3. Arabic-First RTL & English Toggle
- All new labels, empty states, validation messages, quarantine states, rollback confirmations, and «قريباً» notices are Arabic-first RTL with full `Lang.en` English toggle support.
- `SKILL.md` code previews render in an explicit LTR monospace well inside the RTL layout for clean mixed Arabic/YAML readability.

## Server Contract Assumptions
`/workspace/naje-wt-nov27-bot-server/docs/BOT_API.md` currently documents `bot-s01` and `bot-s02` (`bot-s07`/`bot-s08` are not yet landed on the server worktree). Based on `NAJE-BOT-MASTER-PLAN.md` (`P05-01`..`P05-07`), `specs/bot-s07`, `specs/bot-s08`, and existing live server routes (`src/api/skills.ts`, `src/server/routes/skillsPlatformRoutes.ts`):
- **Unified Catalog:** Primary `GET /api/bot/skills?source=&q=&botId=&limit=60` accepting `{ official: [...], user: [...] }` or `{ skills/results/data/items: [...] }`. When not mounted (`404`/`501`/`not_enabled`), falls back to merging live `GET /api/skills/discover` + `GET /v1/skills`; if both are unavailable, displays Arabic «قريباً».
- **Enable/Disable:** Primary `PATCH /api/bot/skills/:id` with `{ enabled, botId? }`, falling back to `POST /api/skills/:id/toggle` and (for `us_*` user skills) `PATCH /v1/skills/:id` with `{ enabled }`.
- **`SKILL.md` Save/Update:** Sends `name`, `title`, `when`, `description` (mirrored from `when` for backward compatibility with `/v1/skills`), `body`, `tools`, `skill_md`, and `note`.
- **Quarantine Status:** Reads `quarantine` / `quarantineStatus` / `status` / `security_issues` / `errors` / `threats` from the skill payload and supports refresh via `GET /api/skills/:id/quarantine` (fallback `GET /api/bot/skills/:id/quarantine`).
- **Versions & Rollback:** Reads `versions` / `history` from skill payload and optional `GET /api/skills/:id/versions`. Rollback calls `POST /api/skills/:id/rollback/:version` (exact `bot-s08` route), falling back to `POST /api/bot/skills/:id/rollback/:version` or `PATCH /v1/skills/:id` when a local version snapshot is available.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline --max-workers=1` — **PASSED** (`COMPILE_OK`)
- `./gradlew :app:assembleDebug -q --offline --max-workers=1` — **PASSED** (`ASSEMBLE_OK`)
- Vendor/model name scan on `BotSkills.kt`, `Skills.kt`, `SkillCreator.kt` — **PASSED** (`NO_VENDOR_STRINGS_FOUND`)
- Direct JVM verification against compiled debug bytecode (`app/build/tmp/kotlin-classes/debug`):
  - `PASS: catalogParseQuarantineFilterToggleAndVendorScrub`
  - `PASS: legacyDiscoverRowsParsed`
  - `PASS: skillMdFormatParseAndValidate`
  - `PASS: skillsFeatureFlagsDefaultOffAndOverrides`
  - `PASS: sampleSkillsCatalogVerified`

## Not Done / Blocked
- Running `./gradlew :app:testDebugUnitTest --offline` (including Robolectric Compose UI tests in `BotSkillsTest.kt`) remains blocked in this offline environment because `junit:4.13.2`, `robolectric:4.14.1`, and `ui-test-junit4` are not present in the offline Gradle cache (same limitation noted in `NOV27-bot-a01-NOTES.md`..`NOV27-bot-a04-NOTES.md`). All pure logic assertions were executed directly on the JVM against compiled debug bytecode and passed.
- Live end-to-end verification against deployed `nov27-bot-s07`/`s08` endpoints is out of scope per hard rules (no deploy / no Cloud Run changes).
- `git push -u origin HEAD` failed in this non-interactive environment (`fatal: could not read Username for 'https://github.com'` — no non-interactive GitHub credentials configured, same as `nov27-bot-a01`..`nov27-bot-a04`). All commits are cleanly recorded on local branch `nov27-bot-a05` and ready to push with `git push -u origin HEAD`.
