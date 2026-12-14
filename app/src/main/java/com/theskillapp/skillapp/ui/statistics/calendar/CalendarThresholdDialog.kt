package com.theskillapp.skillapp.ui.statistics.calendar

import android.content.Context
import android.text.InputType
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.domain.model.ActivityThresholds
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.model.UiMeasurementUnit.Companion.mapToUI
import com.theskillapp.skillapp.shared.Dimension.Companion.dp

internal fun Context.showCalendarThresholdDialog(
    skill: Skill,
    save: (ActivityThresholds?) -> Unit,
) {
    val multiplier = if (skill.unit == MeasurementUnit.Millis) 60_000L else 1L
    val inputUnit = when (skill.unit) {
        MeasurementUnit.Millis -> R.string.calendar_input_minutes
        MeasurementUnit.Meters -> R.string.calendar_input_meters
        else -> skill.unit.mapToUI().nameResId
    }
    val values = skill.activityThresholds?.asList() ?: activityThresholds(skill.unit)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(24.dp.toPx(context), 8.dp.toPx(context), 24.dp.toPx(context), 8.dp.toPx(context))
        addView(TextView(context).apply {
            text = getString(R.string.calendar_threshold_help, getString(inputUnit))
        })
    }
    val fields = values.mapIndexed { index, value ->
        TextInputLayout(this).apply {
            hint = getString(R.string.calendar_threshold_level, index + 2)
            addView(TextInputEditText(context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText((value / multiplier).toString())
                setSelectAllOnFocus(true)
            }, LinearLayout.LayoutParams(-1, -2))
            content.addView(this, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = 8.dp.toPx(context)
            })
        }
    }
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(getString(R.string.calendar_threshold_title, skill.name))
        .setView(ScrollView(this).apply { addView(content) })
        .setNegativeButton(android.R.string.cancel, null)
        .setNeutralButton(R.string.calendar_threshold_defaults) { _, _ -> save(null) }
        .setPositiveButton(R.string.save, null)
        .show()
    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val thresholds = parseThresholds(fields.map { it.editText?.text.toString() }, multiplier)
        if (thresholds == null) {
            fields.last().error = getString(R.string.calendar_threshold_invalid)
        } else {
            save(thresholds)
            dialog.dismiss()
        }
    }
}
