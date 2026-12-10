package com.luna.autoedit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

object TacticalOverlayFactory {
    fun createBadgeOverlay(title: String, clipIndex: Int, verticalTikTok: Boolean): Bitmap {
        val w = if (verticalTikTok) 720 else 1280
        val h = if (verticalTikTok) 1280 else 720
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 15, 23, 42) }
        val accent = if (clipIndex % 2 == 0) Color.parseColor("#38BDF8") else Color.parseColor("#A855F7")
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; color = accent
        }
        val box = if (verticalTikTok) RectF(60f, 130f, 660f, 220f) else RectF(44f, 40f, 460f, 118f)
        c.drawRoundRect(box, 22f, 22f, pillPaint)
        c.drawRoundRect(box, 22f, 22f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = if (verticalTikTok) 36f else 32f; typeface = Typeface.DEFAULT_BOLD
        }
        c.drawText(title.take(20), box.left + 28f, box.centerY() + 12f, textPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.parseColor("#38BDF8")
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.WHITE
            pathEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
        }
        val cx1 = w * (if (clipIndex % 2 == 0) 0.35f else 0.65f)
        val cy1 = h * 0.46f
        val cx2 = w * (if (clipIndex % 2 == 0) 0.65f else 0.35f)
        val cy2 = h * 0.56f
        c.drawLine(cx1, cy1, cx2, cy2, dashPaint)
        c.drawCircle(cx1, cy1, 40f, ringPaint)
        ringPaint.color = Color.parseColor("#F43F5E")
        c.drawCircle(cx2, cy2, 40f, ringPaint)
        return bmp
    }
}
