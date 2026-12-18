/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.agupta07505.smartisland.model.CalendarRules
import com.agupta07505.smartisland.model.NextEvent

internal object CalendarReader {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context,
            Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Next 24 hours only, skips all-day, cancelled and declined events. */
    fun nextEvent(context: Context, nowMs: Long): NextEvent? {
        if (!hasPermission(context)) return null
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, nowMs)
            ContentUris.appendId(it, nowMs + CalendarRules.LOOK_AHEAD_MS)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Events.STATUS,
            CalendarContract.Events.SELF_ATTENDEE_STATUS
        )
        val events = ArrayList<NextEvent>()
        try {
            context.contentResolver.query(uri, projection, null, null, "${CalendarContract.Instances.BEGIN} ASC")
                ?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(3) == 1
                    val cancelled = !c.isNull(4) && c.getInt(4) == CalendarContract.Events.STATUS_CANCELED
                    val declined = !c.isNull(5) && c.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                    if (allDay || cancelled || declined) continue
                    events += NextEvent(title = c.getString(0).orEmpty(), beginMs = c.getLong(1), endMs = c.getLong(2))
                }
            }
        } catch (e: Exception) {
            AppLogRecorder.e("CalendarReader", "Could not read the calendar", e)
        }
        return CalendarRules.pickNext(events, nowMs)
    }

    /** Événements du jour (panneau agenda Ocelys), triés par début. */
    fun todayEvents(context: Context, nowMs: Long): List<NextEvent> {
        if (!hasPermission(context)) return emptyList()
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dayStart = calendar.timeInMillis
        val dayEnd = dayStart + 24L * 60L * 60L * 1000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, dayStart)
            ContentUris.appendId(it, dayEnd)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Events.STATUS,
            CalendarContract.Events.SELF_ATTENDEE_STATUS
        )
        val events = ArrayList<NextEvent>()
        try {
            context.contentResolver.query(
                uri, projection, null, null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                while (c.moveToNext() && events.size < 32) {
                    val cancelled = !c.isNull(4) &&
                        c.getInt(4) == CalendarContract.Events.STATUS_CANCELED
                    val declined = !c.isNull(5) &&
                        c.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                    if (cancelled || declined) continue
                    events += NextEvent(
                        title = c.getString(0).orEmpty(),
                        beginMs = c.getLong(1),
                        endMs = c.getLong(2)
                    )
                }
            }
        } catch (e: Exception) {
            AppLogRecorder.e("CalendarReader", "Could not read today events", e)
        }
        return events
    }

    /**
     * Prochains événements (BUG-035) : de maintenant à [days] jours,
     * triés chronologiquement, journée entière comprise, annulés et
     * refusés exclus. Lecture à l'ouverture du panneau seulement,
     * aucun polling, plafond [limit] lu puis annoncé par le panneau.
     * Le panneau sépare lui-même « aujourd'hui » et « prochains ».
     */
    fun upcomingEvents(
        context: Context,
        nowMs: Long,
        days: Int = 14,
        limit: Int = 64
    ): List<NextEvent> {
        if (!hasPermission(context)) return emptyList()
        val endMs = nowMs + days.coerceIn(1, 31).toLong() * 24L * 60L * 60L * 1000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, nowMs)
            ContentUris.appendId(it, endMs)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Events.STATUS,
            CalendarContract.Events.SELF_ATTENDEE_STATUS
        )
        val events = ArrayList<NextEvent>()
        try {
            context.contentResolver.query(
                uri, projection, null, null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                while (c.moveToNext() && events.size < limit) {
                    val cancelled = !c.isNull(4) &&
                        c.getInt(4) == CalendarContract.Events.STATUS_CANCELED
                    val declined = !c.isNull(5) &&
                        c.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                    if (cancelled || declined) continue
                    events += NextEvent(
                        title = c.getString(0).orEmpty(),
                        beginMs = c.getLong(1),
                        endMs = c.getLong(2)
                    )
                }
            }
        } catch (e: Exception) {
            AppLogRecorder.e("CalendarReader", "Could not read upcoming events", e)
        }
        return events.sortedBy { it.beginMs }
    }
}
