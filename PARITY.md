# NAJE web → Android parity audit
Source is `/workspace/naje-qv/src` (read-only). Status values: **done**, **partial**, **missing**, **n/a**.

## Score
| | done | partial | missing | n/a | total |
|---|---|---|---|---|---|
| Before batch 1 (estimated) | 14 | 12 | 28 | 3 | 57 |
| After batch 2 | 37 | 11 | 6 | 3 | 57 |
| After batch 3 | 46 | 10 | 3 | 3 | 62 |

## Auth & onboarding
| Feature | Source | Status |
|---|---|---|
| Email/password login (Firebase Auth) | pages/Login.tsx | done |
| Google sign-in | pages/Login.tsx | missing (needs SHA-1 registered in Firebase, plus play-services-auth) |
| Error mapping (wrong password, etc.) | pages/Login.tsx | done |
| Terms consent before first use | components/TermsConsentModal.tsx | done (local first-run gate) |
| Onboarding tour (3 steps, then `users.hasCompletedOnboarding`) | components/OnboardingWizard.tsx | done |
| Email verification banner | components/EmailVerification* | partial (unverified accounts are blocked by the backend; no banner) |
| Logout | layout/Sidebar | done |

## Main chat (Chat.tsx → /api/generate)
| Feature | Source | Status |
|---|---|---|
| Chat types: general, image, video, voice, ui, document | pages/Chat.tsx | done |
| General chat picks the tool itself (image/voice/ui/docs; video → button that opens a video chat) | app design (creationEngine cues) | done |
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
| Docs/slides: deck/markdown/csv/json/html/txt via `/api/create/stream` | pages/Chat.tsx, lib/creationEngine.ts | partial (no PDF/Word path) |
| Copy message / code | Chat message actions | done |
| Share chat | Chat share | partial (system share of the text; no public share link) |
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
| CV countries / job match / import / preview tab | NajeCv.tsx | partial |
| NajePrompt | pages/NajePrompt.tsx | partial (no clarification flow) |
| Voice studio | pages/Voice* | done |
| Imagine / CreativelyAI (creatively/generate, video op) | pages/CreativelyAI.tsx | done |
| Image zoom (pinch, download) | components/ImageZoomModal.tsx | done |
| Image inpaint (`/api/image/segment`) | components/NajeImageInpainter.tsx | missing |
| Version history (`edit_history`) | components/NajeVersionHistoryDrawer.tsx | missing |
| NajeIdent logo/identity/brand pack | pages/NajeIdent.tsx | done |
| NajeIdent motion kinds intro/outro/both/logo (naje-ad/generate) | najeMotion/KindCards, lib/motionStudio | done |
| Motion format presets (youtube, tiktok, reels…) | najeMotion/FormatBar | partial (fixed 16:9 / 720p) |
| NajeAd video (naje-ad/generate → generation_jobs) | pages/NajeAd.tsx | done |
| NajeAd cast / location / style gallery / extend | NajeAd components | partial (prompt only) |
| Projects | pages/Projects | done (list) |
| Projects memory | Projects | partial |
| Favorites | pages/Favorites | done (list); saving from media is missing |
| Skills studio | pages/Skills* | partial (results show in the agent studio) |

## Account, plans & store
| Feature | Source | Status |
|---|---|---|
| Balance (/api/user/balance) | Header | done |
| Packages الشرارة / المُبتكر / الأسطورة with features | pages/Store.tsx | done |
| Checkout (PayPal) | Store.tsx | done (opens the web `/store?package=`; no in-app payment, by design) |
| Redeem code | Store / RedeemCode | done |
| Paywall when a feature is locked (402 / feature_locked) | components/FeaturePaywallModal.tsx | done (sheet with the packages, checkout on the web) |
| Theme light/dark | Settings | done |
| Language selector ar/en | Settings | partial (Arabic only) |
| Profile edit (displayName → Auth + `users`) | pages/Profile.tsx | done |
| Notifications (Firestore `notifications`, ownerId) | components/NotificationDropdown.tsx | done (read-only sheet) |
| Push notification permission | NotificationDropdown | n/a for now |
| Referrals | (none in the web code) | n/a |
| Admin pages | pages/Admin* | n/a (note only; not ported on purpose) |
| Legal pages (terms, privacy) | pages/Terms, Privacy | done (open the web pages) |
| Files library | pages/Files | done (local plus links) |

## Visual
Cairo font is bundled, zinc brand palette in light and dark, 8dp grid, full-width assistant text, rounded composer (settings, model chip, send), drawer, haptics, and Material outlined icons. **done**.
