package io.github.sirionero.myglass.guest

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Picture
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.StackView
import android.widget.TextView
import io.github.sirionero.myglass.R

/**
 * The view that Android fills with the widget of another app. What is in it was written by that app: whatever it
 * throws while it is measured, drawn or touched stops here, and a line of text takes its place.
 */
@SuppressLint("ViewConstructor")
class GuestView(context: Context) : AppWidgetHostView(context) {
    /** The Home it was made for, and the look of the phone then: for another one it is made again. */
    var owner: Any? = null
    var stamp = 0

    /** Told when a finger comes down on something in the widget that scrolls up and down, with the time of the touch. */
    var scrolls: ((Long) -> Unit)? = null

    /** Told what the widget looks like, now and then: see [look]. Null when it can't be told. */
    var seen: ((Tone?) -> Unit)? = null

    /** Whether the widget's own content could not be shown: the line of text is there in its place. */
    val broken: Boolean get() = cover != null || error?.parent === this

    /** In a picture of the widget, nothing can be touched. */
    private var still = false
    private var error: View? = null
    private var cover: View? = null
    private var covered: View? = null

    private val looks = Looks()
    private var waiting = false
    private val looker = Runnable {
        waiting = false
        looks.looked(SystemClock.uptimeMillis())
        seen?.invoke(toneOf(this))
    }

    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        // The tile leaves the room around it, the same as around the widgets of myGlass.
        setPadding(0, 0, 0, 0)
    }

    /**
     * Shows what the widget says it looks like, for the list to choose from: there is no widget behind it. An app that
     * asks to have one on the Home may send what that very one will be [like].
     */
    fun preview(info: AppWidgetProviderInfo, like: RemoteViews? = null) {
        still = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        try {
            setAppWidget(0, info.clone().apply { initialLayout = info.previewLayout })
            updateAppWidget(like)
        } catch (e: RuntimeException) {
            broke("previewed", e)
        }
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        cover?.let(::removeView)
        covered?.visibility = VISIBLE
        cover = null
        covered = null
        try {
            super.updateAppWidget(remoteViews)
        } catch (e: RuntimeException) {
            broke("updated", e)
        }
        look()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        look()
    }

    /**
     * Has the widget looked at, for who wants to know what it looks like, after something in it changed: what Android
     * brought, its size, a list that has filled. Not each time, see [Looks].
     */
    private fun look() {
        if (seen == null || waiting || width <= 0 || height <= 0) return
        waiting = true
        postDelayed(looker, looks.wait(SystemClock.uptimeMillis()))
    }

    override fun getErrorView(): View = errorText(context).also { error = it }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        try {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        } catch (e: RuntimeException) {
            broke("measured", e)
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
            // The line of text came in the middle of this measure, too late to have a size: it is measured after it.
            post { requestLayout() }
        }
    }

    /**
     * When something in the widget changes, Android draws again only that, and doesn't pass by [dispatchDraw], where
     * what a widget throws is stopped: up to Android 14, a list scrolled down to a picture too large to be drawn took
     * the whole Home with it. So this view is drawn again too. It costs little: what didn't change in it is not.
     */
    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        try {
            super.dispatchDraw(canvas)
        } catch (e: RuntimeException) {
            // Not while it is drawn: what is in it can't change now.
            post { broke("drawn", e) }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (still) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN && scrollsAt(this, event.x, event.y)) scrolls?.invoke(event.eventTime)
        return try {
            super.dispatchTouchEvent(event)
        } catch (e: RuntimeException) {
            broke("touched", e)
            false
        }
    }

    /** Takes the finger away from the widget: the touch has become a long press, which is for the Home. */
    fun letGo() {
        val now = SystemClock.uptimeMillis()
        val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        try {
            super.dispatchTouchEvent(cancel)
        } catch (e: RuntimeException) {
            broke("let go", e)
        } finally {
            cancel.recycle()
        }
    }

    /** The widget as it looks now, to draw it under the finger that carries its tile. */
    fun picture(): Picture? {
        if (width <= 0 || height <= 0) return null
        val picture = Picture()
        return try {
            draw(picture.beginRecording(width, height))
            picture.endRecording()
            picture
        } catch (e: RuntimeException) {
            Log.w(TAG, "The widget $appWidgetId can't be drawn apart", e)
            null
        }
    }

    private fun broke(how: String, e: Throwable) {
        Log.w(TAG, "The widget $appWidgetId of ${appWidgetInfo?.provider?.packageName} threw while it was $how", e)
        if (cover != null) return
        covered = getChildAt(0)?.also { it.visibility = GONE }
        cover = errorText(context).also { addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)) }
    }

    private fun scrollsAt(group: ViewGroup, x: Float, y: Float): Boolean {
        for (at in group.childCount - 1 downTo 0) {
            val child = group.getChildAt(at)
            if (child.visibility != VISIBLE) continue
            val left = x + group.scrollX - child.left
            val top = y + group.scrollY - child.top
            if (left < 0 || top < 0 || left >= child.width || top >= child.height) continue
            // A stack of cards turns with the same gesture, and doesn't say that it scrolls.
            if (child is StackView || child.canScrollVertically(1) || child.canScrollVertically(-1)) return true
            if (child is ViewGroup && scrollsAt(child, left, top)) return true
        }
        return false
    }
}

internal const val TAG = "myGlass"

/** What is shown in place of a widget that can't be. */
internal fun errorText(context: Context): View = TextView(context).apply {
    setText(R.string.guest_broken)
    gravity = Gravity.CENTER
    setTextColor(Color.WHITE)
    textSize = 13f
    val edge = (12 * resources.displayMetrics.density).toInt()
    setPadding(edge, edge, edge, edge)
    setBackgroundColor(Color.argb(110, 0, 0, 0))
}
