package com.previa.app.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.previa.app.data.DiceType

enum class AtlasVariant {
    D6_PIPS,
    D4,
    D6_NUM,
    D8,
    D10,
    D12,
    D20,
    D100_TENS,
    D100_UNITS
}

object DiceTextureAtlas {

    private val D6_PIPS = mapOf(
        1 to listOf(0.50f to 0.50f),
        2 to listOf(0.72f to 0.28f, 0.28f to 0.72f),
        3 to listOf(0.72f to 0.28f, 0.50f to 0.50f, 0.28f to 0.72f),
        4 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f),
        5 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.50f to 0.50f, 0.28f to 0.72f, 0.72f to 0.72f),
        6 to listOf(
            0.28f to 0.25f, 0.72f to 0.25f,
            0.28f to 0.50f, 0.72f to 0.50f,
            0.28f to 0.75f, 0.72f to 0.75f
        )
    )

    fun variantFor(type: DiceType, dieIndex: Int): AtlasVariant = when (type) {
        DiceType.D6_PIPS -> AtlasVariant.D6_PIPS
        DiceType.D4 -> AtlasVariant.D4
        DiceType.D6_NUM -> AtlasVariant.D6_NUM
        DiceType.D8 -> AtlasVariant.D8
        DiceType.D10 -> AtlasVariant.D10
        DiceType.D12 -> AtlasVariant.D12
        DiceType.D20 -> AtlasVariant.D20
        DiceType.D100 -> if (dieIndex == 0) AtlasVariant.D100_TENS else AtlasVariant.D100_UNITS
    }

    fun createAtlasBitmap(variant: AtlasVariant, accentArgb: Int): Bitmap {
        val (cols, rows, labels) = when (variant) {
            AtlasVariant.D6_PIPS -> Triple(3, 2, (1..6).map { it.toString() })
            AtlasVariant.D4 -> Triple(2, 2, (1..4).map { it.toString() })
            AtlasVariant.D6_NUM -> Triple(3, 2, (1..6).map { it.toString() })
            AtlasVariant.D8 -> Triple(4, 2, (1..8).map { it.toString() })
            AtlasVariant.D10 -> Triple(5, 2, (1..10).map { it.toString() })
            AtlasVariant.D12 -> Triple(4, 3, (1..12).map { it.toString() })
            AtlasVariant.D20 -> Triple(5, 4, (1..20).map { it.toString() })
            AtlasVariant.D100_TENS -> Triple(5, 2, listOf("00", "10", "20", "30", "40", "50", "60", "70", "80", "90"))
            AtlasVariant.D100_UNITS -> Triple(5, 2, listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9"))
        }

        val cellSize = 256
        val bmp = Bitmap.createBitmap(cols * cellSize, rows * cellSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgColor = when (variant) {
            AtlasVariant.D6_PIPS -> Color.parseColor("#EFE9DB") // Marfil realista (como imagen 1)
            AtlasVariant.D100_TENS -> Color.parseColor("#1D3D99") // Azul zafiro (imagen 3)
            AtlasVariant.D100_UNITS -> Color.parseColor("#B91C1C") // Rojo carmesí (imagen 3)
            else -> blendDarkWithAccent(accentArgb)
        }
        canvas.drawColor(bgColor)

        val textColor = when (variant) {
            AtlasVariant.D6_PIPS -> Color.parseColor("#141418")
            else -> Color.WHITE
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val pipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141418")
            style = Paint.Style.FILL
        }

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BDB6A4")
            style = Paint.Style.FILL
        }

        for (i in labels.indices) {
            val c = i % cols
            val r = i / cols
            val left = c * cellSize.toFloat()
            val top = r * cellSize.toFloat()

            // Sombreado sutil por celda para dar profundidad
            val cellGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    left + cellSize * 0.5f,
                    top + cellSize * 0.45f,
                    cellSize * 0.65f,
                    Color.argb(30, 255, 255, 255),
                    Color.argb(35, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(left, top, left + cellSize, top + cellSize, cellGrad)

            if (variant == AtlasVariant.D6_PIPS) {
                val value = i + 1
                val pips = D6_PIPS[value].orEmpty()
                val radius = cellSize * 0.088f
                for ((u, v) in pips) {
                    val px = left + u * cellSize
                    val py = top + v * cellSize
                    canvas.drawCircle(px, py, radius * 1.15f, rimPaint)
                    canvas.drawCircle(px, py, radius, pipPaint)
                }
            } else {
                val label = labels[i]
                val isTriangle = variant == AtlasVariant.D4 || variant == AtlasVariant.D8 ||
                    variant == AtlasVariant.D20
                val yOffset = if (isTriangle) cellSize * 0.64f else cellSize * 0.54f
                textPaint.textSize = when {
                    label.length >= 2 && variant == AtlasVariant.D20 -> cellSize * 0.30f
                    label.length >= 2 -> cellSize * 0.34f
                    isTriangle -> cellSize * 0.38f
                    else -> cellSize * 0.46f
                }

                val fm = textPaint.fontMetrics
                val centerY = yOffset - (fm.ascent + fm.descent) * 0.5f
                canvas.drawText(label, left + cellSize * 0.5f, centerY, textPaint)

                // Subrayado para distinguir 6 y 9 (igual que dados físicos de imagen 2 y 3)
                if (label == "6" || label == "9") {
                    val lineY = centerY + fm.descent * 0.9f
                    val halfW = textPaint.measureText(label) * 0.35f
                    val underPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = textColor
                        strokeWidth = cellSize * 0.025f
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(
                        left + cellSize * 0.5f - halfW,
                        lineY,
                        left + cellSize * 0.5f + halfW,
                        lineY,
                        underPaint
                    )
                }
            }
        }

        return bmp
    }

    private fun blendDarkWithAccent(accentArgb: Int): Int {
        val r = (Color.red(accentArgb) * 0.25f + 24f).toInt().coerceIn(0, 255)
        val g = (Color.green(accentArgb) * 0.25f + 24f).toInt().coerceIn(0, 255)
        val b = (Color.blue(accentArgb) * 0.25f + 34f).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
