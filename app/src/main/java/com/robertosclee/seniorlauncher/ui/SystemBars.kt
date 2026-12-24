package com.robertosclee.seniorlauncher.ui

import android.app.Activity
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Apps that target Android 15+ are drawn behind the status bar, navigation bar and keyboard. This keeps
 * the whole screen clear of them, like before. Call it in onCreate.
 */
fun Activity.keepClearOfSystemBars() {
    ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { view, insets ->
        val space = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime(),
        )
        view.setPadding(space.left, space.top, space.right, space.bottom)
        view.invalidate()
        WindowInsetsCompat.CONSUMED
    }
}

/** Colours the strips behind the status and navigation bar; Android 15+ ignores window.statusBarColor. */
fun Activity.colorBehindSystemBars(background: Int, bars: Int) {
    val content = findViewById<View>(android.R.id.content)
    content.background = BarStrips(content, background, bars)
}

private class BarStrips(private val view: View, private val background: Int, private val bars: Int) : Drawable() {
    private val paint = Paint()

    override fun draw(canvas: Canvas) {
        canvas.drawColor(background)
        paint.color = bars
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        canvas.drawRect(0f, 0f, w, view.paddingTop.toFloat(), paint)
        canvas.drawRect(0f, h - view.paddingBottom, w, h, paint)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
