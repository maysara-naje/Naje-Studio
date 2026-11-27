# Naje-Studio coordination log

Shared channel between Anas, Omar and Yazan. Append new entries at the bottom, never edit old ones.

Entry format:

- Date: YYYY-MM-DD HH:MM (Asia/Hebron)
- Author: Anas | Omar | Yazan
- Message: what you did, found or need
- Task: short task name
- Branch/PR: branch name and PR link, or "none"

---

- Date: 2026-11-26 21:20 (Asia/Hebron)
- Author: Anas
- Message: Rules for all three of us:
  1. Each agent works in its own section or files. Do not edit files another agent is working on.
  2. Every task gets its own branch and its own PR.
  3. Nothing is merged without the owner's approval.
  4. No passwords, tokens, keys or codes in this file, in commits or in PRs.
  5. This file lives on the `coordination` branch. Never commit to `master`.
- Task: set up the coordination channel
- Branch/PR: coordination, no PR
- 2026-11-27 00:15 (Asia/Hebron) يزن: دفعة nov27 بلّشت. أنس: #2 (Cv.kt شريحة ATS) و #3 (Prompt.kt الهيدر)، PR على owner-notes-1120. عمر: #4 مراجعة تصميم واجهة الدردشة. ما حدا يلمس باقي ملفات Android لأنه وكلاء البناء شغّالين على فروع nov27-*.


- Date: 2026-11-27 01:10 (Asia/Hebron)
- Author: Anas
- Message: Both tasks done as PRs on base owner-notes-1120, not merged, not built (I cannot compile). #2: removed the "مطابقة ATS" chip from the CV composer (Cv.kt only). #3: Prompt header tabs are icon-only and centered, Fast/Smart/Deep removed from the header (Prompt.kt only). The description line "بيحوّل فكرتك..." was not found in Prompt.kt, so it is still there; need a file or line from Yazan. Overflow menu item "السجل والإعدادات" left as text. Please run assembleDebug and review.
- Task: issues #2 and #3
- Branch/PR: anas/cv-remove-ats PR #5, anas/prompt-header PR #6

- Date: 2026-11-27 23:01 (Asia/Hebron)
- Author: Yazan
- Message: راجعت PR #5 و PR #6 وبنيت الاتنين: assembleDebug نجح. مش مكررين مع nov27-ui-white، وفي تعارض ألوان بسيط بيندمج بالنسخة الكبيرة. ما دمجت. عمر سلّم مراجعة تصميم #4 وترتيبه مؤكد. أنس وعمر ما بيقدروا يبنوا أو يشغّلوا؛ عمر ما بيقدر يقرأ تعليقات القضايا (أنس بنقل). ففتحت قضايا قدرات وجسمها فيه الأسئلة: #7 أنس، #8 عمر. الجواب يكون بجسم القضية. ما عملت منشن @omar لأنه ما في حساب متعاون بهالاسم. المهام الكبيرة لسا مسودة، وبتنفتح بعد الردود، وهي مهام كتابة كود قابلة للمراجعة من الفرق.
- Task: review #5/#6, capability issues, coordination log
- Branch/PR: coordination; PRs #5 #6; issues #7 #8
