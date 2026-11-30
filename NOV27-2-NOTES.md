# NOV27-2 (Android) — Chat UI System Summary

Branch: `nov27-2`

## Done

### Website Interactive Reply Blocks Parity
- Updated `Rich.kt` fence parser to support both ```` ``` ```` and `~~~` code fences and normalize block language tags, plus added `LocalOnDarkBubble` so prose renders crisp white inside black bubbles while embedded interactive cards/tables/code blocks keep their own card surfaces.
- Updated `Blocks.kt` to route all website interactive block aliases (`visual-steps`, `architecture`, `flowchart`, `decisions`, `naje-canvas`, `naje-writing`, `prompt-doc`, `writing`, `naje-compare`/`compare`, `metrics`, `naje-figures`/`gallery`, `naje-deep`/`details`, `diagram`, `poll`/`naje-choice`/`interactive-choice`, `assessment`/`interactive-assessment`, `timeline`), added markdown fallback for writing canvas blocks, and ported `NajeCompareWidget` from `NajeSmartWidgets.tsx`.

### Item A & Item L — Black Bubbles + Tap-Below Action Bar (Build, Agent, Brand, Bot, CV ONLY)
- Added `LocalActiveBubbleBar`, `BlackBubbleShape`, `BlackBubbleBg`, and `BlackBubbleActionBar` (copy, like, dislike, share, `⋮`) in `Interact.kt`.
- Applied black rounded assistant bubbles (white text) ONLY in **Naje Build**, **Naje Agent** (`Chat.kt`), **Naje Brand** (`BrandChat.kt`, `BrandStudio.kt`), **Naje Bot** (`Bots.kt`), and **CV / السيرة الذاتية** (`Cv.kt`).
- Action bar is never shown inline or inside the bubble; it appears outside and below the bubble on tap, and hides on tapping again, tapping another bubble, or tapping the thread background.
- All other chats (normal text, image, video, voice, etc.) keep their existing bubble style.

### Item B — Thinking UI
- **Normal chats** (`NajeChatStreamingUi.kt`, `WebChat.kt`): restored the pulsing `NajeThinking` N directly below the thinking/reasoning ticker while waiting or streaming, starting with "عم يفكّر" / "Thinking" and transitioning into live snippets of the reasoning stream.
- **Build / Agent / Brand / Bot / CV** (`BgTasks.kt`, `Chat.kt`, `BrandStudio.kt`, `BrandChat.kt`, `Bots.kt`, `Cv.kt`): added `AgentThinkingIcon` and upgraded `BgHeaderIcon` so single tap opens the Thinking sheet and tapping again (or long pressing) opens the Steps sheet; attaches to the reply when a reply exists, otherwise sits in the header or just above the composer.

### Item C — Light Glass Composers, Transparent Surroundings, Caret & Auto-Scroll
- Added `Modifier.najeComposerGlass` in `Glass.kt` (translucent light glass fill, top highlight, soft attached shadow) and applied it across `WebComposer` (`WebChat.kt`), `Composer` (`Chat.kt`), `BotRtlComposer` (`Bots.kt`), `CvComposerDock` (`Cv.kt`), `PromptComposerDock` (`Prompt.kt`), and `CreativeAiProChat.kt`.
- Removed opaque white containers around composers and chat/studio switcher nav pills (`ModeTabs`, `CvModeSwitcherPills`, `BuildTemplateStrip`, etc.) so surrounding areas remain fully transparent.
- Wired `rememberComposerDock` + `PushThread` + `imePadding` in `Bots.kt` (matching `WebChat`, `Chat`, `Brand`, `Cv`, `Prompt`) so composers push message lists up instead of overlaying them.
- Added inner vertical scroll auto-following on newline in all chat composers so growing inputs keep the current typing line visible, and ensured sending auto-scrolls message threads to the very bottom.

### Item D — Empty-State & Suggestion Cards
- Added `Modifier.najeEmptyCard` in `Glass.kt` (distinct tonal surface vs background + soft attached shadow) and applied it to center empty-state/suggestion cards across `AiStudio.kt` (`StarterChip`), `WebChat.kt` (`SiteKindEmpty`), `Chat.kt` (`EmptyChat`), `BuildHome.kt`, `BrandStudio.kt`, `Bots.kt` (`BotStarterCard`), and `Cv.kt` (`CvEmptyState`).

### Item E — `+` Sheet Cleanup, Gray Surface & Photo Picker
- Removed "بطاقات التخطيط والتفاصيل" and "التنفيذ الهندسي" (`onMicroDetails`) from the normal chat `+` sheet (`WebChat.kt`).
- Styled `+` sheet popup and grouped sections in gray instead of white (`WebChat.kt`, `Polish.kt`, `Chat.kt`).
- Wired the Album / photo option to `ActivityResultContracts.PickMultipleVisualMedia` / `PickVisualMedia` (`ImageOnly`) instead of the document file picker (`WebChat.kt`, `Chat.kt`).

### Item F — Temp Chat Button
- Updated `TopBar` (`MainActivity.kt`): Temp chat (`NajeGhost`) stays visible both before and after the first message in normal chats, and is removed from `image` & `video` chats where New Chat (`LuNewChat`) + `⋮` (`ConversationSheet`) are shown instead.

### Item G — Top-Right Header Button Opens Side Drawer
- Added `LocalOpenDrawer` in `MainActivity.kt` (with drawer gestures enabled) and wired the top-right (RTL start) header button to open the side drawer (`LuPanelRight`) across `BrandHeader` (`BrandChat.kt`), `BuildHeader` (`NewSpace.kt`), `FaceBar` & `WebStudioBar` (`Studios.kt`), `CvWebHeader` (`Cv.kt`), and `BotChat` (`Bots.kt`). Hardware back still exits studios normally.

### Item H — Swipe-to-Reply Sensitivity
- Raised swipe-to-reply threshold 2x (`64.dp` → `128.dp`) with a `22.dp` horizontal drag deadzone and drag resistance in `Interact.kt` (`MessageShell`).

### Item I — Emoji Reactions
- Raised AI reaction frequency on user messages by relaxing `/v1/decide` reaction filtering (`Api.kt`), sending `encourage_reaction: true` (`Api.kt`, `Converse.kt`), enabling non-blocking reaction checks for normal text/media chats (`WebChat.kt`), and adding a lightweight contextual fallback (`Converse.suggestReaction`) when the server omits a reaction.
- Tapping any reaction pill opens `ReactionInfoSheet` displaying `"تفاعل ناجي على رسالتك بـ <emoji>"` (with English toggle) and options to change or remove (`Interact.kt`, `BrandChat.kt`, `Converse.kt`).
- Added `FullEmojiPickerSheet` (categorized emoji library + free keyboard input using Unicode grapheme extraction) accessible from the `+` button in every reaction popup/sheet so any Unicode emoji is supported.

### Item J — Admin-Only Token Breakdown
- Gated input/output/cache/thinking/tool token breakdown and itemized usage lines on `UserFlags.admin || UserTier.isAdmin` in `MsgMoreMenu` (`AiStudio.kt`), `UiBillingReceiptCard` (`AiStudio.kt`), and `CostReceipt` (`Campaign.kt`). Normal users see only the total message cost.

### Item K — Model Power Selector & Core Chat Dialogue Button
- Added `GenSettings.textThinkingLevel` and per-model power selector (`Low / سريع`, `Medium / متوازن`, `High / عميق`, `Max / أقصى عمق` — omitting `Max` for `lite`, matching `NajeModelTierSelector.tsx`) in `ModelSheet` (`WebChat.kt`), displaying active model + power on `TextModelChip` and sending `thinkingLevel` in `/api/generate` request payloads.
- Restored the core text chat dialogue (`حوار` / `Talk`) button in `WebComposer` (`WebChat.kt`) and `Composer` (`Chat.kt`) without the `Caps.live` hide gate, and added the dual-dialogue (`حوار`) button in Voice chat composer opening `DualSpeakersModal`.

## Verification
- `./gradlew :app:compileDebugKotlin -q --offline` — PASS
- `./gradlew :app:assembleDebug -q --offline` — PASS (verified before commit)

## Not Done / Notes
- Server-side prompt/model probability tuning for `/v1/converse/turn` and `/v1/decide` is outside this Android repo; client-side conditions, `encourage_reaction` hint, and `Converse.suggestReaction` fallback were added in Android so reactions appear reliably on user messages.
- `git push -u origin HEAD` is blocked in this non-interactive environment because GitHub HTTPS credentials are not configured (`Username for 'https://github.com':` prompt). All commits are cleanly recorded locally on branch `nov27-2` and ready to push from an authenticated shell.
