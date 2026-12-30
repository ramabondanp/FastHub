package com.fastaccess.helper

import android.app.Activity
import android.app.Application
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.ColorInt
import androidx.annotation.RequiresApi
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.fastaccess.R

/**
 * Android 15 and later draw the app behind the system bars and ignore the colours the app sets for them. This keeps the content of
 * every activity between the bars and the keyboard, and draws the colours behind the bars, like earlier versions do.
 */
object SystemBars : Application.ActivityLifecycleCallbacks {

    @JvmStatic fun register(application: Application) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) application.registerActivityLifecycleCallbacks(this)
    }

    /**
     * Has no effect before Android 15, use the colours of the window there.
     */
    fun setColors(activity: Activity, @ColorInt statusBar: Int, @ColorInt navigationBar: Int, isLight: Boolean) {
        val background = activity.findViewById<View>(android.R.id.content)?.background as? BarsDrawable ?: return
        background.setColors(statusBar, navigationBar)
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightNavigationBars = isLight
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (activity.isFinishing || isTranslucent(activity)) return
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val background = BarsDrawable()
        content.background = background
        val hasSurfaceColor = activity.theme.resolveAttribute(R.attr.colorSurface, TypedValue(), true) // not in those of the libraries
        val surface = if (hasSurfaceColor) ViewHelper.getSurfaceColor(activity) else ViewHelper.getWindowBackground(activity)
        val navigationBar = if (!hasSurfaceColor || PrefGetter.isNavBarTintingDisabled()) {
            surface
        } else {
            ViewHelper.getSurfaceContainerColor(activity)
        }
        setColors(activity, surface, navigationBar, PrefGetter.getThemeType(activity) == PrefGetter.LIGHT)
        val window = activity.window
        window.isNavigationBarContrastEnforced = false
        val softInputMode = window.attributes.softInputMode
        if (softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST == WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED) {
            // otherwise Android may also move the window up for the keyboard
            window.setSoftInputMode(softInputMode or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        ViewCompat.setOnApplyWindowInsetsListener(content) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            // these draw behind the status bar themselves, so that the drawer covers it
            val fitsStatusBar = content.getChildAt(0)?.let { ViewCompat.getFitsSystemWindows(it) } ?: false
            content.setPadding(bars.left, if (fitsStatusBar) 0 else bars.top, bars.right, maxOf(bars.bottom, keyboard.bottom))
            background.setNavigationBarHeight(bars.bottom)
            WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, if (fitsStatusBar) bars.top else 0, 0, 0))
                    .build()
        }
        ViewCompat.requestApplyInsets(content)
    }

    private fun isTranslucent(activity: Activity): Boolean {
        val attributes = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent))
        return try {
            attributes.getBoolean(0, false)
        } finally {
            attributes.recycle()
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private class BarsDrawable : Drawable() {
        private val paint = Paint()
        private var color = 0
        private var navigationBarColor = 0
        private var navigationBarHeight = 0

        fun setColors(@ColorInt color: Int, @ColorInt navigationBarColor: Int) {
            this.color = color
            this.navigationBarColor = navigationBarColor
            invalidateSelf()
        }

        fun setNavigationBarHeight(height: Int) {
            navigationBarHeight = height
            invalidateSelf()
        }

        override fun draw(canvas: Canvas) {
            val top = (bounds.bottom - navigationBarHeight).toFloat()
            paint.color = color
            canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), top, paint)
            paint.color = navigationBarColor
            canvas.drawRect(bounds.left.toFloat(), top, bounds.right.toFloat(), bounds.bottom.toFloat(), paint)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
