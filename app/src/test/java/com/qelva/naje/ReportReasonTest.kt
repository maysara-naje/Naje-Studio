package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Finding [2]: the report wire value is the stable reason id, never the translated label. */
class ReportReasonTest {
    private val reasons = listOf(
        ReportReason("incorrect", "إجابة غير صحيحة"),
        ReportReason("harmful", "محتوى ضار"),
        ReportReason("unhelpful", "غير مفيد"),
        ReportReason("technical", "مشكلة تقنية"),
        ReportReason("other", "أخرى"),
    )

    @Test fun knownIdsResolveToThemselves() {
        assertEquals("incorrect", resolveReportReasonId("incorrect", reasons))
        assertEquals("harmful", resolveReportReasonId("harmful", reasons))
        assertEquals("unhelpful", resolveReportReasonId("unhelpful", reasons))
        assertEquals("technical", resolveReportReasonId("technical", reasons))
        assertEquals("other", resolveReportReasonId("other", reasons))
    }

    @Test fun labelIsNeverTheWireValue() {
        reasons.forEach { r ->
            assertNotEquals("reason id must not be the translated label", r.label, resolveReportReasonId(r.id, reasons))
        }
        // Even if a translated label were passed in, it must not resolve to another id's slot.
        assertEquals("Wrong answer", resolveReportReasonId("Wrong answer", reasons))
    }

    @Test fun unknownPickedPassesThrough() {
        assertEquals("custom", resolveReportReasonId("custom", reasons))
        assertEquals("", resolveReportReasonId("", reasons))
    }
}
