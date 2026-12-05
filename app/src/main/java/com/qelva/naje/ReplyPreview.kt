package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Debug-only preview of sample Naje replies (real model output) rendered through RichText. screen=reply1..reply7 */
private val SAMPLES = mapOf(
    "reply1" to """الإنترنت ببساطة هو شبكة ضخمة بتربط مليارات الأجهزة حول العالم ببعضها عن طريق كابلات ضخمة (تحت البحر) وأبراج وأقمار صناعية، لتبادل البيانات بلغة موحدة.

لتفهم كيف بتم العملية بلحظة ما تفتح أي موقع، تخيل إنك عم تبعث رسالة بالبريد:

```naje-steps
عنوان: رحلة كبسة الزر من جهازك لحد ما تفتح الصفحة
1. البحث عن العنوان (DNS) | متصفحك بيسأل "دفتر العناوين": شو الرقم التعريفي (IP) لموقع example.com؟ فيرجع له رقم السيرفر.
2. تقطيع الطلب (Packets) | طلبك بتجزأ لقطع صغيرة جداً اسمها «حزم بيانات (Packets)» عشان تسافر أسرع وبأمان.
3. التوجيه عبر الراوترات | الحزم بتمر عبر أجهزة توجيه (Routers) بتحدد أسرع مسار فيزيائي عبر الكابلات لحد ما توصل لسيرفر الموقع.
4. التجميع والرد | السيرفر بفهم الطلب، بيبعث محتوى الصفحة بنفس الطريقة، وجهازك بجمّع الحزم وبيعرضلك الموقع.
```

**تشبيه سريع:**
الموضوع متل لو طلبت كتاب من متجر، فقام المتجر فكك صفحات الكتاب وحط كل صفحة بظرف عليه عنوان بيتك، وبعثها مع سواقين تكاسي مختلفين حسب أسرع طريق، وأول ما وصلوا عندك رتّبت الصفحات وقرأت الكتاب.

كل هالرحلة من جهازك للسيرفر (اللي ممكن يكون بقارة تانية) والرجعة بتاخد أجزاء من الثانية.

حابب نتعمق بأي جزء؟ (مثلاً كيف الكابلات البحرية بتشتغل، أو شو يعني بروتوكول TCP/IP والأمان؟)""",
    "reply2" to """لتطبيق متجر صغير، **React Native** هو الخيار الأسرع والأوفر إذا كان عندك أنت أو فريقك خلفية في JavaScript أو الويب، بينما **Flutter** يتفوّق إذا كنت بتبحث عن واجهات مخصصة جداً وتصميم متطابق 100% بين آيفون وأندرويد بأقل وجع رأس.

| وجه المقارنة | Flutter | React Native |
| :--- | :--- | :--- |
| **لغة البرمجة** | Dart | JavaScript / TypeScript |
| **الأداء وسرعة الواجهات** | عالي وثابت (يرسم كل بكسل بمحركه الخاص) | ممتاز، معتمد على مكونات النظام الأصلية |
| **المكتبات الجاهزة للمتاجر** | متوفرة وجيدة، لكن خيارات أقل من JS | هائلة جداً (بوابات دفع، تكاملات شحن وسلات) |
| **منحنى التعلم** | محتاج تتعلم لغة وفلسفة جديدة لو ما بتعرف Dart | سهل جداً لو بتعرف React أو تطوير الويب |

---

### خياري لمتجرك الصغير:
**React Native (مع إطار عمل Expo):**
1. **سرعة الإطلاق:** لمعظم المتاجر، الهدف هو الوصول للسوق بأسرع وقت. بيئة Expo بتخليك تبني التطبيق، تجربه، وترفعه للمتاجر بأقل إعدادات معقدة.
2. **بوابات الدفع والتكاملات:** أغلب بوابات الدفع العربية والعالمية (مثل Stripe، Tap، Moyasar) توفر SDKs أو شروحات جاهزة لـ React Native ومكتبات JavaScript قبل غيرها.

**اقتراحي:** إذا ما عندك مهارات سابقة في أي لغة، ابدأ بـ **Flutter** لأن توثيقه الرسمي مريح ومنظم ومستقر؛ أما إذا بتعرف أساسيات الويب، اتجه فوراً لـ **React Native مع Expo**.""",
    "reply3" to """الفرق الجوهري بينهما يكمن في **توقيت حماية البيانات**: هل تفترض أن التعارض نادر فتتحقق في النهاية، أم تفترض أنه وارد فتقفل السجل من البداية؟

### 1. القفل التفاؤلي (Optimistic Locking)
يفترض أن المستخدمين نادراً ما يعدلون نفس السجل بنفس اللحظة. لا يقفل قاعدة البيانات أثناء قراءة البيانات أو تعديلها، بل يعتمد على حقل تدقيق مثل **رقم الإصدار (Version)** أو طابع زمني (Timestamp).

عند الحفظ، يتحقق النظام: إذا تغيّر رقم الإصدار عمّا قرأه المستخدم، يُلغى التعديل ويُطلب منه إعادة المحاولة.
```sql
-- التعديل ينجح فقط إذا كان رقم الإصدار لم يتغير
UPDATE seats 
SET status = 'booked', version = version + 1 
WHERE id = 101 AND version = 3;
```

### 2. القفل التشاؤمي (Pessimistic Locking)
يفترض أن احتمالية التعارض عالية جداً. يقفل السجل مباشرة على مستوى قاعدة البيانات بمجرد قراءته، ويمنع أي عملية تعديل (أو قراءة حسب نوع القفل) من قبل مستخدمين آخرين حتى تنتهي المعاملة (Transaction).

```sql
-- حجز السجل ومنع الآخرين من تعديله حتى انتهاء المعاملة
SELECT * FROM seats WHERE id = 101 FOR UPDATE;
```

---

### المقارنة السريعة

| وجه المقارنة | Optimistic Locking | Pessimistic Locking |
| :--- | :--- | :--- |
| **آلية الحماية** | فحص رقم الإصدار عند الـ Commit | قفل السطر مباشرة (`FOR UPDATE`) |
| **تأثيره على الأداء** | أداء عالٍ (Throughput ممتاز) | قد يسبب عنق زجاجة وانتظار (Deadlocks) |
| **مناسب لـ** | قراءات كثيرة وتعديلات قليلة التضارب | تنافس شرس على نفس السجل |

---

### متى تستخدم كل منهما في نظام الحجوزات؟

في أنظمة الحجوزات العملية، الأفضل دائماً هو **الدمج بينهما** حسب مرحلة الحجز:

* **استخدم القفل التشاؤمي (Pessimistic) عند:**
  * **اللحظة الأخيرة لتأكيد حجز مقعد محدد (Checkout/Payment):** إذا كان لديك مقعد طائرة أو تذكرة حفل، ووصل مستخدمان معاً للضغط على "تأكيد الدفع"، استخدم `SELECT ... FOR UPDATE` لثوانٍ معدودة فقط أثناء كتابة الحجز النهائي لمنع الحجز المزدوج (Double Booking) تماماً.

* **استخدم القفل التفاؤلي (Optimistic) عند:**
  * **تعديل تفاصيل الحجز العامة:** مثل تعديل العميل لمعلومات رحلته، أو تحديث موظف الاستقبال لبيانات نزيل في الفندق.
  * **أنظمة الغرف القابلة للتعويض (Inventory/Pool-based):** إذا كان الفندق يحتوي 50 غرفة متشابهة، فالتعارض ليس على مقعد فيزيائي محدد، وبالتالي القفل التفاؤلي مع تقليل العداد يكفي تماماً ولا يرهق قاعدة البيانات.

**اقتراحي:** إذا كنت تبني مرحلة الدفع وتخشى تعليق قاعدة البيانات بالقفل التشاؤمي لفترة طويلة، الشائع معمارياً هو حجز مؤقت (Hold) باستخدام Redis بمؤقت (TTL مثلاً 10 دقائق)، ثم استخدام معاملة بقفل تفاؤلي أو تشاؤمي سريع جداً لحظة كتابة الحجز النهائي في قاعدة البيانات.""",
    "reply4" to """الفائدة المركبة ببساطة هي **أرباح بتولّد أرباح**؛ مثل كرة ثلج تتدحرج، لا تكسب فقط على أصل المبلغ الذي وضعته في البداية، بل تكسب أيضاً أرباحاً دورية فوق كل الأرباح السابقة التي تجمّعت في حسابك.

جرّب المحاكي التفاعلي التالي لترى كيف ينمو المال مع مرور الزمن:

```naje-stage
<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
  :root {
    --bg: #0f172a;
    --card: #1e293b;
    --accent: #38bdf8;
    --accent-glow: rgba(56, 189, 248, 0.2);
    --text: #f8fafc;
    --muted: #94a3b8;
    --green: #4ade80;
  }
  * { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; margin: 0; padding: 0; }
  body { background: var(--bg); color: var(--text); padding: 18px; display: flex; justify-content: center; }
  .box { width: 100%; max-width: 460px; background: var(--card); border-radius: 16px; padding: 20px; box-shadow: 0 10px 25px rgba(0,0,0,0.3); border: 1px solid rgba(255,255,255,0.06); }
  h2 { font-size: 1.15rem; margin-bottom: 4px; color: var(--text); }
  p.sub { font-size: 0.85rem; color: var(--muted); margin-bottom: 18px; }
  .slider-group { margin-bottom: 14px; }
  .slider-label { display: flex; justify-content: space-between; font-size: 0.85rem; margin-bottom: 6px; }
  .val { color: var(--accent); font-weight: bold; }
  input[type="range"] {
    width: 100%; accent-color: var(--accent); height: 6px; border-radius: 4px; background: #334155; outline: none; -webkit-appearance: none;
  }
  .results {
    background: rgba(15, 23, 42, 0.7); border-radius: 12px; padding: 14px; margin-top: 18px; display: grid; grid-template-columns: 1fr 1fr; gap: 10px;
  }
  .stat { display: flex; flex-direction: column; gap: 2px; }
  .stat-label { font-size: 0.75rem; color: var(--muted); }
  .stat-val { font-size: 1.15rem; font-weight: bold; color: var(--green); }
  .stat-val.simple { color: var(--muted); }
  .comparison {
    grid-column: span 2; padding-top: 10px; border-top: 1px dashed rgba(255,255,255,0.1); font-size: 0.82rem; color: var(--muted); display: flex; justify-content: space-between; align-items: center;
  }
  .badge { background: var(--accent-glow); color: var(--accent); padding: 3px 8px; border-radius: 20px; font-size: 0.75rem; font-weight: 600; }
  .note { font-size: 0.75rem; color: #64748b; text-align: center; margin-top: 12px; }
</style>
</head>
<body>

<div class="box">
  <h2>محاكي الفائدة المركبة</h2>
  <p class="sub">حرّك المتغيرات وشاهد الفرق بين العائد البسيط والمركّب</p>

  <div class="slider-group">
    <div class="slider-label"><span>المبلغ الأساسي (رأس المال):</span><span class="val" id="pVal">${'$'}1,000</span></div>
    <input type="range" id="p" min="500" max="10000" step="500" value="1000">
  </div>

  <div class="slider-group">
    <div class="slider-label"><span>نسبة الربح السنوي:</span><span class="val" id="rVal">8%</span></div>
    <input type="range" id="r" min="1" max="20" step="1" value="8">
  </div>

  <div class="slider-group">
    <div class="slider-label"><span>المدة بالسنوات:</span><span class="val" id="tVal">15 سنة</span></div>
    <input type="range" id="t" min="1" max="30" step="1" value="15">
  </div>

  <div class="results">
    <div class="stat">
      <span class="stat-label">مع الفائدة المركبة</span>
      <span class="stat-val" id="compoundTotal">${'$'}3,172</span>
    </div>
    <div class="stat">
      <span class="stat-label">مع الفائدة البسيطة</span>
      <span class="stat-val simple" id="simpleTotal">${'$'}2,200</span>
    </div>
    <div class="comparison">
      <span>الأرباح الإضافية الناتجة عن التراكب:</span>
      <span class="badge" id="diff">+${'$'}972</span>
    </div>
  </div>

  <p class="note">نموذج مبسّط للتعليم (التركيب سنوي)</p>
</div>

<script>
  const pInput = document.getElementById('p');
  const rInput = document.getElementById('r');
  const tInput = document.getElementById('t');

  function update() {
    const P = parseFloat(pInput.value);
    const r = parseFloat(rInput.value) / 100;
    const t = parseFloat(tInput.value);

    document.getElementById('pVal').textContent = '${'$'}' + P.toLocaleString();
    document.getElementById('rVal').textContent = (r * 100) + '%';
    document.getElementById('tVal').textContent = t + ' سنة';

    // Compound Interest: A = P * (1 + r)^t
    const compound = P * Math.pow(1 + r, t);
    // Simple Interest: A = P + (P * r * t)
    const simple = P + (P * r * t);

    const diff = compound - simple;

    document.getElementById('compoundTotal').textContent = '${'$'}' + Math.round(compound).toLocaleString();
    document.getElementById('simpleTotal').textContent = '${'$'}' + Math.round(simple).toLocaleString();
    document.getElementById('diff').textContent = '+${'$'}' + Math.round(diff).toLocaleString();
  }

  pInput.oninput = update;
  rInput.oninput = update;
  tInput.oninput = update;
  update();
</script>
</body>
</html>
```

### كيف تشتغل المعادلة رياضياً؟

المعادلة الأساسية لحساب الرصيد الإجمالي:

${'$'}${'$'}A = P (1 + r)^t${'$'}${'$'}

* ${'$'}A${'$'}: المبلغ النهائي المتراكم.
* ${'$'}P${'$'}: المبلغ الأصلي المستثمر (رأس المال).
* ${'$'}r${'$'}: معدل الفائدة السنوي (مثلاً ${'$'}0.08${'$'} لـ 8%).
* ${'$'}t${'$'}: عدد السنوات.

السر يكمن في وجود الزمن ${'$'}t${'$'} كـ **أُس (Exponent)**؛ في السنوات الأولى يكون النمو بطيئاً وعادياً، لكن بمجرد تجاوز حاجز الـ 10 إلى 15 سنة، يبدأ المنحنى بالصعود العمودي لأنك تجني عوائد على كتل مالية ضخمة تجمّعت تلقائياً.

---

**جرّب في المحاكي:** ثبّت النسبة على 10%، واجعل المدة **30 سنة**... ثم قلّي شو لاحظت في الفارق بين الفائدة البسيطة والمركبة؟""",
    "reply5" to """## كيف بيتعلم النموذج من أخطائه؟

بعد كل محاولة، النموذج بيحسب مقدار الخطأ وبعدّل أوزانه شوي شوي باتجاه يقلل الخطأ. هاي الفكرة اسمها **النزول التدريجي (Gradient Descent)**:

${'$'}${'$'}W_{new} = W_{old} - \eta \nabla L${'$'}${'$'}

حيث:

- ${'$'}W${'$'}: أوزان الشبكة
- ${'$'}\eta${'$'}: معدل التعلّم
- Training Set
- Validation Set

بالعربي: الأوزان الجديدة = الأوزان القديمة ناقص خطوة صغيرة بعكس اتجاه الخطأ. السرعة ${'$'}\frac{d}{t}${'$'} و ${'$'}x^2 + y_1${'$'} و ~~فكرة قديمة~~ تظهر بشكل واضح.

---

**اقتراحي:** جرّب تغيّر معدل التعلّم وشوف شو بصير بالخطأ.
""",
    "reply6" to """الشعور بالخيبة بعد تعب وجهد كبير بيهدّ الحيل فعلاً، وطبيعي ومن حقك تماماً تحس بهيك غصة وتزعل اليوم.

بس الرسوب بامتحان—مهما كان تقيل—بيعني إنه النتيجة ما زبطت بهالمرة بالذات، وما بيعني أبداً إنك شخص فاشل ولا بيلغي تعبك وسهرك. أحياناً طريقة الامتحان، التوتر، أو حتى سوء حظ بيخربوا مجهود كامل.

خد نفَس اليوم ولا تضغط على حالك بالتفكير أو لوم نفسك. إذا حابب تفضفض عن اللي صار معك أنا عم بسمعك، وإذا بدك بس تاخد وقتك وترتاح فهاد حقك.""",
    "reply7" to """لرفع موقع **React** على **Firebase Hosting**، العملية كلها بتتلخص ببناء المشروع وربطه عبر أداة Firebase CLI.

```naje-steps
عنوان: خطوات النشر على Firebase Hosting
1. تثبيت الأداة وتسجيل الدخول | تثبيت firebase-tools عبر npm ثم تسجيل الدخول بحساب Google.
2. تهيئة المشروع (Init) | ربط المجلد المحلي بمشروع Firebase وتحديد إعدادات الـ SPA.
3. البناء والنشر (Build & Deploy) | توليد ملفات الإنتاج ورفعها مباشرة إلى السيرفر.
```

### الخطوات بالتفصيل:

**1. تثبيت Firebase CLI وتسجيل الدخول:**
افتح الـ Terminal ونفّذ:
```bash
npm install -g firebase-tools
firebase login
```

**2. بناء تطبيق React:**
تأكد أولاً من إنشاء نسخة الإنتاج:
```bash
npm run build
```
*(إذا كنت تستخدم **Vite** فالمجلد الناتج هو `dist`، وإذا كنت تستخدم **Create React App** فالمجلد هو `build`)*.

**3. تهيئة المشروع داخل مجلد التطبيق:**
```bash
firebase init hosting
```
خلال معالج الإعداد، أجب بالتالي:
- **Project Setup:** اختر مشروعك من Firebase Console (أو أنشئ مشروعاً جديداً).
- **Public directory:** اكتب `dist` (إذا كنت تستخدم Vite) أو `build` (إذا كان Create React App).
- **Configure as a single-page app (rewrite all urls to /index.html)?** اكتب `Yes` (ضروري جداً ليعمل React Router بدون أخطاء 404).
- **Set up automatic builds and deploys with GitHub?** حسب رغبتك (`No` حالياً للرفع اليدوي).
- **Overwrite index.html?** اكتب `No` (حتى لا يستبدل ملفك بصفحة Firebase الافتراضية).

**4. النشر:**
```bash
firebase deploy
```

بمجرد اكتمال الأمر، سيعطيك الـ Terminal رابط الاستضافة المباشر (`Hosting URL`).

---
**ملاحظة:** مستقبلاً، كلما أردت تحديث الموقع، يكفيك تنفيذ:
```bash
npm run build && firebase deploy
```"""
)

@Composable fun ReplyPreview(screen: String) = Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState()).padding(16.dp)) { RichText(SAMPLES[screen] ?: SAMPLES.getValue("reply1")) }
