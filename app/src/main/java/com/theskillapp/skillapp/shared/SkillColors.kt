package com.theskillapp.skillapp.shared

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.annotation.StringRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.shared.Dimension.Companion.dp

private data class SkillColor(@StringRes val name: Int, val value: Int)

private val palette = listOf(
    SkillColor(R.string.skill_color_purple, 0xFF8658D7.toInt()),
    SkillColor(R.string.skill_color_red, 0xFFD84353.toInt()),
    SkillColor(R.string.skill_color_green, 0xFF298756.toInt()),
    SkillColor(R.string.skill_color_blue, 0xFF367FD4.toInt()),
    SkillColor(R.string.skill_color_orange, 0xFFD77B25.toInt()),
    SkillColor(R.string.skill_color_teal, 0xFF008C98.toInt()),
    SkillColor(R.string.skill_color_pink, 0xFFC44C87.toInt()),
    SkillColor(R.string.skill_color_indigo, 0xFF5763CE.toInt()),
)

val Skill.displayColor: Int
    get() = (color ?: palette[(id - 1).mod(palette.size)].value) or 0xFF000000.toInt()

fun Context.showSkillColorPicker(selected: Int?, onSelected: (Int?) -> Unit) {
    val colors = listOf(null) + palette.map { it.value }
    val labels = listOf(getString(R.string.skill_color_automatic)) + palette.map { getString(it.name) }
    showColorOptions(R.string.skill_color, labels, colors, colors.indexOf(selected)) { onSelected(colors[it]) }
}

fun Context.showColorOptions(
    @StringRes title: Int,
    labels: List<String>,
    colors: List<Int?>,
    selected: Int,
    onSelected: (Int) -> Unit,
) {
    val context = this
    val options = object : ArrayAdapter<String>(this, android.R.layout.select_dialog_singlechoice, labels) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            (super.getView(position, convertView, parent) as TextView).apply {
                val color = colors[position]
                setCompoundDrawablesRelative(color?.let { context.colorDot(it) }, null, null, null)
                compoundDrawablePadding = 12.dp.toPx(context)
            }
    }
    MaterialAlertDialogBuilder(this)
        .setTitle(title)
        .setSingleChoiceItems(options, selected) { dialog, index ->
            onSelected(index)
            dialog.dismiss()
        }
        .setNegativeButton(android.R.string.cancel, null)
        .show()
}

fun Context.colorDot(color: Int) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
    val size = 14.dp.toPx(this@colorDot)
    setBounds(0, 0, size, size)
}
