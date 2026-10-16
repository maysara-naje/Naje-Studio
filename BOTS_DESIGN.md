# Naje Bots: design, costs, recommendation

Branch `naje-bots` in naje-qv. Nothing here is deployed, and no cloud resources were created. Times are Hebron time (UTC+3), 16 Oct 2026.

## What the feature is
A **bot** is a named helper with its own computer: Linux, Google Chrome, a persistent profile (so sign-ins stay) and a live screen the user can watch or take over. Bots run tasks in the background and stop for the user's OK before any step taken in the user's name, such as sending, buying, posting or deleting. The normal Naje chat keeps its sandbox and terminal; only bots get a full computer.

The reference video showed:
- a Bots section in the drawer with a + button;
- a new bot chat with a greeting and suggested tasks;
- a profile with Info, Computer, Links, Media and Files tabs;
- a "Take control" button whose live view goes through "Acquiring machine", then "Opening its screen", then a "Live" badge;
- permission cards ("Allow once");
- renaming and deleting a bot.

The Android build covers all of these in Naje's own style (see Screenshots).

## Options tested

| | A. Antigravity managed agent | B. Own VM desktop + Gemini computer use | C. Extend the existing sandbox |
|---|---|---|---|
| What it is | `antigravity-preview-09-2026` on the Interactions API: a Google-hosted Linux sandbox with code, files, Search and URL fetching | One small VM per active bot: Xvfb + Chrome + x11vnc + websockify. Gemini (Vertex, `computer_use` tool) sees screenshots and returns clicks and keys, which we run with xdotool | The current chat sandbox, given a display |
| Real browser it can click | **No.** The docs list `computer_use` as "not yet supported" for this agent | **Yes.** Real Chrome | Would have to be built |
| Live view / take control | **No.** There is no screen to stream | **Yes.** noVNC over websocket, view-only or control | Hard: Cloud Run has no long-lived display and request-scoped CPU |
| Persistent sign-ins | Files persist per `environment_id`; no browser profile | Yes: the boot disk keeps the Chrome profile | No |
| Tested here | Called the API with `~/.naje/sa.json`: **HTTP 402, "prepayment credits are depleted"** for the project's Gemini API. The docs alone rule it out for bots (no computer use, no screen) | **Works end to end on the dev box** (no cloud resources), Vertex `gemini-3.8-flash`. See below | Not pursued |
| Fit | Good for code and research subtasks a bot hands off; not the bot's computer | **Recommended** | Not recommended |

### Test runs of option B (local display, real Chrome, Vertex)
The harness is `tools/bots.mts`. It uses `LocalDesktop` (display :77 on the dev box) and `runComputerTask`.

| Task | Steps | Time | Result |
|---|---|---|---|
| "Open the Nablus Wikipedia article and tell me the population in the infobox" | 4 | 17 s | Correct: city 174,387, metro 431,584 (2023) |
| "Open httpbin.org/forms/post, type Asad as the name, choose medium, then submit" | 4 + pause | 41 s | Filled the form, then **stopped before Submit** with a permission request: `{"action":"click","intent":"Click the Submit order button"}` |

A single computer-use call with one 1280x800 screenshot used about 3.6k tokens, both on `gemini-3.8-flash` (3,661) and on `gemini-3.5-flash-lite` (3,595). Both returned correct click coordinates (normalised to 0–999). `gemini-2.5-computer-use-preview-10-2025` returns 404 for this project on Vertex. The loop uses the Gemini 3.x built-in `computer_use` tool instead.

## Recommended architecture (option B on Compute Engine)
```
App (Bots UI) ──HTTPS── Naje server (Cloud Run, /api/bots/*) ──Vertex── Gemini 3.8 Flash (computer_use)
      │                         │  Firestore: naje_bots, naje_bot_tasks
      └──WSS /api/bots/:id/vnc──┘──VPC── bot VM (e2-standard-2, image infra/bots)
                                         Xvfb :1 · Chrome (profile on disk) · x11vnc (localhost)
                                         websockify :6080 · control agent :7070 (/screenshot, /exec xdotool)
```
- **Lifecycle:** a bot's VM is created on its first task. It is **stopped after 10 idle minutes** and started again on the next task or "Take control" (about 20–40 s). The boot disk keeps Chrome's profile. Deleting a bot deletes its VM and disk.
- **The loop runs on the server.** The model never gets credentials. Only the last 3 screenshots stay in context, so the cost per step stays flat.
- **Permissions:**
  - Steps the model marks `require_confirmation`, and any send, pay, buy, post or delete (Arabic and English keywords), pause the task with a card: Allow once, Always for this site, Deny.
  - "Always" choices are stored per bot.
  - Denied steps end the task.
- **Live view:** a single-use token, valid for 2 minutes, for `WSS /api/bots/:id/vnc`. The server proxies to the VM's websockify over the VPC; the VM has no public port. "Take control" switches noVNC from view-only to input.
- **Isolation:**
  - VM with **no service account**, so a page can't reach Google APIs through the metadata server.
  - The control agent requires a shared secret and only runs `xdotool`.
  - Firewall: ingress only from the server's VPC range.
- **Notifications:** task done, needs permission and failed reuse the existing FCM push and deep links (`bot=` can be added next to `mission=`).

## Costs (USD, list prices checked 16 Oct 2026)
Unit prices:
- **Gemini 3.8 Flash** (Vertex, global): $0.75 per 1M input tokens and $3.75 per 1M output tokens, introductory price **until 31 Dec 2026**; from 1 Jan 2027 it is $1.50 / $7.50.
- **Gemini 3.5 Flash-Lite:** $0.30 / $2.50.
- **e2-standard-2** (2 vCPU, 8 GB): on demand about $0.067/h (us-central1) to $0.074/h (europe-west1); Spot about $0.04/h.
- **Disk:** pd-balanced $0.10/GB-month, pd-standard $0.04/GB-month.
- **Egress** (premium tier, worldwide): about $0.12/GB.

| Item | Estimate |
|---|---|
| One computer-use step (avg 8k input incl. 3 screenshots, ~150 output) | 3.8 Flash ≈ **$0.0066**; Flash-Lite ≈ $0.003 |
| Typical task (20 steps) | 3.8 Flash ≈ **$0.13** (≈ $0.26 from 2027); Flash-Lite ≈ $0.06 |
| VM time per task (≈ 20 min incl. boot and the 10-min idle tail) | ≈ $0.025 on demand, ≈ $0.013 Spot |
| Live view, 10 min of watching (~100 KB/s) | ≈ 60 MB ≈ $0.007 |
| Bot disk, kept between tasks (20 GB) | $2.00/month (pd-balanced) or $0.80 (pd-standard) |
| **One active user, 1 bot, 3 tasks a day** | ≈ **$15/month** with 3.8 Flash (model ≈ $11.7, VM ≈ $2.3, disk ≈ $0.8), ≈ **$8** with Flash-Lite |
| Always-on VM, which we avoid | ≈ $49–54/month per bot |

To charge in points, each task needs a pre-quote, like the agent's: about 1 point per 5 steps plus VM minutes, settled from the real step count.

## Built so far
naje-qv, branch `naje-bots` (local, not pushed):
- `src/lib/bots/desktop.ts`:
  - The `DesktopProvider` interface, with a working `LocalDesktop` (Xvfb, Chrome, x11vnc, websockify, ffmpeg screenshots, xdotool).
  - A `GceDesktop` that refuses to run unless `NAJE_BOTS_ALLOW_VMS=1`. Its `instances.insert` / `start` / `stop` calls are not written yet.
- `src/lib/bots/computerUse.ts`: the computer-use loop, xdotool action mapping, screenshot window and permission pauses.
- `src/lib/bots/routes.ts`:
  - Bot CRUD, machine acquire/release, tasks, permission decisions and cancel.
  - The VNC websocket proxy with single-use tokens.
- `server.ts`: everything stays off unless `NAJE_BOTS=1`, so production behaviour is unchanged.
- `infra/bots/`: the Dockerfile, `start.sh` and control `agent.mjs` for the bot computer image.
- `tools/bots.mts`: the local end-to-end harness.

Android (naje-android): `Bots.kt` and the noVNC assets (MPL-2.0, licence included).

## Needs approval (billable or external)
1. **Enable Compute Engine** on the project, and create the image: either Cloud Build + Artifact Registry for `infra/bots`, or a GCE image. One-off, a few cents.
2. **Network:** a VPC firewall rule (ingress from the server range only) and Direct VPC egress (or a Serverless VPC connector) on the Cloud Run service. A connector costs about $0.02–0.05/h for its instances; Direct VPC egress has no extra charge.
3. **Service account** for the server, with `compute.instanceAdmin.v1` limited to bot instances (via a label condition).
4. **Per-bot VMs:** e2-standard-2 on demand or Spot, plus a 20 GB disk per bot. Costs as above, with a suggested **quota of 10 bots per user** (already enforced in the API) and **a cap on concurrent VMs** (e.g. 20 to start, about $1.50/h worst case).
5. **Deploy** the `naje-bots` branch with `NAJE_BOTS=1`, then `NAJE_BOTS_ALLOW_VMS=1` once 1–4 are in place.
6. **Pricing in points** for bot tasks and VM minutes (product decision).
7. **Optional:** top up the Gemini API prepay credits if Antigravity should run subtasks (currently HTTP 402).

## Risks and open points
- **Prompt injection from web pages:** use the model's opt-in screenshot injection scanning, keep the permission gate on, and never put user secrets in the prompt.
- **Sign-ins inside the bot browser** belong to the user. A disk deleted with its bot also deletes them, and the UI says so.
- **Spot VMs** can be pre-empted mid-task. Use on demand for live control and Spot for unattended runs.
- **Cloud Run proxying VNC** needs session affinity and a long request timeout (60 min max). A small dedicated proxy can come later.
- **Native RFB:** the app uses noVNC in a WebView. A native RFB client is possible later for lower latency and battery use.
