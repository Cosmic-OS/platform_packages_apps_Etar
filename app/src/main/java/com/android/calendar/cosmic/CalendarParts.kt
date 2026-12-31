/*
 * Copyright (C) 2026 Cosmic-OS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.android.calendar.cosmic

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import app.cosmic.glass.GlassKind
import app.cosmic.pages.AppLook
import app.cosmic.pages.Dresser
import com.android.calendar.AllInOneActivity
import com.android.calendar.CalendarController.ViewType
import com.google.android.material.navigation.NavigationView
import ws.xsoh.etar.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** An event as coloured glass: what is behind it can be seen, its colour is a stripe at the start, and light falls on its upper edge. */
object EventGlass {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val box = RectF()

    /** [ground] is what an event that stands before another hides that with, or 0 for one that stands alone. An [isOpen] invitation is only a rim. */
    fun draw(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, colour: Int, alpha: Int, density: Float, night: Boolean, ground: Int = 0, isOpen: Boolean = false) {
        if (right - left < 1 || bottom - top < 1) return
        val much = alpha / 255f
        box.set(left, top, right, bottom)
        val round = minOf(10 * density, box.height() / 2.4f, box.width() / 3)
        if (ground != 0) {
            fill.color = ground
            canvas.drawRoundRect(box, round, round, fill)
        }
        fill.color = faded(colour, (if (isOpen) 0.1f else if (night) 0.46f else 0.36f) * much)
        canvas.drawRoundRect(box, round, round, fill)
        fill.color = Color.BLACK
        fill.shader = LinearGradient(0f, top, 0f, top + minOf(box.height(), 26 * density), faded(Color.WHITE, (if (night) 0.16f else 0.34f) * much), faded(Color.WHITE, 0f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(box, round, round, fill)
        fill.shader = null
        // Too narrow a pane has no room for more than its colour.
        if (box.width() > 14 * density && !isOpen) {
            fill.color = faded(colour, much)
            val from = left + 3 * density
            val apart = minOf(4 * density, box.height() / 5)
            canvas.drawRoundRect(from, top + apart, from + 3 * density, bottom - apart, 1.5f * density, 1.5f * density, fill)
        }
        rim.strokeWidth = (if (isOpen) 1.4f else 0.8f) * density
        box.inset(rim.strokeWidth / 2, rim.strokeWidth / 2)
        rim.color = faded(if (isOpen) colour else ColorUtils.blendARGB(colour, Color.WHITE, 0.45f), (if (isOpen) 0.9f else 0.6f) * much)
        canvas.drawRoundRect(box, round, round, rim)
    }

    private fun faded(colour: Int, much: Float) = ColorUtils.setAlphaComponent(colour, (much.coerceIn(0f, 1f) * 255).toInt())
}

/** The same behind a view. */
class EventPane(private val colour: Int, private val density: Float, private val night: Boolean) : Drawable() {
    override fun draw(canvas: Canvas) = EventGlass.draw(canvas, bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), colour, 255, density, night)
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Below the bar: the month or the day in the letters of the theme, and the four ways to look at it on one pane of glass. */
@SuppressLint("ViewConstructor")
class CalendarHeader(private val activity: AllInOneActivity, private val dresser: Dresser) : LinearLayout(activity) {
    private val name = TextView(activity)
    private val line = TextView(activity)
    private val views = LinkedHashMap<Int, TextView>()
    private var chosen = 0

    init {
        id = R.id.cosmic_calendar_header
        orientation = VERTICAL
        // The pane is a little wider than the text above it.
        clipToPadding = false
        setPadding(px(22), 0, px(12), px(12))
        name.maxLines = 1
        name.includeFontPadding = false
        name.isAccessibilityHeading = true
        line.textSize = 15f
        line.maxLines = 1
        AppLook.title(dresser, name, 40f)
        dresser.wear(line) { line.setTextColor(AppLook.muted(dresser)) }
        addView(name, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(line, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(4) })
        val pane = LinearLayout(activity)
        val gap = px(4)
        pane.setPadding(gap, gap, gap, gap)
        AppLook.glass(dresser, pane, 24f, GlassKind.CARD)
        for ((view, text, item) in listOf(
            Triple(ViewType.AGENDA, R.string.agenda_view, R.id.agenda_menu_item), Triple(ViewType.DAY, R.string.day_view, R.id.day_menu_item),
            Triple(ViewType.WEEK, R.string.week_view, R.id.week_menu_item), Triple(ViewType.MONTH, R.string.month_view, R.id.month_menu_item),
        )) {
            val key = TextView(activity)
            key.setText(text)
            key.gravity = Gravity.CENTER
            key.textSize = 14f
            key.maxLines = 1
            key.isClickable = true
            key.isFocusable = true
            key.setOnClickListener { activity.findViewById<NavigationView>(R.id.navigation_view).menu.performIdentifierAction(item, 0) }
            views[view] = key
            pane.addView(key, LayoutParams(0, px(40), 1f))
        }
        addView(pane, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = px(14)
            marginStart = px(-10)
        })
        dresser.wear(this, ::light)
    }

    /** Shows the moment [millis] as somebody sees it who looks at a [view], one of the calendar's view types. [extra] is what else there is to say. */
    fun say(millis: Long, zone: String, view: Int, extra: CharSequence?) {
        val at = Instant.ofEpochMilli(millis).atZone(runCatching { ZoneId.of(zone) }.getOrDefault(ZoneId.systemDefault()))
        val language = Locale.getDefault()
        fun pattern(what: String) = at.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(language, what), language))
        val isDay = view == ViewType.DAY
        name.text = if (isDay) at.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, language).capital(language) else at.month.getDisplayName(TextStyle.FULL_STANDALONE, language).capital(language)
        line.text = when {
            isDay -> pattern("dMMMMy")
            extra.isNullOrEmpty() || view == ViewType.AGENDA -> pattern("y")
            else -> "${pattern("y")} · $extra"
        }
        if (view != chosen) {
            chosen = view
            light()
        }
    }

    private fun light() = views.forEach { (view, key) ->
        val isChosen = view == chosen
        key.isSelected = isChosen
        key.background = if (isChosen) app.cosmic.pages.PageLook.glass(key, dresser.sky.backdrop, dresser.theme, ROUND, GlassKind.CHOSEN, dresser.theme.accent) else null
        key.setTextColor(if (isChosen) AppLook.onAccent(dresser) else AppLook.cardInk(key))
    }

    private fun String.capital(language: Locale) = replaceFirstChar { it.titlecase(language) }

    private fun px(dp: Int) = (dp * resources.displayMetrics.density).toInt()

    private companion object {
        val ROUND = androidx.compose.ui.unit.Dp(20f)
    }
}
