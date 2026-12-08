package com.fueltrack.ai

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Always format with Locale.US so numbers stay Latin digits even on an Arabic-locale phone. */
fun fmtNum(d: Double): String =
    if (d % 1.0 == 0.0) String.format(Locale.US, "%.0f", d) else String.format(Locale.US, "%.1f", d)

fun fmtInt(d: Double): String = String.format(Locale.US, "%,d", d.roundToInt())

fun r1(x: Double): Double = Math.round(x * 10.0) / 10.0

/** Parses numbers typed with Latin, Arabic-Indic or Persian digits and "," or "." decimals. */
fun parseNum(s: String): Double? {
    val sb = StringBuilder()
    for (ch in s.trim()) {
        when (ch) {
            in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
            in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
            '\u066B', ',' -> sb.append('.')
            else -> sb.append(ch)
        }
    }
    return sb.toString().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
}

private val shortFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
private val longFmt = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)

fun dayTitle(epochDay: Long, today: Long): String = when (epochDay) {
    today -> "Today"
    today - 1 -> "Yesterday"
    else -> LocalDate.ofEpochDay(epochDay).format(shortFmt)
}

fun dayFull(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(longFmt)
