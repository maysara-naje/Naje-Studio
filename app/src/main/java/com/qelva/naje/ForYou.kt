package com.qelva.naje

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * «من أجلك» (For You) design library — 1:1 port of naje-qv src/lib/forYouTemplates.ts (categories,
 * all 50 templates, fields, options) + buildForYouPrompt. Values must stay identical to the website.
 */
data class ForYouOption(val value: String, val labelAr: String, val labelEn: String)
data class ForYouField(val id: String, val labelAr: String, val labelEn: String, val type: String, val placeholderAr: String = "", val placeholderEn: String = "", val exampleAr: String = "", val exampleEn: String = "", val options: List<ForYouOption> = emptyList())
data class ForYouTemplate(val id: String, val category: String, val nameAr: String, val nameEn: String, val descAr: String, val descEn: String, val defaultAspectRatio: String, val designBriefEn: String, val fields: List<ForYouField>)
data class ForYouCategory(val id: String, val labelAr: String, val labelEn: String)

val FOR_YOU_CATEGORIES: List<ForYouCategory> = listOf(
    ForYouCategory("certificates", "شهادات وتكريم", "Certificates & Awards"),
    ForYouCategory("invitations", "دعوات ومناسبات", "Invitations & Events"),
    ForYouCategory("education", "المدارس والتعليم", "Schools & Education"),
    ForYouCategory("food", "مطاعم ومقاهي", "Food & Cafés"),
    ForYouCategory("business", "أعمال وشركات", "Business & Corporate"),
    ForYouCategory("social", "صناع المحتوى", "Creators & Social"),
    ForYouCategory("services", "عيادات وخدمات", "Clinics & Services"),
    ForYouCategory("print", "تذاكر ومطبوعات", "Tickets & Print"),
)

val FOR_YOU_TEMPLATES: List<ForYouTemplate> = listOf(
    ForYouTemplate("student_appreciation_cert", "certificates", "شهادة شكر وتقدير للطالب", "Student Appreciation Certificate", "شهادة مدرسية رسمية بكامل بيانات الطالب والصف والمعدل والمدير ونائب المدير والمدرسة.", "Official school certificate with student name, grade, GPA, principal, vice principal, and school.", "4:3", "Formal landscape academic appreciation certificate with ornate framed border, embossed golden academic seal, crisp balanced Arabic/English calligraphic hierarchy, clean signature lines at bottom for Principal and Vice Principal.", listOf(
        ForYouField("schoolName", "اسم المدرسة / المؤسسة التعليمية", "School Name", "text", "مثال: مدارس النور النموذجية الأهلية", "", "مدارس النور النموذجية", "", emptyList()),
        ForYouField("educationAuthority", "الإدارة التعليمية / الوزارة (اختياري)", "Education Authority", "text", "مثال: إدارة التعليم بمنطقة الرياض", "", "إدارة التعليم العام", "", emptyList()),
        ForYouField("studentName", "اسم الطالب / الطالبة كاملاً", "Student Full Name", "text", "مثال: عمر بن خالد المنصور", "", "عمر بن خالد المنصور", "", emptyList()),
        ForYouField("gradeClass", "الصف والفصل الدراسي", "Grade & Class Section", "text", "مثال: الصف الثالث الثانوي — فصل (أ)", "", "الصف الثالث الثانوي - فصل (أ)", "", emptyList()),
        ForYouField("academicYear", "السنة الدراسية والفصل", "Academic Year & Term", "text", "مثال: العام الدراسي 1447هـ / 2026م — الفصل الثاني", "", "العام الدراسي 2026م — الفصل الثاني", "", emptyList()),
        ForYouField("gpaRank", "المعدل / النسبة / الترتيب", "GPA / Score / Rank", "text", "مثال: بتقدير ممتاز وبمعدل 99.4% (المركز الأول)", "", "تقدير ممتاز — معدل 99.4% (المركز الأول)", "", emptyList()),
        ForYouField("awardReason", "نص وسبب التكريم", "Citation / Reason for Award", "textarea", "تقديراً لتفوقه العلمي وتميزه السلوكي واجتهاده المستمر طوال الفصل الدراسي...", "", "تقديراً لتفوقه العلمي الباهر والتزامه الأخلاقي ومشاركته الفاعلة في الأنشطة المدرسية، متمنين له دوام التوفيق والنجاح.", "", emptyList()),
        ForYouField("principalName", "اسم مدير / مديرة المدرسة", "Principal Name", "text", "أ. عبدالله السعيد", "", "أ. عبدالله بن محمد السعيد", "", emptyList()),
        ForYouField("vicePrincipalName", "اسم نائب المدير / الوكيل", "Vice Principal Name", "text", "أ. فهد العتيبي", "", "أ. فهد بن ناصر العتيبي", "", emptyList()),
        ForYouField("issueDate", "تاريخ الإصدار", "Issue Date", "text", "15 مايو 2026", "", "24 مايو 2026", "", emptyList()),
        ForYouField("sealText", "عبارة الختم / الشعار الجانبي", "Seal / Ribbon Text", "text", "التميز الأكاديمي", "", "ختم التميز الأكاديمي", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("employee_of_month", "certificates", "موظف الشهر المثالي", "Employee of the Month", "لوحة وشهادة تكريم احترافية لموظف الشهر مع القسم والإنجازات وتوقيع المدير.", "Executive Employee of the Month recognition award with department, achievements, and CEO signature.", "4:3", "Prestigious corporate Employee of the Month award poster/certificate with refined metallic accents, subtle badge emblem, dedicated portrait space or monogram crest, and executive signature footer.", listOf(
        ForYouField("companyName", "اسم الشركة / المؤسسة", "Company Name", "text", "", "", "شركة أفق للتقنية والحلول", "", emptyList()),
        ForYouField("employeeName", "اسم الموظف المكرّم", "Employee Full Name", "text", "", "", "سارة بنت أحمد العلي", "", emptyList()),
        ForYouField("jobTitle", "المسمى الوظيفي", "Job Title", "text", "", "", "قائدة فريق تجربة المستخدم", "", emptyList()),
        ForYouField("department", "القسم / الإدارة", "Department", "text", "", "", "إدارة المنتجات الرقمية", "", emptyList()),
        ForYouField("awardMonth", "الشهر والسنة", "Month & Year", "text", "", "", "نوفمبر 2026", "", emptyList()),
        ForYouField("achievements", "أبرز الإنجازات وسبب الاختيار", "Key Achievements", "textarea", "", "", "تقديراً لقيادتها الاستثنائية لإطلاق النسخة الجديدة وتفانيها في رفع رضا العملاء بنسبة 40%.", "", emptyList()),
        ForYouField("ceoName", "اسم المدير التنفيذي / العام", "CEO / Director Name", "text", "", "", "م. طارق الحربي", "", emptyList()),
        ForYouField("hrManagerName", "اسم مدير الموارد البشرية (اختياري)", "HR Manager Name", "text", "", "", "أ. نورة القحطاني", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("graduation_cert", "certificates", "شهادة تخرج جامعية / معهد", "Academic Graduation Diploma", "شهادة تخرج رسمية بالجامعة والكلية والتخصص والدرجة العلمية وعميد الكلية.", "Formal university/college graduation certificate with faculty, major, honors, and dean signature.", "4:3", "Prestigious university graduation diploma with guilloché security border pattern, academic crest at top, stately serif/calligraphy typography, embossed gold seal, and dual academic signatures.", listOf(
        ForYouField("universityName", "اسم الجامعة / الأكاديمية", "University / Academy", "text", "", "", "جامعة المستقبل الدولية", "", emptyList()),
        ForYouField("facultyName", "اسم الكلية / القسم", "Faculty / College", "text", "", "", "كلية علوم الحاسب والذكاء الاصطناعي", "", emptyList()),
        ForYouField("graduateName", "اسم الخريج / الخريجة", "Graduate Full Name", "text", "", "", "يوسف بن سعيد الغامدي", "", emptyList()),
        ForYouField("degreeTitle", "الدرجة العلمية", "Academic Degree", "text", "", "", "بكالوريوس هندسة البرمجيات", "", emptyList()),
        ForYouField("honorsGpa", "التقدير ومرتبة الشرف والمعدل", "Honors & GPA", "text", "", "", "امتياز مع مرتبة الشرف الأولى — 4.92 / 5.00", "", emptyList()),
        ForYouField("gradClass", "دفعة / عام التخرج", "Graduation Class / Year", "text", "", "", "دفعة 2026", "", emptyList()),
        ForYouField("deanName", "اسم عميد الكلية", "Dean Name", "text", "", "", "أ.د. سلمان الدوسري", "", emptyList()),
        ForYouField("presidentName", "اسم رئيس الجامعة", "University President", "text", "", "", "أ.د. عبدالرحمن الشهري", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("training_course_cert", "certificates", "شهادة إتمام دورة تدريبية", "Training Course Certificate", "شهادة معتمدة للدورات وورش العمل شاملة الساعات والمحاور والمدرب ورقم الشهادة.", "Accredited workshop & training completion certificate with hours, syllabus, trainer, and ID.", "4:3", "Clean, credible modern training certificate with structured typographic grid, subtle geometric corner accents, verified credential number badge, and trainer/director signature block.", listOf(
        ForYouField("academyName", "اسم المركز / المنصة التدريبية", "Training Center / Platform", "text", "", "", "أكاديمية إتقان للتدريب الاحترافي", "", emptyList()),
        ForYouField("traineeName", "اسم المتدرب / المتدربة", "Trainee Full Name", "text", "", "", "ليلى بنت حسن الشمري", "", emptyList()),
        ForYouField("courseTitle", "عنوان الدورة / البرنامج", "Course Title", "text", "", "", "تصميم الهويات البصرية الاحترافية وتجربة العلامة", "", emptyList()),
        ForYouField("hoursCount", "عدد الساعات التدريبية", "Training Hours", "text", "", "", "30 ساعة تدريبية معتمدة", "", emptyList()),
        ForYouField("dateRange", "تاريخ انعقاد الدورة", "Course Dates", "text", "", "", "من 1 إلى 14 نوفمبر 2026", "", emptyList()),
        ForYouField("certSerial", "رقم الاعتماد / الرقم التسلسلي", "Credential / Serial ID", "text", "", "", "CERT-2026-8492", "", emptyList()),
        ForYouField("trainerName", "اسم المدرب / المحاضر", "Lead Trainer", "text", "", "", "أ. كريم الزهراني", "", emptyList()),
        ForYouField("directorName", "اسم مدير المركز", "Center Director", "text", "", "", "د. ماجد العسيري", "", emptyList()),
        ForYouField("courseTopics", "أبرز المحاور (اختياري)", "Key Modules (Optional)", "textarea", "", "", "بناء استراتيجية العلامة، أنظمة الألوان والخطوط، تطبيقات الهوية المتكاملة.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("quran_memorization_cert", "certificates", "شهادة حفظ القرآن الكريم", "Quran Memorization Certificate", "شهادة مباركة بزخرفة إسلامية راقية لحفاظ كتاب الله وحلقات التحفيظ.", "Reverent Islamic ornamental certificate for Quran memorization and recitation excellence.", "4:3", "Exquisite Islamic geometric illumination certificate (Tazhib gold arabesque border, classical Thuluth and Naskh Arabic calligraphy, deep emerald or sapphire and warm gold foil details, dignified serene layout).", listOf(
        ForYouField("orgName", "اسم الجمعية / المسجد / الحلقة", "Association / Mosque / Circle", "text", "", "", "جمعية الفرقان لتحفيظ القرآن الكريم — جامع الهدى", "", emptyList()),
        ForYouField("studentName", "اسم الحافظ / الحافظة", "Student Full Name", "text", "", "", "عبدالرحمن بن صالح التميمي", "", emptyList()),
        ForYouField("memorizedAmount", "مقدار الحفظ / الأجزاء المنجزة", "Portion Memorized", "text", "", "", "إتمام حفظ خمسة عشر جزءاً من القرآن الكريم", "", emptyList()),
        ForYouField("gradeLevel", "التقدير والإتقان", "Mastery Grade", "text", "", "", "بتقدير ممتاز مع إتقان أحكام التجويد", "", emptyList()),
        ForYouField("teacherName", "اسم المعلم / الشيخ", "Teacher / Sheikh Name", "text", "", "", "الشيخ محمد بن إبراهيم القارئ", "", emptyList()),
        ForYouField("supervisorName", "اسم المشرف العام", "General Supervisor", "text", "", "", "د. سعد بن عبدالعزيز الماجد", "", emptyList()),
        ForYouField("hijriDate", "التاريخ الهجري / الميلادي", "Hijri / Gregorian Date", "text", "", "", "14 جمادى الأولى 1448هـ", "", emptyList()),
        ForYouField("blessingText", "عبارة دعاء وتهنئة", "Blessing & Verse Note", "textarea", "", "", "نسأل الله أن يجعله شفيعاً له ولوالديه، وأن يلبسهما تاج الوقار يوم القيامة.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "زخرفة عربية وإسلامية", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أخضر زمردي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("honor_roll_board", "certificates", "لوحة شرف المتفوقين", "Academic Honor Roll Board", "لوحة شرف جماعية تعرض أسماء ومعدلات أوائل الصف أو المدرسة بتنسيق مشرّف.", "Group honor roll display board featuring top students, ranks, and academic scores.", "3:4", "Organized portrait Honor Roll showcase poster with clean ranked cards/rows for top students, star/laurel crown header emblem, institutional crest, and clear typographic legibility.", listOf(
        ForYouField("schoolName", "اسم المدرسة / الكلية", "School / College Name", "text", "", "", "ثانوية الإبداع الأهلية", "", emptyList()),
        ForYouField("boardTitle", "عنوان اللوحة", "Board Title", "text", "", "", "لوحة شرف العشرة الأوائل", "", emptyList()),
        ForYouField("classTerm", "الصف والفصل والسنة الدراسية", "Grade, Term & Year", "text", "", "", "الصف الثاني الثانوي — الفصل الأول 2026", "", emptyList()),
        ForYouField("studentsList", "أسماء المتفوقين والترتيب والمعدل (سطر لكل طالب)", "Top Students List (one per line)", "textarea", "", "", "1. ريان الخالدي — 99.8%
2. فيصل الحربي — 99.5%
3. زياد العمري — 99.2%
4. معاذ الشهري — 98.9%
5. أنس السالم — 98.6%", "", emptyList()),
        ForYouField("advisorName", "اسم رائد الفصل / المرشد الطلابي", "Class Advisor", "text", "", "", "أ. تركي العتيبي", "", emptyList()),
        ForYouField("principalName", "اسم مدير المدرسة", "Principal Name", "text", "", "", "أ. خالد السبيعي", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("sports_championship_cert", "certificates", "شهادة بطولة / تميز رياضي", "Sports Championship Certificate", "شهادة رياضية ديناميكية لتكريم الأبطال واللاعبين في البطولات والدورات.", "Dynamic athletic certificate honoring champions, MVP players, and tournament winners.", "4:3", "Bold, energetic sports championship certificate with sleek diagonal geometry, metallic gold trophy/medal graphic, crisp high-contrast athletic typography, and official federation signature.", listOf(
        ForYouField("tournamentName", "اسم البطولة / الدوري", "Tournament / League Name", "text", "", "", "بطولة النخبة الرمضانية لكرة القدم 2026", "", emptyList()),
        ForYouField("organizer", "النادي / الاتحاد المنظم", "Club / Federation", "text", "", "", "نادي الأبطال الرياضي", "", emptyList()),
        ForYouField("winnerName", "اسم اللاعب / الفريق المكرّم", "Player / Team Name", "text", "", "", "الكابتن نواف السالم", "", emptyList()),
        ForYouField("positionAward", "المركز أو الجائزة الفردية", "Rank / Award Title", "text", "", "", "المركز الأول — جائزة أفضل لاعب في البطولة", "", emptyList()),
        ForYouField("sportType", "نوع الرياضة", "Sport Type", "text", "", "", "كرة القدم", "", emptyList()),
        ForYouField("cityDate", "المدينة وتاريخ البطولة", "City & Date", "text", "", "", "جدة — مارس 2026", "", emptyList()),
        ForYouField("chairName", "اسم رئيس اللجنة المنظمة", "Committee Chairman", "text", "", "", "أ. بندر المالكي", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("teacher_appreciation", "certificates", "شهادة شكر وتقدير لمعلم/ة", "Teacher Appreciation Award", "بطاقة وشهادة عرفان للمعلمين والمعلمات بمناسبة يوم المعلم أو نهاية العام.", "Warm, dignified recognition certificate honoring dedicated teachers and educators.", "4:3", "Warm, refined educator appreciation certificate with subtle botanical gold accents, open-book or quill crest, graceful Arabic calligraphy, and balanced endorsement signatures.", listOf(
        ForYouField("schoolName", "اسم المدرسة / المؤسسة", "School Name", "text", "", "", "مدارس الرواد العالمية", "", emptyList()),
        ForYouField("teacherName", "اسم المعلم / المعلمة", "Teacher Name", "text", "", "", "الأستاذة منى بنت عبدالعزيز الراشد", "", emptyList()),
        ForYouField("subject", "المادة / التخصص", "Subject / Specialty", "text", "", "", "معلمة الرياضيات والقدرات", "", emptyList()),
        ForYouField("occasion", "المناسبة / العام الدراسي", "Occasion / Academic Year", "text", "", "", "اليوم العالمي للمعلم — 2026", "", emptyList()),
        ForYouField("message", "كلمة الشكر والعرفان", "Appreciation Message", "textarea", "", "", "تقديراً لعطائكم المخلص وجهودكم التربوية المباركة في بناء جيل واعٍ ومتميز، دمتُم منارةً للعلم والأخلاق.", "", emptyList()),
        ForYouField("principalName", "اسم مدير / مديرة المدرسة", "Principal Name", "text", "", "", "أ. هدى العتيبي", "", emptyList()),
        ForYouField("supervisorName", "اسم المشرف التربوي (اختياري)", "Educational Supervisor", "text", "", "", "أ. سلوى الدوسري", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("wedding_invitation", "invitations", "بطاقة دعوة زفاف فاخرة", "Luxury Wedding Invitation", "دعوة زفاف راقية بأسماء العروسين والعائلتين والآية القرآنية وموعد ومكان القاعة.", "Haute-couture wedding invitation card with couple names, families, venue, date, and delicate floral gold foil.", "9:16", "Ultra-refined vertical luxury wedding invitation card on fine textured cotton paper with delicate gold-foil botanical arch, poetic Arabic calligraphy for the couple names, serene ivory/champagne palette, generous margins.", listOf(
        ForYouField("openingVerse", "العبارة الافتتاحية / البسملة", "Opening Blessing", "text", "", "", "بارك الله لهما وبارك عليهما وجمع بينهما في خير", "", emptyList()),
        ForYouField("hostsNames", "اسم الداعي / العائلتين", "Host / Family Names", "text", "", "", "تتشرف عائلتا آل منصور وآل فهد بدعوتكم لحضور حفل زفاف", "", emptyList()),
        ForYouField("groomName", "اسم العريس", "Groom Name", "text", "", "", "خالد", "", emptyList()),
        ForYouField("brideName", "اسم العروس", "Bride Name", "text", "", "", "لين", "", emptyList()),
        ForYouField("eventDate", "اليوم والتاريخ", "Day & Date", "text", "", "", "مساء يوم الجمعة 18 ديسمبر 2026", "", emptyList()),
        ForYouField("eventTime", "وقت الاستقبال والحفل", "Event Time", "text", "", "", "الساعة 8:00 مساءً", "", emptyList()),
        ForYouField("venue", "اسم القاعة والمدينة", "Venue & City", "text", "", "", "قاعة الليلك الكبرى — الرياض", "", emptyList()),
        ForYouField("rsvpNotes", "ملاحظات ختامية", "Closing Notes / RSVP", "text", "", "", "حضوركم يضفي على ليلتنا بهجةً وسروراً", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("graduation_party_invite", "invitations", "دعوة حفل تخرج", "Graduation Party Invitation", "دعوة احتفالية أنيقة لحفل التخرج باسم الخريج والجامعة والتخصص والمكان.", "Celebratory graduation invitation featuring graduate name, major, class year, and party venue.", "9:16", "Chic modern vertical graduation celebration invitation with subtle gold mortarboard icon, refined confetti/foil accents, editorial typography, and crisp event schedule details.", listOf(
        ForYouField("graduateName", "اسم الخريج / الخريجة", "Graduate Name", "text", "", "", "د. ريم السبيعي", "", emptyList()),
        ForYouField("majorUniv", "التخصص والجامعة", "Major & University", "text", "", "", "كلية الطب البشري — جامعة الملك سعود", "", emptyList()),
        ForYouField("classYear", "دفعة عام", "Class Of", "text", "", "", "دفعة 2026", "", emptyList()),
        ForYouField("inviteText", "عبارة الدعوة", "Invitation Message", "textarea", "", "", "بعد سنوات من الجد والاجتهاد، يسعدني مشاركتكم فرحة التخرج وبداية رحلتي الجديدة.", "", emptyList()),
        ForYouField("dateAndTime", "اليوم والتاريخ والوقت", "Date & Time", "text", "", "", "السبت 20 يونيو 2026 — الساعة 7:30 مساءً", "", emptyList()),
        ForYouField("location", "المكان / القاعة", "Location / Venue", "text", "", "", "فندق الفيصلية — قاعة النخيل", "", emptyList()),
        ForYouField("rsvp", "رقم تأكيد الحضور (اختياري)", "RSVP Contact", "text", "", "", "050-000-1234", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("newborn_announcement", "invitations", "بشارة مولود جديد", "Newborn Baby Announcement", "بطاقة بشارة لطيفة بمولود جديد شاملة الاسم والوالدين وتاريخ الولادة والدعاء.", "Sweet, airy newborn welcome card with baby name, parents, birth date, and warm blessing.", "9:16", "Soft, heartwarming vertical newborn baby announcement card with delicate watercolor clouds/stars/botanical wisps, gentle pastel tones, sweet modern Arabic calligraphy.", listOf(
        ForYouField("babyGender", "نوع المولود", "Baby Gender", "select", "", "", "مولود ذكر (أمير صغير)", "", listOf(ForYouOption("boy", "مولود ذكر (أمير صغير)", "Baby Boy"), ForYouOption("girl", "مولودة أنثى (أميرة صغيرة)", "Baby Girl"), ForYouOption("twins", "توأم", "Twins"))),
        ForYouField("babyName", "اسم المولود / المولودة", "Baby Name", "text", "", "", "تيم", "", emptyList()),
        ForYouField("parentsNames", "أسماء الوالدين", "Parents Names", "text", "", "", "عمر ولينا", "", emptyList()),
        ForYouField("birthDateTime", "تاريخ ووقت الولادة", "Birth Date & Time", "text", "", "", "12 نوفمبر 2026 — 4:20 صباحاً", "", emptyList()),
        ForYouField("weightLength", "الوزن والطول (اختياري)", "Weight & Length", "text", "", "", "3.2 كجم • 50 سم", "", emptyList()),
        ForYouField("blessing", "عبارة البشارة والدعاء", "Blessing Message", "textarea", "", "", "الحمد لله الذي بنعمته تتم الصالحات، رُزقنا بمولودنا «تيم»، اللهم أنبته نباتاً حسناً واجعله قرة عين لنا.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "باستيل هادئ ودافئ", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("birthday_invite", "invitations", "دعوة حفل عيد ميلاد", "Birthday Party Invitation", "بطاقة دعوة مبهجة لحفل عيد ميلاد للأطفال أو الكبار بالثيم والموعد والمكان.", "Playful or chic birthday party invitation tailored to age, theme, date, and venue.", "9:16", "Charming vertical birthday party invitation styled cleanly around the requested party theme, crisp readable typography, joyful tasteful illustration accents without clutter.", listOf(
        ForYouField("celebrantName", "اسم صاحب / صاحبة العيد", "Birthday Person Name", "text", "", "", "آدم", "", emptyList()),
        ForYouField("ageTurning", "العمر الجديد", "Turning Age", "text", "", "", "5 سنوات", "", emptyList()),
        ForYouField("partyTheme", "ثيم الحفل (فضاء، أزهار، أميرات، عصري...)", "Party Theme", "text", "", "", "مغامرة الفضاء والنجوم", "", emptyList()),
        ForYouField("dateAndTime", "التاريخ والوقت", "Date & Time", "text", "", "", "الخميس 5 ديسمبر — من 5:00 حتى 9:00 مساءً", "", emptyList()),
        ForYouField("venue", "المكان / العنوان", "Location", "text", "", "", "حديقة المنزل — حي الياسمين", "", emptyList()),
        ForYouField("rsvp", "رقم التواصل والتأكيد", "RSVP Number", "text", "", "", "055-123-4567", "", emptyList()),
        ForYouField("note", "رسالة دعوة لطيفة", "Fun Note", "textarea", "", "", "استعدوا للانطلاق في رحلة مرحة مليئة بالكيك والألعاب!", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "باستيل هادئ ودافئ", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("eid_greeting_card", "invitations", "بطاقة تهنئة عيد (الفطر / الأضحى)", "Eid Mubarak Greeting Card", "بطاقة معايدة فاخرة للأفراد أو الشركات بمناسبة عيد الفطر أو عيد الأضحى.", "Refined Eid greeting card for individuals or corporate brands with Arabic calligraphy.", "1:1", "Square luxury Eid Mubarak greeting card featuring contemporary gold crescent & geometric star motif, masterwork Arabic calligraphy headline, serene luxury background, and crisp sender signature.", listOf(
        ForYouField("eidType", "نوع العيد", "Eid Occasion", "select", "", "", "عيد الفطر المبارك", "", listOf(ForYouOption("fitr", "عيد الفطر المبارك", "Eid Al-Fitr"), ForYouOption("adha", "عيد الأضحى المبارك", "Eid Al-Adha"))),
        ForYouField("senderName", "اسم المرسل / الشركة", "Sender / Company Name", "text", "", "", "أحمد العبدالله وعائلته", "", emptyList()),
        ForYouField("senderTitle", "الصفة أو الشعار اللفظي (اختياري)", "Title / Tagline", "text", "", "", "المدير التنفيذي — شركة مدار", "", emptyList()),
        ForYouField("yearText", "السنة الهجرية / الميلادية", "Year", "text", "", "", "1447هـ — 2026م", "", emptyList()),
        ForYouField("greetingBody", "نص التهنئة", "Greeting Text", "textarea", "", "", "تقبّل الله طاعاتكم، وأعاده الله عليكم وعلى أحبابكم بالخير واليُمن والبركات. كل عام وأنتم بخير.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "زخرفة عربية وإسلامية", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أخضر زمردي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("ramadan_greeting", "invitations", "بطاقة تهنئة رمضان كريم", "Ramadan Kareem Card", "بطاقة رمضانية روحانية بفوانيس وهلال وخط عربي أصيل للأفراد والشركات.", "Serene Ramadan Kareem greeting visual with lantern glow, crescent moon, and Arabic calligraphy.", "1:1", "Atmospheric square Ramadan Kareem greeting card with warm brass lantern glow, delicate crescent moon, subtle architectural arch silhouette, and museum-grade Arabic calligraphy.", listOf(
        ForYouField("senderName", "اسم المرسل / العلامة التجارية", "Sender / Brand Name", "text", "", "", "مؤسسة أثر الإبداعية", "", emptyList()),
        ForYouField("headline", "العبارة الرئيسية", "Main Headline", "text", "", "", "مبارك عليكم الشهر — رمضان كريم", "", emptyList()),
        ForYouField("hijriYear", "العام الهجري", "Hijri Year", "text", "", "", "رمضان 1447هـ", "", emptyList()),
        ForYouField("bodyText", "رسالة التهنئة", "Greeting Message", "textarea", "", "", "أعانكم الله على صيامه وقيامه، وجعله شهر خير وسكينة وبركة على الجميع.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "زخرفة عربية وإسلامية", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("official_conference_invite", "invitations", "دعوة مؤتمر / ندوة رسمية", "Official Conference Invitation", "دعوة مؤسسية رسمية للمؤتمرات والمنتديات وورش العمل الكبرى بالمتحدثين والبرنامج.", "Executive conference or forum invitation with keynote speakers, venue, schedule, and registration.", "3:4", "High-trust editorial corporate conference invitation poster with architectural Swiss grid, crisp hierarchy for event title, keynote speakers, date/venue block, and clean sponsor bar.", listOf(
        ForYouField("organizer", "الجهة المنظمة", "Organizing Entity", "text", "", "", "منتدى الابتكار والتحول الرقمي", "", emptyList()),
        ForYouField("eventTitle", "عنوان المؤتمر / المنتدى", "Event Title", "text", "", "", "قمة الذكاء الاصطناعي وتصميم المستقبل 2026", "", emptyList()),
        ForYouField("guestName", "اسم الضيف المدعو (اختياري)", "Invited Guest (Optional)", "text", "", "", "سعادة الأستاذ / ...", "", emptyList()),
        ForYouField("speakers", "أبرز المتحدثين", "Keynote Speakers", "text", "", "", "د. ناصر العلي • م. ريم الشريف • أ. فيصل العمر", "", emptyList()),
        ForYouField("dateAndTime", "التاريخ والتوقيت", "Date & Time", "text", "", "", "10–11 أكتوبر 2026 | 9:00 صباحاً — 5:00 مساءً", "", emptyList()),
        ForYouField("venue", "المكان / القاعة", "Venue", "text", "", "", "مركز الملك عبدالله للمؤتمرات — القاعة الرئيسية", "", emptyList()),
        ForYouField("registrationLink", "رابط التسجيل / الموقع", "Registration URL / Contact", "text", "", "", "www.future-summit.com", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("condolence_card", "invitations", "بطاقة تعزية ومواساة رسمية", "Formal Condolence Card", "بطاقة تعزية وقورة وهادئة للأفراد والشركات بأسلوب رصين ومحترم.", "Dignified, understated formal condolence card with serene monochrome typography.", "1:1", "Dignified, quiet, minimalist square condolence card with subtle matte charcoal/ivory tones, classic respectful Arabic calligraphy for \"إنا لله وإنا إليه راجعون\", zero loud graphics.", listOf(
        ForYouField("senderEntity", "اسم الجهة / الشخص المعزّي", "Sender / Organization", "text", "", "", "إدارة ومنسوبو شركة البنيان", "", emptyList()),
        ForYouField("deceasedName", "اسم الفقيد / الفقيدة (رحمه الله)", "Name of Deceased", "text", "", "", "الوالد الشيخ عبدالله بن محمد آل راشد", "", emptyList()),
        ForYouField("familyAddressed", "الجهة أو العائلة المعزّاة", "Addressed To", "text", "", "", "إلى أسرة آل راشد الكرام", "", emptyList()),
        ForYouField("message", "نص التعزية والدعاء", "Condolence Message", "textarea", "", "", "بقلوب مؤمنة بقضاء الله وقدره، نتقدم بأحر التعازي وصادق المواساة، سائلين الله أن يتغمده بواسع رحمته ويسكنه فسيح جناته.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("weekly_class_schedule", "education", "جدول الحصص الأسبوعي", "Weekly Class Timetable", "جدول دراسي منظم وجذاب للطلاب يشمل الأيام والحصص واسم الطالب والمدرسة.", "Clean, organized weekly school timetable with days, subjects, student name, and motivational quote.", "16:9", "Crisp landscape printable weekly class timetable grid with clear day columns (Sunday to Thursday), neat readable subject cells, charming minimalist stationery accents, and clean header banner.", listOf(
        ForYouField("studentOrClass", "اسم الطالب أو الصف", "Student Name or Grade", "text", "", "", "جنى محمد — الصف الخامس الابتدائي", "", emptyList()),
        ForYouField("schoolName", "اسم المدرسة", "School Name", "text", "", "", "مدارس الأفق الحديثة", "", emptyList()),
        ForYouField("academicYear", "الفصل والسنة الدراسية", "Term & Year", "text", "", "", "الفصل الثاني 2026", "", emptyList()),
        ForYouField("scheduleData", "توزيع الحصص لكل يوم", "Daily Subjects Schedule", "textarea", "", "", "الأحد: قرآن، رياضيات، لغتي، علوم، إنجليزي
الاثنين: رياضيات، علوم، إنجليزي، تربية فنية، حاسب
الثلاثاء: لغتي، رياضيات، دراسات، علوم، رياضة
الأربعاء: إنجليزي، رياضيات، لغتي، حاسب، قرآن
الخميس: علوم، لغتي، إنجليزي، نشاط، تربية بدنية", "", emptyList()),
        ForYouField("motivation", "عبارة تحفيزية أسفل الجدول", "Motivational Quote", "text", "", "", "كل خطوة صغيرة اليوم تصنع نجاحاً كبيراً غداً", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "باستيل هادئ ودافئ", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("notebook_cover", "education", "غلاف دفتر / ملزمة دراسية", "Notebook / Study Booklet Cover", "غلاف مخصص ومرتب للدفاتر والمذكرات الدراسية باسم المادة والطالب والصف.", "Custom A4 notebook or study booklet cover with subject artwork, student name, and teacher.", "3:4", "Portrait A4 study notebook cover design with clever minimalist subject-themed artwork, framed label box for student/grade/school details, crisp modern typography.", listOf(
        ForYouField("subjectName", "اسم المادة الدراسية", "Subject Name", "text", "", "", "الفيزياء المتقدمة", "", emptyList()),
        ForYouField("studentName", "اسم الطالب / الطالبة", "Student Name", "text", "", "", "مازن خالد", "", emptyList()),
        ForYouField("grade", "الصف / المرحلة", "Grade / Level", "text", "", "", "الأول الثانوي", "", emptyList()),
        ForYouField("teacherName", "اسم المعلم / المعلمة", "Teacher Name", "text", "", "", "أ. حسام العلي", "", emptyList()),
        ForYouField("schoolName", "اسم المدرسة / المعهد", "School Name", "text", "", "", "ثانوية التميز", "", emptyList()),
        ForYouField("year", "السنة الدراسية", "Academic Year", "text", "", "", "2026 / 2027", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("school_announcement_poster", "education", "بوستر إعلان أو نشاط مدرسي", "School Activity Poster", "إعلان مدرسي للمسابقات والرحلات والأنشطة اللاصفية بتنظيم واضح وجذاب.", "Structured school announcement poster for clubs, trips, competitions, and parent notices.", "3:4", "Clean educational announcement poster with friendly editorial illustration accents, high-contrast title, clear date/time/target-grade blocks, and institutional footer.", listOf(
        ForYouField("schoolName", "اسم المدرسة", "School Name", "text", "", "", "مدارس الإشراق الأهلية", "", emptyList()),
        ForYouField("activityTitle", "عنوان النشاط / المسابقة", "Activity / Competition Title", "text", "", "", "أولمبياد الروبوت والبرمجة الطلابي", "", emptyList()),
        ForYouField("details", "تفاصيل وشروط المشاركة", "Details & Rules", "textarea", "", "", "مسابقة فرق طلابية لتصميم وبرمجة روبوت ذكي، جوائز قيمة وشهادات معتمدة للفائزين.", "", emptyList()),
        ForYouField("targetStudents", "الفئة المستهدفة", "Target Grades", "text", "", "", "طلاب المرحلتين المتوسطة والثانوية", "", emptyList()),
        ForYouField("dateLocation", "الموعد والمكان", "Date & Location", "text", "", "", "الأربعاء 28 أكتوبر — معمل الابتكار", "", emptyList()),
        ForYouField("coordinator", "المشرف / للتسجيل", "Coordinator / Registration", "text", "", "", "للتسجيل لدى رائد النشاط أ. سامي", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("exam_schedule_card", "education", "جدول الاختبارات النهائية", "Final Exam Schedule", "بطاقة رسمية لجدول الامتحانات بمواعيد المواد والتنبيهات المهمة للطلاب.", "Official school or university final exam timetable card with dates, times, and guidelines.", "3:4", "Ultra-legible portrait academic exam schedule table with crisp alternating rows, clear subject/date/time columns, concise exam instructions box at bottom, institutional header.", listOf(
        ForYouField("schoolName", "اسم المدرسة / الكلية", "School / College", "text", "", "", "متوسطة البيان النموذجية", "", emptyList()),
        ForYouField("gradeTerm", "الصف والفصل الدراسي", "Grade & Term", "text", "", "", "الصف الثالث المتوسط — اختبارات الفصل الثاني 2026", "", emptyList()),
        ForYouField("examRows", "المواد والتواريخ والأوقات (سطر لكل مادة)", "Exams List (Subject — Day/Date — Time)", "textarea", "", "", "الأحد 10 مايو: الرياضيات — 8:00 ص
الاثنين 11 مايو: اللغة الإنجليزية — 8:00 ص
الثلاثاء 12 مايو: العلوم — 8:00 ص
الأربعاء 13 مايو: لغتي الخالدة — 8:00 ص
الخميس 14 مايو: الدراسات الإسلامية — 8:00 ص", "", emptyList()),
        ForYouField("rules", "تعليمات وتنبيهات الاختبار", "Exam Guidelines", "textarea", "", "", "الحضور قبل بدء الاختبار بـ 15 دقيقة • إحضار الأدوات الهندسية • يُمنع اصطحاب الهواتف.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("student_id_card", "education", "بطاقة طالب مدرسية / جامعية", "Student ID Card", "تصميم بطاقة تعريفية رسمية للطالب بالرقم الأكاديمي والصف ومكان الصورة.", "Official vertical or horizontal student ID badge with photo frame, student number, and school crest.", "4:3", "Crisp laminated-look student ID card mockup with clean portrait photo frame, institutional crest header, clear student name, academic ID barcode strip at bottom, high legibility.", listOf(
        ForYouField("institution", "اسم المدرسة / الجامعة", "School / University", "text", "", "", "جامعة النخبة للتقنية", "", emptyList()),
        ForYouField("studentName", "اسم الطالب الكامل", "Student Full Name", "text", "", "", "راشد بن عمر الدوسري", "", emptyList()),
        ForYouField("studentId", "الرقم الأكاديمي", "Academic ID Number", "text", "", "", "2026-441082", "", emptyList()),
        ForYouField("majorGrade", "التخصص / الصف", "Major / Grade", "text", "", "", "هندسة الحاسب الآلي", "", emptyList()),
        ForYouField("validThru", "سارية حتى / العام الدراسي", "Valid Thru", "text", "", "", "2026 — 2027", "", emptyList()),
        ForYouField("emergencyContact", "هاتف الطوارئ / فصيلة الدم", "Emergency / Blood Type", "text", "", "", "O+ | 050-987-6543", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("private_tutor_ad", "education", "إعلان معلم خصوصي / دورة تقوية", "Private Tutor / Coaching Ad", "بوستر تسويقي منظم للمعلمين الخصوصيين ومراكز التقوية والدروس الأونلاين.", "Trustworthy private tutoring ad highlighting subjects, grade levels, benefits, and WhatsApp contact.", "3:4", "Clean, credible educational service poster with bold headline, structured subject bullets, clear online/in-person badges, and high-visibility WhatsApp/phone CTA footer.", listOf(
        ForYouField("tutorName", "اسم المعلم / المعلمة أو المركز", "Tutor / Center Name", "text", "", "", "الأستاذ طارق منصور — خبير الرياضيات والقدرات", "", emptyList()),
        ForYouField("subjects", "المواد الدراسية المقدمة", "Subjects Taught", "text", "", "", "الرياضيات • الفيزياء • التحصيلي والقدرات", "", emptyList()),
        ForYouField("levels", "المراحل الدراسية المستهدفة", "Target Levels", "text", "", "", "المتوسطة والثانوية والجامعي", "", emptyList()),
        ForYouField("deliveryMode", "نظام التدريس", "Format", "select", "", "", "حضوري وأونلاين", "", listOf(ForYouOption("both", "حضوري وأونلاين", "In-Person & Online"), ForYouOption("online", "أونلاين تفاعلي فقط", "Live Online Only"), ForYouOption("in_person", "حضوري فردي/مجموعات", "In-Person Only"))),
        ForYouField("highlights", "أبرز المميزات والأسعار", "Key Benefits & Rates", "textarea", "", "", "شرح مبسّط خطوة بخطوة • ملخصات وأوراق عمل مجانية • اختبارات تجريبية أسبوعية • حصة تقييمية أولى مجاناً.", "", emptyList()),
        ForYouField("contact", "رقم التواصل / الواتساب والمدينة", "Phone / WhatsApp & City", "text", "", "", "واتساب: 055-432-1987 — الرياض", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("restaurant_menu", "food", "قائمة طعام مطعم (Menu)", "Restaurant Food Menu", "تصميم منيو مطعم أنيق مقسّم إلى أطباق رئيسية ومقبلات ومشروبات مع الأسعار.", "Editorial print-ready restaurant menu organized into mains, starters, and drinks with prices.", "3:4", "Upscale editorial restaurant menu page with fine culinary typography, clean two-column or sectioned price alignment, tasteful food photography vignette or subtle line illustrations.", listOf(
        ForYouField("restaurantName", "اسم المطعم", "Restaurant Name", "text", "", "", "مطعم مائدة الشام", "", emptyList()),
        ForYouField("cuisineType", "نوع المطبخ / الوصف القصير", "Cuisine / Subtitle", "text", "", "", "مشويات وأطباق شرقية أصيلة", "", emptyList()),
        ForYouField("mains", "الأطباق الرئيسية والأسعار", "Main Dishes & Prices", "textarea", "", "", "مشاوي مشكلة فاخرة — 65 ر.س
شيش طاووق مشوي على الفحم — 42 ر.س
كباب حلبي بالكرز — 54 ر.س
مندي لحم بلدي — 72 ر.س", "", emptyList()),
        ForYouField("starters", "المقبلات والسلطات والأسعار", "Starters & Salads", "textarea", "", "", "حمص باللحمة والصنوبر — 24 ر.س
متبل باذنجان — 18 ر.س
فتوش شامي — 20 ر.س
كبة مقلية (4 قطع) — 26 ر.س", "", emptyList()),
        ForYouField("drinksDesserts", "المشروبات والحلويات", "Drinks & Desserts", "text", "", "", "عصير رمان طازج 16 ر.س • كنافة نابلسية 28 ر.س", "", emptyList()),
        ForYouField("contactAddress", "رقم التوصيل والعنوان", "Delivery Phone & Address", "text", "", "", "92000-1234 • طريق الملك فهد", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "رملي وتيراكوتا", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("cafe_drinks_menu", "food", "قائمة مشروبات مقهى مختص", "Specialty Café Menu", "منيو عصري للقهوة المختصة والمشروبات الباردة والحلويات بأسلوب كافيهات عالمية.", "Minimalist specialty coffee shop menu for espresso, iced pours, matcha, and pastries.", "3:4", "Minimalist artisan specialty coffee shop menu on warm off-white textured cardstock, crisp Swiss/editorial typography, aligned prices, clean icons for Hot / Iced / Bakery sections.", listOf(
        ForYouField("cafeName", "اسم المقهى", "Café Name", "text", "", "", "محمصة ومقهى سُكون", "", emptyList()),
        ForYouField("tagline", "الشعار اللفظي", "Tagline", "text", "", "", "قهوة مختصة تُحمّص يومياً", "", emptyList()),
        ForYouField("hotDrinks", "القهوة الساخنة والأسعار", "Hot Coffee & Prices", "textarea", "", "", "إسبريسو — 12 ر.س | فلات وايت — 17 ر.س | كورتادو — 16 ر.س | V60 إثيوبي — 21 ر.س", "", emptyList()),
        ForYouField("coldDrinks", "المشروبات الباردة والماتشا", "Iced & Matcha", "textarea", "", "", "آيس سبانيش لاتيه — 20 ر.س | آيس ماتشا ياباني — 23 ر.س | كولد برو — 19 ر.س", "", emptyList()),
        ForYouField("bakery", "الحلويات والمخبوزات", "Pastries & Sweets", "text", "", "", "كرواسون زبدة 14 ر.س • تيراميسو 26 ر.س • تشيز كيك سان سيباستيان 28 ر.س", "", emptyList()),
        ForYouField("hoursSocial", "ساعات العمل وحساب الإنستغرام", "Hours & Social", "text", "", "", "يومياً 6 ص — 12 م | @sukoon.roastery", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("food_offer_poster", "food", "بوستر عرض وجبة / خصم مطعم", "Restaurant Meal Offer Poster", "إعلان بصري شهي لعرض وجبة أو خصم محدود بالسعر قبل وبعد ومحتويات البوكس.", "Mouth-watering food promo poster featuring hero dish photography, strikethrough old price, and bold deal price.", "3:4", "Commercial food advertising poster with dramatic appetizing studio food photography, bold sale price tag comparing old vs new price, crisp Arabic promo headline, and delivery CTA.", listOf(
        ForYouField("restaurantName", "اسم المطعم", "Restaurant Name", "text", "", "", "سماش برجر هاوس", "", emptyList()),
        ForYouField("offerHeadline", "عنوان العرض الجذاب", "Promo Headline", "text", "", "", "بوكس الويكند العائلي — وفر 35%", "", emptyList()),
        ForYouField("mealContents", "مكونات الوجبة / البوكس", "Meal Contents", "textarea", "", "", "4 دبل سماش برجر بالجبن الذائب + 2 بطاطس مقرمشة + 4 صوصات خاصة + 4 مشروبات غازية", "", emptyList()),
        ForYouField("oldPrice", "السعر قبل الخصم", "Original Price", "text", "", "", "145 ر.س", "", emptyList()),
        ForYouField("newPrice", "السعر بعد الخصم", "Offer Price", "text", "", "", "95 ر.س فقط", "", emptyList()),
        ForYouField("validity", "مدة سريان العرض", "Offer Validity", "text", "", "", "ساري طوال أيام الخميس والجمعة والسبت", "", emptyList()),
        ForYouField("orderInfo", "رقم الطلب / تطبيقات التوصيل", "Order Phone / Apps", "text", "", "", "اطلب الآن: 050-888-2211 | متوفر في جاهز وهنقرستيشن", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عنابي وكريمي فاخر", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("table_tent_qr", "food", "بطاقة طاولة مطعم (QR Menu)", "Table Tent QR Menu Card", "بطاقة أنيقة لطاولات المطاعم والمقاهي لمسح القائمة الرقمية والواي فاي.", "Tabletop tent card displaying QR menu frame, Wi-Fi password, and social handles.", "3:4", "Clean minimalist tabletop tent card with centered crisp QR code placeholder frame, welcoming dining message, Wi-Fi info strip, and subtle restaurant branding.", listOf(
        ForYouField("venueName", "اسم المطعم / المقهى", "Restaurant / Café Name", "text", "", "", "لاونج رُواء", "", emptyList()),
        ForYouField("callToAction", "نص توجيه مسح الكود", "Scan Prompt", "text", "", "", "امسح الكود لتصفّح قائمتنا الرقمية", "", emptyList()),
        ForYouField("wifiInfo", "شبكة الواي فاي وكلمة المرور (اختياري)", "Wi-Fi Network & Password", "text", "", "", "Wi-Fi: Ruwa_Guest | Pass: welcome2026", "", emptyList()),
        ForYouField("socialHandles", "حسابات التواصل للتاق والتقييم", "Social Handles", "text", "", "", "@ruwa.lounge — شاركنا لحظتك!", "", emptyList()),
        ForYouField("promoNote", "ملاحظة أو عرض خاص للطاولة", "Special Table Offer", "text", "", "", "احصل على خصم 10% عند تقييمنا على خرائط قوقل", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("ramadan_iftar_menu", "food", "إعلان إفطار / سحور رمضاني", "Ramadan Iftar / Suhoor Poster", "إعلان فاخر لبوفيهات ووجبات الإفطار والسحور الرمضاني للفنادق والمطاعم.", "Elegant Ramadan Iftar & Suhoor dining showcase poster for hotels and restaurants.", "3:4", "Warm luxury Ramadan hospitality poster combining atmospheric candlelight & brass accents with refined culinary typography, clear Iftar menu highlights, price per guest, and reservation hotline.", listOf(
        ForYouField("venueName", "اسم المطعم / الفندق", "Hotel / Restaurant", "text", "", "", "فندق قصر النخيل — مطعم الديوان", "", emptyList()),
        ForYouField("offerTitle", "عنوان العرض (إفطار / سحور)", "Offer Title", "text", "", "", "بوفيه الإفطار الرمضاني الفاخر", "", emptyList()),
        ForYouField("highlights", "أبرز الأصناف والمأكولات", "Menu Highlights", "textarea", "", "", "أوزي لحم بلدي • محطة شاورما ومشاوي حية • شوربات ومقبلات رمضانية • ركن القهوة العربية والكنافة الساخنة.", "", emptyList()),
        ForYouField("pricing", "السعر للشخص / الأطفال", "Price per Person", "text", "", "", "165 ر.س للكبار • 80 ر.س للأطفال", "", emptyList()),
        ForYouField("reservation", "رقم الحجز والموقع", "Reservation & Location", "text", "", "", "للحجز: 011-444-9900 — طريق العروبة", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "زخرفة عربية وإسلامية", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("bakery_sweets_catalog", "food", "بوستر مخبز وحلويات فاخرة", "Artisan Bakery & Sweets Poster", "تصميم راقٍ لعرض الكيك والحلويات الشرقية والغربية ومواعيد الطلب المسبق.", "Warm patisserie showcase poster for custom cakes, artisan sweets, and pre-order details.", "3:4", "Soft-lit artisan patisserie poster with sumptuous close-up pastry/cake photography, delicate serif & Arabic calligraphy, price list highlight, and WhatsApp pre-order footer.", listOf(
        ForYouField("bakeryName", "اسم المخبز / الحلواني", "Bakery / Patisserie Name", "text", "", "", "أوركيد للحلويات الفرنسية", "", emptyList()),
        ForYouField("featuredItems", "الأصناف المميزة والأسعار", "Signature Items & Prices", "textarea", "", "", "بوكس ماكرون فاخر (12 قطعة) — 85 ر.س
كيكة الفستق والورد (8 أشخاص) — 160 ر.س
تارت التوت الطازج — 135 ر.س", "", emptyList()),
        ForYouField("occasions", "المناسبات المتاحة", "Available For", "text", "", "", "أعياد الميلاد • التخرج • ضيافة الزيارات", "", emptyList()),
        ForYouField("orderLeadTime", "سياسة الطلب المسبق والتوصيل", "Pre-order & Delivery", "text", "", "", "الطلب قبل 24 ساعة — توصيل مبرد داخل المدينة", "", emptyList()),
        ForYouField("contact", "الواتساب وحساب الإنستغرام", "WhatsApp & Instagram", "text", "", "", "054-321-0099 | @orchid.patisserie", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "باستيل هادئ ودافئ", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("employee_id_badge", "business", "بطاقة تعريف موظف (ID Badge)", "Corporate Employee ID Badge", "بطاقة عمل احترافية للموظفين بالرقم الوظيفي والقسم وصلاحية البطاقة.", "Sleek vertical corporate employee ID pass with photo slot, role, department, and ID code.", "3:4", "Executive minimalist vertical corporate ID card design with top lanyard punch slot, clean geometric brand header, crisp portrait photo placeholder frame, employee name/title/ID, and bottom QR/barcode.", listOf(
        ForYouField("companyName", "اسم الشركة / المؤسسة", "Company Name", "text", "", "", "مجموعة ركيزة القابضة", "", emptyList()),
        ForYouField("employeeName", "اسم الموظف الكامل", "Employee Full Name", "text", "", "", "م. عمر عبدالرحمن السالم", "", emptyList()),
        ForYouField("jobTitle", "المسمى الوظيفي", "Job Title", "text", "", "", "مهندس معماري أول", "", emptyList()),
        ForYouField("department", "الإدارة / القسم", "Department", "text", "", "", "قطاع المشاريع والتطوير", "", emptyList()),
        ForYouField("empId", "الرقم الوظيفي", "Employee ID", "text", "", "", "EMP-0492", "", emptyList()),
        ForYouField("validity", "تاريخ الانتهاء / الصلاحية", "Valid Until", "text", "", "", "ديسمبر 2027", "", emptyList()),
        ForYouField("website", "الموقع أو هاتف الشركة", "Website / Phone", "text", "", "", "www.rakeezah.com", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("job_hiring_poster", "business", "إعلان وظيفة شاغرة (We’re Hiring)", "Job Vacancy Hiring Poster", "إعلان توظيف واضح واحترافي بالمسمى الوظيفي والمتطلبات والمزايا وطريقة التقديم.", "Modern recruitment poster highlighting role title, requirements, perks, and how to apply.", "3:4", "Sharp corporate recruitment graphic with bold \"نوظّف الآن / WE ARE HIRING\" headline, cleanly separated Requirements and Benefits columns, and clear email/QR application bar.", listOf(
        ForYouField("companyName", "اسم الشركة", "Company Name", "text", "", "", "شركة نبض للحلول السحابية", "", emptyList()),
        ForYouField("roleTitle", "المسمى الوظيفي المطلوب", "Open Position", "text", "", "", "مصمم واجهات وتجربة مستخدم (UI/UX Designer)", "", emptyList()),
        ForYouField("workTypeLocation", "نوع الدوام ومقر العمل", "Work Type & Location", "text", "", "", "دوام كامل — هجين (الرياض)", "", emptyList()),
        ForYouField("requirements", "أبرز المتطلبات والخبرات", "Key Requirements", "textarea", "", "", "• خبرة لا تقل عن 3 سنوات في تصميم التطبيقات
• إتقان Figma وأنظمة التصميم
• معرض أعمال قوي ومحدث", "", emptyList()),
        ForYouField("benefits", "المزايا المقدمة", "Benefits & Perks", "text", "", "", "راتب تنافسي • تأمين طبي VIP • بيئة عمل مرنة", "", emptyList()),
        ForYouField("applyMethod", "طريقة التقديم وآخر موعد", "How to Apply & Deadline", "text", "", "", "أرسل سيرتك إلى careers@nabd.io قبل 30 نوفمبر", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("pricing_table_card", "business", "جدول باقات وأسعار خدمات", "Service Packages & Pricing Board", "تصميم مقارنة 3 باقات (أساسية، احترافية، متقدمة) بأسعارها ومزاياها بوضوح تام.", "Clean 3-tier service pricing comparison card highlighting the recommended package.", "16:9", "Crisp landscape 3-column pricing table infographic card with elevated center \"Most Popular\" column, checkmarks for features, bold tabular prices, and clean contact CTA.", listOf(
        ForYouField("brandName", "اسم الشركة / الخدمة", "Brand / Service Name", "text", "", "", "وكالة أثر لإدارة حسابات السوشال ميديا", "", emptyList()),
        ForYouField("tier1", "الباقة الأولى (الاسم + السعر + المزايا)", "Basic Tier", "textarea", "", "", "الباقة الأساسية — 1,500 ر.س/شهرياً: 12 منشوراً + كتابة المحتوى + تقرير شهري", "", emptyList()),
        ForYouField("tier2", "الباقة الثانية — الأكثر طلباً", "Pro Tier (Recommended)", "textarea", "", "", "الباقة الاحترافية — 2,900 ر.س/شهرياً: 20 منشوراً + 6 ريلز + إدارة الإعلانات + تقارير أسبوعية", "", emptyList()),
        ForYouField("tier3", "الباقة الثالثة (المتقدمة)", "Enterprise Tier", "textarea", "", "", "باقة النمو الشامل — 4,800 ر.س/شهرياً: محتوى يومي + تصوير احترافي + مدير حساب خاص", "", emptyList()),
        ForYouField("contact", "وسيلة التواصل والحجز", "Contact Info", "text", "", "", "واتساب: 050-112-3344 | www.athar.sa", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("company_announcement", "business", "بيان أو إعلان رسمي لشركة", "Official Company Notice", "تصميم بيان رسمي للعملاء حول مواعيد الإجازات أو انتقال الفرع أو تحديثات الخدمة.", "Clean official corporate notice for holiday hours, branch relocation, or service updates.", "1:1", "Authoritative, minimal square corporate announcement card with clean letterhead header, high-legibility notice body, highlighted effective date box, and official company footer.", listOf(
        ForYouField("companyName", "اسم الشركة / الجهة", "Company / Entity", "text", "", "", "مؤسسة الرؤية التجارية", "", emptyList()),
        ForYouField("noticeTitle", "عنوان الإعلان / التنويه", "Notice Headline", "text", "", "", "تنويه هام حول أوقات العمل خلال الإجازة", "", emptyList()),
        ForYouField("body", "نص الإعلان الرسمي", "Official Notice Text", "textarea", "", "", "عملاءنا الكرام، نود إفادتكم بأن جميع فروعنا ستتوقف عن العمل يومي الجمعة والسبت، على أن يُستأنف الدوام صباح الأحد الساعة 9:00 صباحاً.", "", emptyList()),
        ForYouField("effectiveDate", "التاريخ / الرقم المرجعي", "Date / Reference No.", "text", "", "", "التاريخ: 15 نوفمبر 2026", "", emptyList()),
        ForYouField("supportInfo", "خدمة العملاء / الموقع", "Support Contact", "text", "", "", "خدمة العملاء: 92000-5566", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("voucher_gift_card", "business", "قسيمة شرائية / بطاقة هدية", "Luxury Gift Card & Voucher", "قسيمة هدية أو كوبون خصم فاخر للمتاجر والعيادات والصالونات والمطاعم.", "Tactile luxury gift voucher card with value, promo code, expiry, and brand embossing.", "16:9", "Horizontal luxury gift voucher card with metallic foil border, oversized crisp denomination value, dedicated \"To / From\" line, redemption code badge, and minimalist terms strip.", listOf(
        ForYouField("storeName", "اسم المتجر / العلامة", "Store / Brand Name", "text", "", "", "بوتيك مِسك للعطور الفاخرة", "", emptyList()),
        ForYouField("voucherValue", "قيمة القسيمة أو نسبة الخصم", "Value or Discount", "text", "", "", "500 ريال سعودي", "", emptyList()),
        ForYouField("recipient", "مُهداة إلى (اختياري)", "Recipient Name (Optional)", "text", "", "", "إهداء خاص لأغلى الناس", "", emptyList()),
        ForYouField("promoCode", "كود الخصم / رقم القسيمة", "Voucher / Promo Code", "text", "", "", "GIFT-2026-VIP", "", emptyList()),
        ForYouField("validityTerms", "الصلاحية وشروط الاستخدام", "Validity & Terms", "text", "", "", "صالحة لمدة 6 أشهر في جميع الفروع والمتجر الإلكتروني", "", emptyList()),
        ForYouField("website", "الموقع أو الفروع", "Website / Locations", "text", "", "", "www.miskboutique.com", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("shop_opening_hours", "business", "لوحة أوقات العمل للمحلات", "Business Opening Hours Sign", "لوحة أنيقة لباب المحل أو السوشال ميديا توضح أيام وساعات الدوام والإجازة.", "Crisp minimalist storefront and social opening-hours signboard.", "3:4", "Clean architectural portrait business hours sign with crisp tabular time alignment, refined minimalist border, clear closed-day notice, and phone/social footer.", listOf(
        ForYouField("shopName", "اسم المحل / العيادة / الشركة", "Business Name", "text", "", "", "استوديو قاف للتصوير", "", emptyList()),
        ForYouField("weekdaysHours", "أيام وساعات العمل الأساسية", "Main Working Days & Hours", "textarea", "", "", "السبت — الخميس: 9:00 صباحاً حتى 10:00 مساءً
الجمعة: 4:00 عصراً حتى 11:00 مساءً", "", emptyList()),
        ForYouField("closedNote", "يوم الإجازة أو فترة الصلاة (اختياري)", "Closed / Break Note", "text", "", "", "مفتوح طوال أيام الأسبوع لخدمتكم", "", emptyList()),
        ForYouField("phoneAddress", "الهاتف والعنوان", "Phone & Address", "text", "", "", "050-777-8899 • جدة — حي الروضة", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("real_estate_listing", "business", "إعلان عقاري (للبيع / للإيجار)", "Real Estate Property Listing", "بوستر عقاري احترافي للفلل والشقق والأراضي بالمساحة والغرف والسعر والموقع.", "Architectural real-estate listing card with specs, price, neighborhood, and broker contact.", "3:4", "Upscale architectural real-estate marketing poster with luxury villa/apartment photography, crisp icon-backed specs strip (area, beds, baths), bold price tag, and licensed brokerage footer.", listOf(
        ForYouField("offerType", "نوع العرض والعقار", "Listing & Property Type", "text", "", "", "فيلا مودرن فاخرة للبيع", "", emptyList()),
        ForYouField("location", "المدينة والحي", "City & District", "text", "", "", "الرياض — حي الملقا", "", emptyList()),
        ForYouField("specs", "المساحة وعدد الغرف والمرافق", "Area, Bedrooms & Specs", "text", "", "", "المساحة 450 م² • 5 غرف نوم ماستر • مصعد • مسبح خاص", "", emptyList()),
        ForYouField("price", "السعر المطلوب", "Asking Price", "text", "", "", "3,850,000 ريال سعودي", "", emptyList()),
        ForYouField("features", "أبرز المميزات والضمانات", "Key Features", "textarea", "", "", "تكييف مخفي بالكامل • نظام منزل ذكي • مطبخ ألماني راكب • ضمان 10 سنوات على الهيكل الإنشائي.", "", emptyList()),
        ForYouField("agencyName", "اسم المكتب العقاري ورقم الترخيص", "Brokerage & License No.", "text", "", "", "مكتب دارك العقاري — ترخيص فال 120004567", "", emptyList()),
        ForYouField("phone", "رقم التواصل المباشر", "Contact Phone", "text", "", "", "055-900-8877", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("podcast_cover", "social", "غلاف بودكاست احترافي", "Podcast Cover Art", "غلاف مربع (1:1) ملفت للبودكاست مناسب لمنصات أبل وسبوتيفاي ويوتيوب.", "Bold square 1:1 podcast cover art legible even at small thumbnail sizes.", "1:1", "Striking square 1:1 podcast album cover designed for instant legibility at thumbnail scale, bold modern Arabic/English title lockup, evocative acoustic/editorial visual metaphor.", listOf(
        ForYouField("podcastTitle", "اسم البودكاست", "Podcast Name", "text", "", "", "بودكاست زاوية أخرى", "", emptyList()),
        ForYouField("hostName", "اسم المقدم / المقدمين", "Host Name(s)", "text", "", "", "مع عبدالله الشريف", "", emptyList()),
        ForYouField("topic", "موضوع وفكرة البودكاست", "Theme / Topic", "textarea", "", "", "حوارات عميقة حول ريادة الأعمال، التقنية، وبناء المنتجات الرقمية في العالم العربي.", "", emptyList()),
        ForYouField("seasonTag", "وسم إضافي (الموسم / أسبوعي)", "Badge / Season", "text", "", "", "الموسم الثالث", "", emptyList()),
        ForYouField("visualConcept", "العنصر البصري المفضل", "Visual Symbol", "text", "", "", "ميكروفون استوديو بأمواج صوتية هندسية", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("book_ebook_cover", "social", "غلاف كتاب / كتاب إلكتروني", "Book & E-Book Cover", "غلاف كتاب احترافي بالعنوان الرئيسي والفرعي واسم المؤلف ودار النشر.", "Editorial book & e-book front cover with compelling title typography and conceptual artwork.", "3:4", "Bestseller-caliber vertical book cover design with iconic conceptual editorial artwork, authoritative title typography hierarchy, subtitle, author name at bottom, and publisher colophon.", listOf(
        ForYouField("bookTitle", "عنوان الكتاب الرئيسي", "Book Title", "text", "", "", "هندسة التركيز العميق", "", emptyList()),
        ForYouField("subtitle", "العنوان الفرعي (اختياري)", "Subtitle", "text", "", "", "دليل عملي لبناء عادات الإنجاز في عصر التشتت", "", emptyList()),
        ForYouField("authorName", "اسم المؤلف", "Author Name", "text", "", "", "د. خالد بن منصور", "", emptyList()),
        ForYouField("genre", "تصنيف الكتاب", "Genre", "text", "", "", "تطوير الذات والإنتاجية", "", emptyList()),
        ForYouField("publisher", "دار النشر (اختياري)", "Publisher", "text", "", "", "دار المعرفة للنشر", "", emptyList()),
        ForYouField("coverIdea", "الفكرة البصرية للغلاف", "Visual Concept", "textarea", "", "", "بوصلة ذهبية دقيقة وسط خطوط هندسية هادئة ترمز للوضوح والانضباط.", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("quote_typography_post", "social", "تصميم حكمة / اقتباس ملهم", "Editorial Quote Card", "بطاقة اقتباس أو فائدة بتايبوغرافي عربي وإنجليزي راقٍ جاهزة للنشر.", "Refined typographic quote card with generous whitespace and subtle signature mark.", "1:1", "Minimalist museum-grade typographic quote graphic with expressive Arabic/English calligraphy, refined quotation mark accent, subtle paper grain, and clean author & handle credit.", listOf(
        ForYouField("quoteText", "نص الاقتباس أو الحكمة", "Quote Text", "textarea", "", "", "«البساطة ليست غياب التفاصيل، بل حضور التفاصيل الصحيحة في مكانها الدقيق.»", "", emptyList()),
        ForYouField("author", "اسم القائل / المصدر", "Author / Source", "text", "", "", "حكمة في التصميم", "", emptyList()),
        ForYouField("handle", "حسابك أو توقيعك بالأسفل", "Your Handle / Brand", "text", "", "", "@naje.studio", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("live_stream_announcement", "social", "إعلان بث مباشر / ويبينار", "Live Stream / Webinar Promo", "بوستر إعلاني للقاءات المباشرة والندوات الأونلاين بالمحاور والمقدمين والتوقيت.", "Engaging webinar and live-stream announcement graphic with host, guest, topics, and time.", "16:9", "High-impact landscape webinar/livestream banner with crisp \"بث مباشر / LIVE\" badge, clear host & guest frames, structured topic bullets, and bold date/time/platform bar.", listOf(
        ForYouField("title", "عنوان البث / الندوة", "Webinar / Stream Title", "text", "", "", "كيف تبني منتجك الرقمي الأول باستخدام الذكاء الاصطناعي؟", "", emptyList()),
        ForYouField("hostsGuests", "اسم المقدم والضيف", "Host & Guest Names", "text", "", "", "تقديم: م. أحمد نور | الضيف: أ. سامي العتيبي", "", emptyList()),
        ForYouField("topics", "محاور اللقاء الرئيسية", "Key Talking Points", "textarea", "", "", "• اختيار الفكرة الرابحة
• بناء النموذج الأولي خلال أيام
• استراتيجية الإطلاق وجذب أول 1000 عميل", "", emptyList()),
        ForYouField("dateTime", "التاريخ والساعة والتوقيت", "Date, Time & Timezone", "text", "", "", "الثلاثاء 25 نوفمبر — الساعة 9:00 مساءً بتوقيت مكة", "", emptyList()),
        ForYouField("platform", "منصة البث / رابط الحضور", "Platform / Link", "text", "", "", "مباشر على YouTube و X Spaces", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("giveaway_contest_post", "social", "بوستر مسابقة وسحب جوائز", "Giveaway & Contest Poster", "تصميم حماسي لمسابقات السوشال ميديا يعرض الجائزة وشروط المشاركة وموعد السحب.", "Eye-catching social media giveaway poster with prize hero, numbered entry rules, and draw date.", "1:1", "Vibrant yet clean square giveaway contest poster featuring prized hero product/gift box visual, crisp numbered 1-2-3 entry steps, and bold draw announcement date.", listOf(
        ForYouField("accountName", "اسم المتجر / الحساب المنظم", "Host Account / Store", "text", "", "", "متجر تِك زون للإلكترونيات", "", emptyList()),
        ForYouField("prize", "الجائزة / الجوائز المقدمة", "Prize(s)", "text", "", "", "جهاز iPad Pro أحدث إصدار + 3 قسائم شرائية", "", emptyList()),
        ForYouField("rules", "شروط المشاركة (مرقّمة)", "Entry Rules", "textarea", "", "", "1. متابعة الحساب
2. إعجاب ومشاركة المنشور
3. منشن لصديقين في التعليقات", "", emptyList()),
        ForYouField("drawDate", "موعد السحب وإعلان الفائز", "Draw Date", "text", "", "", "الجمعة 10 ديسمبر الساعة 10 مساءً", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("medical_clinic_post", "services", "إعلان عيادة طبية / طبيب", "Medical Clinic & Doctor Ad", "بوستر طبي موثوق للعيادات والأطباء يشمل التخصص والخدمات والعرض وأرقام الحجز.", "Clean, reassuring healthcare clinic ad with doctor credentials, treatments, and booking phone.", "3:4", "Trustworthy, pristine clinical poster with soft bright medical aesthetics, crisp specialty typography, clean checklist of treatments, and prominent appointment booking bar.", listOf(
        ForYouField("clinicName", "اسم العيادة / المركز الطبي", "Clinic / Medical Center", "text", "", "", "عيادات إشراقة لطب وتجميل الأسنان", "", emptyList()),
        ForYouField("doctorName", "اسم الطبيب والتخصص", "Doctor Name & Specialty", "text", "", "", "د. رنا المنصور — أخصائية تقويم وتجميل الأسنان", "", emptyList()),
        ForYouField("services", "الخدمات والعرض الطبي", "Services & Offer", "textarea", "", "", "تنظيف وتلميع الأسنان + كشف شامل + أشعة بانوراما بـ 199 ريال فقط
تبييض بالليزر • ابتسامة هوليود • تقويم شفاف", "", emptyList()),
        ForYouField("hoursAddress", "العنوان وساعات العمل", "Address & Hours", "text", "", "", "الرياض — طريق التحلية | السبت–الخميس 10 ص–10 م", "", emptyList()),
        ForYouField("bookingPhone", "رقم الحجز والواتساب", "Booking Phone", "text", "", "", "92000-7788 | واتساب: 055-667-7889", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("gym_fitness_poster", "services", "إعلان نادي رياضي / مدرب شخصي", "Gym & Personal Trainer Poster", "تصميم قوي وحماسي لاشتراكات النوادي الرياضية وبرامج التدريب والتغذية.", "High-energy athletic gym or coaching promo with subscription plans and transformation focus.", "3:4", "Bold, sculpted dark-studio fitness poster with dramatic rim-lit gym atmosphere, razor-sharp bold typography, clear membership pricing boxes, and strong join-now CTA.", listOf(
        ForYouField("gymName", "اسم النادي / الكابتن", "Gym / Coach Name", "text", "", "", "نادي فورس للياقة — Force Gym", "", emptyList()),
        ForYouField("headline", "العنوان التحفيزي / العرض", "Promo Headline", "text", "", "", "ابدأ تحوّلك الآن — خصم 40% على الاشتراك السنوي", "", emptyList()),
        ForYouField("packages", "الباقات والخدمات المتوفرة", "Plans & Amenities", "textarea", "", "", "• صالة حديد وكارديو متكاملة
• حصص جماعية يومية وساونا
• قياس InBody مجاني + خطة تدريبية
الاشتراك 3 شهور: 699 ر.س | سنوي: 1,899 ر.س", "", emptyList()),
        ForYouField("locationPhone", "الموقع ورقم التسجيل", "Location & Phone", "text", "", "", "حي النرجس • 050-334-5566", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("salon_beauty_card", "services", "إعلان صالون تجميل / سبا", "Beauty Salon & Spa Menu", "بطاقة ناعمة وراقية لخدمات وعروض صالونات التجميل والعناية والسبا.", "Refined luxury beauty salon & spa service offer poster with serene pastel elegance.", "3:4", "Serene luxury beauty spa & salon editorial poster with soft champagne/ivory textures, botanical silk aesthetics, refined pricing typography, and booking footer.", listOf(
        ForYouField("salonName", "اسم الصالون / السبا", "Salon / Spa Name", "text", "", "", "لاڤندر بيوتي لاونج وسبا", "", emptyList()),
        ForYouField("servicesPrices", "الخدمات والباقات والأسعار", "Services & Prices", "textarea", "", "", "باقة الدلال المتكاملة (مانيكير + باديكير + مساج استرخائي) — 280 ر.س
عناية بالشعر بالبروتين العضوي — خصم 25%
مكياج سهرة احترافي — 350 ر.س", "", emptyList()),
        ForYouField("hoursLocation", "العنوان وأوقات الاستقبال", "Location & Hours", "text", "", "", "حي حطين — يومياً من 1 ظهراً حتى 10 مساءً", "", emptyList()),
        ForYouField("booking", "رقم الحجز والإنستغرام", "Booking & Instagram", "text", "", "", "053-222-4455 | @lavender.spa", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "باستيل هادئ ودافئ", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("travel_tourism_package", "services", "بوستر عرض سياحي وسفر", "Travel & Tourism Package", "بوستر جذاب للرحلات والبرامج السياحية بالوجهة وعدد الأيام والسعر وما يشمله.", "Scenic travel agency package poster featuring destination photography, nights, inclusions, and price.", "3:4", "Magazine-grade travel agency poster with breathtaking destination vista, clean translucent info card listing nights/hotel/flights, bold per-person price badge, and WhatsApp booking strip.", listOf(
        ForYouField("agencyName", "اسم شركة السياحة", "Travel Agency", "text", "", "", "أجنحة العالم للسفر والسياحة", "", emptyList()),
        ForYouField("destination", "الوجهة السياحية", "Destination", "text", "", "", "سويسرا وإيطاليا — رحلة الألب الساحرة", "", emptyList()),
        ForYouField("duration", "مدة الرحلة (أيام / ليالي)", "Duration", "text", "", "", "8 أيام / 7 ليالي", "", emptyList()),
        ForYouField("price", "السعر للشخص", "Price Per Person", "text", "", "", "ابتداءً من 5,490 ر.س", "", emptyList()),
        ForYouField("inclusions", "ما يشمله البرنامج", "Package Inclusions", "textarea", "", "", "• تذاكر طيران دولي ذهاب وعودة
• إقامة في فنادق 5 نجوم مع الإفطار
• استقبال وتوديع وجولات سياحية يومية", "", emptyList()),
        ForYouField("datesContact", "تواريخ الرحلات ورقم الحجز", "Dates & Booking Phone", "text", "", "", "رحلات أسبوعية طوال الصيف | للحجز: 92000-3311", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "عصري بسيط وأنيق", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أزرق تقني وفضي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("car_wash_workshop_ad", "services", "إعلان عناية سيارات / مركز صيانة", "Auto Detailing & Workshop Ad", "إعلان قوي لمراكز العناية بالسيارات والنانو سيراميك والتظليل ومعارض السيارات.", "Sleek automotive detailing, tinting, or showroom advertisement with service packages.", "3:4", "High-gloss studio automotive commercial poster with sleek luxury car reflections, dramatic metallic lighting, crisp package breakdown, warranty badge, and booking phone.", listOf(
        ForYouField("centerName", "اسم المركز / المعرض", "Center / Showroom Name", "text", "", "", "شيلد برو للعناية الفائقة بالسيارات", "", emptyList()),
        ForYouField("offerTitle", "عنوان العرض أو الخدمة", "Main Offer / Service", "text", "", "", "باقة الحماية الشاملة: PPF + نانو سيراميك + تظليل حراري", "", emptyList()),
        ForYouField("details", "التفاصيل والأسعار والضمان", "Details, Price & Warranty", "textarea", "", "", "• أفلام حماية أمريكية أصلية بضمان 10 سنوات
• تلميع داخلي وخارجي مجاني
• عرض الصيف: 4,900 ر.س بدلاً من 6,500 ر.س", "", emptyList()),
        ForYouField("locationPhone", "الموقع ورقم التواصل", "Location & Phone", "text", "", "", "طريق خريص — 050-665-4433", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "تحريري جريء ومعاصر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("event_vip_ticket", "print", "تذكرة دخول حفل / فعالية VIP", "VIP Event Entry Ticket", "تصميم تذكرة دخول احترافية بجزأين (القسيمة + الباركود) برقم المقعد والبوابة.", "Horizontal perforated event ticket with VIP stub, gate, seat, date, and barcode strip.", "16:9", "Ultra-sleek horizontal physical event ticket design with dotted tear-off stub on one end, metallic foil VIP badge, crisp event typography, gate/row/seat table, and vertical barcode.", listOf(
        ForYouField("eventName", "اسم الفعالية / الحفل", "Event Name", "text", "", "", "ليلة الإبداع والفن الرقمي 2026", "", emptyList()),
        ForYouField("ticketTier", "فئة التذكرة (VIP / بلاتيني / عادي)", "Ticket Tier", "text", "", "", "VIP — كبار الشخصيات", "", emptyList()),
        ForYouField("dateTime", "اليوم والتاريخ والوقت", "Date & Time", "text", "", "", "الجمعة 4 ديسمبر 2026 | تفتح الأبواب 7:00 م", "", emptyList()),
        ForYouField("venue", "المكان / المسرح", "Venue / Hall", "text", "", "", "مسرح بوليفارد — البوابة الشمالية", "", emptyList()),
        ForYouField("gateSeat", "البوابة والصف والمقعد", "Gate, Row & Seat", "text", "", "", "بوابة A • صف 02 • مقعد 14", "", emptyList()),
        ForYouField("priceSerial", "السعر والرقم التسلسلي", "Price & Serial No.", "text", "", "", "350 ر.س | #VIP-00482", "", emptyList()),
        ForYouField("organizer", "الجهة المنظمة", "Organizer", "text", "", "", "تنظيم: إيفنت برو", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "كحلي ملكي وذهبي", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("product_packaging_label", "print", "ملصق تغليف منتج (Product Label)", "Product Packaging Label", "تصميم ستيكر وملصق احترافي لمنتجات العسل والقهوة والعطور والمستحضرات.", "Print-ready artisan product label sticker for honey, coffee, perfume, or skincare jars.", "4:3", "Flat print-ready artisan product packaging label design with balanced brand lockup, clear product title, net weight, ingredients note, botanical or geometric framing, ready for die-cut printing.", listOf(
        ForYouField("brandName", "اسم العلامة التجارية", "Brand Name", "text", "", "", "مناحل جبال السراة", "", emptyList()),
        ForYouField("productName", "اسم المنتج ونوعه", "Product Name & Variant", "text", "", "", "عسل سدر جبلي ملكي فاخر", "", emptyList()),
        ForYouField("claim", "العبارة المميزة / الجودة", "Quality Claim", "text", "", "", "طبيعي 100% — مفحوص مخبرياً", "", emptyList()),
        ForYouField("netWeight", "الوزن الصافي / الحجم", "Net Weight / Volume", "text", "", "", "الوزن الصافي: 500 جم", "", emptyList()),
        ForYouField("ingredientsOrigin", "المنشأ والمكونات والحفظ", "Origin & Storage", "textarea", "", "", "منتج طبيعي من مرتفعات الجنوب • يُحفظ في مكان بارد وجاف بعيداً عن أشعة الشمس المباشرة.", "", emptyList()),
        ForYouField("contact", "الموقع / التواصل", "Website / Contact", "text", "", "", "www.saraahoney.sa", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("thank_you_order_card", "print", "بطاقة شكر داخل طلب المتجر", "E-Commerce Order Thank-You Card", "بطاقة مطبوعة توضع داخل طرد العميل مع رسالة شكر وكود خصم للطلب القادم.", "Warm unboxing thank-you card tucked inside store shipments with repeat-order coupon.", "4:3", "Tactile boutique unboxing thank-you card printed on thick matte paper, warm personal headline, clean discount code coupon box, social handle icons, and refined minimalist charm.", listOf(
        ForYouField("storeName", "اسم المتجر", "Store Name", "text", "", "", "متجر لُجين للإكسسوارات", "", emptyList()),
        ForYouField("headline", "عنوان البطاقة", "Card Headline", "text", "", "", "شكراً لدعمك واختيارك لنا!", "", emptyList()),
        ForYouField("message", "رسالة الشكر للعميل", "Thank-You Message", "textarea", "", "", "تم تجهيز طلبك بكل حب وعناية، نتمنى أن ينال إعجابك! يسعدنا جداً مشاركتنا رأيك وتقييمك.", "", emptyList()),
        ForYouField("couponCode", "كود خصم الطلب القادم", "Next Order Promo Code", "text", "", "", "استخدم كود THANK15 لخصم 15% على طلبك القادم", "", emptyList()),
        ForYouField("socials", "حسابات التواصل وخدمة العملاء", "Social & Support", "text", "", "", "@lujain.store | واتساب: 055-101-2020", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "فني دافئ وناعم", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "باستيل هادئ ودافئ", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("wedding_program_welcome", "print", "لوحة ترحيب / برنامج فعالية", "Event Welcome Sign & Program", "لوحة استاند ترحيبية لمدخل القاعة أو برنامج فقرات الحفل والمناسبة.", "Large-format vertical welcome easel sign or event schedule program board.", "3:4", "Elegant vertical welcome easel board designed for event entrance display, graceful arched composition, refined serif/calligraphy welcome headline, clean timeline schedule, generous breathing space.", listOf(
        ForYouField("welcomeHeader", "عبارة الترحيب الرئيسية", "Welcome Headline", "text", "", "", "أهلاً وسهلاً بضيوفنا الكرام", "", emptyList()),
        ForYouField("occasionName", "اسم المناسبة أو أصحاب الحفل", "Event / Couple Name", "text", "", "", "حفل افتتاح معرض الفن المعاصر", "", emptyList()),
        ForYouField("date", "التاريخ", "Date", "text", "", "", "22 نوفمبر 2026", "", emptyList()),
        ForYouField("schedule", "فقرات البرنامج وتوقيتها (اختياري)", "Program Timeline (Optional)", "textarea", "", "", "7:00 م — الاستقبال والضيافة
7:45 م — الكلمة الافتتاحية
8:30 م — جولة المعرض
9:30 م — العشاء والتكريم", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "كلاسيكي ملكي فاخر", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "عاجي وفحمي داكن", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
    ForYouTemplate("cv_infographic_card", "print", "بطاقة بورتفوليو / سيرة مختصرة", "One-Page Profile / Mini CV Card", "بطاقة تعريفية بصرية شاملة بالمهارات والخبرات ومعلومات التواصل للمستقلين والمهنيين.", "Sleek one-page executive bio & visual portfolio summary card for professionals.", "3:4", "Swiss editorial one-page professional profile card with clean two-column layout, portrait circle placeholder, crisp skills matrix, concise experience timeline, and structured contact footer.", listOf(
        ForYouField("fullName", "الاسم الكامل", "Full Name", "text", "", "", "م. عمر الشريف", "", emptyList()),
        ForYouField("headlineRole", "المسمى المهني / التخصص", "Professional Title", "text", "", "", "مطور منتجات ومصمم أنظمة رقمية", "", emptyList()),
        ForYouField("bio", "نبذة تعريفية قصيرة", "Short Bio", "textarea", "", "", "خبرة 6 سنوات في بناء تطبيقات الويب وتصميم الهويات الرقمية للشركات الناشئة في الشرق الأوسط.", "", emptyList()),
        ForYouField("skills", "أبرز المهارات (مفصولة بفاصلة)", "Core Skills", "text", "", "", "UI/UX • TypeScript • React • Brand Systems • Product Strategy", "", emptyList()),
        ForYouField("experience", "أهم الخبرات والمؤهل العلمي", "Key Experience & Education", "textarea", "", "", "• قائد تصميم المنتجات — استوديو أفق (2023–الآن)
• بكالوريوس هندسة البرمجيات — مرتبة الشرف", "", emptyList()),
        ForYouField("contact", "البريد، الهاتف، والموقع/لينكدإن", "Email, Phone & Portfolio", "text", "", "", "omar@domain.com | 050-000-9988 | linkedin.com/in/omar", "", emptyList()),
        ForYouField("visualStyle", "أسلوب التصميم العام", "Visual Style", "select", "", "", "رسمي مؤسسي حاد", "Modern Minimal", listOf(ForYouOption("royal_classic", "كلاسيكي ملكي فاخر", "Royal Classic"), ForYouOption("modern_minimal", "عصري بسيط وأنيق", "Modern Minimal"), ForYouOption("islamic_ornate", "زخرفة عربية وإسلامية", "Arabic Ornate"), ForYouOption("corporate_clean", "رسمي مؤسسي حاد", "Corporate Clean"), ForYouOption("editorial_bold", "تحريري جريء ومعاصر", "Bold Editorial"), ForYouOption("warm_artistic", "فني دافئ وناعم", "Warm Artistic"))),
        ForYouField("colorPalette", "لوحة الألوان المفضلة", "Color Palette", "select", "", "", "أبيض وأسود تحريري", "Royal Navy & Gold", listOf(ForYouOption("gold_navy", "كحلي ملكي وذهبي", "Royal Navy & Gold"), ForYouOption("emerald_gold", "أخضر زمردي وذهبي", "Emerald & Gold"), ForYouOption("ivory_charcoal", "عاجي وفحمي داكن", "Ivory & Charcoal"), ForYouOption("burgundy_cream", "عنابي وكريمي فاخر", "Burgundy & Cream"), ForYouOption("mono_black_white", "أبيض وأسود تحريري", "Editorial Mono"), ForYouOption("pastel_warm", "باستيل هادئ ودافئ", "Soft Warm Pastel"), ForYouOption("cobalt_silver", "أزرق تقني وفضي", "Tech Cobalt & Silver"), ForYouOption("terracotta_sand", "رملي وتيراكوتا", "Sand & Terracotta"))),
        ForYouField("extraNotes", "تفاصيل أو عناصر إضافية (ختم، شعار، زخرفة...)", "Extra Visual Details (seal, emblem, motif...)", "textarea", "مثال: إضافة ختم ذهبي بارز، إطار هندسي ناعم، أو مساحة لصورة شخصية...", "e.g., Add embossed gold seal, geometric border, or portrait frame...", "", "", emptyList()),
    )),
)

fun forYouTemplate(id: String?): ForYouTemplate? = FOR_YOU_TEMPLATES.firstOrNull { it.id == id }

/** Exact port of buildForYouPrompt (naje-qv forYouTemplates.ts): same line order and wording. */
fun buildForYouPrompt(template: ForYouTemplate, values: Map<String, String>, english: Boolean): String {
    val lines = mutableListOf<String>()
    lines.add("DESIGN TYPE: ${template.nameEn} (${template.nameAr})")
    lines.add("ART DIRECTION BASELINE: ${template.designBriefEn}")
    lines.add("")
    lines.add("EXACT CONTENT & FIELDS PROVIDED BY THE USER (MUST INCLUDE EVERY SINGLE FILLED FIELD ACCURATELY IN ITS ORIGINAL LANGUAGE — ZERO OMISSIONS, ZERO TYPOS):")
    for (field in template.fields) {
        val rawVal = values[field.id]?.trim().orEmpty()
        if (rawVal.isEmpty()) continue
        var displayVal = rawVal
        if (field.type == "select" && field.options.isNotEmpty()) {
            val opt = field.options.firstOrNull { it.value == rawVal || it.labelAr == rawVal || it.labelEn == rawVal }
            if (opt != null) displayVal = "${opt.labelEn} (${opt.labelAr})"
        }
        val label = if (!english) "${field.labelAr} (${field.labelEn})" else field.labelEn
        lines.add("- $label: $displayVal")
    }
    return lines.joinToString("\n")
}

// ---- UI: port of naje-qv src/components/creatively/ForYouStudioPanel.tsx ----


/** Small pill chip styled like the website ForYou panel: active = zinc-900/white, inactive = zinc-50 + zinc-200 border. */
@Composable
private fun ForYouChip(label: String, active: Boolean, dark: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) (if (dark) Color.White else CreativeTw.Zinc900) else (if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc50),
        border = BorderStroke(1.dp, if (active) Color.Transparent else (if (dark) CreativeTw.Zinc700 else CreativeTw.Zinc200)),
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            color = if (active) (if (dark) CreativeTw.Zinc900 else Color.White) else (if (dark) CreativeTw.Zinc300 else CreativeTw.Zinc700),
            maxLines = 1,
        )
    }
}

/**
 * «من أجلك» selector + form — 1:1 port of ForYouStudioPanel.tsx:
 * heart header + prev/next category chevrons, category chips, template chips, then the template's fields.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ForYouStudioSection(
    dark: Boolean,
    category: String,
    onCategory: (String) -> Unit,
    templateId: String?,
    onTemplate: (String?) -> Unit,
    values: SnapshotStateMap<String, String>,
) {
    val ink = if (dark) Color.White else CreativeTw.Zinc950
    val muted = if (dark) CreativeTw.Zinc400 else CreativeTw.Zinc600
    val border = if (dark) CreativeTw.Zinc800 else CreativeTw.Zinc200
    val cats = FOR_YOU_CATEGORIES
    val templates = FOR_YOU_TEMPLATES.filter { it.category == category }
    val activeTemplate = forYouTemplate(templateId)

    Column(Modifier.fillMaxWidth()) {
        // Header: heart + title + prev/next chevrons (website selector strip)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FavoriteBorder, null, Modifier.size(16.dp), tint = ink)
            Text(
                if (Lang.en) "Pick a design type" else "اختر نوع التصميم",
                Modifier.padding(start = 6.dp).weight(1f),
                color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = {
                val i = cats.indexOfFirst { it.id == category }.let { if (it < 0) 0 else it }
                onCategory(cats[(i - 1 + cats.size) % cats.size].id)
            }, Modifier.size(28.dp)) {
                Icon(Icons.Outlined.ChevronLeft, null, Modifier.size(16.dp), tint = muted)
            }
            IconButton(onClick = {
                val i = cats.indexOfFirst { it.id == category }.let { if (it < 0) 0 else it }
                onCategory(cats[(i + 1) % cats.size].id)
            }, Modifier.size(28.dp)) {
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = muted)
            }
        }

        // Category chips
        Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.forEach { c ->
                ForYouChip(if (Lang.en) c.labelEn else c.labelAr, c.id == category, dark) {
                    onCategory(c.id)
                    onTemplate(null)
                }
            }
        }

        // Template chips for the selected category
        Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            templates.forEach { t ->
                ForYouChip(if (Lang.en) t.nameEn else t.nameAr, t.id == templateId, dark) {
                    onTemplate(if (t.id == templateId) null else t.id)
                }
            }
        }

        // Fields form for the active template
        if (activeTemplate != null) {
            Text(
                if (Lang.en) activeTemplate.descEn else activeTemplate.descAr,
                Modifier.padding(top = 10.dp),
                color = muted, fontSize = 11.sp,
            )
            activeTemplate.fields.forEach { f ->
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text(
                        if (Lang.en) f.labelEn else f.labelAr,
                        color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    )
                    when (f.type) {
                        "select" -> {
                            FlowRow(
                                Modifier.padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                f.options.forEach { o ->
                                    ForYouChip(if (Lang.en) o.labelEn else o.labelAr, values[f.id] == o.value, dark) {
                                        values[f.id] = o.value
                                    }
                                }
                            }
                        }
                        "textarea" -> {
                            OutlinedTextField(
                                values[f.id].orEmpty(),
                                { values[f.id] = it },
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                placeholder = { Text(if (Lang.en) f.placeholderEn else f.placeholderAr, fontSize = 12.sp) },
                                minLines = 3,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ink,
                                    unfocusedBorderColor = border,
                                    focusedTextColor = ink,
                                    unfocusedTextColor = ink,
                                ),
                            )
                        }
                        else -> {
                            OutlinedTextField(
                                values[f.id].orEmpty(),
                                { values[f.id] = it },
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                placeholder = { Text(if (Lang.en) f.placeholderEn else f.placeholderAr, fontSize = 12.sp) },
                                supportingText = {
                                    val ex = if (Lang.en) f.exampleEn else f.exampleAr
                                    if (ex.isNotBlank()) Text(ex, fontSize = 10.sp, color = muted)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ink,
                                    unfocusedBorderColor = border,
                                    focusedTextColor = ink,
                                    unfocusedTextColor = ink,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
