package pl.cashshare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.cashshare.data.Debt
import pl.cashshare.data.DebtWithRepayments
import pl.cashshare.data.Entry
import pl.cashshare.data.Money
import pl.cashshare.data.Person
import pl.cashshare.data.PersonWithDebts
import pl.cashshare.data.Repayment
import pl.cashshare.data.entries
import pl.cashshare.data.currentPayDeadline
import pl.cashshare.data.firstCharge
import pl.cashshare.data.hasEnded
import pl.cashshare.data.isSettled
import pl.cashshare.data.nextInstalment
import pl.cashshare.data.periods
import pl.cashshare.data.remaining
import pl.cashshare.data.toEpochMillis
import pl.cashshare.ui.screens.splitEvenly
import pl.cashshare.util.Remind
import pl.cashshare.util.Updates
import java.time.LocalDate

class LogicTest {
    private fun owed(title: String, minor: Long) = DebtWithRepayments(
        Debt(personId = 1, direction = 1, title = title, amountMinor = minor, currency = "PLN"), emptyList(),
    )

    @Test fun reminderTextHasNoNames() {
        val pl = java.util.Locale.forLanguageTag("pl-PL")
        val prev = java.util.Locale.getDefault()
        java.util.Locale.setDefault(pl)
        try {
            val zl = Money.format(2000, "PLN")
            assertEquals("Internet $zl", Remind.items(listOf(owed("Internet", 2000))))
            assertEquals("Internet $zl",
                Remind.groupBody("Internet", listOf("Jan Kowalski" to listOf(owed("Internet", 2000)), "Ola" to listOf(owed("Internet", 2000)))))
            assertEquals("Internet (Jan $zl, Ola ${Money.format(3000, "PLN")})",
                Remind.groupBody("Internet", listOf("Jan Kowalski" to listOf(owed("Internet", 2000)), "Ola" to listOf(owed("Internet", 3000)))))
        } finally { java.util.Locale.setDefault(prev) }
    }

    @Test fun parseAmounts() {
        assertEquals(1250L, Money.parse("12,50"))
        assertEquals(120050L, Money.parse("1 200.5"))
        assertEquals(100L, Money.parse("1"))
        assertNull(Money.parse(""))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-5"))
        assertEquals("12.5", Money.toInput(1250))
    }

    @Test fun splitAddsUp() {
        assertEquals(listOf(34L, 33L, 33L), splitEvenly(100, 3))
        assertEquals(100L, splitEvenly(100, 7).sum())
        assertTrue(splitEvenly(100, 0).isEmpty())
    }

    @Test fun monthlyPeriods() {
        val start = LocalDate.of(2027, 1, 10)
        val d = Debt(personId = 1, direction = 1, title = "Netflix", amountMinor = 2000, currency = "PLN",
            monthly = true, startDate = start.toEpochMillis())
        assertEquals(0L, d.periods(LocalDate.of(2026, 12, 8)))
        assertEquals(start, d.nextInstalment(LocalDate.of(2026, 12, 8)))
        assertEquals(1L, d.periods(LocalDate.of(2027, 1, 10)))
        assertEquals(LocalDate.of(2027, 2, 10), d.nextInstalment(LocalDate.of(2027, 1, 15)))
        assertEquals(3L, d.periods(LocalDate.of(2027, 3, 10)))
    }

    @Test fun releaseNotesPickLanguage() {
        val body = "## en\n- Group SMS\n- **Widget**\n## pl\n- Grupowy SMS\n"
        assertEquals(listOf("Grupowy SMS"), Updates.notesFor(body, "pl"))
        assertEquals(listOf("Group SMS", "Widget"), Updates.notesFor(body, "de"))
        val generated = "## What's Changed\n* Cash Share 1.0.6 by @someone in https://github.com/x/y/pull/8\n\n**Full Changelog**: https://x"
        assertEquals(listOf("Cash Share 1.0.6"), Updates.notesFor(generated, "pl"))
    }

    @Test fun monthlyPayWindow() {
        val d = Debt(personId = 1, direction = 1, title = "Internet", amountMinor = 2000, currency = "PLN", monthly = true,
            startDate = LocalDate.of(2027, 1, 15).toEpochMillis(), payFromDay = 1, payToDay = 10)
        // Charged on the 1st, starting in the start month.
        assertEquals(LocalDate.of(2027, 1, 1), d.firstCharge())
        assertEquals(2L, d.periods(LocalDate.of(2027, 2, 1)))
        assertEquals(LocalDate.of(2027, 2, 10), d.currentPayDeadline(LocalDate.of(2027, 2, 5)))
        assertEquals(LocalDate.of(2027, 3, 1), d.nextInstalment(LocalDate.of(2027, 2, 5)))
        val late = d.copy(payFromDay = 25, payToDay = 31)
        assertEquals(LocalDate.of(2027, 2, 28), late.currentPayDeadline(LocalDate.of(2027, 2, 26)))
    }

    @Test fun monthlyWithPlannedEnd() {
        val d = Debt(personId = 1, direction = 1, title = "Internet", amountMinor = 2000, currency = "PLN", monthly = true,
            startDate = LocalDate.of(2027, 1, 10).toEpochMillis(), endDate = LocalDate.of(2027, 3, 10).toEpochMillis())
        assertEquals(LocalDate.of(2027, 2, 10), d.nextInstalment(LocalDate.of(2027, 1, 15)))
        assertFalse(d.hasEnded(LocalDate.of(2027, 2, 15)))
        assertEquals(3L, d.periods(LocalDate.of(2027, 6, 1)))
        assertNull(d.nextInstalment(LocalDate.of(2027, 3, 10)))
        assertTrue(d.hasEnded(LocalDate.of(2027, 3, 10)))
        val open = d.copy(endDate = null)
        assertFalse(open.hasEnded(LocalDate.of(2030, 1, 1)))
    }

    @Test fun remainingAfterRepayment() {
        val d = DebtWithRepayments(
            Debt(id = 1, personId = 1, direction = 0, title = "Pizza", amountMinor = 5000, currency = "PLN"),
            listOf(Repayment(id = 1, debtId = 1, amountMinor = 2000)),
        )
        assertEquals(3000L, d.remaining)
    }

    @Test fun groupsBecomeOneEntry() {
        fun debt(id: Long, pid: Long, gid: String?) =
            DebtWithRepayments(Debt(id = id, personId = pid, direction = 1, title = "Internet", amountMinor = 1000, currency = "PLN", groupId = gid), emptyList())
        val data = listOf(
            PersonWithDebts(Person(1, "Paulina"), listOf(debt(1, 1, "g"), debt(3, 1, null))),
            PersonWithDebts(Person(2, "Paweł"), listOf(debt(2, 2, "g"))),
        )
        val list = data.entries(1)
        assertEquals(2, list.size)
        val group = list.filterIsInstance<Entry.GroupEntry>().single()
        assertEquals(2, group.members.size)
        assertEquals(1, list.filterIsInstance<Entry.PersonEntry>().single().debts.size)
        assertTrue(data.entries(0).isEmpty())
    }

    @Test fun versionCompare() {
        assertTrue(Updates.isNewer("1.0.5", "1.0.4"))
        assertTrue(Updates.isNewer("v1.1", "1.0.9"))
        assertFalse(Updates.isNewer("1.0.4", "1.0.4"))
        assertFalse(Updates.isNewer("1.0.3", "1.0.4"))
    }
}

class StatsTest {
    @Test fun monthlyTotals() {
        val zone = java.time.ZoneId.systemDefault()
        fun millis(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli()
        val oneOff = DebtWithRepayments(
            Debt(id = 1, personId = 1, direction = 1, title = "Pizza", amountMinor = 5000, currency = "PLN", createdAt = millis(2026, 11, 3)),
            listOf(
                Repayment(id = 1, debtId = 1, amountMinor = 2000, date = millis(2026, 12, 1)),
                Repayment(id = 2, debtId = 1, amountMinor = 3000, date = millis(2026, 12, 2), forgiven = true),
            ),
        )
        val monthly = DebtWithRepayments(
            Debt(id = 2, personId = 1, direction = 1, title = "Netflix", amountMinor = 1000, currency = "PLN", monthly = true, startDate = millis(2026, 10, 10)),
            emptyList(),
        )
        val other = DebtWithRepayments(Debt(id = 3, personId = 1, direction = 0, title = "x", amountMinor = 999, currency = "PLN"), emptyList())
        val stats = pl.cashshare.data.monthlyStats(listOf(oneOff, monthly, other), 1, "PLN", 3, LocalDate.of(2026, 12, 15))
        assertEquals(3, stats.size)
        assertEquals(1000L, stats[0].charged) // October
        assertEquals(6000L, stats[1].charged) // November
        assertEquals(1000L, stats[2].charged) // December
        assertEquals(2000L, stats[2].repaid)
        assertEquals(3000L, stats[2].forgiven)
    }
}
