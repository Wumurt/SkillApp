package com.theskillapp.skillapp.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class SkillColorsTest : FunSpec({
    test("custom HEX colors are opaque and accept six digits in either case") {
        val color = 0xFFA9D7F3.toInt()
        parseSkillColorHex(" #a9d7f3 ") shouldBe color
        parseSkillColorHex("A9D7F3") shouldBe color
        skillColorHex(color) shouldBe "#A9D7F3"
        parseSkillColorHex("#00GG00") shouldBe null
        parseSkillColorHex("#80A9D7F3") shouldBe null
    }

    test("saved colors remain reusable and an imported color is shown only once") {
        val saved = 0xFFAABBCC.toInt()
        val imported = 0xFF112233.toInt()
        val standard = 0xFFCAB8F0.toInt()
        val options = setOf("#AABBCC", "#aabbcc", "#CAB8F0", "invalid")
        customSkillColors(options, imported, listOf(standard)) shouldBe listOf(imported, saved)
        customSkillColors(options, saved, listOf(standard)) shouldBe listOf(saved)
    }

    test("pastels do not reassign the automatic colors of existing skills") {
        automaticSkillColor(1) shouldBe 0xFF8658D7.toInt()
        automaticSkillColor(8) shouldBe 0xFF5763CE.toInt()
        automaticSkillColor(9) shouldBe automaticSkillColor(1)
    }
})
