package com.theskillapp.skillapp.ui.skills

import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.navigation.fragment.NavHostFragment
import androidx.preference.ListPreference
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.google.android.material.card.MaterialCardView
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.data.db.AppDatabase
import com.theskillapp.skillapp.data.skill.DBSkill
import com.theskillapp.skillapp.ui.MainActivity
import com.theskillapp.skillapp.ui.settings.SettingsFragment
import com.theskillapp.skillapp.ui.skills.recyclerview.skill.SkillCardStyle
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import javax.inject.Inject

@HiltAndroidTest
class SkillCardAppearanceTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Inject lateinit var db: AppDatabase

    @Before
    fun inject() {
        hiltRule.inject()
    }

    @Test
    fun settingsApplyAllThreeStylesToAnExistingSkillCard() = runBlocking {
        val color = 0xFFD84353.toInt()
        val id = db.skillDao().insert(DBSkill(name = "Card appearance", color = color))
        val highlighted = awaitCard(id) { it.accentVisible }

        selectStyle(SkillCardStyle.Fill, previous = SkillCardStyle.Highlight)
        val filled = awaitCard(id) { !it.accentVisible && it.background != highlighted.background }

        selectStyle(SkillCardStyle.Original, previous = SkillCardStyle.Fill)
        val original = awaitCard(id) { !it.accentVisible && it.background != filled.background }
        assertNotEquals(highlighted.background, original.background)
        assertTrue(ColorUtils.calculateContrast(color, filled.background) <
            ColorUtils.calculateContrast(color, highlighted.background))

        selectStyle(SkillCardStyle.Highlight, previous = SkillCardStyle.Original)
        val highlightedAgain = awaitCard(id) { it.accentVisible }
        assertEquals(highlighted, highlightedAgain)
    }

    @Test
    fun fillKeepsTextReadableInBothThemes() {
        val themes = listOf(
            Triple(0xFFFFFFFF.toInt(), 0xFF313131.toInt(), 0xFF002A61.toInt()),
            Triple(0xFF2F313E.toInt(), 0xFFE0E0E0.toInt(), 0xFFFFE6A9.toInt()),
        )
        for ((surface, text, skill) in themes) {
            val background = SkillCardStyle.Fill.backgroundColor(surface, skill, text, text)
            assertNotEquals(surface, background)
            assertTrue(ColorUtils.calculateContrast(text, background) >= 4.5)
        }
    }

    private suspend fun selectStyle(style: SkillCardStyle, previous: SkillCardStyle) {
        activityRule.scenario.onActivity { it.navController.navigate(R.id.settings_fragment_dest) }
        withTimeout(5_000) {
            var changed = false
            while (!changed) {
                activityRule.scenario.onActivity { activity ->
                    val host = activity.supportFragmentManager.findFragmentById(R.id.nav_host_container) as NavHostFragment
                    val settings = host.childFragmentManager.primaryNavigationFragment as? SettingsFragment
                    val preference = settings?.findPreference<ListPreference>(SkillCardStyle.preferenceKey)
                        ?: return@onActivity
                    assertEquals(previous.name, preference.value)
                    preference.value = style.name
                    activity.navController.popBackStack()
                    changed = true
                }
                if (!changed) delay(50)
            }
        }
    }

    private suspend fun awaitCard(id: Long, matches: (CardAppearance) -> Boolean): CardAppearance =
        withTimeout(5_000) {
            var appearance: CardAppearance? = null
            while (appearance == null) {
                activityRule.scenario.onActivity { activity ->
                    val list = activity.findViewById<RecyclerView>(R.id.recycler_view)
                    val row = list?.findViewHolderForItemId(id)?.itemView ?: return@onActivity
                    val card = row.findViewById<MaterialCardView>(R.id.card)
                    val accent = row.findViewById<View>(R.id.skill_color_accent)
                    val current = CardAppearance(card.cardBackgroundColor.defaultColor, accent.visibility == View.VISIBLE)
                    if (matches(current)) appearance = current
                }
                if (appearance == null) delay(50)
            }
            requireNotNull(appearance)
        }

    private data class CardAppearance(val background: Int, val accentVisible: Boolean)
}
