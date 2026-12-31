/*
 * Copyright (C) 2026 Cosmic-OS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.android.calendar.cosmic

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import app.cosmic.glass.GlassKind
import app.cosmic.pages.AppLook
import app.cosmic.pages.CosmicPages
import app.cosmic.pages.Dresser
import app.cosmic.pages.PageBook
import app.cosmic.pages.PageLook
import com.android.calendar.AllInOneActivity
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.navigation.NavigationView
import ws.xsoh.etar.R

/** The calendar in the theme of the phone: days, weeks and months stand on one sheet of glass under the sky. */
object CalendarLook : PageBook {
    /** How far a sheet keeps from the sides of the screen, in dp. */
    private const val EDGE = 10

    @JvmStatic
    fun install(app: Application) = CosmicPages.install(app, this)

    /** The colour called [name] on glass, or null if the app is to use its own, as its widgets do. */
    fun colour(context: Context, name: String?): Int? {
        val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.firstOrNull { it is Activity } as? Activity ?: return null
        val dresser = CosmicPages.of(activity) ?: return null
        val theme = PageLook.theme(activity)
        val ink = PageLook.cardInk(activity)
        val accent = AppLook.cardAccent(dresser, activity.window.decorView)
        return when (name) {
            "week_today", "today_highlight_color", "month_today_number", "mini_month_today_outline_color" -> accent
            "week_saturday", "week_sunday", "month_saturday", "month_sunday", "month_day_names_color" -> AppLook.faded(ink, 0.62f)
            "calendar_date_banner_text_color", "month_day_number", "month_event_color", "month_mini_day_number", "agenda_item_standard_color" -> ink
            "calendar_hour_label", "month_event_extra_color", "month_event_other_color", "agenda_item_where_text_color" -> AppLook.faded(ink, 0.6f)
            "month_day_number_other", "month_other_month_day_number", "month_event_extra_other_color", "month_week_num_color" -> AppLook.faded(ink, 0.38f)
            "agenda_item_declined_color", "agenda_item_where_declined_text_color" -> AppLook.faded(ink, 0.45f)
            "calendar_hour_background", "month_bgcolor", "month_focus_month_bgcolor" -> Color.TRANSPARENT
            // What is still to come is a little lighter than what has been.
            "calendar_future_bg_color" -> AppLook.faded(Color.WHITE, if (PageLook.isNight(activity)) 0.035f else 0.24f)
            "month_other_bgcolor" -> AppLook.faded(ink, 0.035f)
            "calendar_grid_line_inner_horizontal_color", "calendar_grid_line_inner_vertical_color", "month_grid_lines" -> AppLook.faded(ink, 0.1f)
            "calendar_grid_area_selected", "pressed", "day_clicked_background_color", "day_event_clicked_background_color", "month_selected_week_bgcolor" -> AppLook.faded(accent, 0.26f)
            "month_today_bgcolor" -> AppLook.faded(accent, 0.16f)
            // Names of days stay in place while the rows go on below them, so nothing may be seen through.
            "agenda_day_background" -> PageLook.tint(activity, theme).toArgb()
            "agenda_item_primary" -> Color.TRANSPARENT
            "agenda_item_secondary" -> AppLook.faded(ink, 0.035f)
            "staggered_event_shadow_color" -> PageLook.tint(activity, theme).toArgb()
            else -> null
        }
    }

    /** Puts the name of a day on a strip of glass, below which the rows go on. False if there is no theme. */
    @JvmStatic
    fun strip(view: View): Boolean {
        val dresser = dresserOf(view.context) ?: return false
        if (view.getTag(R.id.floating_action_button) == null) {
            view.setTag(R.id.floating_action_button, true)
            AppLook.glass(dresser, view, 16f)
        }
        return true
    }

    /** The colour of the line that shows what time it is, or null for the app's own. */
    @JvmStatic
    fun now(context: Context): Int? = colour(context, "week_today")

    private fun dresserOf(context: Context): Dresser? =
        (generateSequence(context) { (it as? ContextWrapper)?.baseContext }.firstOrNull { it is Activity } as? Activity)?.let(CosmicPages::of)

    override fun dress(activity: Activity, fragment: Fragment?, view: View, dresser: Dresser): Boolean {
        if (fragment == null) {
            dresser.head(view)
            if (activity is AllInOneActivity) main(activity, dresser)
            return activity is AllInOneActivity
        }
        // Its pages are made of settings, which are dressed as everywhere.
        if (fragment is androidx.preference.PreferenceFragmentCompat) return false
        val part = view.findViewById<View>(R.id.event_info_scroll_view) ?: view
        view.background = null
        if (part !== view) dresser.head(view)
        sheet(part, dresser)
        return true
    }

    private fun main(activity: Activity, dresser: Dresser) {
        val bar = activity.findViewById<Toolbar>(R.id.toolbar)
        // This one opens the drawer, and doesn't lead back.
        dresser.wear(bar) {
            val ink = AppLook.ink(dresser)
            bar.navigationIcon = activity.getDrawable(R.drawable.ic_menu_navigator)?.mutate()?.apply { setTint(ink) }
            for (i in 0 until bar.childCount) (bar.getChildAt(i) as? TextView)?.typeface = PageLook.typeface(activity, dresser.theme)
        }
        val button = activity.findViewById<FloatingActionButton>(R.id.floating_action_button)
        button.shapeAppearanceModel = button.shapeAppearanceModel.withCornerSize(RelativeCornerSize(0.5f))
        dresser.wear(button) {
            button.backgroundTintList = ColorStateList.valueOf(AppLook.accent(dresser))
            button.imageTintList = ColorStateList.valueOf(AppLook.onAccent(dresser))
        }
        val drawer = activity.findViewById<NavigationView>(R.id.navigation_view)
        AppLook.glass(dresser, drawer, 30f, GlassKind.SHEET)
        dresser.wear(drawer) {
            // What is chosen has the accent behind it already.
            val inks = ColorStateList.valueOf(AppLook.cardInk(drawer))
            drawer.itemTextColor = inks
            drawer.itemIconTintList = inks
        }
    }

    private fun sheet(part: View, dresser: Dresser) {
        val side = (EDGE * part.resources.displayMetrics.density).toInt()
        (part.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            it.setMargins(side, it.topMargin, side, side)
            part.layoutParams = it
        }
        part.clipToOutline = true
        dresser.glass(part)
        (part as? AbsListView)?.cacheColorHint = Color.TRANSPARENT
        part.doOnLayout { part.invalidateOutline() }
    }
}
