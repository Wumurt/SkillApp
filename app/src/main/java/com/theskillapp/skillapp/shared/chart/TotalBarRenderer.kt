package com.theskillapp.skillapp.shared.chart

import android.graphics.Canvas
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.renderer.BarChartRenderer
import com.github.mikephil.charting.utils.Utils
import kotlin.math.ceil

/** Draws the total above a stacked bar at the same position as a regular bar label. */
internal class TotalBarRenderer(private val chart: BarChart) :
    BarChartRenderer(chart, chart.animator, chart.viewPortHandler) {
    override fun drawValues(canvas: Canvas) {
        val bars = chart.barData?.getDataSetByIndex(0) ?: return
        if (!bars.isStacked) {
            super.drawValues(canvas)
            return
        }
        if (!bars.isDrawValuesEnabled || !isDrawingValuesAllowed(chart)) return

        applyValueTextStyle(bars)
        val transformer = chart.getTransformer(bars.axisDependency)
        val viewport = chart.viewPortHandler
        val point = FloatArray(2)
        val offset = Utils.convertDpToPixel(4.5f)
        val visibleCount = ceil(bars.entryCount * chart.animator.phaseX).toInt()
        for (index in 0 until visibleCount) {
            val entry = bars.getEntryForIndex(index)
            if (entry.y <= 0f) continue
            point[0] = entry.x
            point[1] = entry.y * chart.animator.phaseY
            transformer.pointValuesToPixel(point)
            if (viewport.isInBoundsX(point[0]) && viewport.isInBoundsY(point[1])) {
                drawValue(canvas, bars.valueFormatter.getBarLabel(entry), point[0], point[1] - offset,
                    bars.getValueTextColor(index))
            }
        }
    }
}
