package com.theskillapp.skillapp.ui.skills.recyclerview.skill

import android.content.Context
import androidx.core.graphics.ColorUtils
import com.theskillapp.skillapp.data.extensions.sharedPrefs

internal enum class SkillCardStyle(private val tint: Float, val showAccent: Boolean) {
    Fill(.22f, false),
    Highlight(.06f, true),
    Original(0f, false);

    fun backgroundColor(background: Int, skillColor: Int, title: Int, amount: Int): Int {
        if (this == Original) return background
        val surface = ColorUtils.setAlphaComponent(background, 255)
        val textColors = listOf(title, amount)
        val minimumContrasts = textColors.map { ColorUtils.calculateContrast(it, surface).coerceAtMost(4.5) }
        for (strength in listOf(tint, tint / 2f)) {
            val blend = ColorUtils.blendARGB(surface, skillColor, strength)
            if (textColors.indices.all { ColorUtils.calculateContrast(textColors[it], blend) >= minimumContrasts[it] }) {
                return blend
            }
        }
        return background
    }

    fun accentColor(background: Int, skillColor: Int, title: Int): Int {
        val surface = ColorUtils.setAlphaComponent(background, 255)
        if (ColorUtils.calculateContrast(skillColor, surface) >= 1.4) return skillColor
        return ColorUtils.blendARGB(skillColor, ColorUtils.setAlphaComponent(title, 255), .28f)
    }

    companion object {
        const val preferenceKey = "skill_card_style"

        fun fromPreference(value: String?) = entries.firstOrNull { it.name == value } ?: Highlight
    }
}

internal val Context.skillCardStyle: SkillCardStyle
    get() = SkillCardStyle.fromPreference(sharedPrefs.getString(SkillCardStyle.preferenceKey, null))
