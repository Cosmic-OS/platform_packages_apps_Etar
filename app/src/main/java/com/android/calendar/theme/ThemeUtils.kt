package com.android.calendar.theme

import android.content.Context
import com.android.calendar.theme.model.Theme
import kotlin.text.lowercase

object ThemeUtils {


    val Context.isPureBlackModeEnabled: Boolean
        get() = false

    /** By day and by night as the phone is. */
    fun getTheme(context: Context): Theme = Theme.SYSTEM

    fun getSuffix(context: Context): String {
        val theme = getTheme(context)
        when (theme) {
            Theme.SYSTEM -> if (isSystemInDarkTheme(context)) {
                return if (context.isPureBlackModeEnabled) "_" + "black" else "_" + "dark"
            } else {
                return ""
            }
            Theme.LIGHT -> return ""
            Theme.DARK -> return if (context.isPureBlackModeEnabled) "_" + "black" else "_" + "dark"
            Theme.BLACK -> return "_" + theme.name.lowercase()
            else -> throw IllegalArgumentException("Unknown theme: " + theme)
        }
    }

}
