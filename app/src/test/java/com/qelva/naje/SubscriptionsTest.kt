package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubscriptionsTest {
    @Test fun walletDateUsesGregorianCalendar() {
        val oldTz = TimeZone.getDefault()
        val oldLocale = Locale.getDefault()
        val oldEn = Lang.en
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val ms = GregorianCalendar(2027, Calendar.FEBRUARY, 15).timeInMillis
            Lang.en = true
            assertEquals("15 Feb 2027", walletDate(ms))
            Lang.en = false
            assertEquals("15 شباط 2027", walletDate(ms))
            // A device locale with a non-Gregorian default calendar (e.g. Hijri) must not
            // leak into the formatted date.
            Locale.setDefault(Locale("ar", "SA"))
            Lang.en = false
            assertEquals("15 شباط 2027", walletDate(ms))
            Lang.en = true
            assertEquals("15 Feb 2027", walletDate(ms))
        } finally {
            TimeZone.setDefault(oldTz)
            Locale.setDefault(oldLocale)
            Lang.en = oldEn
        }
    }
}
