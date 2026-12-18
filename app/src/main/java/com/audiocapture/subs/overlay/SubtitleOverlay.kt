package com.audiocapture.subs.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import com.audiocapture.subs.R
import kotlin.math.abs

/**
 * A draggable subtitle window drawn on top of other apps.
 * All methods must be called on the main thread.
 */
class SubtitleOverlay(
    context: Context,
    private val showOriginal: Boolean,
    private val onCloseRequested: () -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val root: View = LayoutInflater.from(context).inflate(R.layout.overlay_subtitles, null)
    private val statusView: TextView = root.findViewById(R.id.overlay_status)
    private val originalView: TextView = root.findViewById(R.id.overlay_original)
    private val translationView: TextView = root.findViewById(R.id.overlay_translation)

    private val history = ArrayDeque<Subtitle>()
    private var attached = false

    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        y = context.resources.displayMetrics.heightPixels / 2
    }

    init {
        root.findViewById<ImageButton>(R.id.overlay_close).setOnClickListener { onCloseRequested() }
        originalView.visibility = View.GONE
        enableDragging()
    }

    fun show() {
        if (!attached) {
            windowManager.addView(root, layoutParams)
            attached = true
        }
    }

    fun dismiss() {
        if (attached) {
            windowManager.removeView(root)
            attached = false
        }
    }

    fun setStatus(text: String) {
        statusView.text = text
    }

    fun showSubtitle(original: String, translation: String) {
        history.addLast(Subtitle(original, translation))
        while (history.size > HISTORY_SIZE) history.removeFirst()

        translationView.text = history.joinToString("\n") { it.translation }
        if (showOriginal && original != translation) {
            originalView.text = history.joinToString("\n") { it.original }
            originalView.visibility = View.VISIBLE
        } else {
            originalView.visibility = View.GONE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun enableDragging() {
        var startY = 0
        var touchStartY = 0f
        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = layoutParams.y
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - touchStartY
                    if (abs(dy) > DRAG_SLOP_PX && attached) {
                        layoutParams.y = (startY + dy).toInt().coerceAtLeast(0)
                        windowManager.updateViewLayout(root, layoutParams)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private data class Subtitle(val original: String, val translation: String)

    private companion object {
        const val HISTORY_SIZE = 2
        const val DRAG_SLOP_PX = 4
    }
}
