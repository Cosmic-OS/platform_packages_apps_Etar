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
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.AbsListView
import android.widget.ListView
import android.widget.Button
import android.widget.CompoundButton
import android.widget.GridLayout
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.children
import androidx.core.view.descendants
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import app.cosmic.glass.GlassKind
import app.cosmic.pages.AppLook
import app.cosmic.pages.CosmicPages
import app.cosmic.pages.Dresser
import app.cosmic.pages.PageBook
import app.cosmic.pages.PageLook
import com.android.calendar.AllInOneActivity
import com.android.calendar.DayFragment
import com.android.calendar.agenda.AgendaFragment
import com.android.calendar.event.EditEventFragment
import com.android.calendar.month.MonthByWeekFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.navigation.NavigationView
import ws.xsoh.etar.R

/** The calendar in the theme of the phone: days, weeks and months stand on one sheet of glass under the sky. */
object CalendarLook : PageBook {
    /** How far a sheet keeps from the sides of the screen, in dp. */
    private const val EDGE = 10

    /** How tall a window is that has room for more than a bar above the days, in dp. */
    private const val TALL = 560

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
            "month_today_bgcolor" -> AppLook.faded(accent, 0.12f)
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
            view.setPadding(0, 0, 0, (8 * view.resources.displayMetrics.density).toInt())
            AppLook.glass(dresser, view, 16f)
        }
        return true
    }

    /** The ink of text on an event, or null if the app is to use its own. */
    @JvmStatic
    fun inkOnEvent(context: Context): Int? = if (dresserOf(context) == null) null else PageLook.cardInk(context)

    /** Draws an event that takes [place]. One that is [isBefore] another hides it. False if there is no theme. */
    @JvmStatic
    fun event(context: Context, canvas: Canvas, place: Rect, colour: Int, alpha: Int, isBefore: Boolean, isOpen: Boolean): Boolean {
        dresserOf(context) ?: return false
        val ground = if (isBefore) PageLook.tint(context, PageLook.theme(context)).copy(alpha = 1f).toArgb() else 0
        EventGlass.draw(
            canvas, place.left.toFloat(), place.top.toFloat(), place.right.toFloat(), place.bottom.toFloat(), colour, alpha,
            context.resources.displayMetrics.density, PageLook.isNight(context), ground, isOpen,
        )
        return true
    }

    /** Draws the name and the number of a day in the middle of its column, today's in a drop of the accent. False if there is no theme. */
    @JvmStatic
    fun day(context: Context, canvas: Canvas, name: String, number: String, left: Int, right: Int, height: Int, isToday: Boolean): Boolean {
        val dresser = dresserOf(context) ?: return false
        val density = context.resources.displayMetrics.density
        val ink = PageLook.cardInk(context)
        val x = (left + right) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = PageLook.body(context)
        paint.textSize = 11 * density
        paint.color = AppLook.faded(ink, 0.6f)
        canvas.drawText(name, x, 13 * density, paint)
        val middle = 13 * density + (height - 13 * density) / 2
        number(context, canvas, number, x, middle, isToday, dresser, ink)
        return true
    }

    private fun number(context: Context, canvas: Canvas, number: String, x: Float, middle: Float, isToday: Boolean, dresser: Dresser, ink: Int) {
        val density = context.resources.displayMetrics.density
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (isToday) {
            paint.color = AppLook.accent(dresser)
            canvas.drawCircle(x, middle, 14 * density, paint)
        }
        paint.color = if (isToday) AppLook.onAccent(dresser) else ink
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = AppLook.keyface(dresser, dresser.activity.window.decorView)
        paint.textSize = 16 * density
        val size = Rect()
        paint.getTextBounds(number, 0, number.length, size)
        canvas.drawText(number, x, middle - size.exactCenterY(), paint)
    }

    /** The same for a day of a month. [colour] is that of the text. */
    @JvmStatic
    fun dayOfMonth(context: Context, canvas: Canvas, number: String, left: Int, right: Int, isToday: Boolean, colour: Int): Boolean {
        val dresser = dresserOf(context) ?: return false
        val density = context.resources.displayMetrics.density
        number(context, canvas, number, (left + right) / 2f, 17 * density, isToday, dresser, colour)
        return true
    }

    /** Whether days have no lines between them. */
    @JvmStatic
    fun isWorn(context: Context): Boolean = dresserOf(context) != null

    /** Gives an event of a list its own pane of glass, with a stripe in its [colour]. */
    @JvmStatic
    fun row(view: View, chip: View, colour: Int): Boolean {
        val dresser = dresserOf(view.context) ?: return false
        if (view.getTag(R.id.agenda_item_color) == null) {
            view.setTag(R.id.agenda_item_color, true)
            (view as? ViewGroup)?.getChildAt(0)?.visibility = View.INVISIBLE
            chip.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(chip: View, outline: Outline) = outline.setRoundRect(0, 0, chip.width, chip.height, chip.width / 2f)
            }
            chip.clipToOutline = true
            view.setPadding(0, (9 * view.resources.displayMetrics.density).toInt(), 0, (10 * view.resources.displayMetrics.density).toInt())
            AppLook.glass(dresser, view, 20f)
        }
        val density = view.resources.displayMetrics.density
        chip.layoutParams = (chip.layoutParams as GridLayout.LayoutParams).apply {
            width = (6 * density).toInt()
            height = (36 * density).toInt()
            setGravity(Gravity.CENTER_VERTICAL or Gravity.START)
            marginEnd = (14 * density).toInt()
        }
        return true
    }

    /** Puts what an event is called on a pane in its [colour]. False if there is no theme. */
    @JvmStatic
    fun headline(view: View, colour: Int): Boolean {
        dresserOf(view.context) ?: return false
        val density = view.resources.displayMetrics.density
        if (view.getTag(R.id.event_info_headline) == null) {
            view.setTag(R.id.event_info_headline, true)
            val room = (12 * density).toInt()
            (view.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
                it.setMargins(room, room, room, room / 2)
                view.layoutParams = it
            }
            view.setPadding((20 * density).toInt(), (12 * density).toInt(), room, (16 * density).toInt())
        }
        view.background = EventPane(colour, density, PageLook.isNight(view.context))
        return true
    }

    /** Says when the calendar is looked at, in place of the bar. */
    @JvmStatic
    fun title(activity: Activity, bar: Toolbar, millis: Long, zone: String, view: Int, extra: CharSequence?) {
        if (activity !is AllInOneActivity) return
        val header = activity.findViewById<CalendarHeader>(R.id.cosmic_calendar_header) ?: return
        header.say(millis, zone, view, extra)
        bar.title = ""
        bar.subtitle = ""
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
        val dp = view.resources.displayMetrics.density
        when (fragment) {
            // Nothing in it touches the edge of the glass.
            is DayFragment -> view.setPadding(0, (4 * dp).toInt(), (6 * dp).toInt(), 0)
            is MonthByWeekFragment -> {
                view.setPadding((6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt(), 0)
                (view.findViewById<ViewGroup>(R.id.day_names))?.children?.filter { it.id != R.id.wk_label }?.forEach {
                    (it as TextView).gravity = Gravity.CENTER
                    it.layoutParams = (it.layoutParams as ViewGroup.MarginLayoutParams).apply { marginEnd = 0 }
                }
            }
            is EditEventFragment -> form(view as ViewGroup, dresser)
        }
        view.background = null
        if (part !== view) dresser.head(view)
        // Its events stand on panes of their own.
        if (fragment is AgendaFragment) {
            val side = (EDGE * view.resources.displayMetrics.density).toInt()
            view.setPadding(side, 0, side, 0)
            view.findViewById<ListView>(R.id.agenda_events_list)?.apply {
                cacheColorHint = Color.TRANSPARENT
                divider = ColorDrawable(Color.TRANSPARENT)
                dividerHeight = side * 6 / 10
            }
            return true
        }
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
        // A low window has no room for it.
        if (activity.resources.configuration.screenHeightDp >= TALL && activity.findViewById<View>(R.id.cosmic_calendar_header) == null) {
            (bar.parent as ViewGroup).addView(CalendarHeader(activity as AllInOneActivity, dresser))
            activity.renewTitle()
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
            // What is chosen stands in a drop of the accent.
            val inks = AppLook.choices(AppLook.onAccent(dresser), AppLook.cardInk(drawer))
            val density = drawer.resources.displayMetrics.density
            // The menu copies it for every row, which glass can't be.
            val drop = GradientDrawable().apply {
                cornerRadius = 26 * density
                setColor(AppLook.accent(dresser))
            }
            drawer.itemBackground = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_checked), InsetDrawable(drop, (12 * density).toInt(), 0, (12 * density).toInt(), 0))
                addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
            }
            drawer.itemTextColor = inks
            drawer.itemIconTintList = inks
        }
    }

    /** The page an event is written on. */
    private fun form(page: ViewGroup, dresser: Dresser) {
        val density = page.resources.displayMetrics.density
        page.setPadding(0, (6 * density).toInt(), 0, 0)
        page.findViewById<View>(R.id.calendars_spinner)?.background = null
        dresser.wear(page) {
            val ink = AppLook.cardInk(page)
            page.findViewById<TextView>(R.id.title)?.typeface = AppLook.keyface(dresser, page)
            page.descendants.forEach {
                if (it is Button && it !is CompoundButton) it.setTextColor(AppLook.cardAccent(dresser, page))
                if (it is MaterialButton) it.strokeColor = ColorStateList.valueOf(AppLook.faded(ink, 0.22f))
                // Lines between its parts.
                if (it.layoutParams?.height in 1..(3 * density).toInt() && it !is ViewGroup && it !is TextView) it.background = ColorDrawable(AppLook.faded(ink, 0.12f))
            }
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
