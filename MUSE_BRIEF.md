# MUSE_BRIEF — NAJE Android: 5 languages + automatic system-language matching

> **Read this whole file before writing any code.** It describes the real state of the NAJE Android
> codebase (`Naje-Studio`, branch `master`) as of the base commit recorded in the README, and the exact
> work expected from you (Muse). Every file, count and line reference below was checked against that commit.

- **Workspace repo (yours):** https://github.com/maysara-naje/naje-muse-i18n (private, full copy of `Naje-Studio` `master`)
- **Upstream source of truth:** https://github.com/maysara-naje/Naje-Studio (default branch `master`)
- **App:** NAJE Studio, package `com.qelva.naje`, module `:app`, Kotlin 2.0.21, AGP 8.13.0, Jetpack Compose (BOM 2025.06.01), minSdk 26, targetSdk/compileSdk 36, versionCode 232 / versionName 2.0.0.32 at the base commit.
- **All code is under** `app/src/main/java/com/qelva/naje/` (185 `.kt` files, flat package + `loginbrand/`). Resources: `app/src/main/res/`. Unit tests (Robolectric 4.14.1 + Roborazzi): `app/src/test/java/com/qelva/naje/`.

---

## 1. Goal

Make the NAJE Android app available in **5 languages**, and make the app **follow the phone's system language automatically by default**:

| # | Language | Code | Direction | Resource folder (target) |
|---|----------|------|-----------|--------------------------|
| 1 | العربية Arabic | `ar` | **RTL** | `app/src/main/res/values-ar/strings_*.xml` |
| 2 | English | `en` | LTR | `app/src/main/res/values/strings_*.xml` (default fallback) |
| 3 | Français French | `fr` | LTR | `app/src/main/res/values-fr/strings_*.xml` |
| 4 | Español Spanish | `es` | LTR | `app/src/main/res/values-es/strings_*.xml` |
| 5 | Türkçe Turkish | `tr` | LTR | `app/src/main/res/values-tr/strings_*.xml` |

System-language matching is **required**, not optional. Details in section 3.

---

## 2. Current localization state (inventory of the base commit)

### 2.1 The app is bilingual today: Arabic (default) + English

**Important difference from the standard Android convention — read carefully:**

- Today `app/src/main/res/values/` holds **Arabic** (it is the default), and `app/src/main/res/values-en/` holds **English**. There is **no** `strings.xml`; the strings are split across 6 files in each folder:

| File | `values/` (Arabic today) | `values-en/` (English) |
|------|------:|------:|
| `strings_l10n.xml` | 906 | 906 |
| `strings_manual.xml` | 220 | 220 |
| `strings_tiers.xml` | 49 | 49 |
| `strings_router.xml` | 35 | 35 |
| `strings_billing.xml` | 18 | 18 |
| `strings_net.xml` | 7 | 7 |
| **Total `<string>` keys** | **1,235** | **1,235** |

- Key parity today: 1,235 = 1,235, zero missing keys either way. 64 positional placeholders (`%1$s` / `%1$d` …) in `values/`. No `plurals` / `string-array` resources.
- `values-night/` only has colors/themes (no strings).

**Target layout decision:** the required target is the standard convention in the table in section 1 (English in `values/` as the default fallback, Arabic moved to `values-ar/`). If you do this move:
- Move every Arabic file `values/strings_*.xml` → `values-ar/strings_*.xml` unchanged, then copy `values-en/strings_*.xml` → `values/strings_*.xml`, then remove `values-en/` (or keep it as an identical copy — prefer removing it to avoid two sources of truth).
- `values/colors_tone.xml` and `values/themes.xml` are **not** strings — leave them in `values/`.
- Because the old default was Arabic, **every code path must resolve an explicit locale** (section 3.3); otherwise a device in an unsupported language would suddenly show English from `values/` — which is actually the desired fallback — but any code that assumed "default = Arabic" will break. Search for such assumptions.
- If you find a strong technical reason not to move the folders (e.g. large screenshot-test churn), you may keep Arabic in `values/` **only if** the runtime always applies an explicit resolved locale (`ar/en/fr/es/tr`) so that unsupported system languages still get **English**. Explain the choice in the PR description.

### 2.2 Existing language plumbing

| Where | What it does today |
|-------|--------------------|
| `app/src/main/java/com/qelva/naje/L10n.kt` | `object L10n`: `code(ctx)` reads SharedPreferences `"naje"` key `"lang"` with **default `"ar"`**; `wrap()` builds a `Configuration` context with `Locale(code)` and its layout direction; `apply()` sets `L10n.res` and `Lang.en = code == "en"`; `set()` saves + applies + pushes to the system; `boot()` / `adopt()` reconcile with the system per-app locale. `object AppLocale`: `normalize()` maps anything that is not `"en"` to `"ar"`; `resolve()` accepts only `"en"`/`"ar"` from the system; `readSystem()` / `push()` use `android.app.LocaleManager` **only on API 33+**. Top-level `tr(id)` / `tr(id, vararg)` read from `L10n.res`. `class NajeApp : Application` calls `L10n.boot(this)` in `onCreate`. |
| `Login.kt:200` | `object Lang { var en by mutableStateOf(false) }` — a **binary** Arabic/English flag. |
| `MainActivity.kt:105` | `attachBaseContext`: `L10n.adopt(base)` then `super.attachBaseContext(L10n.wrap(base))`. |
| `MainActivity.kt:229` | Root `CompositionLocalProvider(LocalLayoutDirection provides (if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl), …)` — **binary**: anything that is not English becomes RTL. |
| `MainActivity.kt:~1353` | Settings → "الشكل واللغة" (Appearance & language): `WSeg(listOf("ar" to …, "en" to …))` two-way toggle calling `L10n.set(ctx, k)`. |
| `app/src/main/AndroidManifest.xml` | `<application android:label="ناجي" android:supportsRtl="true" android:localeConfig="@xml/locales_config" …>` |
| `app/src/main/res/xml/locales_config.xml` | Lists only `ar` and `en`. |
| `NajeQuickTile.kt:12`, `NajeWidget.kt:45` | Use `L10n.wrap(ctx)` for localized tile/widget text. |
| `app/build.gradle.kts` | **No `androidx.appcompat` dependency** (Compose-only app). No `resourceConfigurations`/`localeFilters`. |
| `app/src/test/java/com/qelva/naje/AppearancePrefsTest.kt:75-85` | Asserts current `AppLocale.resolve` behaviour (`fr` → stored value, unknown → `ar`). These assertions will change with the new rules — update them deliberately and explain in the PR. |

### 2.3 The big problem: most UI text is **inline bilingual Kotlin**, not resources

Usage of resources: `tr(R.string.…)` ≈ 1,253 calls, `getString(` ≈ 162 calls.
Usage of the binary flag: `Lang.en` appears **≈ 2,490 times in 143 files**; `if (en)` / `if (Lang.en)` branches ≈ 2,992.

Arabic string literals hardcoded in Kotlin: **≈ 11,260 literals in 152 files** (comment lines excluded). Breakdown by pattern:

| Pattern | Approx. Arabic literals | Notes |
|---------|----:|-------|
| `if (Lang.en) "English" else "عربي"` / `if (en) … else …` on one line | ≈ 2,495 | Classic inline bilingual branch. |
| Calls to a local bilingual helper `L(ar, en)`, `loc`, `nc`, `b`, `bc`, `bs`, `bt`, `bp`, `bk`, `cb`, `r`, `srcText`, `pmText`, `agentTxt`, … | ≈ 1,083 via `L(`/`loc(` alone | **60** private helper definitions of the form `fun X(ar: String, en: String) = if (Lang.en) en else ar` in **57** files. Each helper is binary. |
| Other Arabic literals | ≈ 7,682 | Mostly **bilingual data catalogs** with paired fields (`labelAr`/`labelEn`, `nameAr`/`nameEn`, `PlanText(ar, en)`, `comingSoonAr`/`comingSoonEn`, `ForYouField(labelAr, labelEn, placeholderAr, placeholderEn, …)`), plus some Arabic-only UI text, plus Arabic text-processing tables (e.g. the spelling-normalization map in `NajeLiveCallOverlay.kt:142-149`, regexes) which are **not UI** and must stay Arabic. |

Other bilingual sources:
- `app/src/main/assets/legal.json` has top-level keys `"ar"` and `"en"` (legal texts shown in-app).
- 4 of 54 JSON files under `app/src/main/assets/` contain both `"ar"` and `"en"` keys.
- `AndroidManifest.xml` `android:label="ناجي"` is Arabic only. Localize the launcher label with `@string/app_name` per language if you touch it (Arabic «ناجي», other languages "NAJE").
- ≈ 20 places send a language code to the server as `if (Lang.en) "en" else "ar"` (e.g. `Api.kt:471` flashcards `"lang"`). See section 4.4.
- `LayoutDirection.Rtl/Ltr` is referenced 173 times; several screens force direction from `Lang.en` (e.g. `WebReplica.kt:133`, `BotUsage.kt:2126`, `UsageHistoryUi.kt:217`, plus `Blocks.kt`, `Publish.kt`, `Live.kt`, `SourceLib.kt`, `Cv.kt`, `Prompt.kt`).

### 2.4 Top files by hardcoded Arabic literals

Columns: total Arabic literals | inline `if (…en)` | `L(`/`loc(` calls | other (catalogs, Arabic-only text, Arabic processing tables).

| File (under `app/src/main/java/com/qelva/naje/`) | Total | `if (en)` | `L(`/`loc(` | Other |
|---|---:|---:|---:|---:|
| ForYou.kt | 1697 | 1 | 0 | 1696 |
| NajeMicroDetails.kt | 560 | 10 | 0 | 550 |
| Cv.kt | 445 | 194 | 0 | 251 |
| Prompt.kt | 431 | 187 | 0 | 244 |
| Blocks.kt | 425 | 13 | 176 | 236 |
| NajeLiveCallOverlay.kt | 420 | 41 | 0 | 379 |
| AiStudio.kt | 395 | 214 | 0 | 181 |
| Creatively.kt | 386 | 200 | 0 | 186 |
| Bots.kt | 293 | 1 | 0 | 292 |
| WebChat.kt | 212 | 153 | 16 | 43 |
| BrandStudio.kt | 195 | 6 | 0 | 189 |
| Chat.kt | 187 | 150 | 0 | 37 |
| Live.kt | 176 | 0 | 164 | 12 |
| SourceLib.kt | 167 | 0 | 0 | 167 |
| Publish.kt | 165 | 9 | 150 | 6 |
| BotRoutines.kt | 162 | 20 | 0 | 142 |
| SkillCreator.kt | 146 | 0 | 114 | 32 |
| NajeComputer.kt | 142 | 0 | 0 | 142 |
| BotChannels.kt | 139 | 25 | 0 | 114 |
| NajePersonalityModal.kt | 136 | 0 | 0 | 136 |
| MainActivity.kt | 132 | 111 | 0 | 21 |
| BotVault.kt | 131 | 27 | 0 | 104 |
| GenControls.kt | 129 | 10 | 98 | 21 |
| BotApi.kt | 126 | 0 | 0 | 126 |
| BotMemory.kt | 120 | 14 | 0 | 106 |
| Agent.kt | 119 | 5 | 0 | 114 |
| BotConnectors.kt | 110 | 11 | 0 | 99 |
| Studios.kt | 110 | 88 | 0 | 22 |
| BotsDesk.kt | 108 | 7 | 0 | 101 |
| BotUsage.kt | 107 | 55 | 0 | 52 |
| BotPages.kt | 105 | 9 | 0 | 96 |
| AssistantSettings.kt | 100 | 6 | 0 | 94 |
| BotSubagents.kt | 96 | 17 | 0 | 79 |
| BotSkills.kt | 93 | 0 | 0 | 93 |
| PlanCatalog.kt | 90 | 0 | 0 | 90 |
| CreativeAiProChat.kt | 89 | 72 | 0 | 17 |
| NajeChatStreamingUi.kt | 87 | 18 | 0 | 69 |
| BotEvents.kt | 86 | 17 | 0 | 69 |
| AdPro.kt | 82 | 15 | 0 | 67 |
| BotComputer.kt | 80 | 1 | 0 | 79 |
| BotApprovals.kt | 79 | 16 | 0 | 63 |
| BrandMotionPack.kt | 79 | 0 | 0 | 79 |
| BuildSettingsOverview.kt | 78 | 0 | 73 | 5 |
| BuildWebChrome.kt | 75 | 1 | 71 | 3 |
| AgentToolUi.kt | 71 | 19 | 0 | 52 |
| Learn.kt | 68 | 61 | 0 | 7 |
| NajeAvatar.kt | 66 | 16 | 0 | 50 |
| AssistantResultCardsUi.kt | 57 | 0 | 0 | 57 |
| MediaStudioModals.kt | 56 | 36 | 0 | 20 |
| CostSheet.kt | 55 | 31 | 0 | 24 |
| DevSandbox.kt | 54 | 30 | 0 | 24 |
| CopyBlockParse.kt | 52 | 13 | 0 | 39 |
| Plans.kt | 51 | 0 | 0 | 51 |
| BrandSocialPack.kt | 49 | 0 | 0 | 49 |
| NajeRoute.kt | 47 | 5 | 0 | 42 |
| BrandKits.kt | 44 | 0 | 0 | 44 |
| BrandChat.kt | 43 | 0 | 0 | 43 |
| BuildSettingsApi.kt | 43 | 0 | 37 | 6 |
| NewSpace.kt | 41 | 0 | 41 | 0 |
| Polish.kt | 38 | 31 | 0 | 7 |
| ChatExtras.kt | 36 | 36 | 0 | 0 |
| ImageStudio.kt | 36 | 5 | 0 | 31 |
| UltraTools.kt | 36 | 0 | 0 | 36 |
| NajeDrawer.kt | 35 | 35 | 0 | 0 |
| Interact.kt | 33 | 29 | 0 | 4 |
| BgTasks.kt | 32 | 15 | 0 | 17 |
| BrandLogoPack.kt | 31 | 0 | 0 | 31 |
| MediaStudioPolish.kt | 28 | 24 | 0 | 4 |
| BuildSettingsSeo.kt | 27 | 3 | 24 | 0 |
| ChatsSheet.kt | 26 | 24 | 0 | 2 |
| BotComputerUse.kt | 25 | 0 | 0 | 25 |
| BuildSettingsAi.kt | 25 | 0 | 24 | 1 |
| BrandResize.kt | 24 | 0 | 0 | 24 |
| SearchSourcesUi.kt | 24 | 13 | 0 | 11 |
| BrandCheck.kt | 22 | 0 | 0 | 22 |
| Metering.kt | 22 | 10 | 0 | 12 |
| NajeRouteCards.kt | 22 | 2 | 0 | 20 |
| BotTaskCard.kt | 21 | 0 | 0 | 21 |
| Campaign.kt | 21 | 11 | 7 | 3 |
| LiveCamera.kt | 20 | 20 | 0 | 0 |
| SiteBlocks.kt | 20 | 0 | 17 | 3 |
| AdminGrant.kt | 19 | 17 | 0 | 2 |
| AssistantActivityPill.kt | 19 | 0 | 0 | 19 |
| BuildSettings.kt | 19 | 0 | 12 | 7 |
| BuildSettingsVersions.kt | 18 | 0 | 15 | 3 |
| Dictation.kt | 18 | 17 | 0 | 1 |
| Api.kt | 17 | 4 | 0 | 13 |
| ChatMemory.kt | 17 | 0 | 16 | 1 |
| Subscriptions.kt | 17 | 5 | 0 | 12 |
| UsageHistoryUi.kt | 17 | 13 | 0 | 4 |
| AppearanceScreen.kt | 16 | 14 | 0 | 2 |
| TelegramLink.kt | 16 | 0 | 0 | 16 |
| BotPage.kt | 15 | 15 | 0 | 0 |
| AssistantVariants.kt | 14 | 2 | 0 | 12 |
| FirstRunTips.kt | 14 | 14 | 0 | 0 |
| Temp.kt | 14 | 9 | 5 | 0 |
| Viewers.kt | 14 | 14 | 0 | 0 |
| AssistantCreation.kt | 13 | 3 | 0 | 10 |
| ChatExport.kt | 13 | 13 | 0 | 0 |
| AppLock.kt | 12 | 11 | 0 | 1 |
| BuildHome.kt | 12 | 10 | 0 | 2 |
| ImageDeck.kt | 12 | 12 | 0 | 0 |
| LimitReachedCard.kt | 12 | 10 | 0 | 2 |
| Push.kt | 12 | 4 | 0 | 8 |
| AssistantComposer.kt | 11 | 0 | 0 | 11 |
| BotAvatar.kt | 11 | 0 | 0 | 11 |
| BuildSettingsDesign.kt | 11 | 0 | 11 | 0 |
| BuildSettingsStats.kt | 10 | 0 | 10 | 0 |
| Converse.kt | 9 | 0 | 2 | 7 |
| Legal.kt | 9 | 9 | 0 | 0 |
| Motion.kt | 9 | 9 | 0 | 0 |
| PrivacyControls.kt | 9 | 9 | 0 | 0 |
| Tone.kt | 9 | 0 | 0 | 9 |
| StudioCards.kt | 8 | 0 | 0 | 8 |
| ChatActions.kt | 7 | 7 | 0 | 0 |
| Profile.kt | 7 | 7 | 0 | 0 |
| WebReplica.kt | 7 | 3 | 0 | 4 |
| L10n.kt | 6 | 2 | 0 | 4 |
| UpdateBanner.kt | 6 | 6 | 0 | 0 |
| AssistantHome.kt | 5 | 5 | 0 | 0 |
| ChatArchive.kt | 5 | 5 | 0 | 0 |
| Gallery.kt | 5 | 5 | 0 | 0 |
| Projects.kt | 5 | 0 | 0 | 5 |
| AssistantReactions.kt | 4 | 0 | 0 | 4 |
| BotChatHeader.kt | 4 | 4 | 0 | 0 |
| Skills.kt | 4 | 4 | 0 | 0 |
| Billing.kt | 3 | 3 | 0 | 0 |
| BotsList.kt | 3 | 3 | 0 | 0 |
| Catalog.kt | 3 | 3 | 0 | 0 |
| CreativeSupport.kt | 3 | 3 | 0 | 0 |
| Ident.kt | 3 | 3 | 0 | 0 |
| Insufficient.kt | 3 | 1 | 0 | 2 |
| LiveCreditBadge.kt | 3 | 0 | 0 | 3 |
| Login.kt | 3 | 3 | 0 | 0 |
| NajeBlocks.kt | 3 | 3 | 0 | 0 |
| NajeWorkService.kt | 3 | 0 | 0 | 3 |
| Poetry.kt | 3 | 0 | 0 | 3 |
| Rich.kt | 3 | 3 | 0 | 0 |
| AssistantRobot.kt | 2 | 2 | 0 | 0 |
| ChatSearchContent.kt | 2 | 2 | 0 | 0 |
| LiveCreditMeter.kt | 2 | 2 | 0 | 0 |
| LiveLogic.kt | 2 | 2 | 0 | 0 |
| Local.kt | 2 | 0 | 0 | 2 |
| RetryOnReconnect.kt | 2 | 2 | 0 | 0 |
| SpendGuard.kt | 2 | 1 | 0 | 1 |
| StudioPayload.kt | 2 | 0 | 0 | 2 |
| ChatTurnSupport.kt | 1 | 0 | 0 | 1 |
| NajeThinkingLoop.kt | 1 | 1 | 0 | 0 |
| PhotoBooth.kt | 1 | 1 | 0 | 0 |
| QuoteReply.kt | 1 | 1 | 0 | 0 |
| ReplyPreview.kt | 1 | 0 | 0 | 1 |
| StateViews.kt | 1 | 1 | 0 | 0 |

> Counts are produced by a literal scan and are approximate (they include catalog data and Arabic processing tables). Use them to plan, and verify file by file.

**Full list:** all 152 files are in the table above.

---

## 3. Required behaviour: system-language auto-matching

### 3.1 Language modes
Introduce an explicit language **preference** with 6 values: `"system"` (default), `"ar"`, `"en"`, `"fr"`, `"es"`, `"tr"`.
- **Default for new installs and for users who never picked a language = `"system"`.**
- Existing users: today the stored value defaults to `"ar"` even when the user never chose. Migrate carefully: if there is **no explicit stored choice**, treat it as `"system"`. If you cannot distinguish "explicitly chose Arabic" from "default Arabic", prefer `"system"` and document it in the PR. Do not lose an explicit English choice (`lang = "en"`).

### 3.2 Resolution rules
1. If preference = `"system"`: read the device system languages **in priority order** (`Resources.getSystem().configuration.locales` / `LocaleListCompat.getAdjustedDefault()`), pick the **first** one whose language is one of `ar, en, fr, es, tr`.
2. If none of the system languages is supported → **English (`en`)**.
3. If preference = one of the 5 languages → use it regardless of the system.
4. Normalize regional tags: `fr-CA` → `fr`, `es-419` → `es`, `pt-BR` → unsupported → `en`, `ar-EG` → `ar`. Match on language only, case-insensitive.
5. React to system language changes while the app runs (`onConfigurationChanged` / activity recreation, `android:configChanges` permitting) and when returning from system Settings.
6. Replace the binary `Lang.en` logic with a real current-language value (e.g. `Lang.code: String` or `Lang.current: NajeLanguage`), keeping `Lang.en` as a derived `get() = code == "en"` **only** during migration if needed — but every place that today means "not English ⇒ Arabic" must be fixed, because French/Spanish/Turkish are **not** Arabic.

### 3.3 Per-app language (Android 13+) and older versions
- Update `app/src/main/res/xml/locales_config.xml` to list `ar`, `en`, `fr`, `es`, `tr` (keep `android:localeConfig="@xml/locales_config"` on `<application>`).
- Android 13+ (API 33): the system Settings → Apps → NAJE → Language screen must show the 5 languages. When the user picks one there, the app must adopt it; when the user picks "System default", the app returns to `"system"` mode.
- The project has **no AppCompat**. Two acceptable implementations:
  - **Preferred (no new dependency):** keep the existing manual mechanism (`L10n.wrap` in `attachBaseContext` + `android.app.LocaleManager` on API 33+) and extend it to 5 languages + `"system"`. On API 26–32 persist the preference yourself in SharedPreferences.
  - **Alternative:** add `androidx.appcompat` and use `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("fr"))` / `setApplicationLocales(LocaleListCompat.getEmptyLocaleList())` for "system", with `MainActivity` extending `AppCompatActivity`, plus the `AppLocalesMetadataHolderService` (`androidx.appcompat.app.AppLocalesMetadataHolderService`, `android:enabled="false"`, `android:exported="false"`, meta-data `autoStoreLocales=true`) so the choice persists on Android 12 and below. Only do this if it does not change the UI.
- Every entry point that shows text must use the resolved locale: `MainActivity`, `NajeApp`, `NajeQuickTile`, `NajeWidget`, notifications (`NajeMessagingService`, `NajeWorkService`), assistant/voice services, share targets.

### 3.4 In-app language selector (Settings)
In Settings → Appearance & language (`MainActivity.kt`, currently the 2-option `WSeg` at ~line 1353), replace the Arabic/English toggle with a selector offering:
1. **System default** (لغة النظام / System default / Langue du système / Idioma del sistema / Sistem varsayılanı) — show the resolved language next to it.
2. العربية
3. English
4. Français
5. Español
6. Türkçe

Each language name is written in its own language. Keep the existing flat visual style (no new colors, no gradients, no cards redesign). Use a list/radio sheet or a wrapping chip row if 6 options do not fit a segmented control on small screens. Changing the language must update the UI immediately without restarting the app where possible, and must update layout direction immediately.

### 3.5 RTL / LTR
- Arabic → `LayoutDirection.Rtl`. English, French, Spanish, Turkish → `LayoutDirection.Ltr`.
- Fix the root provider at `MainActivity.kt:229` and every screen that derives direction from `Lang.en` so direction comes from the resolved language (or from `TextUtils.getLayoutDirectionFromLocale`).
- Check drawers (`NajeDrawer`), floating circular-button headers, chat bubbles (user vs assistant sides), composers, sheets, back/forward icons that mirror (`Icons.AutoMirrored`), swipe gestures, and progress indicators in all 5 languages.
- Mixed content: keep numbers, codes, URLs, emails and Latin brand names readable inside Arabic RTL text (existing `keepLatn` helper).
- Dates/times: `SimpleDateFormat(..., Locale.getDefault())` (e.g. `MainActivity.kt:1090`, `BotsList.kt:46`, `Bots.kt:838`, `Interact.kt:635`) should use the **app** locale, not the raw device locale.

---

## 4. Extraction & translation work

### 4.1 Strategy
1. Build the 5 resource sets with identical key sets: `values/` (English), `values-ar/`, `values-fr/`, `values-es/`, `values-tr/`.
2. Move inline bilingual UI strings into resources and read them with `stringResource(R.string.…)` in composables or `tr(R.string.…)` outside composition. Prefer resources over extending every `X(ar, en)` helper to 5 parameters.
3. Bilingual data catalogs (`labelAr/labelEn`, `PlanText(ar, en)`, `comingSoonAr/En`, `ForYou*`): add a language-aware accessor (e.g. `fun PlanText.get(lang)`) backed by resources or by per-language fields, with **English fallback** when a translation is missing. Do not leave French/Spanish/Turkish users seeing Arabic.
4. `assets/legal.json`: add `fr`, `es`, `tr` versions (or move to resources). Legal text must be accurate; if a legal translation cannot be verified, fall back to English and list it in the PR.
5. Keep **Arabic text-processing logic** (normalization maps, Arabic regexes, Arabic prompt templates sent to the model) unchanged — it is not UI.

### 4.2 Translation quality
- Natural, concise, native-quality translations. French and Spanish: neutral international register. Turkish: standard modern Turkish.
- Keep the same tone as the existing Arabic/English copy (friendly, short).
- Keep placeholders exactly: `%1$s`, `%1$d`, `%2$s` … same count and types in every language; escape `'` as `\'`, `"` as `\"`, `&` as `&amp;`, and `<` where needed.
- Watch length: French/Spanish strings are often 20–30% longer than English. Buttons, chips, floating headers and composer labels must not clip or wrap badly — check on a small phone width.
- Do not translate brand names (section 5.1).

### 4.3 What "done" means for coverage
- Every user-visible string in the app appears in all 5 languages.
- No screen shows Arabic when the resolved language is `fr`, `es`, `tr` or `en`, and no screen shows English-only leftovers when the resolved language is Arabic (except brand names and technical tokens).

### 4.4 Server language parameters
≈ 20 calls send `"lang"` as `"ar"` or `"en"` to the backend. The backend may not support `fr/es/tr`. Rule: send the real app language only if the backend accepts it; otherwise send `"en"` for `fr/es/tr` (never `"ar"`). Do not change backend contracts. Document what you chose.

---

## 5. Strict product rules

### 5.1 Brand names only — never expose model/vendor names
- User-visible text always uses NAJE brand names: **Naje Lite, Naje Core, Naje Imagine, Naje Motion, Naje Learn, Naje Build**, and **Assistant / مساعدك** (French « Assistant », Spanish « Asistente », Turkish « Asistan »).
- Never write Gemini, GPT, OpenAI, ChatGPT, Claude, Anthropic, Llama, Mistral, DeepSeek, NVIDIA, Grok, Imagen, Veo, Flux, Vertex, etc. in any language or transliteration.
- The Gradle guard `checkVendorStrings` (in `app/build.gradle.kts`) scans `res/**` and Kotlin UI strings and fails the build on vendor/model names. It must pass. Note it scans resource folders — make sure new `values-ar/fr/es/tr` folders are covered.

### 5.2 Do not change design or business logic
- Keep the flat theme: pure black `#000000` dark / pure white `#FFFFFF` light.
- Keep the floating circular-button headers, the 3D robot, layouts, spacing, animations and navigation exactly as they are.
- No changes to pricing, credits, billing, networking, generation logic or server APIs beyond passing the language where section 4.4 allows.
- Do not bump `versionCode`/`versionName`, do not build release APKs/AABs, do not upload to Google Play.

### 5.3 Tests (must all pass)
- `./gradlew testDebugUnitTest` must pass (and `./gradlew assembleDebug`, `./gradlew checkNajeGuards`).
- Add unit tests (Robolectric is available) that verify:
  1. **Locale resolution:** `"system"` + device `fr-CA` → `fr`; device `es-419` → `es`; device `tr` → `tr`; device `de-DE` → `en`; device list `[de, tr]` → `tr`; explicit preference `ar` on a French device → `ar`; empty/unknown → `en`.
  2. **Direction:** `ar` → RTL; `en`, `fr`, `es`, `tr` → LTR.
  3. **Key parity:** every key in `values/strings_*.xml` exists in `values-ar`, `values-fr`, `values-es`, `values-tr` and vice versa (zero missing, zero extra).
  4. **Placeholders:** for every key, the set of format placeholders (`%\d+\$[sd]`, `%s`, `%d`) is identical across the 5 languages.
  5. **Non-empty values** and no untranslated copies where a translation is expected (allow identical values for brand names, numbers, and words that are genuinely the same).
  6. **locales_config.xml** lists exactly `ar, en, fr, es, tr`.
- Update existing tests that assert the old Arabic-default behaviour (e.g. `AppearancePrefsTest`) and screenshot tests only as required by the new language rules; explain each changed assertion in the PR.

### 5.4 Git workflow
- Work on a clean branch: `git checkout -b feat/i18n-5-languages` from the latest `master` of this repo.
- Before starting, and again before opening the PR, fetch upstream `Naje-Studio` `master` and merge it in (other work is landing there daily):
  `git remote add upstream https://github.com/maysara-naje/Naje-Studio.git && git fetch upstream && git merge upstream/master`.
- Commit in logical steps (locale engine → resources → extraction per area → settings UI → tests).
- Open a **Pull Request into `master`** of `maysara-naje/naje-muse-i18n` (and say in the PR whether it is ready to be ported to `maysara-naje/Naje-Studio`).
- **Never force-push. Never delete branches.** Do not rewrite history.
- Never commit secrets: `keystore/`, `local.properties`, `google-services.json`, `*.jks`, `*.apk`, `*.aab` are gitignored — keep it that way.

---

## 6. Suggested plan

1. **Locale engine:** new language model (`system + 5`), resolution rules, persistence + migration, per-app language sync, direction from language. Unit tests for resolution/direction.
2. **Resources layout:** English → `values/`, Arabic → `values-ar/`; add `values-fr/`, `values-es/`, `values-tr/` for all existing 1,235 keys; `locales_config.xml` with 5 locales.
3. **Settings selector:** System default + 5 languages.
4. **Extraction:** replace `Lang.en` branches and `X(ar, en)` helpers file by file, starting with the most visible screens: chat (`Chat.kt`, `WebChat.kt`), composer, drawer (`NajeDrawer.kt`), settings (`MainActivity.kt`), studios (`Studios.kt`, `AiStudio.kt`, `ImageStudio`, `Motion.kt`, `Learn.kt`, `BuildHome.kt`), assistant (`AssistantHome.kt`, `AssistantSettings.kt`), login (`Login.kt`), plans/billing, then the rest of the table in 2.4.
5. **Catalogs & assets:** bilingual data classes, `legal.json`.
6. **RTL/LTR audit** of drawers, headers, bubbles, composers in all 5 languages.
7. **Tests + guards**, then PR with a status table: per language, number of keys, screens checked, test results.

## 7. PR checklist (paste into the PR and tick)
- [ ] Default language mode is "System default"; supported system language is used; unsupported → English.
- [ ] Android 13+ per-app language lists ar, en, fr, es, tr and stays in sync with the in-app selector.
- [ ] Android 8–12 (API 26–32) remembers the choice.
- [ ] Settings selector: System default + العربية + English + Français + Español + Türkçe.
- [ ] RTL only for Arabic; LTR for en/fr/es/tr across drawers, headers, bubbles, composers.
- [ ] 5 resource sets, identical keys, identical placeholders.
- [ ] No `Lang.en`-based "not English ⇒ Arabic" paths left for UI text or direction (list any intentional leftovers).
- [ ] No vendor/model names; `checkVendorStrings` passes.
- [ ] Flat theme, floating headers, 3D robot and business logic unchanged.
- [ ] `./gradlew testDebugUnitTest`, `assembleDebug`, `checkNajeGuards` pass; new i18n tests added.
- [ ] Branch `feat/i18n-5-languages`, PR into `master`, no force-push, no branch deletion.
