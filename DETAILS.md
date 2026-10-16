# Details pass — status (v1.3.0, versionCode 10)

## Done in this build
| Detail | Where | Screenshot |
|---|---|---|
| Haptic tick on every option chip (Naje Ad panels, quality, duration, direction, chats filter) | AdPro.kt `OptChip` | 63-ad-* |
| Long-press haptics on send / login / stop (already there), chip/style selection haptics | WebChat.kt | — |
| Composer draft saved per chat (and per type for new chats), restored when you come back | WebChat.kt (`naje_drafts` prefs) | — |
| Chats panel: new chat on top, search, type filter, grouped Today / Yesterday / Last 7 days / Older / Pinned, swipe a row for actions | ChatsSheet.kt | 65-chats-sheet(-dark) |
| Custom "chats" icon (two bubbles on the 24-grid, Material stroke weight) | ChatsSheet.kt `NajeChatsIcon` | 65-* |
| Text-chat empty state = small centred starter pills with tinted icon tiles (web PROMPT_STARTERS); tap fills the composer | WebChat.kt `PromptStarters` | 66-text-starters |
| Model chip inside the composer for text chats ("Naje … ⚡"); web-search toggle removed, search is automatic | WebChat.kt; server af1c419 | 66-text-starters |
| Real "searching the web" step in the work trace (with the queries) when NAJE actually searches | server `surface.activity.searching` + WebChat.kt | server-dependent |
| Pure white light theme (no grey surfaces); glassy composer (white 88%, hairline border, no shadow) | MainActivity.kt LightC, WebChat.kt | all light shots |
| Points cost on the pinned Naje Ad produce button and on every quality option | Studios.kt / AdPro.kt | 63-ad-* |
| Scroll-to-latest button (existing JumpDown) | WebChat.kt | 14-* |
| Dark-mode parity shots for new screens | — | 63-ad-1-dark, 64-creatively-logo-dark, 65-chats-sheet-dark |

## Not done yet (queued, nothing faked)
- Shared-element transition from style card to composer chip; skeleton loaders; pull-to-refresh in history; offline queued sends; unread count on the jump button.
- Warm Levantine rewrite of all empty/error copy (only the new panels use it).
- Long-press copy toast with line count, share code as a file.
- Server-dependent: "while you were away" mission summary, completion push with thumbnail deep link, progressive image reveal (needs partial frames from the server), purchase receipt sheet (needs the Play verify response surfaced).
- Insufficient-balance warning under send, tap-paragraph "continue / rewrite", regenerate-versions swipe compare, remember favourite style/quality per studio, dictation auto-stop on silence.
- Full accessibility/RTL audit: new controls are ≥36dp; a 48dp pass is still to do.
