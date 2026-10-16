# NAJE web → Android parity audit
Source is `/workspace/naje-qv/src` (read-only). Status values: **done**, **partial**, **missing**, **n/a**.

## Score
| | done | partial | missing | n/a | total |
|---|---|---|---|---|---|
| Before batch 1 (estimated) | 14 | 12 | 28 | 3 | 57 |
| After batch 2 | 37 | 11 | 6 | 3 | 57 |
| After batch 3 | 46 | 10 | 3 | 3 | 62 |
| After batch 7 + live check | 58 | 1 | 0 | 4 | 63 |

## Mechanical inventory (tools/inventory.py, 16 Oct 2026, 16:10 Hebron)
| Inventory | coverage |
|---|---|
| Interactive elements (web buttons/handlers) | 42.3% |
| Data lists | 35.0% |
| Client API calls | 66.7% |
| Server endpoints used | 54.2% |

The mechanical counts are stricter than the feature table above. A web element counts as ported only when the app references it by key, i18n label or handler name, so features rebuilt natively under different names score low.

## Auth & onboarding
| Feature | Source | Status |
|---|---|---|
| Email/password login (Firebase Auth) | pages/Login.tsx | done |
| Google sign-in | pages/Login.tsx | done (Credential Manager + Firebase; release and debug SHA-1 already on the Android app) |
| Error mapping (wrong password, etc.) | pages/Login.tsx | done |
| Terms consent before first use | components/TermsConsentModal.tsx | done (local first-run gate) |
| Onboarding tour (3 steps, then `users.hasCompletedOnboarding`) | components/OnboardingWizard.tsx | done |
| Email verification banner (resend via Firebase) | layout banner | done |
| Logout | layout/Sidebar | done |

## Main chat (Chat.tsx → /api/generate)
| Feature | Source | Status |
|---|---|---|
| Chat types: general, image, video, voice, ui, document | pages/Chat.tsx | done |
| General chat: the server's text model picks tool, image model, quality and size (JSON decision on `/api/generate`, same transport as the web's `askNaje`); app-side rules only if that call fails; video → button that opens a video chat | lib/askNaje.ts pattern | done |
| Specialized chats have inline composer controls | *ChatPanel.tsx | done |
| Navigation: drawer only (new chat + type, studios, files, credits, history, profile) | layout/Sidebar | done |
| SSE streaming (text, thought, activity, replaceContent) | lib/readNajeSse | done |
| Job polling for media types (generation_jobs) | Chat.tsx | done |
| Text tiers Lite/Core/Pro model picker | Chat model menu | done |
| Image models, quality, 13 presets, aspect ratios | ImageChatPanel | done |
| Video models, resolution, duration, aspect ratio | VideoChatPanel | done |
| Voice single/dual, 30 voices, delivery styles | VoiceChatPanel | done |
| UI build/plan mode | UiChatPanel | done |
| Search grounding toggle | Chat toolbar | done |
| Starter cards | TextChatPanel | done |
| Attach files in main composer (`files: [{name,data,mimeType}]`) | pages/Chat.tsx handleFileChange | done |
| Docs: slides/markdown/csv/json/html/txt via `/api/create/stream`; PDF/Word via `/api/generate` type document (docType, pagesCount, paperSize) | pages/Chat.tsx | done |
| Copy message / code | Chat message actions | done |
| Share chat | Chat share | done (system share; the web has no public share links) |
| Regenerate / edit / copy / share message | components/chat/MessageBubble.tsx | done |
| History drawer synced with Firestore `chats` | layout/Sidebar | done |
| Media download | Chat media | done (DownloadManager) |

## Studios
| Studio / sub-mode | Source | Status |
|---|---|---|
| NajeAgent chat-turn (reply, clarification, proposal) | pages/NajeAgent.tsx | done |
| Mission execution (autonoma_missions, execute-tool, stream, repair retry) | NajeAgent.tsx | done |
| Developer (ZIP unpack + SSE chat) | pages/Developer* | done |
| Source (source/add + SSE chat) | pages/Source* | done |
| CV builder + 8 personas | pages/NajeCv.tsx | done |
| CV countries / job match / cover letter / Word-PDF export / import (attach) | NajeCv.tsx, lib/cvStudio.ts | done (in a chat; the web's form builder is not ported) |
| NajePrompt with clarifying questions (≤3, ask/ready engine JSON) | pages/NajePrompt.tsx, lib/najePromptEngine.ts | done |
| Voice studio | pages/Voice* | done |
| Imagine / CreativelyAI (creatively/generate, video op) | pages/CreativelyAI.tsx | done |
| Image zoom (pinch, download) | components/ImageZoomModal.tsx | done |
| Image edit + inpaint (brush mask → `maskData`, `isEdit`, source image in `files`, like Chat.tsx) | components/NajeImageInpainter.tsx | done (brush only; no tap-to-auto-select via `/api/image/segment`) |
| Version history (`edit_history` for UI chats, restore; image chats list every generated image) | components/NajeVersionHistoryDrawer.tsx | done |
| NajeIdent logo/identity/brand pack | pages/NajeIdent.tsx | done |
| NajeIdent motion kinds intro/outro/both/logo (naje-ad/generate) | najeMotion/KindCards, lib/motionStudio | done |
| Motion formats (YouTube, TikTok, Instagram, Reels, Shorts, Podcast, Corporate → aspect ratio) | najeMotion/FormatBar | done |
| NajeAd video (naje-ad/generate → generation_jobs) | pages/NajeAd.tsx | done |
| NajeAd style gallery (20), cast (138 avatars), locations (150), edit, extend | components/najeAd/*, data/* | done |
| Projects | pages/Projects | done (list) |
| Projects memory (`projects/{id}/memory_items`) | components/ProjectMemoryManager.tsx | partial (read-only; upload/delete on the web) |
| Favorites | pages/Favorites | done (list + save/remove from media via Firestore `favorites`) |
| Skills studio | (the web has no Skills page; only server endpoints) | n/a |

## Account, plans & store
| Feature | Source | Status |
|---|---|---|
| Balance (/api/user/balance) | Header | done |
| Packages الشرارة / المُبتكر / الأسطورة with features | pages/Store.tsx | done |
| Checkout (PayPal) | Store.tsx | done (opens the web `/store?package=`; no in-app payment, by design) |
| Redeem code | Store / RedeemCode | done |
| Paywall when a feature is locked (402 / feature_locked) | components/FeaturePaywallModal.tsx | done (sheet with the packages, checkout on the web) |
| Theme light/dark | Settings | done |
| Language selector ar/en | Settings | done (ar/en segmented control, L10n wrap, values + values-en) |
| Profile edit (displayName → Auth + `users`) | pages/Profile.tsx | done |
| Notifications (Firestore `notifications`, ownerId) | components/NotificationDropdown.tsx | done (read-only sheet) |
| Push notification permission | NotificationDropdown | n/a for now |
| Referrals | (none in the web code) | n/a |
| Admin pages | pages/Admin* | n/a (note only; not ported on purpose) |
| Legal pages (terms, privacy) | pages/Terms, Privacy | done (open the web pages) |
| Files library | pages/Files | done (local plus links) |

## Visual
Cairo font is bundled, zinc brand palette in light and dark, 8dp grid, full-width assistant text, rounded composer (settings, model chip, send), drawer, haptics, and Material outlined icons. **done**.
