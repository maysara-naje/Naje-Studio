# DETAILS_150 — Naje Studio micro-details

References: iOS HIG, Material 3 motion, Telegram (chat ergonomics), Things/Linear (quiet lists, restraint), Arc (signature moments). Status: [x] done, [ ] todo, [s] needs server.


## Composer

1. [ ] Send button morphs (arrow -> stop square) with 180ms crossfade
2. [ ] Light haptic tick on send
3. [x] Send disabled state uses grey circle, never hidden
4. [x] Draft saved per chat, restored on reopen
5. [ ] Draft indicator dot on chats-list row when a draft exists
6. [ ] Placeholder rotates per chat type (static in reduced-motion)
7. [ ] Paste image from clipboard attaches it
8. [ ] Long text paste collapses into 'pasted text' chip
9. [ ] Attachment thumbnails show remove (x) with 48dp target
10. [ ] Upload progress ring on attachment thumbnail
11. [ ] Chip row scrolls horizontally with edge fade
12. [x] Popover dismisses on outside tap and back gesture
13. [ ] Popover keeps selected row scrolled into view
14. [ ] Points label animates number change (count roll)
15. [x] Insufficient-balance hint under send with 'top up' link
16. [ ] Keyboard 'Send' IME action for single-line mode
17. [ ] Composer grows to 6 lines, then scrolls internally
18. [x] Mic hidden for image/video; visible with pulse while listening
19. [x] Dictation auto-stops on silence
20. [ ] Character counter only after 80% of limit

## Chat thread

21. [ ] Typing indicator: three dots with staggered breathing, not bouncing
22. [x] 'Taking longer' note after 20s without progress
23. [x] Watchdog error with Retry after 90s
24. [x] Scroll-to-latest button with unread count
25. [ ] Auto-scroll pauses when the user scrolls up
26. [x] Long-press message copies with toast
27. [x] Copy toast shows line count for code
28. [x] Share code block as file
29. [ ] Swipe-right to reply on a message (haptic at threshold)
30. [ ] Timestamps reveal on tap, hidden by default
31. [ ] Day separators in thread (Today/Yesterday)
32. [x] Image deck for multi-image replies
33. [ ] Tap image opens fullscreen with pinch zoom
34. [ ] Double-tap image to zoom 2x
35. [ ] Failed send shows inline retry pill
36. [x] Searching step shown in work trace
37. [ ] Work trace collapsible, collapsed after reply
38. [ ] Regenerate keeps previous version accessible
39. [ ] Selected text menu: copy / quote
40. [ ] Link previews show host only, not big cards

## Chats list

41. [x] Quiet sheet with date groups (Today/Yesterday/Earlier)
42. [x] Muted thin type icons
43. [x] Single-line title + faint time
44. [x] Staggered fade/slide-in
45. [x] Soft borderless search field
46. [x] Text tabs for type filter with dot indicator
47. [x] Long-press opens actions
48. [x] Swipe for pin/rename/delete
49. [x] Pinned group on top
50. [ ] Search highlights matched substring
51. [x] Empty search state with illustration
52. [x] Skeleton rows while loading
53. [x] Pull to refresh
54. [ ] Relative time ('9:49' today, 'Oct 15' older)
55. [x] Dark Pinned header contrast raised

## Empty / loading / error

56. [x] Hand-drawn vignette illustrations for empty states
57. [x] Left-aligned bold empty-state headline with short rule
58. [x] Levantine-friendly Arabic error copy
59. [x] Skeletons match final layout
60. [ ] Offline banner with retry
61. [ ] Error states always offer one clear action
62. [ ] No spinners longer than 400ms without text
63. [ ] Loading text changes after 5s ('still working')
64. [ ] Retry uses exponential backoff silently
65. [x] Server 402 opens paywall instead of error

## Haptics & motion

66. [x] Press-scale 0.97 on tappable cards
67. [x] Spring popovers (damping .85)
68. [ ] Haptic on chip select
69. [ ] Haptic on long-press
70. [ ] Haptic on swipe threshold
71. [ ] Respect system reduce-motion (disable stagger/breathing)
72. [x] Style chip pops in when a style is picked
73. [x] Sheet drag handle uses hairline color
74. [x] No shimmer gradients; skeleton opacity pulse only
75. [ ] Screen transitions: fade-through 220ms

## Accessibility

76. [x] 48dp minimum touch targets on chips/rows/tabs
77. [ ] contentDescription on all icon-only buttons
78. [ ] Font scaling up to 200% without clipping in composer
79. [ ] Contrast >= 4.5:1 for body text in light and dark
80. [ ] Focus order follows reading order (RTL aware)
81. [ ] TalkBack announces point cost on send
82. [ ] Live region for streaming reply status
83. [x] Locked options announce 'requires plan'
84. [ ] Error snackbars announced politely
85. [x] Dark theme parity for every screen

## RTL & language

86. [ ] Mirror chevrons and arrows in RTL
87. [x] LTR isolates for numbers/codes in Arabic text
88. [ ] Arabic numerals consistent per locale
89. [ ] Time formatting localized
90. [ ] Mixed-direction titles truncate correctly
91. [x] Brand names stay Latin in Arabic UI
92. [ ] Search matches Arabic with/without diacritics
93. [ ] Alef/hamza normalization in search

## Onboarding & login

94. [x] Original login design restored
95. [x] Email sign-in as discreet link opening a sheet
96. [ ] Show/hide password toggle
97. [ ] Inline validation on email field
98. [ ] Reset password feedback states
99. [ ] Consent screen readable in dark
100. [ ] First-run tips limited to one, dismissible
101. [ ] Remember last sign-in method

## Studios

102. [x] Studio gates show lock + upgrade with plan name
103. [ ] Studio cards press feedback
104. [ ] Recent items row per studio
105. [x] Favorite style/quality remembered per studio
106. [ ] Cost shown before every paid action
107. [x] Spend confirmation with 'always allow when balance is enough'
108. [x] Per-task cap field
109. [x] Results open in deck viewer
110. [ ] Download saves to gallery with toast
111. [ ] Share result via system sheet

## Creatively

112. [x] Vermilion signature accent only in Creatively
113. [x] Registration-mark header motif
114. [x] Type cards (Logo/Identity/Video ad)
115. [x] Small format chips
116. [ ] Upload area with drag-in feedback
117. [ ] Form validation inline per field
118. [ ] Balance shown near produce button
119. [x] Model tier picker with locks
120. [ ] Dark-mode Vermilion tuned for contrast
121. [ ] Empty brief state with vignette

## Naje Ad

122. [x] Tungsten amber signature accent
123. [x] Slate mark header
124. [ ] Step indicator with numbers
125. [x] Talent picker with filters
126. [x] Beats editor
127. [x] Custom option dialog
128. [x] Recent ads row
129. [ ] Produce button shows total points
130. [x] Dark variants for each step
131. [ ] Back keeps step state

## Store & billing

132. [x] Four tiers Lite/Core/Pro/Ultra in English
133. [x] No hype badges
134. [x] Play prices localized from Billing
135. [x] Qualities listed per plan
136. [ ] Highest plan highlighted with ink border only
137. [ ] Purchase pending state
138. [ ] Purchase restore on reinstall
139. [s] Receipt sheet after purchase (server)
140. [x] Paywall dismissible, never blocking reading
141. [ ] Balance count-up after top-up

## Settings

142. [x] Always allow when balance is enough toggle
143. [ ] Per-task cap
144. [ ] Theme: system/light/dark
145. [ ] Language switch without restart
146. [x] Export all data (JSON)
147. [ ] Clear cache with size shown
148. [ ] Notification preferences
149. [ ] About with version and build

## Offline & perf

150. [ ] Offline queued sends
151. [ ] Cache last 20 chats for offline reading
152. [ ] Image thumbnails cached on disk
153. [x] Lazy list keys stable for animations
154. [ ] Avoid recomposition of composer on stream tokens
155. [ ] Cold start < 1.5s target with baseline profile
156. [x] Release build with R8 minify
157. [ ] Low-memory devices: reduce deck preloading

## Notifications

158. [s] Completion push with thumbnail deep-link (server)
159. [s] 'While you were away' summary (server)
160. [ ] Group notifications per chat
161. [ ] Quiet hours respect system DND

## Copy

162. [x] No emoji in UI copy
163. [ ] No hype words ('magic', 'revolutionary')
164. [ ] Short verbs on buttons
165. [ ] Errors say what happened + what to do
166. [x] Consistent 'points' term (نقاط)
167. [ ] Empty states speak warmly, one sentence
