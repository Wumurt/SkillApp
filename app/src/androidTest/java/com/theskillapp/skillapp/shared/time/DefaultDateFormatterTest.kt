package com.theskillapp.skillapp.shared.time

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import com.theskillapp.skillapp.data.extensions.sharedPrefs
import com.theskillapp.skillapp.domain.time.StubDateProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DefaultDateFormatterTest {
    @Test
    fun originalHistoryDatesAndWeekRangesRespectTheAppLocale() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val english = app.createConfigurationContext(Configuration(app.resources.configuration).apply {
            setLocale(Locale.US)
        })
        val context = object : android.content.ContextWrapper(english) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("history_date_formatter_test", Context.MODE_PRIVATE)
        }
        val today = LocalDate.of(2026, 12, 14)
        val formatter = DefaultDateFormatter(context, StubDateProvider(today))
        try {
            context.sharedPrefs.edit(commit = true) { clear() }
            assertEquals("Today", formatter.format(today))
            assertEquals("Yesterday", formatter.format(today.minusDays(1)))
            assertEquals("Sat, Dec 12", formatter.format(today.minusDays(2)))
            assertEquals("Sun, Dec 14, 2025", formatter.format(today.minusYears(1)))
            assertEquals("Dec 14", formatter.formatRangeEndpoint(today))

            context.sharedPrefs.edit(commit = true) { putString(DATE_STYLE_KEY, DateStyle.Iso.name) }
            assertEquals("2026-12-14", formatter.format(today))
            assertEquals("2026-12-14", formatter.formatRangeEndpoint(today))
        } finally {
            context.sharedPrefs.edit(commit = true) { clear() }
        }
    }
}
