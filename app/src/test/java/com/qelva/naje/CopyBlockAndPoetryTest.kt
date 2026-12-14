package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CopyBlockAndPoetryTest {

    private val motherPoemWithStars = """
        أمّي يا جنّةَ الدّنيا ومأوايا *** ويا من حبُّها قد صاغ دنيايا
        لو طفتُ في الأرضِ أرجو مثلَ رحمتِها *** ما كنتُ ألقى سواها في حنايايا
        في عينِها النّورُ يهدي كلَّ تائهةٍ *** وفي يديها أماني حين ألقايا
        يا ربِّ باركْ لها في عمرِها أبداً *** واجعل رضاها دليلي نحو مَثوايا
    """.trimIndent()

    // ── A. Copy-block parser ─────────────────────────────────────────────────────────────

    @Test fun labelOnlyBlockIsEmptyAndNeverLeaksMetadataIntoBody() {
        val parsed = parseCopyBlock("label: قصيدة الأم")
        assertEquals("قصيدة الأم", parsed.label)
        assertNull(parsed.title)
        assertNull(parsed.subtitle)
        assertEquals("", parsed.body)
        assertTrue(parsed.isEmpty)
        assertNull(parseWritingBlock("label: قصيدة الأم"))
    }

    @Test fun labelFollowedByPoemStripsLabelAndPreservesPoem() {
        val raw = "label: قصيدة\n$motherPoemWithStars"
        val parsed = parseCopyBlock(raw)
        assertEquals("قصيدة", parsed.label)
        assertNull(parsed.title)
        assertFalse(parsed.isEmpty)
        assertFalse(parsed.body.contains("label:"))
        assertEquals(motherPoemWithStars, parsed.body)

        val writing = parseWritingBlock(raw)
        assertNotNull(writing)
        assertEquals("قصيدة", writing?.label)
        assertEquals(motherPoemWithStars, writing?.body)
    }

    @Test fun supportsMetadataVariantsFullWidthColonAndArabicKeys() {
        val parsed1 = parseCopyBlock("Label：منشور\ntitle: افتتاح المحل\nsubtitle: انستغرام\n\nأهلاً بكم في الافتتاح!")
        assertEquals("منشور", parsed1.label)
        assertEquals("افتتاح المحل", parsed1.title)
        assertEquals("انستغرام", parsed1.subtitle)
        assertEquals("أهلاً بكم في الافتتاح!", parsed1.body)

        val parsed2 = parseCopyBlock("النوع: بريد إلكتروني\nالموضوع: طلب إجازة\nالسلام عليكم")
        assertEquals("بريد إلكتروني", parsed2.label)
        assertNull(parsed2.title)
        assertEquals("الموضوع: طلب إجازة\nالسلام عليكم", parsed2.body)

        val parsed3 = parseCopyBlock("التصنيف: قصيدة\n\n$motherPoemWithStars")
        assertEquals("قصيدة", parsed3.label)
        assertEquals(motherPoemWithStars, parsed3.body)
    }

    @Test fun supportsBareKnownLabelsAndYamlFrontmatter() {
        val bareOnly = parseCopyBlock("الكتابة")
        assertEquals("الكتابة", bareOnly.label)
        assertTrue(bareOnly.isEmpty)

        val bareWithBody = parseCopyBlock("Writing\n\nDear team,\nHere is the update.")
        assertEquals("Writing", bareWithBody.label)
        assertEquals("Dear team,\nHere is the update.", bareWithBody.body)

        val frontmatter = parseCopyBlock("---\nlabel: قصيدة\ntitle: قصيدة الأم\n---\n$motherPoemWithStars")
        assertEquals("قصيدة", frontmatter.label)
        assertEquals("قصيدة الأم", frontmatter.title)
        assertEquals(motherPoemWithStars, frontmatter.body)
    }

    @Test fun parsesJsonCopyBlocksIncludingEmptyBodyAndNullSafety() {
        val emptyJson = parseCopyBlock("""{"label":"الكتابة","title":"قصيدة الأم"}""")
        assertEquals("الكتابة", emptyJson.label)
        assertEquals("قصيدة الأم", emptyJson.title)
        assertTrue(emptyJson.isEmpty)

        val nullBody = parseCopyBlock("""{"label":"الكتابة","body":null}""")
        assertEquals("الكتابة", nullBody.label)
        assertTrue(nullBody.isEmpty)
        assertEquals("", nullBody.body)

        val contentAlias = parseCopyBlock("""{"label":"إيميل","title":"طلب إجازة","content":"السلام عليكم"}""")
        assertEquals("إيميل", contentAlias.label)
        assertEquals("طلب إجازة", contentAlias.title)
        assertEquals("السلام عليكم", contentAlias.body)

        val textAlias = parseCopyBlock("""{"text":"مرحباً بكم"}""")
        assertEquals("مرحباً بكم", textAlias.body)
    }

    @Test fun preservesInstagramPostAndFormalEmailBodiesCompletely() {
        val igPost = """
            label: منشور انستغرام

            ☕️ افتتاح جديد في قلب المدينة!
            قهوتنا المختصة جاهزة لتبدأ بها يومك بأجمل نكهة.
            زورونا اليوم واستمتعوا بخصم 20% على جميع المشروبات!
            #قهوة #افتتاح #كافيه
        """.trimIndent()
        val parsedIg = parseCopyBlock(igPost)
        assertEquals("منشور انستغرام", parsedIg.label)
        assertTrue(parsedIg.body.contains("افتتاح جديد في قلب المدينة!"))
        assertTrue(parsedIg.body.contains("#قهوة #افتتاح #كافيه"))

        val email = """
            label: بريد إلكتروني

            الموضوع: طلب إجازة سنوية

            السيد مدير الشركة المحترم،
            السلام عليكم ورحمة الله وبركاته،

            أرجو التكرم بالموافقة على منحي إجازة لمدة خمسة أيام اعتباراً من يوم الأحد القادم.

            وتفضلوا بقبول فائق الاحترام،
            أحمد
        """.trimIndent()
        val parsedEmail = parseCopyBlock(email)
        assertEquals("بريد إلكتروني", parsedEmail.label)
        assertTrue(parsedEmail.body.startsWith("الموضوع: طلب إجازة سنوية"))
        assertTrue(parsedEmail.body.contains("وتفضلوا بقبول فائق الاحترام"))
    }

    // ── B. Previous assistant message fallback ───────────────────────────────────────────

    @Test fun emptyCopyCardFallsBackToPreviousAssistantPoem() {
        val msgs = listOf(
            Msg(role = "user", text = "هلا اكتبلي قصيده عن الام"),
            Msg(
                role = "assistant",
                text = "بكل سرور، إليك قصيدة عن الأم:\n\n$motherPoemWithStars\n\nهل تود تعديلها أو إضافة أبيات أخرى؟",
            ),
            Msg(role = "user", text = "حطها في شاشة نسخ"),
            Msg(
                role = "assistant",
                text = "تفضل، هذه القصيدة جاهزة للنسخ بنقرة واحدة:\n\n```naje-doc\nlabel: قصيدة الأم\n```",
            ),
        )
        val fallback = previousAssistantDeliverable(msgs, currentIndex = 3)
        assertEquals(motherPoemWithStars, fallback)

        val resolved = resolveCopyBlock("label: قصيدة الأم", fallback)
        assertNotNull(resolved)
        assertEquals("قصيدة الأم", resolved?.label)
        assertEquals(motherPoemWithStars, resolved?.body)
    }

    @Test fun jsonWithoutBodyFallsBackToPreviousMessageKeepingMetadata() {
        val msgs = listOf(
            Msg(role = "user", text = "اكتبلي قصيدة عن الأم"),
            Msg(role = "assistant", text = "إليك القصيدة:\n\n$motherPoemWithStars"),
            Msg(role = "user", text = "ضعها في بطاقة نسخ"),
        )
        val fallback = previousAssistantDeliverable(msgs, currentIndex = 3)
        val resolved = resolveCopyBlock("""{"label":"الكتابة","title":"قصيدة الأم"}""", fallback)
        assertNotNull(resolved)
        assertEquals("الكتابة", resolved?.label)
        assertEquals("قصيدة الأم", resolved?.title)
        assertEquals(motherPoemWithStars, resolved?.body)
    }

    @Test fun emptyCopyBlockWithNoPreviousAssistantReturnsNullSoNoEmptyCardRenders() {
        val msgs = listOf(
            Msg(role = "user", text = "حطها في شاشة نسخ"),
            Msg(role = "assistant", text = "تفضل:\n```naje-doc\nlabel: قصيدة الأم\n```"),
        )
        assertNull(previousAssistantDeliverable(msgs, currentIndex = 1))
        assertNull(resolveCopyBlock("label: قصيدة الأم", null))
    }

    @Test fun fallbackSkipsErrorsEmptyCopyWrappersAndExtractsFromPreviousCopyFence() {
        val msgs = listOf(
            Msg(role = "user", text = "اكتبلي قصيدة عن الأم"),
            Msg(role = "assistant", text = "تفضل:\n```naje-doc\nlabel: قصيدة\n$motherPoemWithStars\n```"),
            Msg(role = "assistant", text = "حدث خطأ مؤقت", kind = "error"),
            Msg(role = "user", text = "حطها في شاشة نسخ"),
            Msg(role = "assistant", text = "تفضل، هذه القصيدة جاهزة للنسخ:\n```naje-doc\nlabel: قصيدة الأم\n```"),
            Msg(role = "user", text = "مرة أخرى"),
            Msg(role = "assistant", text = "تفضل:\n```naje-doc\nlabel: قصيدة الأم\n```"),
        )
        val fallback = previousAssistantDeliverable(msgs, currentIndex = 6)
        assertEquals(motherPoemWithStars, fallback)
    }

    @Test fun fallbackStripsWidgetFencesAndFollowUpsAndKeepsEmailHeaders() {
        val emailBody = """
            الموضوع: طلب إجازة سنوية

            السيد المدير المحترم،
            أرجو الموافقة على إجازة لمدة ثلاثة أيام.

            وتفضلوا بقبول فائق الاحترام
        """.trimIndent()
        val prevReply = """
            إليك مسودة إيميل رسمي لطلب إجازة:

            $emailBody

            ```naje-sources
            {"items":[{"name":"Source","url":"https://example.com"}]}
            ```
            ↳ هل تريد تعديل عدد الأيام؟
        """.trimIndent()
        val extracted = extractAssistantDeliverable(prevReply)
        assertEquals(emailBody, extracted)
    }

    // ── D. Poetry detection & clipboard formatting ───────────────────────────────────────

    @Test fun detectsFourVerseMotherPoemWithTripleStarsAndPreservesTashkeel() {
        val reply = "إليك قصيدة عن الأم:\n\n$motherPoemWithStars\n\nأتمنى أن تنال إعجابك!"
        val segments = segmentPoetryText(reply)
        assertEquals(3, segments.size)
        assertTrue(segments[0] is TextSegment.Prose)
        assertEquals("إليك قصيدة عن الأم:", (segments[0] as TextSegment.Prose).text)

        val poem = segments[1] as TextSegment.Poem
        assertEquals(4, poem.verses.size)
        assertEquals("أمّي يا جنّةَ الدّنيا ومأوايا", poem.verses[0].sadr)
        assertEquals("ويا من حبُّها قد صاغ دنيايا", poem.verses[0].ajuz)
        assertEquals("يا ربِّ باركْ لها في عمرِها أبداً", poem.verses[3].sadr)
        assertEquals("واجعل رضاها دليلي نحو مَثوايا", poem.verses[3].ajuz)
        // Never leak ***
        assertTrue(poem.verses.none { it.sadr.contains("***") || it.ajuz.contains("***") })

        assertTrue(segments[2] is TextSegment.Prose)
        assertEquals("أتمنى أن تنال إعجابك!", (segments[2] as TextSegment.Prose).text)
    }

    @Test fun detectsAlternateSeparatorsAndBlankLineSeparatedVerses() {
        val rubElHizb = """
            قِفا نَبكِ مِن ذِكرى حَبيبٍ وَمَنزِلِ ۞ بِسِقطِ اللِوى بَينَ الدَخولِ فَحَومَلِ

            فَتوضِحَ فَالمِقراةِ لَم يَعفُ رَسمُها ۞ لِما نَسَجَتها مِن جَنوبٍ وَشَمأَلِ
        """.trimIndent()
        val segs1 = segmentPoetryText(rubElHizb)
        assertEquals(1, segs1.size)
        val poem1 = segs1[0] as TextSegment.Poem
        assertEquals(2, poem1.verses.size)
        assertFalse(poem1.verses[0].sadr.contains("۞"))

        val singleStar = """
            ألا ليتَ الشّبابَ يعودُ يوماً * فأُخبرَهُ بما فعلَ المشيبُ
            وما نيلُ المطالبِ بالتمنّي * ولكن تُؤخذُ الدّنيا غِلابا
        """.trimIndent()
        val segs2 = segmentPoetryText(singleStar)
        assertEquals(1, segs2.size)
        assertEquals(2, (segs2[0] as TextSegment.Poem).verses.size)

        val pipeSep = """
            أمّي يا جنّةَ الدّنيا ومأوايا | ويا من حبُّها قد صاغ دنيايا
            لو طفتُ في الأرضِ أرجو مثلَ رحمتِها | ما كنتُ ألقى سواها في حنايايا
        """.trimIndent()
        val segs3 = segmentPoetryText(pipeSep)
        assertEquals(1, segs3.size)
        assertEquals(2, (segs3[0] as TextSegment.Poem).verses.size)
    }

    @Test fun detectsPairedShortArabicHemistichLinesWithoutExplicitSeparator() {
        val stanzaPairs = """
            أمّي يا جنّةَ الدّنيا ومأوايا
            ويا من حبُّها قد صاغ دنيايا

            لو طفتُ في الأرضِ أرجو مثلَ رحمتِها
            ما كنتُ ألقى سواها في حنايايا
        """.trimIndent()
        val segsStanza = segmentPoetryText(stanzaPairs)
        assertEquals(1, segsStanza.size)
        val poemStanza = segsStanza[0] as TextSegment.Poem
        assertEquals(2, poemStanza.verses.size)
        assertEquals("أمّي يا جنّةَ الدّنيا ومأوايا", poemStanza.verses[0].sadr)
        assertEquals("ويا من حبُّها قد صاغ دنيايا", poemStanza.verses[0].ajuz)

        val contiguousPairs = """
            أمّي يا جنّةَ الدّنيا ومأوايا
            ويا من حبُّها قد صاغ دنيايا
            لو طفتُ في الأرضِ أرجو مثلَ رحمتِها
            ما كنتُ ألقى سواها في حنايايا
        """.trimIndent()
        val segsContig = segmentPoetryText(contiguousPairs)
        assertEquals(1, segsContig.size)
        assertEquals(2, (segsContig[0] as TextSegment.Poem).verses.size)
    }

    @Test fun negativeCasesAreNeverDetectedAsPoetry() {
        // Standalone *** rule
        assertNull(parseExplicitVerseLine("***"))
        val withRule = "فقرة أولى.\n\n***\n\nفقرة ثانية."
        assertTrue(segmentPoetryText(withRule).all { it is TextSegment.Prose })

        // Single verse line (< 2)
        val singleVerse = "أمّي يا جنّةَ الدّنيا ومأوايا *** ويا من حبُّها قد صاغ دنيايا"
        assertTrue(segmentPoetryText(singleVerse).all { it is TextSegment.Prose })

        // Instagram post
        val igPost = """
            ☕️ افتتاح جديد في قلب المدينة!
            قهوتنا المختصة جاهزة لتبدأ بها يومك بأجمل نكهة.
            زورونا اليوم واستمتعوا بخصم 20% على جميع المشروبات!
            #قهوة #افتتاح #كافيه
        """.trimIndent()
        assertTrue(segmentPoetryText(igPost).all { it is TextSegment.Prose })

        // Formal email
        val email = """
            الموضوع: طلب إجازة سنوية

            السيد مدير الشركة المحترم،
            تحية طيبة وبعد،

            أرجو التكرم بالموافقة على منحي إجازة لمدة خمسة أيام.
            شاكرين لكم حسن تعاونكم المستمر معنا.

            وتفضلوا بقبول فائق الاحترام،
            أحمد
        """.trimIndent()
        assertTrue(segmentPoetryText(email).all { it is TextSegment.Prose })

        // English/code lines with * and |
        val codeLike = """
            val x = a * b
            val y = c * d
            foo | bar
            baz | qux
        """.trimIndent()
        assertTrue(segmentPoetryText(codeLike).all { it is TextSegment.Prose })

        // Markdown bullets and bold
        val bullets = """
            - عنصر أول **مهم** هنا
            - عنصر ثاني *مائل* هنا
            - عنصر ثالث واضح هنا
            - عنصر رابع أخير هنا
        """.trimIndent()
        assertTrue(segmentPoetryText(bullets).all { it is TextSegment.Prose })
    }

    @Test fun clipboardFormattingStripsStarsAndPreservesNonPoetryUnchanged() {
        val cleanedPoem = formatTextForClipboard(motherPoemWithStars)
        assertFalse(cleanedPoem.contains("***"))
        assertTrue(cleanedPoem.contains("أمّي يا جنّةَ الدّنيا ومأوايا\nويا من حبُّها قد صاغ دنيايا"))
        assertTrue(cleanedPoem.contains("يا ربِّ باركْ لها في عمرِها أبداً\nواجعل رضاها دليلي نحو مَثوايا"))

        val email = "الموضوع: طلب إجازة\n\nالسيد المدير المحترم،\nأرجو الموافقة."
        assertEquals(email, formatTextForClipboard(email))
    }
}
