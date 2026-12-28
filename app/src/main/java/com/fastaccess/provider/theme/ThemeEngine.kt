package com.fastaccess.provider.theme

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import androidx.annotation.StyleRes
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.view.WindowInsetsControllerCompat
import com.danielstone.materialaboutlibrary.MaterialAboutActivity
import com.fastaccess.R
import com.fastaccess.helper.PrefGetter
import com.fastaccess.helper.ViewHelper
import com.fastaccess.ui.base.BaseActivity
import com.fastaccess.ui.modules.login.LoginActivity
import com.fastaccess.ui.modules.login.chooser.LoginChooserActivity
import com.fastaccess.ui.modules.main.donation.DonateActivity
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions

/**
 * Created by Kosh on 07 Jun 2017, 6:52 PM
 */

object ThemeEngine {

    fun apply(activity: BaseActivity<*, *>) {
        if (hasTheme(activity)) {
            return
        }
        val themeMode = PrefGetter.getThemeType(activity)
        activity.setTheme(getTheme(themeMode))
        applyColors(activity, themeMode)
        setTaskDescription(activity)
        applyNavBarColor(activity)
    }

    fun applyForAbout(activity: MaterialAboutActivity) {
        val themeMode = PrefGetter.getThemeType(activity)
        when (themeMode) {
            PrefGetter.LIGHT -> activity.setTheme(R.style.AppTheme_AboutActivity_Light)
            PrefGetter.DARK -> activity.setTheme(R.style.AppTheme_AboutActivity_Dark)
            PrefGetter.AMLOD -> activity.setTheme(R.style.AppTheme_AboutActivity_Amlod)
            PrefGetter.MID_NIGHT_BLUE -> activity.setTheme(R.style.AppTheme_AboutActivity_Midnight)
            PrefGetter.BLUISH -> activity.setTheme(R.style.AppTheme_AboutActivity_Bluish)
        }
        applyColors(activity, themeMode)
        setTaskDescription(activity)
        applyNavBarColor(activity)
    }

    /**
     * A context to show what the app looks like in a theme which is not the current one.
     */
    fun createPreviewContext(context: Context, @StyleRes theme: Int): Context {
        val themed = ContextThemeWrapper(context, theme)
        val preview = if (DynamicColors.isDynamicColorAvailable()) {
            DynamicColors.wrapContextIfAvailable(themed, colorOptions(context))
        } else {
            themed.theme.applyStyle(getAccentOverlay(PrefGetter.getThemeColor(context)), true)
            themed
        }
        preview.theme.applyStyle(theme, false) // colours from an accent colour come without the theme they are for
        getSurfaceOverlay(theme)?.let { preview.theme.applyStyle(it, true) }
        return preview
    }

    /**
     * Android 12 and later generate the colours from the wallpaper or from the accent colour, older versions use the accent colour only.
     */
    private fun applyColors(activity: Activity, themeMode: Int) {
        if (DynamicColors.isDynamicColorAvailable()) {
            DynamicColors.applyToActivityIfAvailable(activity, colorOptions(activity))
        } else {
            activity.theme.applyStyle(getAccentOverlay(PrefGetter.getThemeColor(activity)), true)
        }
        getSurfaceOverlay(getTheme(themeMode))?.let { activity.theme.applyStyle(it, true) }
    }

    private fun colorOptions(context: Context): DynamicColorsOptions {
        val options = DynamicColorsOptions.Builder()
        if (!PrefGetter.isWallpaperColorsEnabled()) {
            val colors = context.resources.obtainTypedArray(R.array.theme_colors_hex)
            options.setContentBasedSource(colors.getColor(PrefGetter.getThemeColor(context) - 1, Color.BLUE))
            colors.recycle()
        }
        return options.build()
    }

    private fun applyNavBarColor(activity: Activity) {
        if (PrefGetter.isNavBarTintingDisabled()) return
        if (PrefGetter.getThemeType() != PrefGetter.LIGHT) {
            activity.window.navigationBarColor = ViewHelper.getSurfaceContainerColor(activity)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) { // earlier versions can not show dark buttons
            activity.window.navigationBarColor = ViewHelper.getSurfaceContainerColor(activity)
            WindowInsetsControllerCompat(activity.window, activity.window.decorView).isAppearanceLightNavigationBars = true
        }
    }

    @StyleRes private fun getTheme(themeMode: Int): Int = when (themeMode) {
        PrefGetter.DARK -> R.style.ThemeDark
        PrefGetter.AMLOD -> R.style.ThemeAmlod
        PrefGetter.MID_NIGHT_BLUE -> R.style.ThemeMidnight
        PrefGetter.BLUISH -> R.style.ThemeBluish
        else -> R.style.ThemeLight
    }

    private fun getSurfaceOverlay(@StyleRes theme: Int): Int? = when (theme) {
        R.style.ThemeAmlod -> R.style.ThemeOverlay_Surface_Amlod
        R.style.ThemeMidnight -> R.style.ThemeOverlay_Surface_Midnight
        R.style.ThemeBluish -> R.style.ThemeOverlay_Surface_Bluish
        else -> null
    }

    @StyleRes private fun getAccentOverlay(themeColor: Int): Int = when (themeColor) {
        PrefGetter.RED -> R.style.ThemeOverlay_Accent_Red
        PrefGetter.PINK -> R.style.ThemeOverlay_Accent_Pink
        PrefGetter.PURPLE -> R.style.ThemeOverlay_Accent_Purple
        PrefGetter.DEEP_PURPLE -> R.style.ThemeOverlay_Accent_DeepPurple
        PrefGetter.INDIGO -> R.style.ThemeOverlay_Accent_Indigo
        PrefGetter.LIGHT_BLUE -> R.style.ThemeOverlay_Accent_LightBlue
        PrefGetter.CYAN -> R.style.ThemeOverlay_Accent_Cyan
        PrefGetter.TEAL -> R.style.ThemeOverlay_Accent_Teal
        PrefGetter.GREEN -> R.style.ThemeOverlay_Accent_Green
        PrefGetter.LIGHT_GREEN -> R.style.ThemeOverlay_Accent_LightGreen
        PrefGetter.LIME -> R.style.ThemeOverlay_Accent_Lime
        PrefGetter.YELLOW -> R.style.ThemeOverlay_Accent_Yellow
        PrefGetter.AMBER -> R.style.ThemeOverlay_Accent_Amber
        PrefGetter.ORANGE -> R.style.ThemeOverlay_Accent_Orange
        PrefGetter.DEEP_ORANGE -> R.style.ThemeOverlay_Accent_DeepOrange
        else -> R.style.ThemeOverlay_Accent_Blue
    }

    private fun setTaskDescription(activity: Activity) {
        activity.setTaskDescription(ActivityManager.TaskDescription(activity.getString(R.string.app_name),
                BitmapFactory.decodeResource(activity.resources, R.mipmap.ic_launcher), ViewHelper.getSurfaceColor(activity)))
    }

    private fun hasTheme(activity: BaseActivity<*, *>) = (activity is LoginChooserActivity || activity is LoginActivity ||
            activity is DonateActivity)
}