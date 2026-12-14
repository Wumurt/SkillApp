package com.theskillapp.skillapp.ui.statistics.calendar

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.os.ConfigurationCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.databinding.ActivityCalendarFragBinding
import com.theskillapp.skillapp.domain.model.MeasurementUnit
import com.theskillapp.skillapp.domain.model.Record
import com.theskillapp.skillapp.model.UiMeasurementUnit
import com.theskillapp.skillapp.model.UiMeasurementUnit.Companion.mapToUI
import com.theskillapp.skillapp.shared.Dimension.Companion.dp
import com.theskillapp.skillapp.shared.colorDot
import com.theskillapp.skillapp.shared.displayColor
import com.theskillapp.skillapp.shared.extensions.getColorAttributeValue
import com.theskillapp.skillapp.shared.extensions.primaryColor
import com.theskillapp.skillapp.shared.extensions.textColor
import com.theskillapp.skillapp.shared.fragment.showDatePicker
import com.theskillapp.skillapp.shared.showColorOptions
import com.theskillapp.skillapp.shared.time.DisplayDateTime
import com.theskillapp.skillapp.shared.time.displayDateTime
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@AndroidEntryPoint
class ActivityCalendarFragment : Fragment(R.layout.activity_calendar_frag) {
    private val viewModel: ActivityCalendarViewModel by viewModels()
    private val locale get() = ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault()
    private val periodLabels = listOf(R.string.calendar_month, R.string.calendar_last_365, R.string.calendar_this_year)
    private var annualGrid: AnnualGrid? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = ActivityCalendarFragBinding.bind(view)
        val firstDay = WeekFields.of(locale).firstDayOfWeek
        repeat(7) { index ->
            val weekday = firstDay.plus(index.toLong())
            binding.weekdays.addView(textCell().apply {
                text = weekday.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
                contentDescription = weekday.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            }, weight())
            binding.annualWeekdays.addView(textCell().apply {
                text = weekday.getDisplayName(TextStyle.SHORT, locale)
                textSize = 11f
                contentDescription = weekday.getDisplayName(TextStyle.FULL, locale)
                setPadding(0, 0, pixels(4), 0)
            }, LinearLayout.LayoutParams(-1, pixels(32)))
        }
        binding.annualWeekdays.setPadding(0, pixels(24), 0, 0)
        val cells = buildList {
            repeat(6) {
                val row = LinearLayout(requireContext())
                repeat(7) {
                    val frame = FrameLayout(requireContext())
                    val cell = textCell()
                    val margin = pixels(2)
                    frame.addView(cell, FrameLayout.LayoutParams(-1, -1).apply {
                        setMargins(margin, margin, margin, margin)
                    })
                    row.addView(frame, weight(pixels(48)))
                    add(cell)
                }
                binding.days.addView(row)
            }
        }
        ViewCompat.setAccessibilityHeading(binding.dayTitle, true)
        binding.skillFilter.setOnClickListener {
            val state = viewModel.state.value
            requireContext().showColorOptions(
                R.string.calendar_filter,
                listOf(getString(R.string.calendar_all_skills)) + state.skills.map { it.name },
                listOf(null) + state.skills.map { it.displayColor },
                if (state.allSkills) 0 else state.skills.indexOf(state.skill) + 1,
            ) { index ->
                if (index == 0) viewModel.selectAllSkills() else viewModel.selectSkill(state.skills[index - 1].id)
            }
        }
        binding.previousMonth.setOnClickListener { viewModel.moveMonth(-1) }
        binding.nextMonth.setOnClickListener { viewModel.moveMonth(1) }
        binding.chooseMonth.setOnClickListener { showDatePicker(viewModel.state.value) }
        binding.calendarPeriod.setOnClickListener {
            val state = viewModel.state.value
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.calendar_period)
                .setSingleChoiceItems(periodLabels.map { getString(it) }.toTypedArray(), state.period.ordinal) { dialog, index ->
                    viewModel.selectPeriod(CalendarPeriod.entries[index])
                    dialog.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        binding.calendarThresholds.setOnClickListener {
            val skill = viewModel.state.value.skill ?: return@setOnClickListener
            requireContext().showCalendarThresholdDialog(skill) { viewModel.updateThresholds(skill.id, it) }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    render(binding, cells, firstDay, state)
                }
            }
        }
    }

    override fun onDestroyView() {
        annualGrid = null
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }

    private fun render(
        binding: ActivityCalendarFragBinding,
        cells: List<TextView>,
        firstDay: DayOfWeek,
        state: ActivityCalendarViewModel.State,
    ) {
        val skill = state.skill
        val hasSkills = state.skills.isNotEmpty()
        binding.emptySkills.isVisible = !hasSkills
        binding.skillFilter.isVisible = hasSkills
        binding.calendarContent.isVisible = hasSkills
        if (!hasSkills) return

        val context = requireContext()
        val display = context.displayDateTime
        val color = skill?.displayColor ?: context.primaryColor
        val unit = skill?.unit?.mapToUI()
        val thresholds = skill?.let { it.activityThresholds?.asList() ?: activityThresholds(it.unit) }.orEmpty()
        val surface = ColorUtils.setAlphaComponent(
            context.getColorAttributeValue(com.google.android.material.R.attr.colorSurface), 255,
        )
        val neutral = ColorUtils.compositeColors(ColorUtils.setAlphaComponent(context.textColor, 26), surface)
        val shades = listOf(neutral) +
            listOf(.24f, .43f, .65f, .88f).map { ColorUtils.blendARGB(surface, visibleColor(color, surface), it) }
        val filterName = skill?.name ?: getString(R.string.calendar_all_skills)
        binding.skillFilter.text = filterName
        binding.skillFilter.contentDescription = getString(R.string.calendar_filter_label, filterName)
        binding.skillFilter.iconTint = null
        binding.skillFilter.icon = skill?.let { context.colorDot(color) }
        binding.calendarThresholds.isVisible = skill != null
        binding.calendarPeriod.setText(periodLabels[state.period.ordinal])
        val monthly = state.period == CalendarPeriod.Month
        binding.previousMonth.isVisible = monthly
        binding.nextMonth.isVisible = monthly
        binding.weekdays.isVisible = monthly
        binding.days.isVisible = monthly
        binding.annualGrid.isVisible = !monthly
        val visibleCells = if (monthly) {
            annualGrid = null
            binding.chooseMonth.text = display.month(state.date)
            cells.zip(calendarDays(YearMonth.from(state.date), firstDay)).mapNotNull { (cell, date) ->
                cell.isVisible = date != null
                date?.let { it to cell }
            }
        } else {
            binding.chooseMonth.text = getString(R.string.calendar_date_span,
                display.date(state.range.start), display.date(state.range.endInclusive))
            annualCells(binding, state, firstDay, display)
        }
        visibleCells.forEach { (date, cell) ->
            val totals = state.totals[date].orEmpty()
            val count = skill?.let { totals[it.id] } ?: 0L
            val shade = if (state.allSkills) neutral else shades[activityLevel(count, thresholds)]
            val selected = date == state.date
            val foreground = contrastingText(shade)
            cell.text = if (monthly) date.dayOfMonth.toString() else ""
            cell.isSelected = selected
            cell.setTextColor(foreground)
            cell.setTypeface(null, if (selected || date == viewModel.today) Typeface.BOLD else Typeface.NORMAL)
            val outline = when (date) {
                state.date -> foreground
                viewModel.today -> color
                else -> null
            }
            val activity = if (state.allSkills) dailySkillActivity(state.skills, totals) else emptyList()
            val base = tile(shade, outline)
            val content = if (activity.isEmpty()) base else LayerDrawable(arrayOf(base, SkillBandsDrawable(
                activity.map { entry ->
                    val opacity = .46f + entry.level * .135f
                    ColorUtils.blendARGB(surface, visibleColor(entry.skill.displayColor, surface), opacity)
                },
                inset = pixels(3).toFloat(),
                height = if (monthly) pixels(8).toFloat() else null,
                radius = pixels(3).toFloat(),
                gap = pixels(1).toFloat(),
            )))
            cell.background = RippleDrawable(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(foreground, 40)),
                content, null,
            )
            cell.setPadding(0, 0, 0, if (monthly && state.allSkills) pixels(8) else 0)
            val summary = if (unit != null) amount(count, unit)
                else activity.joinToString(", ", transform = ::describeSkillActivity)
                    .ifEmpty { getString(R.string.calendar_no_records) }
            cell.contentDescription = getString(
                R.string.calendar_day_label, display.date(date), summary,
            )
            cell.setOnClickListener { viewModel.selectDate(date) }
        }

        binding.legend.isVisible = unit != null
        binding.allSkillsLegend.isVisible = state.allSkills
        binding.dayTitle.text = display.date(state.date)
        if (skill != null) {
            val skillUnit = skill.unit.mapToUI()
            renderLegend(binding.legend, thresholds, shades, skillUnit)
            binding.dayTotal.text = amount(state.totals[state.date]?.get(skill.id) ?: 0L, skillUnit)
            renderRecords(binding.dayRecords, state.records, display)
        } else {
            val activity = dailySkillActivity(state.skills, state.totals[state.date].orEmpty())
            binding.dayTotal.text = resources.getQuantityString(R.plurals.calendar_active_skills, activity.size, activity.size)
            renderAllSkills(binding.dayRecords, activity, state.records, display)
        }
    }

    private fun annualCells(
        binding: ActivityCalendarFragBinding,
        state: ActivityCalendarViewModel.State,
        firstDay: DayOfWeek,
        display: DisplayDateTime,
    ): List<Pair<LocalDate, TextView>> {
        val current = annualGrid
        if (current != null && current.range == state.range) {
            focusAnnualDate(binding, current, state.date)
            return current.cells
        }
        val weeks = calendarWeeks(state.range, firstDay)
        val weekWidth = pixels(36)
        binding.annualWeeks.removeAllViews()
        val cells = buildList {
            weeks.forEachIndexed { index, week ->
                val column = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
                val month = if (index == 0) state.range.start else week.filterNotNull().firstOrNull { it.dayOfMonth == 1 }
                column.addView(textCell().apply {
                    minHeight = 0
                    textSize = 11f
                    text = month?.let(display::monthLabel).orEmpty()
                    isSingleLine = true
                }, LinearLayout.LayoutParams(-1, pixels(24)))
                week.forEach { date ->
                    val slot = FrameLayout(requireContext())
                    column.addView(slot, LinearLayout.LayoutParams(-1, pixels(32)))
                    if (date != null) {
                        val cell = textCell().apply {
                            minHeight = 0
                            isFocusable = true
                        }
                        slot.addView(cell, FrameLayout.LayoutParams(-1, -1).apply {
                            setMargins(pixels(2), pixels(2), pixels(2), pixels(2))
                        })
                        add(date to cell)
                    }
                }
                binding.annualWeeks.addView(column, LinearLayout.LayoutParams(weekWidth, -2))
            }
        }
        val grid = AnnualGrid(state.range, cells, weeks, weekWidth)
        annualGrid = grid
        focusAnnualDate(binding, grid, state.date)
        return cells
    }

    private fun focusAnnualDate(binding: ActivityCalendarFragBinding, grid: AnnualGrid, date: LocalDate) {
        if (grid.selected == date) return
        grid.selected = date
        val week = grid.weeks.indexOfFirst { date in it }
        val left = week * grid.weekWidth
        val right = left + grid.weekWidth
        binding.annualScroll.post {
            if (annualGrid !== grid || grid.selected != date) return@post
            val scroll = binding.annualScroll
            if (left < scroll.scrollX) scroll.scrollTo(left, 0)
            if (right > scroll.scrollX + scroll.width) scroll.scrollTo(right - scroll.width, 0)
        }
    }

    private class AnnualGrid(
        val range: ClosedRange<LocalDate>,
        val cells: List<Pair<LocalDate, TextView>>,
        val weeks: List<List<LocalDate?>>,
        val weekWidth: Int,
    ) {
        var selected: LocalDate? = null
    }

    private fun renderLegend(view: LinearLayout, thresholds: List<Long>, shades: List<Int>, unit: UiMeasurementUnit) {
        val formatter = unit.getValueFormatter(requireContext())
        val labels = listOf(getString(R.string.calendar_zero),
            getString(R.string.calendar_below, formatter.getFormattedValue(thresholds.first().toFloat()))) +
            thresholds.map { getString(R.string.calendar_at_least, formatter.getFormattedValue(it.toFloat())) }
        view.removeAllViews()
        labels.zip(shades).forEach { (label, shade) ->
            view.addView(textCell().apply {
                text = label
                textSize = 12f
                setTextColor(contrastingText(shade))
                background = tile(shade)
                minHeight = pixels(28)
            }, weight().apply { setMargins(pixels(2), 0, pixels(2), 0) })
        }
    }

    private fun renderRecords(view: LinearLayout, records: List<Record>, display: DisplayDateTime) {
        view.removeAllViews()
        if (records.isEmpty()) view.addView(recordLine(getString(R.string.calendar_no_records)))
        else records.forEach { view.addView(recordLine(describeRecord(it, display))) }
    }

    private fun renderAllSkills(
        view: LinearLayout, activity: List<DailySkillActivity>, records: List<Record>, display: DisplayDateTime,
    ) {
        view.removeAllViews()
        if (activity.isEmpty()) view.addView(recordLine(getString(R.string.calendar_no_records)))
        val recordsBySkill = records.groupBy { it.skillId }
        activity.forEach { entry ->
            view.addView(recordLine(describeSkillActivity(entry)).apply {
                setTypeface(null, Typeface.BOLD)
                setCompoundDrawablesRelative(requireContext().colorDot(entry.skill.displayColor), null, null, null)
                compoundDrawablePadding = pixels(8)
                ViewCompat.setAccessibilityHeading(this, true)
            })
            recordsBySkill[entry.skill.id].orEmpty().forEach { record ->
                view.addView(recordLine(describeRecord(record, display)).apply {
                    setPaddingRelative(pixels(22), pixels(6), 0, pixels(6))
                })
            }
        }
    }

    private fun describeSkillActivity(entry: DailySkillActivity): String =
        getString(R.string.calendar_skill_amount, entry.skill.name, amount(entry.amount, entry.skill.unit.mapToUI()))

    private fun describeRecord(record: Record, display: DisplayDateTime): String {
        val count = amount(record.count, record.unit.mapToUI())
        return record.timeRange?.let { range ->
            getString(R.string.calendar_record_with_time, display.time(range.start), display.time(range.endInclusive), count)
        } ?: count
    }

    private fun recordLine(label: String) = TextView(requireContext()).apply {
        TextViewCompat.setTextAppearance(this, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body1)
        setPadding(0, pixels(6), 0, pixels(6))
        text = label
    }

    private fun visibleColor(color: Int, surface: Int): Int =
        if (ColorUtils.calculateContrast(color, surface) >= 1.2) color
        else ColorUtils.blendARGB(color, contrastingText(surface), .25f)

    private fun amount(count: Long, unit: UiMeasurementUnit): String =
        if (unit.domainCounterpart == MeasurementUnit.Millis && count % 60_000 != 0L) {
            DateUtils.formatElapsedTime(count / 1_000)
        } else unit.toLongString(count, requireContext())

    private fun showDatePicker(state: ActivityCalendarViewModel.State) {
        childFragmentManager.showDatePicker(
            requireContext(), state.date, state.range.takeUnless { state.period == CalendarPeriod.Month },
            viewModel::selectDate,
        )
    }

    private fun tile(color: Int, outline: Int? = null) = GradientDrawable().apply {
        cornerRadius = pixels(8).toFloat()
        setColor(color)
        if (outline != null) setStroke(pixels(2), outline)
    }

    private fun contrastingText(color: Int): Int =
        if (ColorUtils.calculateContrast(Color.WHITE, color) >= 4.5) Color.WHITE else Color.BLACK

    private fun textCell() = TextView(requireContext()).apply {
        gravity = Gravity.CENTER
        minHeight = pixels(24)
    }

    private fun weight(height: Int = LinearLayout.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(0, height, 1f)

    private fun pixels(value: Int) = value.dp.toPx(requireContext())
}
