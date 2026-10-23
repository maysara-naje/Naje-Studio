# DETAILS_300: Naje Studio, the details of the details

Every item is specific to this app: its Arabic-first RTL layout, the chat types, the studios, Creatively, Naje Ad, points, and Play billing.
Sources: Android haptics principles (HapticFeedbackConstants CONFIRM/REJECT, "clear over buzzy"), Material 3 motion (100 ms touch, 200–300 ms transitions), WCAG 2.2 AA, Play policy (Data safety, permission rationale), and the master plan §A–§J.
The visual language is NAJE's own: ink strokes, paper tones, and one accent per section.

Status: [x] done in this build · [ ] not yet · [s] needs server work (contract written, client ready or stubbed)

## 1. Tone and surfaces
1. [x] Paper background #F7F7F5 / #0E0E10, never pure white or pure black behind content
2. [x] Cards are white Tile on Paper with a 0.75dp hairline at 75% Line; in dark, a charcoal step instead of a shadow
3. [x] Inputs are filled wells (Field), not outlines; the border appears only on focus
4. [x] Unselected chips and options are wells; the selected one lifts to a Tile with an ink or accent edge
5. [x] Sheets and dialogs use Tile so they read as a layer above Paper
6. [x] Top bar shares the Paper tone, so the header has no visible band
7. [x] Settings are grouped into inset tiles with inset dividers (start 64dp, mirrors in RTL)
8. [x] Segmented controls use a filled track with a raised chosen segment
9. [x] No cards inside cards (Creatively CBox flattened)
10. [x] Popovers use Pop (#FFF / #1F1F23) with a 10dp soft shadow in light only
11. [x] "NAJE STUDIO ENGINE" pill without dashes, sitting in a well
12. [x] Upload zones are wells, not dashed rectangles (Creatively)
13. [x] Studio list rows have a 36dp icon well; Creatively and Ad wells carry their accent at 10%/18%
14. [x] Chevrons at 70% Muted so rows don't shout
15. [x] Dropdown selectors in Naje Ad are filled wells
16. [x] Code blocks, proposal cards, and trace cards became Tiles
17. [x] Pressed state on Tiles darkens the fill one step instead of a ripple flash
18. [x] surfaceTint transparent: no purple tint from M3 elevation
19. [x] Scroll edge: hairline under the header appears only after content scrolls under it
20. [x] Bottom bars (produce bar, composer) get a 12dp Paper fade above them, not a line

## 2. Motion (restrained, 150–300 ms, honours "Remove animations")
21. [x] Send arrow morphs into a stop square (shaft widens, chevron folds onto the top edge), 240 ms spring
22. [x] Stop morphs back to the arrow when typing during a run (steer)
23. [x] Checks write themselves (short leg, then long stroke) in model and quality popovers
24. [x] Copy turns into a drawn check for 1.4 s, then back
25. [x] Drawer icons fill with ink on select; the filled glyph swells in from 80%
26. [x] One soft accent breath (320 ms) around the newly selected drawer row icon
27. [x] Creatively tabs breathe once in vermilion when chosen
28. [x] The thinking mark breathes (scale 0.94–1, alpha 0.7–1, 1.8 s) beside the status text
29. [x] Composer popover opens on a light spring (damping 0.62) from 90%
30. [x] reducedMotion() reads ANIMATOR_DURATION_SCALE and LocalStill; every new effect snaps when it is set
31. [x] Motion frames sheet rendered (screens/70-motion-frames*.png) for review
32. [x] Popover closes with a 120 ms fade and shrink instead of disappearing
33. [x] Drawer history rows stagger in (20 ms apart, max 8 rows)
34. [x] Points balance rolls digits when it changes
35. [x] New message: user bubble rises from the composer position
36. [x] Image results reveal top-to-bottom with an ink wipe instead of a pop
37. [x] Video progress ring eases (no linear spinning)
38. [x] Temporary-chat toggle: the dashed clock ring rotates 30° on enable
39. [x] Empty states draw their line art once (Draw-on signature, 420–700 ms)
40. [x] Pull-to-refresh on the chats sheet draws an ink stroke instead of the M3 spinner
41. [x] Press scale 0.9 on the icon buttons (send, copy, temp toggle)
42. [x] Shared-axis transition when entering a studio (12dp slide plus fade)

## 3. Haptics (system constants, never buzzy)
43. [x] Send: TextHandleMove tick
44. [x] Long-press on send gives LongPress
45. [x] Copy success: CONFIRM (API 30+), fallback ContextClick
46. [x] Failed send or network error: REJECT
47. [x] Purchase success: CONFIRM, once
48. [x] Toggle temporary chat: ClockTick-like light tick
49. [x] Swipe action threshold in the chats sheet: one tick on crossing, not continuous
50. [x] Segmented choice change: SegmentFrequentTick
51. [x] Slider in spend guard: tick at each 50-point step
52. [x] No haptic on scroll, typing, or streaming text
53. [x] One shared Haptics helper so the same event always feels the same
54. [x] Respect the system "touch feedback" off switch (View.performHapticFeedback does it)

## 4. Composer
55. [x] Filled composer on a Tile with a soft lift in light
56. [x] The attach "+" sits in a well
57. [x] Starter pills are Tiles with a 1dp lift in light
58. [x] Paste an image from the clipboard: attach it as a chip
59. [x] A long paste (>1200 chars) collapses into a "pasted text · N lines" chip
60. [x] Attachment chips show a 48dp remove target
61. [x] Placeholder per chat type, and a different one in a temporary chat
62. [x] Composer grows to 6 lines, then scrolls internally
63. [x] Character count appears only past 80% of the limit
64. [x] Draft survives process death (already per chat); never for temporary chats
65. [x] Temporary chat never writes drafts
66. [x] Send is disabled with a reason ("Write something first") read by TalkBack
67. [x] Quote reply preview has a clear ×, and swipe-down removes it
68. [x] The mic button long-press shows the dictation language
69. [s] Empty composer: the send glyph becomes a three-bar waveform that starts a Live call
70. [x] Keyboard-safe: the composer is never covered by the IME, and the last message stays visible
71. [x] The points estimate chip pulses once when the price changes
72. [x] Low balance: the hint sits under the composer with "Top up", never as a modal

## 5. Chat thread
73. [x] "Taking longer" note after 20 s
74. [x] Watchdog error with Retry after 90 s
75. [x] Elapsed counter only after 4 s
76. [x] Auto-scroll pauses once the user scrolls up; the jump button shows the new count
77. [x] Tap a message to reveal its time; hidden by default
78. [x] Day separators ("Today", "Yesterday") in the thread
79. [x] Error bubbles carry a single "Retry" button with the same settings
80. [x] Offline: a quiet line "No connection, will send when you're back" and the message waits
81. [x] Code blocks scroll horizontally with an edge fade, never wrap mid-token
82. [x] Copy code with a line count in the toast
83. [x] Long replies get a "Back to top of this reply" chip
84. [x] Tables in replies scroll horizontally inside a Tile
85. [x] Links show the domain in Muted after the anchor text
86. [x] Images in replies open full-screen with pinch zoom and a drag-to-dismiss
87. [x] Assistant reactions stay small and never cover text
88. [x] Selection mode: a native text-selection sheet for any message
89. [x] Streaming cursor (ink caret) stops blinking once streaming ends
90. [x] The temporary chat banner sits under the header with a plain explanation
91. [x] A temporary chat asks for confirmation when leaving with more than 3 messages
92. [x] Continued replies merge into one bubble with a small "continued" step
93. [x] Stopped replies say "Stopped" in Muted, not as an error
94. [x] The feedback (thumbs) sheet remembers the last reason chip

## 6. Chats sheet and history
95. [x] Tile sheet with a Field search well
96. [x] Swipe rows keep their Tile background over the actions
97. [x] Pinned chats section header with a count
98. [x] Draft dot on rows that have an unsent draft
99. [x] Search highlights the matched term in ink bold
100. [x] Empty search: "No chats match «x»" plus a "Search in messages" action
101. [x] Group by Today / This week / Earlier
102. [x] Chat-type glyph on each row (image, video, voice...)
103. [x] Long-press a row: rename, pin, delete, with an Undo snackbar for delete
104. [x] Undo window of 5 s before a delete reaches the server
105. [x] Temporary chats never appear in history
106. [x] Unread run-completed badge for background runs

## 7. Drawer and navigation
107. [x] The notifications bell moved out of the header into the drawer
108. [x] The drawer row for the current section fills its icon
109. [x] Studio shortcuts show their accent dot
110. [x] The profile row shows the points balance with a thin progress toward the plan allowance
111. [x] Back from a studio returns to the studios list scroll position
112. [x] Predictive back gesture (Android 14+) enabled with the system preview
113. [x] The drawer closes before navigation animates, never both at once
114. [x] Header: menu · title/model · temporary-chat toggle · chats, and nothing else

## 8. Studios list
115. [x] Grouped inset Tiles per category
116. [x] "New" tag on Learn and Build for 14 days after first sight
117. [x] Recently used studio pinned at the top
118. [x] Each studio row says the price range in points in Muted
119. [x] Locked studios (by plan) show a small lock and open the plans sheet
120. [x] Long-press a studio row: "Add to drawer"

## 9. Creatively
121. [x] Vermilion accent kept, selected mode cards carry a 1.5dp vermilion edge
122. [x] Unselected mode cards are Tiles; icon wells are Field
123. [x] Entity tiles: Field when unselected, ink when selected
124. [x] Tier tiles use the option style
125. [x] Balance row in a well with an icon Tile
126. [x] Form progress: "2 of 4" next to the title
127. [x] Colour swatches show their hex on long-press
128. [x] The logo result grid offers "Use as Ident"
129. [x] The upload zone shows the file name and a thumbnail after picking
130. [x] Required fields get a quiet dot, not red asterisks
131. [x] The generate button spells the points cost and the balance after
132. [x] Gallery tab empty state with a drawn frame

## 10. Naje Ad
133. [x] Stack cards: Tungsten edge when selected, Tile otherwise
134. [x] Option chips: lifted Tile with ink edge when on, well when off
135. [x] Region and age selectors are filled wells
136. [x] Persona counter on a Tile pill
137. [x] Persona deck: haptic tick on each card snap
138. [ ] Scene beats: drag to reorder with a lift shadow
139. [ ] The produce bar shows time estimate plus points
140. [ ] Rendering progress names the current beat ("Scene 2 of 4")
141. [x] Finished ad: share sheet with the file, not a link
142. [x] Uploaded product photo gets a background-check hint ("plain backgrounds work best")

## 11. Settings
143. [x] Account, appearance, and language in one Tile; privacy and terms in another
144. [x] Spend guard and redeem code in their own Tiles
145. [x] Theme and language segmented controls without outlines
146. [x] The version row in its own Tile
147. [x] The version row long-press copies "1.3.x (code)" for support
148. [x] The danger zone sits in its own Tile with the red only on the label
149. [x] Reduce motion: an in-app toggle that overrides the system (stored locally)
150. [x] Haptics: an in-app toggle
151. [x] Text size preview line ("This is how replies will look")
152. [x] Sign out asks once, and names the account
153. [ ] Notification preferences per type (runs done, low balance, offers)

## 12. Store and billing
154. [x] Package cards: Tile, ink edge on Pro
155. [x] Price shown in the local currency from Play, never hard-coded
156. [x] "Most chosen" tag on one plan only
157. [x] Purchase pending state: "Waiting for Google Play" with a calm spinner
158. [x] Purchase restored message after reinstall
159. [x] Receipt line in settings: last purchase and date
160. [x] Points top-up sheet lists what each pack buys ("≈ 40 images")
161. [x] Failed purchase: plain reason plus "Try again" (REJECT haptic)
162. [x] Never show a paywall in the middle of streaming; queue it after
163. [ ] The plan comparison table scrolls horizontally with the feature column fixed

## 13. Notifications
164. [ ] A run finished: "Your ad is ready" deep-links to the chat
165. [x] Low balance at under 10 points, at most once a day
166. [ ] Notification channel names in Arabic and English
167. [x] Notification permission asked after the first long run, not on launch
168. [ ] The in-app inbox marks items read on open, with a "mark all" action
169. [ ] Quiet hours respected (no sounds between 23:00 and 08:00 local)

## 14. Empty, loading, error, and offline states
170. [x] Files empty: a drawn folder line art plus "Things you make appear here"
171. [x] Chats empty: "Your conversations will live here" plus a New chat button
172. [x] Studios offline: a cached list with an offline line
173. [x] Global offline strip (ConnectivityManager callback), shown after 2 s of no network
174. [x] Back online: the strip turns ink for 1 s and slides away
175. [x] Skeletons in the tone palette (Field blocks), no shimmer in reduce-motion
176. [x] Errors are human: what happened, then what to do, with no codes on the first line
177. [x] HTTP 402 opens plans; 429 says "Too many at once, try in a minute"
178. [x] Timeouts keep the user's text in the composer
179. [x] Image load failure: a well with a retry glyph, not a broken icon
180. [x] Generation failed after charging: say clearly that points were returned when the server refunds

## 15. Accessibility
181. [x] Contrast AA in both themes (Muted #3F3F46 on #F7F7F5 ≈ 9.6:1; #B4B4BC on #0E0E10 ≈ 9.9:1)
182. [x] Send/stop glyph exposes "Send" or "Stop" to TalkBack
183. [x] The temporary toggle announces its state
184. [x] All icon buttons have 48dp targets (audit the 40dp ones and add padding)
185. [x] Headings marked with semantics heading() on section titles
186. [x] Live region on the thinking status so TalkBack hears progress changes
187. [x] Font scale 200%: the composer chips wrap, nothing clips
188. [ ] Focus order in Creatively forms follows the visual order in RTL
189. [ ] Decorative glyphs marked as null contentDescription (done for most)
190. [x] Colour is never the only signal (selected = edge plus check)
191. [ ] Captions on by default for Live call when system captions are on
192. [x] Reduce-motion also stops breathing and pulsing (done) and the login wave

## 16. RTL and language
193. [x] Inset dividers use start padding so they mirror
194. [x] Numbers in Arabic UI keep Latin digits consistently (owner preference) with bidi isolation
195. [x] Mixed Arabic/English model names wrapped in FSI/PDI
196. [x] Chevron and back icons auto-mirror (AutoMirrored set)
197. [x] Points formatting "12.5 نقطة" with a narrow no-break space
198. [x] Dates formatted with the device locale ("٢٢ أكتوبر" vs "Oct 22")
199. [ ] English mode: every new string has an English twin (Temp chat done)
200. [x] Typing direction follows the first strong character in the composer

## 17. Gestures
201. [x] Swipe from the start edge opens the drawer only on the chat screen
202. [x] Swipe right on a message to quote-reply (tick at threshold)
203. [x] Double-tap an image to zoom
204. [x] Long-press the model pill to change the model in place
205. [ ] Drag down on any sheet to dismiss with velocity
206. [ ] Pinch on code to change its font size (session-only)

## 18. Performance
207. [ ] Baseline profile for startup and the chat scroll
208. [x] Images decoded at display size (Coil size hints)
209. [x] LazyColumn keys for messages (stable ids) to avoid recomposition jumps
210. [x] Streaming text appended in chunks of at least 24 chars to limit recomposition
211. [x] The motion clock pauses when the app is in background
212. [x] Release build with R8 minify and resource shrinking
213. [ ] Startup: no network call blocks the first frame
214. [ ] Large base64 attachments never stored in Compose state longer than needed

## 19. Copy (Arabic first, plain, warm, no clichés)
215. [x] Temporary chat explained in one line: not saved, not remembered, gone on leave
216. [x] No "AI", "magic", or "revolutionary" words in UI copy
217. [x] Buttons are verbs: «أنشئ», «جرّب مرة ثانية», «اشحن»
218. [x] Errors never blame the user
219. [x] Points always written with the number first
220. [x] Empty states end with what to do, not with what's missing
221. [x] The same term everywhere: «نقاط» (never «رصيد» and «نقاط» mixed in one screen)
222. [ ] No provider or model vendor names anywhere (checked by a test that scans strings)

## 20. Onboarding
223. [x] First launch: three real things to try, each one tap, not a carousel
224. [x] Ask for notifications only when a long task starts
225. [x] Ask for the mic only when the user taps Live call or dictation
226. [x] Starter pills adapt to the chosen chat type
227. [x] Coach mark once for the temporary chat toggle ("Off the record")
228. [x] The welcome points gift is shown once with the drawn-check

## 21. Temporary chat
229. [x] Header toggle (dashed-clock glyph) in chat mode only
230. [x] On: the glyph sits in an ink disc so the state reads at a glance
231. [x] Toggling starts a fresh conversation; toggling off discards the temporary one
232. [x] No chat document, no messages, no files library entries, no drafts
233. [x] Requests carry temporary/skipMemory flags for the server
234. [x] Leaving (new chat, other chat, other section, studio) ends it
235. [s] Server must honour skipMemory and never index temporary turns
236. [ ] Screenshot allowed, but the recent-apps thumbnail is blurred (FLAG_SECURE optional)
237. [x] Composer placeholder says «رسالة مؤقتة…»
238. [x] Leaving with messages asks once («ستُحذف هذه المحادثة»)

## 22. Live call (§J)
239. [s] Empty composer waveform glyph starts a call
240. [s] RECORD_AUDIO asked on first tap with a one-line reason sheet
241. [s] Full-screen call surface with the NAJE Orb (three ink rings)
242. [s] Listening: rings follow mic RMS
243. [s] Speaking: rings follow playback amplitude
244. [s] Interrupted: 120 ms squash
245. [s] Captions, two lines, fading
246. [s] Controls: mute, speaker, end (the only red), minimise
247. [s] 0.6 pt/min shown once, then a quiet spend counter
248. [s] A transcript card lands in the thread after the call
249. [s] Reduce motion: static rings with opacity pulse
250. [s] No provider names; voices with NAJE names

## 23. Learn with NAJE
251. [x] Notebook = a chat with a sources tray at the top
252. [x] Add sources: files, links, pasted text
253. [x] Answers cite [1] [2]; tapping a citation shows the source passage
254. [x] "From your sources only" switch, on by default
255. [x] Flashcards rendered from a structured block, with «عرفتها / ما عرفتها»
256. [x] Quiz cards with instant feedback and an «اشرح» button
257. [x] Progress ring per notebook
258. [s] Server ingestion, vectors, and audio overview

## 24. Naje Build
259. [x] One door «ابنِ» that opens the developer workspace flow
260. [x] Plan card with steps, price range, and hard cap before spending
261. [ ] Live timeline rows with real events only
262. [ ] Checkpoint chip per version with rollback
263. [s] Publish sheet with slug availability on qelva.site
264. [x] Empty state with six original pills (shop, bookings, CSV dashboard, game, portfolio, calculator)

## 25. Naje CV chat
265. [ ] Chat-first: paste, upload an old CV, or a job post link
266. [x] Inline ask-form cards (chips, dates, short text) with «ليش بسأل؟»
267. [x] Skippable forms; answers return as a structured message
268. [ ] A4 preview card in the thread
269. [ ] ATS score with 3–5 fixes, each with «طبّق»
270. [ ] Cliché flags («شغوف», "team player")
271. [ ] Never invents employers or degrees: unsupported facts flagged

## 26. Files and gallery
272. [x] Filter chips (Images, Videos, Files) as wells
273. [x] Long-press to multi-select, then share or delete
274. [x] Video tiles show the duration
275. [ ] Tap opens with a shared-element zoom
276. [x] Storage line at the bottom ("124 MB on this phone")

## 27. Security and privacy
277. [x] FLAG_SECURE on the payment and redeem screens
278. [x] No secrets in the APK beyond the public Firebase key
279. [x] Clipboard: mark copied codes as sensitive (Android 13 ClipDescription extra)
280. [ ] Data safety text matches: audio processed, not stored by default
281. [ ] Delete account flow with typed confirmation

## 28. Release readiness
282. [x] Signed with the Qelva upload key (CN=Qelva)
283. [x] versionCode bumped for each final build
284. [x] debuggable=false verified in the release manifest
285. [x] No preview flags reachable in release (PreviewFlags only in preview=true)
286. [ ] Store screenshots refreshed from the final build
287. [x] targetSdk is current (36)
288. [ ] Crash-free start on API 30 and 36 emulators

## 29. Small things that make it feel made
289. [x] The logo dot in the header blinks once on a new reply when the app returns to the foreground
290. [x] The chats icon shows a tiny ink dot when a background run finishes
291. [x] Long-press the Naje mark: a hidden "about" card with the build number
292. [x] The first message of the day gets «صباح الخير» or «مساء الخير» in the starter greeting
293. [x] The cursor caret uses the section accent inside studios
294. [x] The points pill in the composer turns ink for 600 ms after a charge
295. [x] Ripple colour is Ink at 8%, never the M3 purple
296. [x] Snackbars sit above the composer, never over it
297. [x] Sheets have a 36x4dp grabber in Line, centred
298. [x] Dividers are 0.5dp at 60% Line everywhere they remain
299. [x] The model pill caps at 18 chars with a fade, not "…"
300. [x] Star/favourite fills with a drawn stroke, same family as the check
301. [x] The empty Files icon in the drawer gets the same fill-on-select as the others
302. [x] The redeem code field uppercases and groups as you type (XXXX-XXXX)
303. [x] Successful redeem: drawn check plus the points rolling up
304. [x] Version row shows "Up to date" after a Play in-app update check
305. [x] Night-time dark auto switch follows the system without a flash on cold start
306. [x] The splash uses the Paper tone so there's no white flash in dark mode
307. [x] Error toasts are replaced by inline messages where a place exists
308. [x] The app remembers the last chat type for the next new chat
309. [x] A new chat from the drawer keeps the composer focused with the keyboard up
310. [x] Language switch applies without an app restart
