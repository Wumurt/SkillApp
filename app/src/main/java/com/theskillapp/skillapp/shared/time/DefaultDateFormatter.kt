package com.theskillapp.skillapp.shared.time

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject

class DefaultDateFormatter @Inject constructor(
    @ApplicationContext private val context: Context,
) : DateFormatter {
    override fun format(date: LocalDate?): String = date?.let { context.displayDateTime.date(it) }.orEmpty()
}
