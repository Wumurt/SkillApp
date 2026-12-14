package com.theskillapp.skillapp.shared

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.data.extensions.sharedPrefs
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.shared.Dimension.Companion.dp

private data class SkillColor(@StringRes val name: Int, val value: Int)

private val automaticPalette = listOf(
    SkillColor(R.string.skill_color_purple, 0xFF8658D7.toInt()),
    SkillColor(R.string.skill_color_red, 0xFFD84353.toInt()),
    SkillColor(R.string.skill_color_green, 0xFF298756.toInt()),
    SkillColor(R.string.skill_color_blue, 0xFF367FD4.toInt()),
    SkillColor(R.string.skill_color_orange, 0xFFD77B25.toInt()),
    SkillColor(R.string.skill_color_teal, 0xFF008C98.toInt()),
    SkillColor(R.string.skill_color_pink, 0xFFC44C87.toInt()),
    SkillColor(R.string.skill_color_indigo, 0xFF5763CE.toInt()),
)

private val palette = automaticPalette + listOf(
    SkillColor(R.string.skill_color_pastel_lavender, 0xFFCAB8F0.toInt()),
    SkillColor(R.string.skill_color_pastel_peach, 0xFFFFC2A8.toInt()),
    SkillColor(R.string.skill_color_pastel_mint, 0xFFAFE3C8.toInt()),
    SkillColor(R.string.skill_color_pastel_sky, 0xFFA9D7F3.toInt()),
)
private val customColorsKey = "custom_skill_colors"

val Skill.displayColor: Int
    get() = (color ?: automaticSkillColor(id)) or 0xFF000000.toInt()

internal fun automaticSkillColor(id: Int) = automaticPalette[(id - 1).mod(automaticPalette.size)].value

fun Context.showSkillColorPicker(selected: Int?, onSelected: (Int?) -> Unit) {
    val selectedColor = selected?.or(0xFF000000.toInt())
    val standardColors = palette.map { it.value }
    val customColors = customSkillColors(sharedPrefs.getStringSet(customColorsKey, emptySet()).orEmpty(),
        selectedColor, standardColors)
    val colors = listOf(null) + standardColors + customColors
    val labels = listOf(getString(R.string.skill_color_automatic)) +
        palette.map { getString(it.name) } + customColors.map(::skillColorHex)
    showColorOptions(R.string.skill_color, labels, colors, colors.indexOf(selectedColor), onAddColor = {
        showCustomSkillColorDialog(selectedColor ?: automaticPalette.first().value) { color ->
            if (color !in standardColors) {
                sharedPrefs.edit {
                    putStringSet(customColorsKey, sharedPrefs.getStringSet(customColorsKey, emptySet()).orEmpty() +
                        skillColorHex(color))
                }
            }
            onSelected(color)
        }
    }) { onSelected(colors[it]) }
}

internal fun customSkillColors(entries: Set<String>, selected: Int?, standard: List<Int>): List<Int> =
    (entries.mapNotNull(::parseSkillColorHex) + listOfNotNull(selected))
        .distinct().filterNot { it in standard }.sortedBy(::skillColorHex)

fun Context.showColorOptions(
    @StringRes title: Int,
    labels: List<String>,
    colors: List<Int?>,
    selected: Int,
    onAddColor: (() -> Unit)? = null,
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
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(title)
        .setSingleChoiceItems(options, selected) { dialog, index ->
            onSelected(index)
            dialog.dismiss()
        }
        .setNegativeButton(android.R.string.cancel, null)
    if (onAddColor != null) dialog.setNeutralButton(R.string.skill_color_custom) { _, _ -> onAddColor() }
    dialog.show()
}

fun Context.colorDot(color: Int) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
    val size = 14.dp.toPx(this@colorDot)
    setBounds(0, 0, size, size)
}
