package com.theskillapp.skillapp.shared.chart

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.test.platform.app.InstrumentationRegistry
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.utils.Transformer
import com.github.mikephil.charting.utils.Utils
import com.github.mikephil.charting.utils.ViewPortHandler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultilineXAxisRendererTest {
    @Test
    fun labelsOnANarrowAxisKeepBothLinesAndDoNotOverlap() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            Utils.init(instrumentation.targetContext)
            val width = Utils.convertDpToPixel(200f).toInt()
            val height = Utils.convertDpToPixel(160f).toInt()
            val viewport = ViewPortHandler().apply {
                setChartDimens(width.toFloat(), height.toFloat())
                val side = Utils.convertDpToPixel(15f)
                restrainViewPort(side, 0f, side, height / 2f)
            }
            val transform = Transformer(viewport).apply {
                prepareMatrixValuePx(0f, 6f, 1f, 0f)
                prepareMatrixOffset(false)
            }
            val axis = XAxis().apply {
                position = XAxis.XAxisPosition.BOTTOM
                textSize = 17f
                mEntries = FloatArray(7) { it.toFloat() }
                mEntryCount = mEntries.size
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float) = "${10 + value.toInt()}\nсент."
                }
            }
            val renderer = MultilineXAxisRenderer(viewport, axis, transform)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val rows = mutableMapOf<Float, MutableList<Pair<Float, Float>>>()
                val canvas = object : Canvas(bitmap) {
                    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                        val bounds = Rect()
                        paint.getTextBounds(text, 0, text.length, bounds)
                        rows.getOrPut(y) { mutableListOf() }.add((x + bounds.left) to (x + bounds.right))
                    }
                }
                renderer.renderAxisLabels(canvas)

                assertEquals(2, rows.size)
                assertEquals(rows.values.first().size, rows.values.last().size)
                for (line in rows.values) {
                    assertTrue(line.size in 2..6)
                    assertTrue(line.all { (left, right) -> left >= 0f && right <= bitmap.width })
                    assertTrue(line.zipWithNext().all { (first, next) -> first.second < next.first })
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
