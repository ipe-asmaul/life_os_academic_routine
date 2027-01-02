package com.lifeos

import android.app.WallpaperManager
import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.view.WindowManager
import com.lifeos.domain.Entry
import com.lifeos.domain.Routine
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object Wallpaper {
    private val header = DateTimeFormatter.ofPattern("EEEE · dd MMM", Locale.ENGLISH)
    private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    /** Today's whole routine: finished items are dimmed and the current one is highlighted. */
    fun render(entries: List<Entry>, now: LocalDateTime, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), 0xFF0B1020.toInt(), 0xFF111A2E.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        fill.shader = RadialGradient(width * 0.9f, height * 0.15f, width.toFloat(), 0x556366F1, 0, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        fill.shader = null

        val unit = width / 100f
        val left = unit * 7
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun draw(value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
            text.textSize = size
            text.color = color
            text.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            val fitted = TextUtils.ellipsize(value, text, width - x - left, TextUtils.TruncateAt.END)
            canvas.drawText(fitted, 0, fitted.length, x, y, text)
        }

        // The top part stays empty for the lock-screen clock.
        draw(now.format(header).uppercase(Locale.ENGLISH), left, height * 0.23f, unit * 4.2f, 0xFF60A5FA.toInt(), true)

        val today = Routine.forDate(entries, now.toLocalDate())
        val current = Routine.current(entries, now)
        val top = height * 0.255f
        if (today.isEmpty()) {
            draw("Nothing scheduled today", left, top + unit * 8, unit * 5, 0xFFF8FAFC.toInt())
            return bitmap
        }
        val row = minOf(unit * 8.5f, (height * 0.92f - top) / today.size)
        val size = minOf(unit * 3.7f, row * 0.5f)
        today.forEachIndexed { i, e ->
            val y = top + row * i
            val isCurrent = e.id == current?.id
            val past = e.end <= now.toLocalTime()
            if (isCurrent) {
                fill.color = 0xFF2563EB.toInt()
                canvas.drawRoundRect(left - unit * 3, y + row * 0.08f, width - left + unit * 3, y + row * 0.96f, unit * 2, unit * 2, fill)
            }
            val baseline = y + row * 0.52f + size * 0.35f
            val strong = if (past) 0x66F8FAFC else 0xFFF8FAFC.toInt()
            val soft = if (past) 0x6694A3B8 else if (isCurrent) 0xFFDBEAFE.toInt() else 0xFF94A3B8.toInt()
            draw(e.start.format(clock), left, baseline, size * 0.9f, soft)
            draw(e.title, left + unit * 20, baseline, size, strong, isCurrent)
        }
        return bitmap
    }

    @Suppress("DEPRECATION")
    private fun screenSize(context: Context): Pair<Int, Int> {
        val windows = context.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= 30) {
            val bounds = windows.maximumWindowMetrics.bounds
            return minOf(bounds.width(), bounds.height()) to maxOf(bounds.width(), bounds.height())
        }
        val metrics = android.util.DisplayMetrics()
        windows.defaultDisplay.getRealMetrics(metrics)
        return minOf(metrics.widthPixels, metrics.heightPixels) to maxOf(metrics.widthPixels, metrics.heightPixels)
    }

    /** Sets home and lock screens. Returns null on success, otherwise why Android refused. */
    @Synchronized
    fun update(context: Context, force: Boolean = false): String? {
        val store = Store(context)
        val entries = store.entries()
        val now = LocalDateTime.now(Sync.zone)
        val today = Routine.forDate(entries, now.toLocalDate())
        val signature = "${now.toLocalDate()}|${Routine.current(entries, now)?.id}|" +
            "${today.count { it.end <= now.toLocalTime() }}|${today.hashCode()}"
        if (!force && signature == store.applied) return null
        val manager = WallpaperManager.getInstance(context)
        if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) return "This phone does not allow apps to set the wallpaper."
        return try {
            val (w, h) = screenSize(context)
            val bitmap = render(entries, now, w, h)
            val id = manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            bitmap.recycle()
            if (id == 0) "Android rejected the wallpaper." else { store.applied = signature; null }
        } catch (e: Exception) {
            "Could not set the wallpaper: ${e.message}"
        }
    }
}
