package com.konjed.ray.data

import com.konjed.ray.core.VpnState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class UsageTest {
    @Test fun daysMonthsAndTotal() {
        var l = UsageLog()
        l = l.add(LocalDate.of(2026, 11, 30), Bytes(1, 10))
        l = l.add(LocalDate.of(2026, 12, 1), Bytes(2, 20))
        l = l.add(LocalDate.of(2026, 12, 16), Bytes(3, 30))
        l = l.add(LocalDate.of(2026, 12, 16), Bytes(4, 40))
        val d = LocalDate.of(2026, 12, 16)
        assertEquals(Bytes(7, 70), l.today(d))
        assertEquals(Bytes(9, 90), l.month(d))
        assertEquals(Bytes(10, 100), l.total)
        // a new month starts from zero, the total stays, and old days are dropped
        val jan = LocalDate.of(2027, 2, 20)
        assertEquals(Bytes(), l.month(jan))
        l = l.add(jan, Bytes(5, 5))
        assertEquals(1, l.days.size)
        assertEquals(Bytes(15, 105), l.total)
    }

    @Test fun graphKeepsSixtySecondsWhenSpeedChanges() {
        VpnState.resetTraffic(); VpnState.setStep(1000)
        repeat(60) { VpnState.pushTraffic(it.toLong(), 0, 0, 0) }
        VpnState.setStep(250)
        assertEquals(240, VpnState.traffic.value.history.size)
        VpnState.pushTraffic(99, 0, 0, 0, points = 4)
        assertEquals(240, VpnState.traffic.value.history.size)
        VpnState.setStep(1000)
        assertEquals(60, VpnState.traffic.value.history.size)
        assertEquals(99L, VpnState.traffic.value.history.last().first)
        VpnState.resetTraffic()
    }
}
