package com.theskillapp.skillapp.shared.chart

import android.graphics.Canvas
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.components.YAxis
import com.github.mikephil.charting.renderer.XAxisRenderer
import com.github.mikephil.charting.utils.MPPointF
import com.github.mikephil.charting.utils.Transformer
import com.github.mikephil.charting.utils.Utils
import com.github.mikephil.charting.utils.ViewPortHandler

class MultilineXAxisRenderer(
    viewPortHandler: ViewPortHandler?,
    xAxis: XAxis?,
    trans: Transformer?
) : XAxisRenderer(viewPortHandler, xAxis, trans) {
    constructor(chart: TheBarChart) : this(
        chart.viewPortHandler,
        chart.xAxis,
        chart.getTransformer(YAxis.AxisDependency.LEFT)
    )

    private var previousLabelRight = Float.NEGATIVE_INFINITY

    override fun renderAxisLabels(canvas: Canvas) {
        previousLabelRight = Float.NEGATIVE_INFINITY
        super.renderAxisLabels(canvas)
    }

    override fun drawLabel(
        c: Canvas,
        formattedLabel: String,
        x: Float,
        y: Float,
        anchor: MPPointF,
        angleDegrees: Float,
    ) {
        val lines = formattedLabel.split('\n')
        val width = lines.maxOf(mAxisLabelPaint::measureText)
        val left = x - width * anchor.x
        val right = left + width
        val gap = Utils.convertDpToPixel(4f)
        if (left < 0f || right > mViewPortHandler.chartWidth || left < previousLabelRight + gap) return

        lines.forEachIndexed { index, line ->
            Utils.drawXAxisValue(c, line, x, y + index * mAxisLabelPaint.fontSpacing,
                mAxisLabelPaint, anchor, angleDegrees)
        }
        previousLabelRight = right
    }
}
