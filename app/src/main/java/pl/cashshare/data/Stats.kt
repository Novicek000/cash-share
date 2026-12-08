package pl.cashshare.data

import java.time.LocalDate
import java.time.YearMonth

/** Money that moved in one month, for one direction and currency (minor units). */
data class MonthStat(val month: YearMonth, val charged: Long, val repaid: Long, val forgiven: Long)

/**
 * For the last [months] months (including the current one): how much new debt appeared
 * (one-off debts on the day they were added, monthly debts on every charge date) and how much was paid back.
 */
fun monthlyStats(
    debts: List<DebtWithRepayments>,
    direction: Int,
    currency: String,
    months: Int,
    now: LocalDate = today(),
): List<MonthStat> {
    val last = YearMonth.from(now)
    val range = (months - 1 downTo 0).map { last.minusMonths(it.toLong()) }
    val charged = HashMap<YearMonth, Long>()
    val repaid = HashMap<YearMonth, Long>()
    val forgiven = HashMap<YearMonth, Long>()
    for (d in debts) {
        if (d.debt.direction != direction || d.debt.currency != currency) continue
        if (d.debt.monthly) {
            val start = d.debt.startDate.toLocalDate()
            for (k in 0 until d.debt.periods(now)) {
                val ym = YearMonth.from(start.plusMonths(k))
                charged[ym] = (charged[ym] ?: 0) + d.debt.amountMinor
            }
        } else {
            val ym = YearMonth.from(d.debt.createdAt.toLocalDate())
            charged[ym] = (charged[ym] ?: 0) + d.debt.amountMinor
        }
        for (r in d.repayments) {
            val ym = YearMonth.from(r.date.toLocalDate())
            val map = if (r.forgiven) forgiven else repaid
            map[ym] = (map[ym] ?: 0) + r.amountMinor
        }
    }
    return range.map { MonthStat(it, charged[it] ?: 0, repaid[it] ?: 0, forgiven[it] ?: 0) }
}
