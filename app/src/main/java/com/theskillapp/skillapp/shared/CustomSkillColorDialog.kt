package com.theskillapp.skillapp.shared

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.shared.Dimension.Companion.dp
import java.util.Locale

private val rgbHex = Regex("[0-9a-fA-F]{6}")

internal fun parseSkillColorHex(value: String): Int? =
    value.trim().removePrefix("#").takeIf { it.matches(rgbHex) }
        ?.toInt(16)?.or(0xFF000000.toInt())

internal fun skillColorHex(color: Int): String =
    String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

internal fun Context.showCustomSkillColorDialog(initialColor: Int, save: (Int) -> Unit) {
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(24.dp.toPx(context), 8.dp.toPx(context), 24.dp.toPx(context), 8.dp.toPx(context))
    }
    val preview = TextView(this).apply {
        gravity = Gravity.CENTER
        minHeight = 48.dp.toPx(context)
        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    content.addView(preview, LinearLayout.LayoutParams(-1, -2))
    val hexLayout = TextInputLayout(this).apply { hint = getString(R.string.skill_color_hex) }
    val hex = TextInputEditText(hexLayout.context).apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        filters = arrayOf(InputFilter.LengthFilter(7))
        setSingleLine()
        setSelectAllOnFocus(true)
    }
    hexLayout.addView(hex, LinearLayout.LayoutParams(-1, -2))
    content.addView(hexLayout, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12.dp.toPx(this@showCustomSkillColorDialog) })
    val sliders = listOf(R.string.skill_color_channel_red, R.string.skill_color_channel_green, R.string.skill_color_channel_blue)
        .map { label ->
            content.addView(TextView(this).apply { setText(label) })
            Slider(this).apply {
                valueFrom = 0f
                valueTo = 255f
                stepSize = 1f
                contentDescription = getString(label)
                content.addView(this, LinearLayout.LayoutParams(-1, -2))
            }
        }
    fun showColor(color: Int) {
        preview.text = skillColorHex(color)
        preview.background = GradientDrawable().apply {
            cornerRadius = 8.dp.toPx(this@showCustomSkillColorDialog).toFloat()
            setColor(color)
        }
        preview.setTextColor(if (ColorUtils.calculateContrast(Color.WHITE, color) >= 4.5) Color.WHITE else Color.BLACK)
        listOf(Color.red(color), Color.green(color), Color.blue(color)).forEachIndexed { index, value ->
            sliders[index].value = value.toFloat()
        }
    }
    hex.doAfterTextChanged { text ->
        hexLayout.error = null
        parseSkillColorHex(text.toString())?.let(::showColor)
    }
    sliders.forEach { slider ->
        slider.addOnChangeListener { _, _, fromUser ->
            if (fromUser) {
                val color = Color.rgb(sliders[0].value.toInt(), sliders[1].value.toInt(), sliders[2].value.toInt())
                hex.setText(skillColorHex(color))
            }
        }
    }
    hex.setText(skillColorHex(initialColor))
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(R.string.skill_color_custom)
        .setView(ScrollView(this).apply { addView(content) })
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.save, null)
        .show()
    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val color = parseSkillColorHex(hex.text.toString())
        if (color == null) hexLayout.error = getString(R.string.skill_color_hex_invalid)
        else {
            save(color)
            dialog.dismiss()
        }
    }
}
