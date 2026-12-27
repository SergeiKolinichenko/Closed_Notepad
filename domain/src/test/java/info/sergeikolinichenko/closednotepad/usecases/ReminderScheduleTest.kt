package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.models.ReminderRepeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderScheduleTest {

    private val zone = ZoneId.of("Europe/Sofia")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun daily_keepsWallClockAcrossDaylightSaving() {
        // Summer time ends on 25 October 2026 in Sofia
        val next = ReminderSchedule.nextAfter(at("2026-10-24T09:00"), ReminderRepeat.DAILY, at("2026-10-24T09:00"), zone)
        assertEquals(at("2026-10-25T09:00"), next)
    }

    @Test
    fun weekly_afterLongPause_givesFirstFutureTime() {
        val next = ReminderSchedule.nextAfter(at("2026-01-03T10:00"), ReminderRepeat.WEEKLY, at("2026-12-27T12:00"), zone)
        assertEquals(at("2027-01-02T10:00"), next)
    }

    @Test
    fun monthly_onThe31st_fallsOnLastDayOfShortMonth() {
        val next = ReminderSchedule.nextAfter(at("2027-01-31T08:00"), ReminderRepeat.MONTHLY, at("2027-02-01T00:00"), zone)
        assertEquals(at("2027-02-28T08:00"), next)
    }

    @Test
    fun oneOff_isUsedUpAfterRinging() {
        val ring = ReminderSchedule.ring(Reminder(1, at("2026-12-27T10:00")), at("2026-12-27T10:00"), zone)
        assertTrue(ring.notify)
        assertFalse(ring.newPeriod)
        assertNull(ring.next)
    }

    @Test
    fun repeating_movesOnAndStartsNewPeriod() {
        val reminder = Reminder(1, at("2026-12-27T10:00"), ReminderRepeat.DAILY, resetChecks = true)
        val ring = ReminderSchedule.ring(reminder, at("2026-12-27T09:59:30"), zone)
        assertTrue(ring.notify)
        assertTrue(ring.newPeriod)
        assertEquals(at("2026-12-28T10:00"), ring.next?.time)
    }

    @Test
    fun snoozedRepeating_ringsOnceAndKeepsSchedule() {
        val reminder = Reminder(1, at("2026-12-28T10:00"), ReminderRepeat.DAILY)
        val snoozed = ReminderSchedule.snooze(reminder, 1, at("2026-12-27T10:00"), 10 * 60_000L)
        assertEquals(at("2026-12-27T10:10"), snoozed.nextRing)
        val ring = ReminderSchedule.ring(snoozed, at("2026-12-27T10:10"), zone)
        assertTrue(ring.notify)
        assertFalse(ring.newPeriod)
        assertEquals(reminder, ring.next)
    }

    @Test
    fun snoozeAfterOneOffRang_makesNewOneOff() {
        val snoozed = ReminderSchedule.snooze(null, 7, 1000, 3_600_000)
        assertEquals(Reminder(7, 3_601_000), snoozed)
    }

    @Test
    fun earlyAlarm_doesNotRing() {
        val reminder = Reminder(1, at("2026-12-27T10:00"))
        val ring = ReminderSchedule.ring(reminder, at("2026-12-27T09:00"), zone)
        assertFalse(ring.notify)
        assertEquals(reminder, ring.next)
    }

    @Test
    fun listChecks_toggleMovesCheckedToEnd_andUncheckAll() {
        val items = listOf(NoteItem("a", "Milk"), NoteItem("b", "Bread"), NoteItem("c", "Eggs", isChecked = true))
        val toggled = ListChecks.toggle(NoteType.CHECKLIST, items, "a")
        assertEquals(listOf("b", "c", "a"), toggled.map { it.id })
        val back = ListChecks.toggle(NoteType.CHECKLIST, toggled, "a")
        assertEquals(listOf("b", "a", "c"), back.map { it.id })
        assertTrue(ListChecks.uncheckAll(toggled).none { it.isChecked })
    }
}
