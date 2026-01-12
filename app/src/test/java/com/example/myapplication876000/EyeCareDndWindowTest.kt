package com.example.myapplication876000

import com.example.myapplication876000.worker.EyeCareReminderWorker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EyeCareDndWindowTest {

    @Test
    fun dnd_startLessThanEnd_insideAndOutside() {
        // 9:00 -> 18:00
        assertTrue(EyeCareReminderWorker.isInDndWindow(9, 18, 9))
        assertTrue(EyeCareReminderWorker.isInDndWindow(9, 18, 17))
        assertFalse(EyeCareReminderWorker.isInDndWindow(9, 18, 18))
        assertFalse(EyeCareReminderWorker.isInDndWindow(9, 18, 8))
    }

    @Test
    fun dnd_crossMidnight_insideAndOutside() {
        // 22:00 -> 8:00
        assertTrue(EyeCareReminderWorker.isInDndWindow(22, 8, 22))
        assertTrue(EyeCareReminderWorker.isInDndWindow(22, 8, 23))
        assertTrue(EyeCareReminderWorker.isInDndWindow(22, 8, 0))
        assertTrue(EyeCareReminderWorker.isInDndWindow(22, 8, 7))
        assertFalse(EyeCareReminderWorker.isInDndWindow(22, 8, 8))
        assertFalse(EyeCareReminderWorker.isInDndWindow(22, 8, 21))
    }

    @Test
    fun dnd_startEqualsEnd_disabled() {
        assertFalse(EyeCareReminderWorker.isInDndWindow(8, 8, 8))
        assertFalse(EyeCareReminderWorker.isInDndWindow(0, 0, 12))
    }
}

