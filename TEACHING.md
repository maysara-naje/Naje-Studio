# Teacher/student loop (Vertex, no user accounts)
`tools/teach/` calls the same prompts the server uses, directly through Vertex AI, with the service account at `~/.naje/sa.json` (it is read from disk and never printed).
- `h.mjs`: extracts `NAJE_CORE_IDENTITY` plus the text-chat system prompt from `server.ts` and asks the lite model (gemini-3.5-flash-lite).
- `router.mjs`: runs the app's router prompt from `Api.kt` (tool + smart reaction) against `cases.json`.
- `agent.mts` (run with `npx tsx` from naje-qv): imports `processAgentChatTurn` from `src/lib/agentPlanner.ts` itself.

## Findings → fixes
| Finding | Fix | After |
|---|---|---|
| Router reacted to "تمام بس غيّر اللون", "لا" and "ok what is…" | Stricter react rule; the app also requires ≤4 words, ≤40 chars and no ? | 19/20 (the one miss needs chat context) |
| English question answered in Arabic dialect | Language-match rule in the server text prompt and the agent planner | English in, English out |
| Stock openers ("أهلاً بك! ولا يهمك") | Rule: answer directly | removed |
| Invented brand name ("جوري كافيه" for "مقهى ورد"), brackets for given facts | Rule: use given details, never invent names; treat the word after a business type as its name | uses "مقهى ورد" |
| Agent greeting full of grand titles | Plain 2–4 line greeting with concrete examples | done |
| "3 posts" planned as one image call | Literal-count rule | 4/4 runs: logo + 3 posts + voice |
| propose_mission sometimes came back with **empty steps** | Retry once with an explicit note (never hand back an empty plan) | 4/4 full plans |

Server and planner changes are on naje-qv branch `android-steer` (not pushed, not deployed).

## Round (17:15 Hebron): router cases3.json
14 new cases covering reactions (يسلمو, merci, حلو, 👍), corrective short messages, greetings and tools. Result: 13/14 as scored. The one miss was a bad test case: "سيرة ذاتية لمهندس مدني" routed to `document`. The router has no `cv` tool, so `document` is correct, which makes the true score 14/14. Every reaction was a single emoji. "تمام بس خليها أقصر", "ok but in arabic" and "شكرا، وكم سعرها؟" all got replies, as intended.

## Round 4 (17:50 Hebron): text answers, gemini-3.5-flash-lite, server.ts prompt from android-steer
Problems found:
- Stock openers ("يا هلا! ولا يهمك", and "هلا والله" when replying in dialect).
- TikTok timing credited to "2024 studies" with no search behind it.
- The apology letter promised compensation and made up a cause ("ظروف طارئة").
- The reply switched from the user's dialect to formal Arabic.

Fixes on android-steer: added rules for each problem. Re-test: no opener in 2 of 2 runs, the dialect was kept, the studies claim became general guidance, and the apology now leaves compensation in [brackets].
