package com.theskillapp.skillapp.shared.fragment

import android.content.Context
import androidx.fragment.app.FragmentManager
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.CompositeDateValidator
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.theskillapp.skillapp.shared.time.displayDateTime
import com.theskillapp.skillapp.shared.util.dateOfEpochMillis
import com.theskillapp.skillapp.shared.util.millisSinceEpoch
import java.time.LocalDate

fun FragmentManager.showDatePicker(
    context: Context,
    selectedDate: LocalDate,
    availableDates: ClosedRange<LocalDate>? = null,
    onSelected: (LocalDate) -> Unit,
) {
    val builder = MaterialDatePicker.Builder.datePicker()
        .setSelection(selectedDate.millisSinceEpoch)
    context.displayDateTime.dateInputFormat()?.let(builder::setTextInputFormat)
    if (availableDates != null) {
        val first = availableDates.start.millisSinceEpoch
        val last = availableDates.endInclusive.millisSinceEpoch
        builder.setCalendarConstraints(CalendarConstraints.Builder()
            .setStart(first)
            .setEnd(last)
            .setValidator(CompositeDateValidator.allOf(listOf(
                DateValidatorPointForward.from(first),
                DateValidatorPointBackward.before(last),
            )))
            .build())
    }
    val picker = builder.build()

    picker.addOnPositiveButtonClickListener { millis ->
        val date = dateOfEpochMillis(millis)
        if (date != selectedDate) onSelected(date)
    }

    picker.show(this, null)
}
