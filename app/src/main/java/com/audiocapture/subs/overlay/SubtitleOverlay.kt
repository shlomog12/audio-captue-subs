package com.audiocapture.subs.overlay

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.audiocapture.subs.R
import com.audiocapture.subs.settings.AppSettings
import com.audiocapture.subs.settings.OverlayBounds
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The floating subtitle window drawn over other apps.
 *
 * It has two forms: a panel with subtitles and controls, and a small bubble used when
 * nobody is speaking or when the user minimizes it. All methods run on the main thread.
 */
class SubtitleOverlay(
    private val context: Context,
    private val settings: AppSettings,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun onCloseRequested()
        fun onPauseToggled()
        fun onOpenAppRequested()
    }

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())

    private val root: View = LayoutInflater.from(context).inflate(R.layout.overlay_subtitles, null)
    private val panel: LinearLayout = root.findViewById(R.id.overlay_panel)
    private val toolbar: View = root.findViewById(R.id.overlay_toolbar)
    private val statusDot: View = root.findViewById(R.id.overlay_dot)
    private val statusView: TextView = root.findViewById(R.id.overlay_status)
    private val pauseButton: ImageButton = root.findViewById(R.id.overlay_pause)
    private val activityBar: View = root.findViewById(R.id.overlay_activity)
    private val textArea: View = root.findViewById(R.id.overlay_text_area)
    private val originalView: TextView = root.findViewById(R.id.overlay_original)
    private val translationView: TextView = root.findViewById(R.id.overlay_translation)
    private val resizeHandle: View = root.findViewById(R.id.overlay_resize)
    private val bubble: View = root.findViewById(R.id.overlay_bubble)
    private val bubbleDot: View = root.findViewById(R.id.overlay_bubble_dot)

    private val history = ArrayDeque<Subtitle>()
    private var partialText: String? = null
    private var attached = false
    private var minimizedByUser = false
    private var collapsedForQuiet = false
    private var statusIsError = false
    private val bubblePulse: ValueAnimator = ObjectAnimator.ofFloat(bubbleDot, View.ALPHA, 1f, 0.2f).apply {
        duration = PULSE_MS
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
    }

    private val screenWidth get() = context.resources.displayMetrics.widthPixels
    private val screenHeight get() = context.resources.displayMetrics.heightPixels
    private val minWidth get() = (MIN_WIDTH_DP * density).roundToInt()
    private val defaultWidth get() = screenWidth - (DEFAULT_MARGIN_DP * 2 * density).roundToInt()

    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
    }
    private var panelWidth = 0

    private val quietRunnable = Runnable { onQuiet() }

    init {
        val saved = settings.overlayBounds
        panelWidth = saved?.width?.takeIf { it >= minWidth }?.coerceAtMost(screenWidth) ?: defaultWidth
        layoutParams.x = saved?.x ?: ((screenWidth - panelWidth) / 2)
        layoutParams.y = saved?.y ?: (screenHeight * 0.6).roundToInt()
        panel.layoutParams.width = panelWidth

        val regular = ResourcesCompat.getFont(context, R.font.rubik)
        translationView.typeface = regular?.let { Typeface.create(it, TRANSLATION_WEIGHT, false) }
        originalView.typeface = regular

        root.findViewById<View>(R.id.overlay_close).setOnClickListener { callbacks.onCloseRequested() }
        pauseButton.setOnClickListener { callbacks.onPauseToggled() }
        root.findViewById<View>(R.id.overlay_text_smaller).setOnClickListener { changeTextSize(-TEXT_STEP_SP) }
        root.findViewById<View>(R.id.overlay_text_larger).setOnClickListener { changeTextSize(TEXT_STEP_SP) }
        root.findViewById<View>(R.id.overlay_minimize).setOnClickListener {
            minimizedByUser = true
            showBubble()
        }
        statusView.setOnClickListener { if (statusIsError) callbacks.onOpenAppRequested() }
        textArea.setOnLongClickListener {
            copyLatest()
            true
        }

        enableDragging(toolbar)
        enableBubbleGestures()
        enableResizing()
        applyTheme(settings.overlayTheme)
        applyTextSize()
    }

    fun show() {
        if (attached) return
        windowManager.addView(root, layoutParams)
        attached = true
        scheduleQuietCheck()
    }

    fun dismiss() {
        handler.removeCallbacksAndMessages(null)
        bubblePulse.cancel()
        if (attached) {
            windowManager.removeView(root)
            attached = false
        }
    }

    fun setStatus(text: String, isError: Boolean = false) {
        statusIsError = isError
        statusView.text = text
        statusView.setTextColor(
            context.getColor(if (isError) R.color.overlay_error else R.color.overlay_text_secondary)
        )
        statusDot.background.setTint(
            context.getColor(if (isError) R.color.overlay_error else R.color.overlay_accent)
        )
        if (isError && collapsedForQuiet) showPanel()
    }

    /** Shows the moving progress line while speech is being processed. */
    fun setActive(active: Boolean) {
        activityBar.visibility = if (active) View.VISIBLE else View.INVISIBLE
        if (active) bubblePulse.start() else bubblePulse.end()
    }

    fun setPaused(paused: Boolean) {
        pauseButton.setImageResource(if (paused) R.drawable.ic_play else R.drawable.ic_pause)
        pauseButton.contentDescription =
            context.getString(if (paused) R.string.action_resume else R.string.action_pause)
    }

    /** Text the provider is still refining (streaming providers only). */
    fun showPartial(original: String) {
        partialText = original
        onSpeech()
        render(animate = false)
    }

    fun showSubtitle(original: String, translation: String) {
        partialText = null
        history.addLast(Subtitle(original, translation))
        while (history.size > HISTORY_SIZE) history.removeFirst()
        onSpeech()
        render(animate = true)
    }

    private fun render(animate: Boolean) {
        val latest = history.lastOrNull()
        translationView.text = dimAllButLast(history.map { it.translation })

        // Without a translation (same language) the original would just repeat it.
        val originalAddsInfo = latest == null || latest.original != latest.translation
        val originals = if (settings.showOriginalText && originalAddsInfo) {
            history.map { it.original } + listOfNotNull(partialText)
        } else {
            listOfNotNull(partialText)
        }
        originalView.text = dimAllButLast(originals)
        originalView.visibility = if (originals.isEmpty()) View.GONE else View.VISIBLE

        if (animate) {
            translationView.alpha = 0f
            translationView.animate().alpha(1f).setDuration(FADE_MS).start()
        }
    }

    private fun dimAllButLast(lines: List<String>): CharSequence {
        val builder = SpannableStringBuilder()
        lines.forEachIndexed { index, line ->
            if (index > 0) builder.append('\n')
            val start = builder.length
            builder.append(line)
            if (index < lines.lastIndex) {
                builder.setSpan(
                    ForegroundColorSpan(Color.argb(140, 255, 255, 255)),
                    start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        return builder
    }

    private fun onSpeech() {
        if (collapsedForQuiet && !minimizedByUser) showPanel()
        scheduleQuietCheck()
    }

    private fun scheduleQuietCheck() {
        handler.removeCallbacks(quietRunnable)
        handler.postDelayed(quietRunnable, QUIET_TIMEOUT_MS)
    }

    private fun onQuiet() {
        if (!settings.compactWhenQuiet || statusIsError) return
        history.clear()
        partialText = null
        translationView.text = ""
        originalView.visibility = View.GONE
        if (!minimizedByUser) {
            collapsedForQuiet = true
            showBubble()
        }
    }

    private fun showBubble() {
        panel.visibility = View.GONE
        bubble.visibility = View.VISIBLE
        // Keep the bubble at the panel's trailing edge so it does not jump across the screen.
        layoutParams.x = (layoutParams.x + panelWidth - bubbleSizePx()).coerceIn(0, screenWidth - bubbleSizePx())
        updateLayout()
    }

    private fun showPanel() {
        if (panel.visibility == View.VISIBLE) return
        collapsedForQuiet = false
        minimizedByUser = false
        bubble.visibility = View.GONE
        panel.visibility = View.VISIBLE
        layoutParams.x = (layoutParams.x + bubbleSizePx() - panelWidth).coerceIn(0, maxOf(0, screenWidth - panelWidth))
        updateLayout()
        scheduleQuietCheck()
    }

    private fun bubbleSizePx() = (BUBBLE_DP * density).roundToInt()

    private fun changeTextSize(deltaSp: Float) {
        settings.subtitleTextSizeSp += deltaSp
        applyTextSize()
    }

    private fun applyTextSize() {
        val size = settings.subtitleTextSizeSp
        translationView.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        originalView.setTextSize(TypedValue.COMPLEX_UNIT_SP, size * ORIGINAL_TEXT_RATIO)
    }

    private fun applyTheme(theme: OverlayTheme) {
        val outline = theme == OverlayTheme.OUTLINE
        panel.setBackgroundResource(
            when (theme) {
                OverlayTheme.DARK -> R.drawable.overlay_background
                OverlayTheme.TRANSLUCENT -> R.drawable.overlay_background_translucent
                OverlayTheme.OUTLINE -> android.R.color.transparent
            }
        )
        toolbar.setBackgroundResource(if (outline) R.drawable.overlay_toolbar_pill else 0)
        val shadowRadius = if (outline) OUTLINE_SHADOW_RADIUS else 0f
        listOf(translationView, originalView).forEach {
            it.setShadowLayer(shadowRadius, 0f, 0f, Color.BLACK)
        }
    }

    private fun copyLatest() {
        val latest = history.lastOrNull() ?: return
        val text = if (latest.original == latest.translation) latest.original
        else "${latest.original}\n${latest.translation}"
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun enableDragging(handleView: View) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        handleView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layoutParams.x
                    startY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    moveTo(startX + (event.rawX - touchX).roundToInt(), startY + (event.rawY - touchY).roundToInt())
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    saveBounds()
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun enableBubbleGestures() {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false
        bubble.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layoutParams.x
                    startY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (dragging || abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        dragging = true
                        moveTo(startX + dx.roundToInt(), startY + dy.roundToInt())
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        saveBounds()
                    } else {
                        view.performClick()
                        showPanel()
                    }
                }
            }
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun enableResizing() {
        var startWidth = 0
        var touchX = 0f
        resizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startWidth = panelWidth
                    touchX = event.rawX
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxWidth = screenWidth - layoutParams.x
                    panelWidth = (startWidth + (event.rawX - touchX).roundToInt()).coerceIn(minWidth, maxWidth)
                    panel.layoutParams.width = panelWidth
                    panel.requestLayout()
                    updateLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    saveBounds()
                    true
                }
                else -> false
            }
        }
    }

    private fun moveTo(x: Int, y: Int) {
        val width = if (panel.visibility == View.VISIBLE) panelWidth else bubbleSizePx()
        layoutParams.x = x.coerceIn(0, maxOf(0, screenWidth - width))
        layoutParams.y = y.coerceIn(0, maxOf(0, screenHeight - root.height))
        updateLayout()
    }

    private fun updateLayout() {
        if (attached) windowManager.updateViewLayout(root, layoutParams)
    }

    private fun saveBounds() {
        if (panel.visibility != View.VISIBLE) return
        settings.overlayBounds = OverlayBounds(layoutParams.x, layoutParams.y, panelWidth)
    }

    private data class Subtitle(val original: String, val translation: String)

    private companion object {
        const val HISTORY_SIZE = 2
        const val QUIET_TIMEOUT_MS = 6_000L
        const val FADE_MS = 180L
        const val PULSE_MS = 600L
        const val TEXT_STEP_SP = 2f
        const val ORIGINAL_TEXT_RATIO = 0.78f
        const val TRANSLATION_WEIGHT = 600
        const val OUTLINE_SHADOW_RADIUS = 10f
        const val MIN_WIDTH_DP = 200
        const val DEFAULT_MARGIN_DP = 8
        const val BUBBLE_DP = 52
    }
}
