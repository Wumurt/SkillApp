package com.theskillapp.skillapp.ui.skills.recyclerview.skill

import android.graphics.drawable.GradientDrawable
import androidx.core.view.isVisible
import com.theskillapp.skillapp.databinding.SkillsItemBinding
import com.theskillapp.skillapp.domain.model.Skill
import com.theskillapp.skillapp.shared.Dimension.Companion.dp
import com.theskillapp.skillapp.shared.displayColor
import com.theskillapp.skillapp.shared.recyclerview.BaseViewHolder
import com.theskillapp.skillapp.shared.recyclerview.itemdecoration.fakecardview.PartOfFakeCardView
import com.theskillapp.skillapp.shared.tracking.RecordUtil
import com.theskillapp.skillapp.ui.skills.SkillsFragmentCallback

class SkillViewHolder(
    private val binding: SkillsItemBinding,
    private val recordUtil: RecordUtil,
    callback: SkillsFragmentCallback,
) : BaseViewHolder(binding), PartOfFakeCardView {
    private val viewModel = binding.viewModel!!
    private val originalBackground = binding.card.cardBackgroundColor
    private val colorAccent = GradientDrawable().apply {
        cornerRadius = 2.dp.toPx(binding.root.context).toFloat()
    }

    init {
        binding.skillColorAccent.background = colorAccent
        viewModel.startDrag.observe(lifecycleOwner) {
            callback.startDrag(this)
        }

        viewModel.navigateToDetails.observe(lifecycleOwner) { skill ->
            callback.navigateToSkillDetail(binding.card, skill)
        }

        viewModel.showRecordsAdded.observe(lifecycleOwner, recordUtil::notifyRecordsAdded)
    }

    fun setItem(item: Skill) {
        viewModel.setSkill(item)
        isSmall = item.isInAGroup
    }

    internal fun applyCardStyle(style: SkillCardStyle) {
        val skill = viewModel.skill.value ?: return
        binding.skillColorAccent.isVisible = style.showAccent
        if (style == SkillCardStyle.Original) {
            binding.card.setCardBackgroundColor(originalBackground)
            return
        }

        val title = binding.name.currentTextColor
        val background = style.backgroundColor(
            originalBackground.defaultColor, skill.displayColor, title, binding.totalTime.currentTextColor,
        )
        binding.card.setCardBackgroundColor(background)
        if (style.showAccent) colorAccent.setColor(style.accentColor(background, skill.displayColor, title))
    }

    var isSmall: Boolean
        get() = binding.isSmall
        set(value) = binding.setIsSmall(value)

    var isHighlighted: Boolean
        get() = binding.isHighlighted
        set(value) = binding.setIsHighlighted(value)

    override val cardId get() = viewModel.groupId
}
