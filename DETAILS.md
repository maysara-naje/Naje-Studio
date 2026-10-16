# Details pass — status (v1.3.3, versionCode 13)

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

| Spend confirmation on every paid action that has a known cost: image/video chat send, Naje Ad produce, Creatively generate. Skipped when "always allow" is on and the balance covers it (and it's under the cap); asks or offers a top-up when it doesn't | SpendGuard.kt, WebChat.kt, Studios.kt, Creatively.kt | 67-settings-spend |
| Not-enough-balance hint next to the cost label | WebChat.kt | 68-image-low-balance |
| Code block: copy toast with line count + share as a real file (`naje-snippet.<ext>` via FileProvider) | Rich.kt | — |
| Skeleton rows while chats load (chats sheet + history) | ChatsSheet.kt `SkeletonRow`, MainActivity.kt | — |
| Pull-to-refresh in history and the chats sheet; animated row placement | ChatsSheet.kt, MainActivity.kt | — |
| Unread count on the jump-to-latest button (48dp target) | Interact.kt, WebChat.kt | — |
| Favourite model/quality/aspect/duration per chat type remembered across chats | WebChat.kt (`naje_fav`) | — |
| Dictation stops by itself after ~1.6s of silence | WebChat.kt `listen()` | — |
| Warmer Levantine copy for offline/invalid-code/empty-search messages | strings_l10n.xml, ChatsSheet.kt | — |

## Not done yet (queued, nothing faked)
- Shared-element transition from style card to composer chip; offline queued sends (steer-while-busy queue exists, there is no offline queue yet).
- Spend confirmation for studios without a known cost on the client (Imagine/Ident/Prompt): the server's 402 still opens the paywall.
- Server-dependent: "while you were away" mission summary, completion push with thumbnail deep link, progressive image reveal (needs partial frames from the server), purchase receipt sheet (needs the Play verify response surfaced).
- Tap-paragraph "continue / rewrite", regenerate-versions swipe compare.
- Full accessibility/RTL audit: new controls are ≥36dp; a 48dp pass is still to do.
